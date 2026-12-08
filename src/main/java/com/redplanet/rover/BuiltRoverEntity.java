package com.redplanet.rover;

import com.redplanet.item.WrenchItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A rover built by hand ({@link RoverAssembly}): the blocks of a {@link RoverFrame}, driven like the
 * open rover. What it is made of decides the rest: its batteries the battery, its storage tanks the
 * air, its motor drives against its weight the speed, its wheels the step height (1 block, or 2 on
 * large wheels only), its lamps the headlights, its chests the cargo.
 *
 * <p>Seats inside a sealed shape of its own blocks are a cabin: with air in its tanks, riders there
 * breathe without a suit, out of the storm, as in the pressurised rover; a cryo bunk on board then
 * makes it a respawn point. Riders on open seats need a suit.
 *
 * <p>Using it: a seat gets in (the clicked one, or the first free); a chest opens it; sneaking with a
 * wrench takes it apart into blocks again. Hull plating, oxygen tanks and battery cells work as on the
 * open rover.
 */
public class BuiltRoverEntity extends RoverEntity {
    /** Whether its shape is made of parts ({@link RoverPart}); off, its one main box is solid instead. */
    public static final boolean USE_PARTS = true;
    /** How many parts it has, used or not: their entity ids are kept for them from the start. */
    public static final int PARTS = 32;

    private static final EntityDataAccessor<CompoundTag> FRAME =
            SynchedEntityData.defineId(BuiltRoverEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Who sits where: rider UUID to seat number. */
    private static final EntityDataAccessor<CompoundTag> SEATING =
            SynchedEntityData.defineId(BuiltRoverEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private @Nullable RoverFrame frame;
    /** Each block's own data (server): a battery's health, a chest's contents saved back in on taking apart. */
    private final Map<Integer, CompoundTag> blockData = new HashMap<>();
    /** The inventories of its chests and barrels, by block number (server). */
    private final Map<Integer, SimpleContainer> inventories = new HashMap<>();
    private final RoverPart[] parts = new RoverPart[PARTS];
    /** Each part's box, local, before turning; fewer than {@link #PARTS}, the rest idle. */
    private List<AABB> partBoxes = List.of();
    private UUID bunkId = UUID.randomUUID();
    /** The seat a player asked for by clicking it, while they are being seated (server). */
    private int wantedSeat = -1;

    public BuiltRoverEntity(EntityType<? extends BuiltRoverEntity> type, Level level) {
        super(type, level);
        for (int i = 0; i < PARTS; i++) {
            parts[i] = new RoverPart(this);
        }
        // Ids for the parts right after the rover's own, as the ender dragon's are.
        setId(ENTITY_COUNTER.getAndAdd(PARTS + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) {
            for (int i = 0; i < PARTS; i++) {
                if (parts[i] != null) {
                    parts[i].setId(id + i + 1);
                }
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FRAME, new CompoundTag());
        builder.define(SEATING, new CompoundTag());
    }

    // --- The frame ---

    public @Nullable RoverFrame frame() {
        return frame;
    }

    /** Sets what it is made of (server, at assembly), its blocks' data included. */
    void setFrame(RoverFrame frame) {
        blockData.clear();
        inventories.clear();
        for (int i = 0; i < frame.pieces.size(); i++) {
            RoverFrame.Piece piece = frame.pieces.get(i);
            if (piece.blockEntity() != null) {
                blockData.put(i, piece.blockEntity());
                if (piece.slots() > 0) {
                    SimpleContainer inventory = new Inventory(piece.slots());
                    NonNullList<ItemStack> items = NonNullList.withSize(piece.slots(), ItemStack.EMPTY);
                    ContainerHelper.loadAllItems(piece.blockEntity(), items, registryAccess());
                    for (int slot = 0; slot < items.size(); slot++) {
                        inventory.setItem(slot, items.get(slot));
                    }
                    inventories.put(i, inventory);
                }
            }
        }
        useFrame(frame);
        entityData.set(FRAME, frame.sync());
    }

    /** The blocks' own data as it stands, inventories written back in (server). */
    Map<Integer, CompoundTag> blockData() {
        Map<Integer, CompoundTag> out = new HashMap<>();
        for (Map.Entry<Integer, CompoundTag> entry : blockData.entrySet()) {
            CompoundTag tag = entry.getValue().copy();
            SimpleContainer inventory = inventories.get(entry.getKey());
            if (inventory != null) {
                tag.remove("Items");
                ContainerHelper.saveAllItems(tag, inventory.getItems(), true, registryAccess());
            }
            out.put(entry.getKey(), tag);
        }
        return out;
    }

    /** Taken apart into blocks: gone, without dropping anything. */
    void discardFrame() {
        inventories.clear();
        discard();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FRAME.equals(key) && level().isClientSide) {
            CompoundTag tag = entityData.get(FRAME);
            if (tag.contains("pieces")) {
                useFrame(RoverFrame.fromSync(tag));
            }
        }
    }

    /** Takes on what the frame makes it: size, speed, step height, health, and its parts' boxes. */
    private void useFrame(RoverFrame frame) {
        this.frame = frame;
        setBase(Attributes.MOVEMENT_SPEED, frame.speed);
        setBase(Attributes.STEP_HEIGHT, frame.stepHeight);
        setBase(Attributes.MAX_HEALTH, frame.maxHealth);
        if (getHealth() > getMaxHealth()) {
            setHealth(getMaxHealth());
        }
        partBoxes = partBoxes(frame);
        refreshDimensions();
        placeParts();
    }

    private void setBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (frame == null) {
            return EntityDimensions.fixed(1.0F, 1.0F);
        }
        return EntityDimensions.fixed(Math.max(frame.sizeX, frame.sizeZ) - 0.02F, frame.sizeY);
    }

    @Override
    public int batteryCapacity() {
        return frame == null ? 0 : frame.batteryCapacity;
    }

    @Override
    public int airCapacity() {
        return frame == null ? 0 : frame.airCapacity;
    }

    @Override
    public double hitchBack() {
        return frame == null ? 0.55 : frame.sizeZ / 2.0 + 0.05;
    }

    /** Its solar panel blocks are its roof panels. */
    @Override
    public int solarPeak() {
        return frame == null ? 0 : frame.solarPeak;
    }

    /** Upgrades come as blocks: solar panels in the frame. */
    @Override
    protected boolean acceptsUpgrades() {
        return false;
    }

    /** Its speed is its frame's ({@link #useFrame}). */
    @Override
    protected void applySpeed() {
    }

    @Override
    protected double costPerBlock() {
        return frame == null ? 30.0 : frame.costPerBlock;
    }

    @Override
    protected int seats() {
        return frame == null ? 0 : frame.seats.size();
    }

    @Override
    public boolean needsSuit() {
        return true;
    }

    // --- Parts ---

    /**
     * The shape as boxes: each column of blocks from its lowest block to its highest, and runs of
     * columns the same height joined into one box, along and then across.
     */
    private static List<AABB> partBoxes(RoverFrame frame) {
        int[][] low = new int[frame.sizeX][frame.sizeZ];
        int[][] high = new int[frame.sizeX][frame.sizeZ];
        for (int[] row : low) {
            java.util.Arrays.fill(row, Integer.MAX_VALUE);
        }
        for (int[] row : high) {
            java.util.Arrays.fill(row, -1);
        }
        for (RoverFrame.Piece piece : frame.pieces) {
            BlockPos pos = piece.pos();
            low[pos.getX()][pos.getZ()] = Math.min(low[pos.getX()][pos.getZ()], pos.getY());
            high[pos.getX()][pos.getZ()] = Math.max(high[pos.getX()][pos.getZ()], pos.getY());
        }
        boolean[][] used = new boolean[frame.sizeX][frame.sizeZ];
        List<AABB> boxes = new ArrayList<>();
        for (int x = 0; x < frame.sizeX; x++) {
            for (int z = 0; z < frame.sizeZ; z++) {
                if (used[x][z] || high[x][z] < 0) {
                    continue;
                }
                int lo = low[x][z];
                int hi = high[x][z];
                int z2 = z;
                while (z2 + 1 < frame.sizeZ && !used[x][z2 + 1] && low[x][z2 + 1] == lo && high[x][z2 + 1] == hi) {
                    z2++;
                }
                int x2 = x;
                grow:
                while (x2 + 1 < frame.sizeX) {
                    for (int zz = z; zz <= z2; zz++) {
                        if (used[x2 + 1][zz] || low[x2 + 1][zz] != lo || high[x2 + 1][zz] != hi) {
                            break grow;
                        }
                    }
                    x2++;
                }
                for (int xx = x; xx <= x2; xx++) {
                    for (int zz = z; zz <= z2; zz++) {
                        used[xx][zz] = true;
                    }
                }
                double ox = -frame.sizeX / 2.0;
                double oz = -frame.sizeZ / 2.0;
                boxes.add(new AABB(x + ox, lo, z + oz, x2 + 1 + ox, hi + 1, z2 + 1 + oz));
            }
        }
        // More boxes than parts: the last part takes in all the rest.
        if (boxes.size() > PARTS) {
            AABB rest = boxes.get(PARTS - 1);
            for (int i = PARTS; i < boxes.size(); i++) {
                rest = rest.minmax(boxes.get(i));
            }
            List<AABB> kept = new ArrayList<>(boxes.subList(0, PARTS - 1));
            kept.add(rest);
            boxes = kept;
        }
        return List.copyOf(boxes);
    }

    /** Puts each part where its box is now, turned with the rover. */
    private void placeParts() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        for (int i = 0; i < PARTS; i++) {
            if (!USE_PARTS || i >= partBoxes.size()) {
                parts[i].place(null);
                continue;
            }
            AABB local = partBoxes.get(i);
            double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (int corner = 0; corner < 4; corner++) {
                Vec3 point = new Vec3((corner & 1) == 0 ? local.minX : local.maxX, 0.0,
                        (corner & 2) == 0 ? local.minZ : local.maxZ).yRot(-yaw);
                minX = Math.min(minX, point.x);
                maxX = Math.max(maxX, point.x);
                minZ = Math.min(minZ, point.z);
                maxZ = Math.max(maxZ, point.z);
            }
            parts[i].place(new AABB(getX() + minX, getY() + local.minY, getZ() + minZ,
                    getX() + maxX, getY() + local.maxY, getZ() + maxZ));
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return USE_PARTS;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    /** With parts, the rover's main box is for the ground only: the parts are what is solid and clicked. */
    @Override
    public boolean isPickable() {
        return !USE_PARTS && super.isPickable();
    }

    @Override
    public boolean canBeCollidedWith() {
        return !USE_PARTS && super.canBeCollidedWith();
    }

    /** It never bumps into its own parts. */
    @Override
    public boolean canCollideWith(Entity other) {
        return !(other instanceof RoverPart part && part.getParent() == this) && super.canCollideWith(other);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // Turned partway round, its corners reach past the main box.
        return getBoundingBox().inflate(getBbWidth() * 0.25, 0.5, getBbWidth() * 0.25);
    }

    @Override
    public void tick() {
        super.tick();
        placeParts();
    }

    // --- Seats ---

    private int seatOf(Entity passenger) {
        CompoundTag seating = entityData.get(SEATING);
        String key = passenger.getStringUUID();
        if (seating.contains(key)) {
            return seating.getInt(key);
        }
        return getPassengers().indexOf(passenger);
    }

    private boolean seatTaken(int seat) {
        for (Entity passenger : getPassengers()) {
            if (seatOf(passenger) == seat) {
                return true;
            }
        }
        return false;
    }

    private boolean sealed(int seat) {
        return frame != null && seat >= 0 && seat < frame.seats.size() && frame.seats.get(seat).sealed();
    }

    /** The seat a new rider gets: the one asked for if free, else the first free one, cabin seats first. */
    private int freeSeat(int wanted) {
        if (frame == null) {
            return -1;
        }
        if (wanted >= 0 && wanted < frame.seats.size() && !seatTaken(wanted)) {
            return wanted;
        }
        int open = -1;
        for (int seat = 0; seat < frame.seats.size(); seat++) {
            if (!seatTaken(seat)) {
                if (sealed(seat)) {
                    return seat;
                }
                if (open < 0) {
                    open = seat;
                }
            }
        }
        return open;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        int seat = level().isClientSide ? -1 : freeSeat(wantedSeat);
        super.addPassenger(passenger);
        if (!level().isClientSide && seat >= 0) {
            CompoundTag seating = entityData.get(SEATING).copy();
            seating.putInt(passenger.getStringUUID(), seat);
            entityData.set(SEATING, seating);
            if (passenger instanceof ServerPlayer player && sealed(seat) && frame != null && frame.bunk
                    && airCapacity() > 0) {
                RoverBunk.claim(player, this);
            }
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide) {
            CompoundTag seating = entityData.get(SEATING).copy();
            seating.remove(passenger.getStringUUID());
            entityData.set(SEATING, seating);
        }
    }

    /** The driver is whoever sits behind the console. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player player && seatOf(passenger) == 0) {
                return player;
            }
        }
        return null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        int seat = seatOf(entity);
        if (frame == null || seat < 0 || seat >= frame.seats.size()) {
            return new Vec3(0.0, 1.0, 0.0);
        }
        return frame.seats.get(seat).ride().yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected boolean needsSuitFor(Entity passenger) {
        return !sealed(seatOf(passenger));
    }

    @Override
    protected boolean needsSuitToBoard(Player player) {
        return !sealed(freeSeat(wantedSeat));
    }

    @Override
    public boolean cabinAir(Player rider) {
        return sealed(seatOf(rider)) && air() > 0;
    }

    @Override
    public @Nullable UUID bunkId() {
        return frame != null && frame.bunk ? bunkId : null;
    }

    /** Off the nearest side of the rover from the rider's seat. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        int seat = seatOf(passenger);
        if (frame == null || seat < 0 || seat >= frame.seats.size()) {
            return super.getDismountLocationForPassenger(passenger);
        }
        Vec3 ride = frame.seats.get(seat).ride();
        double halfX = frame.sizeX / 2.0 + 0.6;
        double halfZ = frame.sizeZ / 2.0 + 0.6;
        List<Vec3> exits = new ArrayList<>(List.of(
                new Vec3(ride.x >= 0 ? halfX : -halfX, 0, ride.z),
                new Vec3(ride.x >= 0 ? -halfX : halfX, 0, ride.z),
                new Vec3(ride.x, 0, -halfZ),
                new Vec3(ride.x, 0, halfZ)));
        exits.sort(java.util.Comparator.comparingDouble(exit -> exit.distanceToSqr(ride.x, 0, ride.z)));
        for (Vec3 exit : exits) {
            Vec3 world = exit.yRot(-getYRot() * Mth.DEG_TO_RAD).add(position());
            BlockPos at = BlockPos.containing(world);
            for (BlockPos pos : List.of(at, at.above(), at.below())) {
                Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos, true);
                if (spot != null) {
                    return spot;
                }
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void tickCabin(ServerLevel level) {
        if (tickCount % 20 != 0 || bunkId() == null) {
            return;
        }
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof ServerPlayer player) {
                RoverBunk.follow(player, this);
            }
        }
    }

    // --- Lights ---

    @Override
    public @Nullable Vec3 headlightOrigin() {
        if (frame == null || frame.headlight == null) {
            return null;
        }
        return position().add(frame.headlight.yRot(-getYRot() * Mth.DEG_TO_RAD));
    }

    // --- Using it ---

    /** Which of its blocks {@code player} is looking at, by number, or -1. */
    public int lookedAt(Player player) {
        if (frame == null) {
            return -1;
        }
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        Vec3 from = player.getEyePosition().subtract(position()).yRot(yaw);
        Vec3 to = from.add(player.getViewVector(1.0F).yRot(yaw).scale(player.entityInteractionRange() + 2.0));
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < frame.pieces.size(); i++) {
            Optional<Vec3> hit = frame.box(frame.pieces.get(i).pos()).clip(from, to);
            if (hit.isPresent() && hit.get().distanceToSqr(from) < bestDistance) {
                bestDistance = hit.get().distanceToSqr(from);
                best = i;
            }
        }
        return best;
    }

    /** Whether a hangar remote panel is built into it. */
    public boolean hasHangarPanel() {
        if (frame == null) {
            return false;
        }
        for (RoverFrame.Piece piece : frame.pieces) {
            if (piece.state().getBlock() instanceof com.redplanet.machine.hangar.HangarRemotePanelBlock) {
                return true;
            }
        }
        return false;
    }

    /** The link of the first linked hangar remote panel built into it, or null. Server side only. */
    public @org.jetbrains.annotations.Nullable net.minecraft.core.GlobalPos hangarLink() {
        if (frame == null) {
            return null;
        }
        for (RoverFrame.Piece piece : frame.pieces) {
            if (piece.state().getBlock() instanceof com.redplanet.machine.hangar.HangarRemotePanelBlock) {
                net.minecraft.core.GlobalPos link = com.redplanet.machine.hangar.HangarRemote.linkIn(piece.blockEntity());
                if (link != null) {
                    return link;
                }
            }
        }
        return null;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (frame == null) {
            return InteractionResult.PASS;
        }
        if (held.getItem() instanceof WrenchItem && player.isShiftKeyDown()) {
            if (!client) {
                RoverAssembly.disassemble(this, player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        int looked = lookedAt(player);
        RoverFrame.Piece piece = looked >= 0 ? frame.pieces.get(looked) : null;
        // A chest or barrel opens, sneaking or not.
        if (piece != null && piece.slots() > 0) {
            if (!client) {
                SimpleContainer inventory = inventories.get(looked);
                if (inventory != null && inventory.getContainerSize() % 9 == 0 && inventory.getContainerSize() <= 54) {
                    int rows = inventory.getContainerSize() / 9;
                    player.openMenu(new SimpleMenuProvider((id, playerInventory, who) ->
                            new ChestMenu(chestMenu(rows), id, playerInventory, inventory, rows),
                            piece.state().getBlock().getName()));
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        // A hangar remote panel built in is pressed.
        if (piece != null && piece.state().getBlock() instanceof com.redplanet.machine.hangar.HangarRemotePanelBlock) {
            if (level() instanceof ServerLevel server) {
                com.redplanet.machine.hangar.HangarRemote.press(server,
                        com.redplanet.machine.hangar.HangarRemote.linkIn(piece.blockEntity()), position(), player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        // Clicking a seat asks for that one.
        wantedSeat = -1;
        if (piece != null) {
            for (int seat = 0; seat < frame.seats.size(); seat++) {
                if (frame.seats.get(seat).pos().equals(piece.pos())) {
                    wantedSeat = seat;
                }
            }
        }
        InteractionResult result = super.interact(player, hand);
        wantedSeat = -1;
        return result;
    }

    private static net.minecraft.world.inventory.MenuType<ChestMenu> chestMenu(int rows) {
        return switch (rows) {
            case 1 -> net.minecraft.world.inventory.MenuType.GENERIC_9x1;
            case 2 -> net.minecraft.world.inventory.MenuType.GENERIC_9x2;
            case 3 -> net.minecraft.world.inventory.MenuType.GENERIC_9x3;
            case 4 -> net.minecraft.world.inventory.MenuType.GENERIC_9x4;
            case 5 -> net.minecraft.world.inventory.MenuType.GENERIC_9x5;
            default -> net.minecraft.world.inventory.MenuType.GENERIC_9x6;
        };
    }

    // --- Damage ---

    /** Players don't break it by hitting it, in creative either: the wrench takes it apart. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Player player && source.getEntity() == player) {
            if (!level().isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.built_rover.use_wrench"), true);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    /** Wrecked: its inventories spill, and its blocks drop as broken blocks would. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        for (SimpleContainer inventory : inventories.values()) {
            Containers.dropContents(level, this, inventory);
        }
        inventories.clear();
        if (frame == null) {
            return;
        }
        BlockPos at = blockPosition();
        for (RoverFrame.Piece piece : frame.pieces) {
            for (ItemStack drop : Block.getDrops(piece.state(), level, at, null)) {
                spawnAtLocation(drop);
            }
        }
    }

    // --- Saving ---

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (frame != null) {
            tag.put("frame", frame.save(blockData()));
        }
        tag.putUUID("bunk_id", bunkId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("frame")) {
            setFrame(RoverFrame.load(tag.getCompound("frame")));
        }
        if (tag.hasUUID("bunk_id")) {
            bunkId = tag.getUUID("bunk_id");
        }
        // After the frame: the battery and air capacities come from it.
        super.readAdditionalSaveData(tag);
    }

    /** A chest's contents, open only while the rover is there and the player near it. */
    private final class Inventory extends SimpleContainer {
        Inventory(int size) {
            super(size);
        }

        @Override
        public boolean stillValid(Player player) {
            return isAlive() && player.distanceToSqr(BuiltRoverEntity.this) < 100.0;
        }
    }
}

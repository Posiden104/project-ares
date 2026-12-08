package com.redplanet.machine.hangar;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.machine.SolarPanelBlockEntity;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import com.redplanet.rover.RoverEntity;
import com.redplanet.rover.RoverItem;
import com.redplanet.weather.RedPlanetEntities;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The vehicle hangar: a controller on the wall of a bay big enough to drive a rover into
 * ({@link #WIDTH} across, {@link #DEPTH} deep and {@link #HEIGHT} high, in front of the controller),
 * with a floor under all of it and a roof over all of it. The bay and its floor and roof are the
 * multiblock: the controller checks them every second and does nothing while they are not whole.
 *
 * <ul>
 *   <li><b>Build</b>: with the parts ({@link #PARTS}) in its inventory, the bay empty and power, it builds
 *       a rover in the middle of the bay over {@link Tuning#HANGAR_BUILD_TICKS}, drawing
 *       {@link Tuning#HANGAR_BUILD_PER_TICK} FE a tick. The parts are taken when it starts. The rover
 *       comes out charged, facing out along the bay.
 *   <li><b>Store</b>: a rover parked in the bay, with nobody in it, goes into the rover slot, cargo and
 *       all. <b>Deploy</b> puts it back in the middle of the bay.
 *   <li>Rovers in the bay, and the one in the slot, are charged from its power.
 *   <li>Solar panels standing on the roof over the bay feed it directly, no cables needed; it also takes
 *       power by cable like any machine.
 * </ul>
 */
public class HangarBlockEntity extends PoweredBlockEntity implements MenuProvider {
    public static final int WIDTH = 5;
    public static final int DEPTH = 8;
    public static final int HEIGHT = 3;
    /** How far above the bay's top the roof may be. */
    private static final int ROOF_REACH = 4;

    public static final int PART_SLOTS = 12;
    public static final int ROVER_SLOT = PART_SLOTS;
    public static final int SLOTS = PART_SLOTS + 1;

    /** What a rover is built from. */
    public record Part(Supplier<? extends Item> item, int count) {}

    public static final List<Part> PARTS = List.of(
            new Part(() -> RedPlanetItems.ROVER_CHASSIS.get(), 1),
            new Part(() -> RedPlanetItems.ROVER_WHEEL.get(), 4),
            new Part(() -> RedPlanetItems.ROVER_BATTERY_PACK.get(), 1),
            new Part(() -> RedPlanetItems.ROVER_CONSOLE.get(), 1));

    /** Loaded with the parts above, a cabin makes the build a pressurised rover. */
    public static final Part CABIN = new Part(() -> RedPlanetItems.ROVER_CABIN.get(), 1);

    public static final int STATUS_READY = 0;
    public static final int STATUS_NO_FLOOR = 1;
    public static final int STATUS_NO_ROOF = 2;
    public static final int STATUS_BLOCKED = 3;
    public static final int STATUS_BUILDING = 4;
    public static final int STATUS_NO_POWER = 5;

    public static final int DATA_ENERGY = 0;
    public static final int DATA_CAPACITY = 1;
    public static final int DATA_STATUS = 2;
    public static final int DATA_PROGRESS = 3;
    public static final int DATA_SOLAR = 4;
    public static final int DATA_PANELS = 5;
    public static final int DATA_ROVERS = 6;
    public static final int DATA_PROBLEMS = 7;
    public static final int DATA_COUNT = 8;
    /** Energy goes to the screen in hundreds of FE: a container data value is 16 bits. */
    public static final int ENERGY_UNIT = 100;

    private final MachineEnergy energy = new MachineEnergy(Tuning.HANGAR_BUFFER, Tuning.HANGAR_MAX_INPUT, 0, this::setChanged);

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == ROVER_SLOT ? stack.getItem() instanceof RoverItem : isPart(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == ROVER_SLOT ? 1 : 64;
        }
    };

    private int status = STATUS_NO_FLOOR;
    /** Cells of the bay that are not clear, or columns with no floor or roof: what the status is about. */
    private int problems;
    /** Ticks of building done; 0 while not building. */
    private int progress;
    private boolean building;
    /** What is being built: the pressurised rover, if a cabin went in. */
    private boolean pressurised;
    private int solarLastTick;
    private int panels;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_ENERGY -> energy.getEnergyStored() / ENERGY_UNIT;
                case DATA_CAPACITY -> energy.getMaxEnergyStored() / ENERGY_UNIT;
                case DATA_STATUS -> status;
                case DATA_PROGRESS -> progress;
                case DATA_SOLAR -> solarLastTick;
                case DATA_PANELS -> panels;
                case DATA_ROVERS -> roversInBay().size();
                case DATA_PROBLEMS -> problems;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public HangarBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.HANGAR.get(), pos, state);
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public IEnergyStorage energy(@Nullable Direction side) {
        return energy;
    }

    public ItemStackHandler items() {
        return items;
    }

    public ContainerData data() {
        return data;
    }

    /** Building, and how far along: for the renderer, as last synced. */
    /** The bay's status: on the client, as last synced, for the outline's colour. */
    public int status() {
        return status;
    }

    public boolean building() {
        return building;
    }

    public int progress() {
        return progress;
    }

    /** Whether the rover being built is the pressurised one: for the renderer, as last synced. */
    public boolean pressurised() {
        return pressurised;
    }

    public static boolean isPart(ItemStack stack) {
        if (stack.is(CABIN.item().get())) {
            return true;
        }
        for (Part part : PARTS) {
            if (stack.is(part.item().get())) {
                return true;
            }
        }
        return false;
    }

    /** How many of an item the part slots hold. */
    public int count(Item item) {
        int total = 0;
        for (int i = 0; i < PART_SLOTS; i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private boolean hasParts() {
        for (Part part : PARTS) {
            if (count(part.item().get()) < part.count()) {
                return false;
            }
        }
        return true;
    }

    private boolean hasCabin() {
        return count(CABIN.item().get()) >= CABIN.count();
    }

    private void takeParts(boolean withCabin) {
        List<Part> parts = new java.util.ArrayList<>(PARTS);
        if (withCabin) {
            parts.add(CABIN);
        }
        for (Part part : parts) {
            int left = part.count();
            for (int i = 0; i < PART_SLOTS && left > 0; i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (stack.is(part.item().get())) {
                    int taken = Math.min(left, stack.getCount());
                    items.extractItem(i, taken, false);
                    left -= taken;
                }
            }
        }
    }

    // --- The bay ---

    private Direction facing() {
        return getBlockState().getValue(HangarBlock.FACING);
    }

    /** A cell of the bay: {@code along} 1..DEPTH out from the controller, {@code across} -2..2, {@code up} 0..HEIGHT-1. */
    private BlockPos cell(int along, int across, int up) {
        Direction facing = facing();
        Direction right = facing.getClockWise();
        return worldPosition.relative(facing, along).relative(right, across).above(up);
    }

    /** The bay's space, for finding rovers in it and for the renderer. */
    public AABB bay() {
        BlockPos a = cell(1, -WIDTH / 2, 0);
        BlockPos b = cell(DEPTH, WIDTH / 2, HEIGHT - 1);
        return new AABB(a).minmax(new AABB(b));
    }

    /** Where a rover stands in the bay: the middle of its floor. */
    public Vec3 bayCentre() {
        AABB bay = bay();
        return new Vec3((bay.minX + bay.maxX) / 2.0, bay.minY, (bay.minZ + bay.maxZ) / 2.0);
    }

    /** The way a rover built here faces: out along the bay, away from the controller. */
    public float roverYaw() {
        return facing().toYRot();
    }

    /** Checks the bay, its floor and its roof; sets {@link #status} and {@link #problems}; counts roof panels. */
    private void check(ServerLevel level) {
        int before = status;
        checkBay(level);
        if (status != before) {
            // Clients colour the bay's outline by it.
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    private void checkBay(ServerLevel level) {
        int blocked = 0;
        int noFloor = 0;
        int noRoof = 0;
        panels = 0;
        for (int along = 1; along <= DEPTH; along++) {
            for (int across = -WIDTH / 2; across <= WIDTH / 2; across++) {
                BlockPos floor = cell(along, across, -1);
                if (!level.isLoaded(floor) || level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
                    noFloor++;
                }
                for (int up = 0; up < HEIGHT; up++) {
                    BlockPos at = cell(along, across, up);
                    if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                        blocked++;
                    }
                }
                BlockPos roof = roofOver(level, cell(along, across, HEIGHT));
                if (roof == null) {
                    noRoof++;
                } else if (level.getBlockEntity(roof.above()) instanceof SolarPanelBlockEntity) {
                    panels++;
                }
            }
        }
        if (noFloor > 0) {
            status = STATUS_NO_FLOOR;
            problems = noFloor;
        } else if (noRoof > 0) {
            status = STATUS_NO_ROOF;
            problems = noRoof;
        } else if (blocked > 0) {
            status = STATUS_BLOCKED;
            problems = blocked;
        } else {
            status = building ? STATUS_BUILDING : STATUS_READY;
            problems = 0;
        }
    }

    /** The roof over a column: the first solid block from the bay's top up to {@link #ROOF_REACH}. */
    private static @Nullable BlockPos roofOver(Level level, BlockPos top) {
        for (int i = 0; i <= ROOF_REACH; i++) {
            BlockPos at = top.above(i);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                return at;
            }
        }
        return null;
    }

    public boolean formed() {
        return status == STATUS_READY || status == STATUS_BUILDING || status == STATUS_NO_POWER;
    }

    private List<RoverEntity> roversInBay() {
        if (level == null) {
            return List.of();
        }
        return level.getEntitiesOfClass(RoverEntity.class, bay(), RoverEntity::isAlive);
    }

    // --- Ticking ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, HangarBlockEntity hangar) {
        ServerLevel server = (ServerLevel) level;
        if (Math.floorMod(server.getGameTime() + pos.asLong(), 20) == 0) {
            hangar.check(server);
        }
        hangar.drawSolar(server);
        hangar.chargeRovers();
        if (hangar.building) {
            hangar.tickBuild(server);
        }
    }

    /** Pulls what the panels on the roof over the bay have made into its own store. */
    private void drawSolar(ServerLevel level) {
        int drawn = 0;
        if (formed() && panels > 0) {
            for (int along = 1; along <= DEPTH; along++) {
                for (int across = -WIDTH / 2; across <= WIDTH / 2; across++) {
                    BlockPos roof = roofOver(level, cell(along, across, HEIGHT));
                    if (roof != null && level.getBlockEntity(roof.above()) instanceof SolarPanelBlockEntity panel) {
                        int room = energy.getMaxEnergyStored() - energy.getEnergyStored();
                        if (room <= 0) {
                            break;
                        }
                        int got = panel.energy().extractEnergy(room, false);
                        energy.generate(got);
                        drawn += got;
                    }
                }
            }
        }
        solarLastTick = drawn;
    }

    /** Rovers parked in the bay, and the one in the slot, are topped up. */
    private void chargeRovers() {
        for (RoverEntity rover : roversInBay()) {
            int wanted = Math.min(Tuning.ROVER_CHARGE_PER_TICK, energy.getEnergyStored());
            int given = rover.charge(wanted);
            if (given > 0) {
                energy.consume(given);
                rover.markCharging();
            }
        }
        ItemStack stored = items.getStackInSlot(ROVER_SLOT);
        if (!stored.isEmpty()) {
            int battery = stored.getItem() instanceof RoverItem kind ? kind.battery() : Tuning.ROVER_BATTERY;
            int charge = stored.getOrDefault(RedPlanetDataComponents.STORED_ENERGY.get(), battery);
            int wanted = Math.min(Math.min(Tuning.ROVER_CHARGE_PER_TICK, battery - charge),
                    energy.getEnergyStored());
            if (wanted > 0 && energy.consume(wanted)) {
                stored.set(RedPlanetDataComponents.STORED_ENERGY.get(), charge + wanted);
                setChanged();
            }
        }
    }

    private void tickBuild(ServerLevel level) {
        if (!formed()) {
            return; // paused until the bay is whole again
        }
        if (!energy.consume(Tuning.HANGAR_BUILD_PER_TICK)) {
            status = STATUS_NO_POWER;
            return;
        }
        status = STATUS_BUILDING;
        progress++;
        if (progress % 10 == 0) {
            sync();
            Vec3 centre = bayCentre();
            double height = 1.6 * progress / Tuning.HANGAR_BUILD_TICKS;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, centre.x, centre.y + height, centre.z, 12, 1.0, 0.05, 2.0, 0.1);
            level.playSound(null, BlockPos.containing(centre), progress % 40 == 0 ? SoundEvents.ANVIL_USE : SoundEvents.CHAIN_PLACE,
                    SoundSource.BLOCKS, 0.4F, 1.2F + level.random.nextFloat() * 0.4F);
        }
        if (progress >= Tuning.HANGAR_BUILD_TICKS) {
            RoverEntity rover = spawnRover(level, new ItemStack(pressurised ? RedPlanetItems.PRESSURISED_ROVER.get() : RedPlanetItems.ROVER.get()));
            building = false;
            progress = 0;
            status = STATUS_READY;
            if (rover != null) {
                level.playSound(null, rover.blockPosition(), SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
            }
            sync();
        }
        setChanged();
    }

    private @Nullable RoverEntity spawnRover(ServerLevel level, ItemStack item) {
        if (!(item.getItem() instanceof RoverItem kind)) {
            return null;
        }
        RoverEntity rover = kind.entityType().create(level);
        if (rover == null) {
            return null;
        }
        Vec3 at = bayCentre();
        float yaw = roverYaw();
        rover.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        rover.setYBodyRot(yaw);
        rover.setYHeadRot(yaw);
        rover.fromItem(item);
        if (item.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            rover.setCustomName(item.getHoverName());
        }
        level.addFreshEntity(rover);
        return rover;
    }

    // --- Buttons ---

    void build(Player player) {
        if (building) {
            return;
        }
        if (!formed()) {
            tell(player, "message.redplanet.hangar.not_formed");
        } else if (!roversInBay().isEmpty()) {
            tell(player, "message.redplanet.hangar.bay_occupied");
        } else if (!hasParts()) {
            tell(player, "message.redplanet.hangar.no_parts");
        } else {
            pressurised = hasCabin();
            takeParts(pressurised);
            building = true;
            progress = 0;
            status = STATUS_BUILDING;
            setChanged();
            sync();
        }
    }

    void store(Player player) {
        if (!items.getStackInSlot(ROVER_SLOT).isEmpty()) {
            tell(player, "message.redplanet.hangar.slot_full");
            return;
        }
        for (RoverEntity rover : roversInBay()) {
            if (rover.isVehicle()) {
                continue;
            }
            items.setStackInSlot(ROVER_SLOT, rover.toItem());
            rover.discard();
            if (level != null) {
                level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
            return;
        }
        tell(player, "message.redplanet.hangar.no_rover");
    }

    void deploy(Player player) {
        ItemStack stored = items.getStackInSlot(ROVER_SLOT);
        if (stored.isEmpty() || !(level instanceof ServerLevel server)) {
            return;
        }
        if (!formed() || building || !roversInBay().isEmpty()) {
            tell(player, "message.redplanet.hangar.bay_occupied");
            return;
        }
        if (spawnRover(server, stored) != null) {
            items.setStackInSlot(ROVER_SLOT, ItemStack.EMPTY);
            server.playSound(null, worldPosition, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
        }
    }

    private static void tell(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    // --- Saving and syncing ---

    private void sync() {
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("building", building);
        tag.putBoolean("pressurised", pressurised);
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
        if (tag.contains("energy")) {
            energy.setStored(tag.getInt("energy"));
        }
        building = tag.getBoolean("building");
        pressurised = tag.getBoolean("pressurised");
        progress = tag.getInt("progress");
        if (tag.contains("status")) {
            status = tag.getInt("status");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("building", building);
        tag.putBoolean("pressurised", pressurised);
        tag.putInt("progress", progress);
        tag.putInt("status", status);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.redplanet.hangar_controller");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new HangarMenu(id, inventory, this);
    }

}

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
 *   <li>Solar panels standing on the roof over the bay (or raised on solar stands or trackers there)
 *       feed it directly, no cables needed; it also takes
 *       power by cable like any machine.
 * </ul>
 */
public class HangarBlockEntity extends PoweredBlockEntity implements MenuProvider {
    /** The smallest bay. It grows into a bigger room, up to {@link Tuning#HANGAR_MAX_WIDTH} and the rest ({@link #size}). */
    public static final int WIDTH = Tuning.HANGAR_MIN_WIDTH;
    public static final int DEPTH = Tuning.HANGAR_MIN_DEPTH;
    public static final int HEIGHT = Tuning.HANGAR_MIN_HEIGHT;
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

    /** In place of the chassis: the rover comes out on an alloy chassis, lighter and faster. */
    public static final Part ALLOY_CHASSIS = new Part(() -> RedPlanetItems.ALLOY_ROVER_CHASSIS.get(), 1);

    /** What repairing a wreck in the rover slot takes, instead of the parts. */
    public static final List<Part> REPAIR = List.of(
            new Part(() -> com.redplanet.block.RedPlanetBlocks.HULL_PLATING.get().asItem(), Tuning.ROVER_REPAIR_PLATING),
            new Part(() -> RedPlanetItems.MOTOR.get(), Tuning.ROVER_REPAIR_MOTORS));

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
    public static final int DATA_WIDTH = 8;
    public static final int DATA_DEPTH = 9;
    public static final int DATA_HEIGHT = 10;
    public static final int DATA_COUNT = 11;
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
            return slot == ROVER_SLOT ? fitsRoverSlot(stack) : isPart(stack);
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
    /** What is being built is a repair of the wreck in the rover slot. */
    private boolean repairing;
    /** The bay's size as it last checked: across, along and up. Synced, for the outline. */
    private int width = WIDTH;
    private int depth = DEPTH;
    private int height = HEIGHT;
    /** A hangar door across the far end of the bay, or null. */
    private @Nullable BlockPos door;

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
                case DATA_WIDTH -> width;
                case DATA_DEPTH -> depth;
                case DATA_HEIGHT -> height;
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
        if (stack.is(CABIN.item().get()) || stack.is(ALLOY_CHASSIS.item().get())) {
            return true;
        }
        for (Part part : PARTS) {
            if (stack.is(part.item().get())) {
                return true;
            }
        }
        for (Part part : REPAIR) {
            if (stack.is(part.item().get())) {
                return true;
            }
        }
        return false;
    }

    /** The rover slot takes a rover to store, or a wreck to repair. */
    public static boolean fitsRoverSlot(ItemStack stack) {
        return stack.getItem() instanceof RoverItem || stack.getItem() instanceof com.redplanet.rover.WreckedRoverItem;
    }

    /** Whether the rover slot holds a wreck, so Build repairs it. */
    public boolean hasWreck() {
        return items.getStackInSlot(ROVER_SLOT).getItem() instanceof com.redplanet.rover.WreckedRoverItem;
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

    /** How many of a part are loaded: for the chassis, an alloy chassis counts too. */
    public static int loaded(Part part, java.util.function.ToIntFunction<Item> count) {
        int have = count.applyAsInt(part.item().get());
        if (part.item().get() == RedPlanetItems.ROVER_CHASSIS.get()) {
            have += count.applyAsInt(ALLOY_CHASSIS.item().get());
        }
        return have;
    }

    private boolean hasParts(List<Part> parts) {
        for (Part part : parts) {
            if (loaded(part, this::count) < part.count()) {
                return false;
            }
        }
        return true;
    }

    private boolean hasCabin() {
        return count(CABIN.item().get()) >= CABIN.count();
    }

    /** Takes the parts for a build; returns whether an alloy chassis went in place of the plain one. */
    private boolean takeParts(boolean withCabin) {
        List<Part> parts = new java.util.ArrayList<>();
        boolean alloy = count(ALLOY_CHASSIS.item().get()) >= 1;
        for (Part part : PARTS) {
            parts.add(alloy && part.item().get() == RedPlanetItems.ROVER_CHASSIS.get() ? ALLOY_CHASSIS : part);
        }
        if (withCabin) {
            parts.add(CABIN);
        }
        take(parts);
        return alloy;
    }

    private void take(List<Part> parts) {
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
        BlockPos a = cell(1, -width / 2, 0);
        BlockPos b = cell(depth, width / 2, height - 1);
        return new AABB(a).minmax(new AABB(b));
    }

    /** The bay's size: across, along and up. On the client, as last synced. */
    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public int height() {
        return height;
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
        long size = (long) width << 16 | depth << 8 | height;
        checkBay(level);
        if (status != before || size != ((long) width << 16 | depth << 8 | height)) {
            // Clients colour the bay's outline by it.
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    private void checkBay(ServerLevel level) {
        // The smallest bay first: it must be whole before the bay looks for more room.
        width = WIDTH;
        depth = DEPTH;
        height = HEIGHT;
        checkSize(level);
        if (status == STATUS_READY || status == STATUS_BUILDING) {
            grow(level);
            checkSize(level);
        }
        findDoor(level);
    }

    /** A cell the bay can use: clear, and not a hangar door (open or shut, a door is the bay's end). */
    private static boolean clear(Level level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return state.getCollisionShape(level, at).isEmpty() && !(state.getBlock() instanceof HangarDoorBlock);
    }

    /** A column the bay can take in: floor under it, clear for the bay's height, a roof over it. */
    private boolean column(Level level, int along, int across) {
        BlockPos floor = cell(along, across, -1);
        if (!level.isLoaded(floor) || level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
            return false;
        }
        for (int up = 0; up < height; up++) {
            if (!clear(level, cell(along, across, up))) {
                return false;
            }
        }
        return roofOver(level, cell(along, across, height)) != null;
    }

    /**
     * Grows the bay into the room it stands in: longer, while each row across is clear and roofed;
     * then wider, a column each side at a time; then taller, while the layer above is clear and still
     * roofed. Never past {@link Tuning#HANGAR_MAX_WIDTH} and the rest.
     */
    private void grow(ServerLevel level) {
        while (depth < Tuning.HANGAR_MAX_DEPTH && row(level, depth + 1)) {
            depth++;
        }
        while (width + 2 <= Tuning.HANGAR_MAX_WIDTH && side(level, width / 2 + 1) && side(level, -(width / 2 + 1))) {
            width += 2;
        }
        while (height < Tuning.HANGAR_MAX_HEIGHT && layer(level, height)) {
            height++;
        }
    }

    private boolean row(Level level, int along) {
        for (int across = -width / 2; across <= width / 2; across++) {
            if (!column(level, along, across)) {
                return false;
            }
        }
        return true;
    }

    private boolean side(Level level, int across) {
        for (int along = 1; along <= depth; along++) {
            if (!column(level, along, across)) {
                return false;
            }
        }
        return true;
    }

    /** Whether the bay can rise to take in layer {@code up}: all of it clear, a roof still over each column. */
    private boolean layer(Level level, int up) {
        for (int along = 1; along <= depth; along++) {
            for (int across = -width / 2; across <= width / 2; across++) {
                if (!clear(level, cell(along, across, up)) || roofOver(level, cell(along, across, up + 1)) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Finds a hangar door across the far end of the bay, if there is one. */
    private void findDoor(Level level) {
        door = null;
        for (int across = -width / 2 - 1; across <= width / 2 + 1 && door == null; across++) {
            for (int up = 0; up <= height && door == null; up++) {
                BlockPos at = cell(depth + 1, across, up);
                if (level.getBlockState(at).getBlock() instanceof HangarDoorBlock) {
                    door = at.immutable();
                }
            }
        }
    }

    /**
     * Opens the bay's door, if it has one, for a rover coming or going. A bay holding air is pumped down
     * into its tanks first, and the door opens after.
     */
    private void openDoor() {
        if (!(level instanceof ServerLevel server) || !hasDoor(server)) {
            return;
        }
        if (bayHoldsAir(server)) {
            if (cycle == CYCLE_IDLE) {
                startPumpDown(server, null);
            }
            return;
        }
        HangarDoorBlock.setOpen(server, door, true);
    }

    /** The hangar door across the far end of the bay, as it last checked, or null. */
    public @Nullable BlockPos door() {
        return door;
    }

    private boolean hasDoor(Level level) {
        return door != null && level.getBlockState(door).getBlock() instanceof HangarDoorBlock;
    }

    private boolean doorOpen(Level level) {
        return hasDoor(level) && level.getBlockState(door).getValue(HangarDoorBlock.OPEN);
    }

    // --- The remote: pumping the bay down to open the door, and shutting it to fill the bay ---

    private static final int CYCLE_IDLE = 0;
    private static final int CYCLE_PUMP_DOWN = 1;
    private static final int CYCLE_FILL = 2;
    /** Waiting for the door to shut and the bay to become a room before filling it. */
    private static final int CYCLE_SHUTTING = 3;

    private int cycle = CYCLE_IDLE;
    private int shutting;
    /** Who pressed the remote, to tell them how it goes. Not saved. */
    private @Nullable java.util.UUID presser;

    /** A cell in the middle of the bay's floor row: where its air is read. */
    private BlockPos bayCell() {
        return cell(Math.max(1, depth / 2), 0, 0);
    }

    /** The bay's air, if the bay is a sealed room right now. */
    private @Nullable com.redplanet.habitat.AirSpace bayRoom(ServerLevel level) {
        BlockPos at = bayCell();
        if (!level.isLoaded(at)) {
            return null;
        }
        com.redplanet.habitat.AirSpace room = com.redplanet.habitat.AirSpaces.trackedAt(level, at);
        if (room == null) {
            room = com.redplanet.habitat.AirSpaces.roomAt(level, at);
        }
        return room == null || room.leaking() ? null : room;
    }

    /**
     * The bay's air pressure (1 is a full room), or -1 if the bay is not a sealed room: for display
     * panels.
     */
    public double bayPressure(ServerLevel level) {
        com.redplanet.habitat.AirSpace room = bayRoom(level);
        return room == null ? -1.0 : room.pressure();
    }

    /** Whether the bay's door, if it has one, is open; null if it has none. For display panels. */
    public @Nullable Boolean doorState(Level level) {
        return hasDoor(level) ? doorOpen(level) : null;
    }

    /** Whether the bay is sealed and holds enough air that opening the door would vent it. */
    private boolean bayHoldsAir(ServerLevel level) {
        com.redplanet.habitat.AirSpace room = com.redplanet.habitat.AirSpaces.trackedAt(level, bayCell());
        return room != null && !room.leaking() && room.pressure() > Tuning.HANGAR_EMPTY_PRESSURE;
    }

    /** Whether a remote cycle is running: the door stays as it is meanwhile. */
    public boolean cycling() {
        return cycle != CYCLE_IDLE;
    }

    /**
     * The remote was pressed. A bay holding air is pumped down into its tanks and then its door opens.
     * Otherwise the door shuts, if it was open, and the bay fills from the tanks. (The door also shuts
     * itself a little after it was last needed, so an empty bay behind a shut door fills too.)
     */
    public void remote(@Nullable Player player) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!hasDoor(server)) {
            remoteTell(player, "message.redplanet.hangar_remote.no_door", net.minecraft.ChatFormatting.RED);
            return;
        }
        if (cycle != CYCLE_IDLE) {
            remoteTell(player, "message.redplanet.hangar_remote.busy", net.minecraft.ChatFormatting.GOLD);
            return;
        }
        presser = player == null ? null : player.getUUID();
        if (bayHoldsAir(server)) {
            startPumpDown(server, player);
            return;
        }
        if (doorOpen(server)) {
            List<BlockPos> blocks = HangarDoorBlock.door(server, door);
            if (HangarDoorBlock.blocked(server, blocks)) {
                remoteTell(player, "message.redplanet.hangar_remote.doorway_blocked", net.minecraft.ChatFormatting.RED);
                presser = null;
                return;
            }
            HangarDoorBlock.setOpen(server, door, false);
            remoteTell(player, "message.redplanet.hangar_remote.closing", net.minecraft.ChatFormatting.AQUA);
        }
        cycle = CYCLE_SHUTTING;
        shutting = Tuning.HANGAR_SHUT_TICKS;
        setChanged();
    }

    private void startPumpDown(ServerLevel server, @Nullable Player player) {
        cycle = CYCLE_PUMP_DOWN;
        remoteTell(player, "message.redplanet.hangar_remote.depressurising", net.minecraft.ChatFormatting.AQUA);
        server.playSound(null, worldPosition, com.redplanet.RedPlanetSounds.AIRLOCK_CYCLE.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
        setChanged();
    }

    private void tickCycle(ServerLevel server) {
        if (cycle == CYCLE_SHUTTING) {
            if (--shutting > 0) {
                return;
            }
            com.redplanet.habitat.AirSpace room = bayRoom(server);
            if (room == null) {
                endCycle(server, "message.redplanet.hangar_remote.not_sealed", net.minecraft.ChatFormatting.RED);
                return;
            }
            cycle = CYCLE_FILL;
            remoteTell(presser(server), "message.redplanet.hangar_remote.pressurising", net.minecraft.ChatFormatting.AQUA);
            server.playSound(null, worldPosition, com.redplanet.RedPlanetSounds.AIRLOCK_CYCLE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            setChanged();
            return;
        }
        com.redplanet.habitat.AirSpace room = bayRoom(server);
        if (room == null) {
            // The bay was opened up some other way: nothing to pump.
            if (cycle == CYCLE_PUMP_DOWN && hasDoor(server)) {
                HangarDoorBlock.setOpen(server, door, true);
            }
            endCycle(server, null, null);
            return;
        }
        double rate = Math.max(0.5, (double) room.volume() / Tuning.HANGAR_CYCLE_TICKS);
        List<com.redplanet.habitat.StorageTankBlockEntity> tanks =
                com.redplanet.habitat.AirlockControllerBlockEntity.reachableTanks(server, room);
        if (cycle == CYCLE_PUMP_DOWN) {
            double share = room.co2Fraction();
            double out = com.redplanet.habitat.AirSpaces.takeAir(server, room, Math.min(rate, room.air()));
            for (com.redplanet.habitat.StorageTankBlockEntity tank : tanks) {
                out -= tank.store(out, share);
            }
            // Whatever the tanks can't hold is vented.
            if (room.pressure() < 0.01) {
                com.redplanet.habitat.AirSpaces.setPressure(server, room, 0.0);
                if (hasDoor(server)) {
                    HangarDoorBlock.setOpen(server, door, true);
                }
                endCycle(server, "message.redplanet.hangar_remote.opened", net.minecraft.ChatFormatting.GREEN);
            }
        } else {
            double want = Math.min(rate, Math.max(0.0, room.volume() - room.air()));
            double got = 0.0;
            for (com.redplanet.habitat.StorageTankBlockEntity tank : tanks) {
                if (got >= want) {
                    break;
                }
                double share = tank.co2Share();
                double drawn = tank.draw(want - got);
                com.redplanet.habitat.AirSpaces.addAir(server, room, drawn, 1.0, share);
                got += drawn;
            }
            if (room.pressure() >= 0.999) {
                endCycle(server, "message.redplanet.hangar_remote.pressurised", net.minecraft.ChatFormatting.GREEN);
            } else if (got <= 1.0E-6) {
                server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6F, 0.6F);
                endCycle(server, tanks.isEmpty() ? "message.redplanet.hangar_remote.no_tanks"
                        : "message.redplanet.hangar_remote.out_of_air", net.minecraft.ChatFormatting.GOLD);
            }
        }
    }

    private void endCycle(ServerLevel server, @Nullable String key, @Nullable net.minecraft.ChatFormatting colour) {
        if (key != null) {
            remoteTell(presser(server), key, colour);
        }
        cycle = CYCLE_IDLE;
        presser = null;
        setChanged();
    }

    private @Nullable Player presser(ServerLevel server) {
        return presser == null ? null : server.getPlayerByUUID(presser);
    }

    private static void remoteTell(@Nullable Player player, String key, net.minecraft.ChatFormatting colour) {
        if (player != null) {
            player.displayClientMessage(Component.translatable(key).withStyle(colour), true);
        }
    }

    /** Opens the door for a driven rover near it, inside or out, unless the bay holds air. */
    private void doorForRovers(ServerLevel level) {
        if (!hasDoor(level) || doorOpen(level) || cycle != CYCLE_IDLE || bayHoldsAir(level)) {
            return;
        }
        AABB near = new AABB(door).inflate(Tuning.HANGAR_DOOR_OPEN_REACH);
        if (!level.getEntitiesOfClass(RoverEntity.class, near,
                rover -> rover.isAlive() && rover.getControllingPassenger() != null).isEmpty()) {
            openDoor();
        }
    }

    private void checkSize(ServerLevel level) {
        int blocked = 0;
        int noFloor = 0;
        int noRoof = 0;
        panels = 0;
        for (int along = 1; along <= depth; along++) {
            for (int across = -width / 2; across <= width / 2; across++) {
                BlockPos floor = cell(along, across, -1);
                if (!level.isLoaded(floor) || level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
                    noFloor++;
                }
                for (int up = 0; up < height; up++) {
                    BlockPos at = cell(along, across, up);
                    if (!clear(level, at)) {
                        blocked++;
                    }
                }
                BlockPos roof = roofOver(level, cell(along, across, height));
                if (roof == null) {
                    noRoof++;
                } else if (panelOver(level, roof) != null) {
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

    /** Most solar stands a panel can be raised on over the roof and still feed the hangar. */
    private static final int MAX_STANDS = 8;

    /**
     * The solar panel standing on a roof block: right on it, or on top of solar stands or trackers
     * stacked on it. Null if there is none.
     */
    private static @Nullable SolarPanelBlockEntity panelOver(Level level, BlockPos roof) {
        BlockPos at = roof.above();
        for (int i = 0; i < MAX_STANDS && level.getBlockState(at).getBlock() instanceof com.redplanet.machine.SolarScaffoldBlock; i++) {
            at = at.above();
        }
        return level.getBlockEntity(at) instanceof SolarPanelBlockEntity panel ? panel : null;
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
            hangar.doorForRovers(server);
        }
        if (hangar.cycle != CYCLE_IDLE) {
            hangar.tickCycle(server);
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
            for (int along = 1; along <= depth; along++) {
                for (int across = -width / 2; across <= width / 2; across++) {
                    BlockPos roof = roofOver(level, cell(along, across, height));
                    SolarPanelBlockEntity panel = roof == null ? null : panelOver(level, roof);
                    if (panel != null) {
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
            ItemStack made;
            ItemStack wreck = items.getStackInSlot(ROVER_SLOT);
            if (repairing && wreck.getItem() instanceof com.redplanet.rover.WreckedRoverItem kind) {
                made = kind.repaired(wreck);
                items.setStackInSlot(ROVER_SLOT, ItemStack.EMPTY);
            } else {
                made = new ItemStack(pressurised ? RedPlanetItems.PRESSURISED_ROVER.get() : RedPlanetItems.ROVER.get());
                if (alloy) {
                    made.set(RedPlanetDataComponents.ROVER_UPGRADES.get(), com.redplanet.rover.RoverUpgrade.ALLOY.bit);
                }
            }
            RoverEntity rover = spawnRover(level, made);
            repairing = false;
            alloy = false;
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
        } else if (hasWreck()) {
            if (!hasParts(REPAIR)) {
                tell(player, "message.redplanet.hangar.no_repair_parts");
                return;
            }
            take(REPAIR);
            repairing = true;
            pressurised = items.getStackInSlot(ROVER_SLOT).is(RedPlanetItems.WRECKED_PRESSURISED_ROVER.get());
            building = true;
            progress = 0;
            status = STATUS_BUILDING;
            setChanged();
            sync();
        } else if (!hasParts(PARTS)) {
            tell(player, "message.redplanet.hangar.no_parts");
        } else {
            pressurised = hasCabin();
            alloy = takeParts(pressurised);
            building = true;
            progress = 0;
            status = STATUS_BUILDING;
            setChanged();
            sync();
        }
    }

    /** The rover being built is going on an alloy chassis. */
    private boolean alloy;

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
        if (stored.getItem() instanceof com.redplanet.rover.WreckedRoverItem) {
            tell(player, "message.redplanet.hangar.wreck_needs_repair");
            return;
        }
        if (!formed() || building || !roversInBay().isEmpty()) {
            tell(player, "message.redplanet.hangar.bay_occupied");
            return;
        }
        openDoor();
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
        tag.putBoolean("repairing", repairing);
        tag.putBoolean("alloy", alloy);
        tag.putInt("progress", progress);
        tag.putInt("cycle", cycle);
        tag.putInt("shutting", shutting);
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
        repairing = tag.getBoolean("repairing");
        alloy = tag.getBoolean("alloy");
        progress = tag.getInt("progress");
        cycle = tag.getInt("cycle");
        shutting = tag.getInt("shutting");
        if (tag.contains("status")) {
            status = tag.getInt("status");
        }
        if (tag.contains("width")) {
            width = tag.getInt("width");
            depth = tag.getInt("depth");
            height = tag.getInt("height");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("building", building);
        tag.putBoolean("pressurised", pressurised);
        tag.putInt("progress", progress);
        tag.putInt("status", status);
        tag.putInt("width", width);
        tag.putInt("depth", depth);
        tag.putInt("height", height);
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

package com.redplanet.machine;

import com.redplanet.power.MachineSides;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.habitat.AirRoute;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.StorageTankBlock;
import com.redplanet.habitat.StorageTankBlockEntity;
import com.redplanet.habitat.AirSpaces;
import com.redplanet.habitat.DuctBlock;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.habitat.SupplyVentBlockEntity;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import com.redplanet.habitat.SealedRoomCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The generator's power buffer, its run/stop decision, and its four O2 tank slots.
 *
 * <p>It feeds the rooms beside it, and through any {@link DuctBlock ducts} touching it, the rooms its
 * supply vents face. Several generators on one duct network add their output together. With nothing
 * else to do, it fills the storage tanks it touches or its ducts reach.
 *
 * <p>While it runs it also fills any tanks in its slots — the only way to refill a tank, since a worn
 * tank no longer tops itself up in a pressurised room.
 */
public class OxygenGeneratorBlockEntity extends PoweredBlockEntity implements MenuProvider, MachineSides.Holder {
    /** Ticks between checks of whether the room it feeds is sealed. */
    private static final int ROOM_CHECK_INTERVAL = 40;
    /** Ticks between refills of the tanks in its slots; each refill is this many ticks' worth. */
    private static final int FILL_INTERVAL = 10;

    public static final int TANK_SLOTS = 4;

    /** Indices into {@link #data}, which the menu mirrors to the client. */
    public static final int DATA_ENERGY = 0;
    public static final int DATA_CAPACITY = 1;
    public static final int DATA_STATUS = 2;
    public static final int DATA_OXYGEN = 3;
    public static final int DATA_COUNT = 4;

    /** Values of {@link #DATA_STATUS}, the same four looks its face shows. */
    public static final int STATUS_OFF = 0;
    public static final int STATUS_NO_POWER = 1;
    public static final int STATUS_RUNNING = 2;
    public static final int STATUS_LEAKING = 3;
    /** Switched on with power, but every room it feeds is full and its tanks need nothing. */
    public static final int STATUS_STANDBY = 4;

    /** Accepts power from anything; gives none back. */
    private final MachineEnergy energy = new MachineEnergy(
            Tuning.OXYGEN_GENERATOR_BUFFER, Tuning.OXYGEN_GENERATOR_MAX_INPUT, 0, this::setChanged);

    /**
     * Air made and not yet put in a tank, up to one full tank's worth. It fills while the generator
     * runs and empties into the tank slots fast, so a spent tank swapped in comes out full in seconds.
     */
    private int oxygen;

    /** The air cells beside it that belong to rooms, found every couple of seconds. Not saved. */
    private @Nullable LongArrayList fedCells;
    /** The supply vents its ducts reach, found with {@link #fedCells}. Not saved. */
    private final List<BlockPos> vents = new ArrayList<>();
    /** The storage tanks it touches or its ducts reach, found with {@link #fedCells}. Not saved. */
    private final List<BlockPos> storage = new ArrayList<>();
    /** It touches air, but none of it is a closed room: the yellow light. */
    private boolean noRoom;
    /** Started by a room below 90%, and filling until every room it feeds is full. */
    private boolean pumping;

    /** Four O2 tanks, one to a slot. Nothing else fits. */
    private final ItemStackHandler tanks = new ItemStackHandler(TANK_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(RedPlanetItems.OXYGEN_TANK.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    /** What hoppers and pipes see: empty or part-filled tanks go in, only full ones come out. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return TANK_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return tanks.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return tanks.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack stack = tanks.getStackInSlot(slot);
            return OxygenTankItem.oxygen(stack) >= Tuning.SUIT_TANK_CAPACITY
                    ? tanks.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return tanks.isItemValid(slot, stack);
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
                case DATA_STATUS -> status(getBlockState());
                case DATA_OXYGEN -> oxygen;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Only the server writes these; the client copy is filled by the menu's data sync.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public OxygenGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.OXYGEN_GENERATOR.get(), pos, state);
    }

    /**
     * Its faces: power in, its tank slots to hoppers both ways, and air out to any duct touching it. A
     * wrench can disconnect any of them.
     */
    private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER)
            .items(MachineSides.ALL).gas(MachineSides.GENERATOR);

    @Override
    public MachineSides sides() {
        return sides;
    }

    /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return sides.updateTag();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** The power store on a face, or nothing on a disconnected one. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public ItemStackHandler tanks() {
        return tanks;
    }

    public IItemHandler automation() {
        return automation;
    }

    public ContainerData data() {
        return data;
    }

    public static int status(BlockState state) {
        if (!(state.getBlock() instanceof OxygenGeneratorBlock) || !state.getValue(OxygenGeneratorBlock.ENABLED)) {
            return STATUS_OFF;
        }
        if (!state.getValue(OxygenGeneratorBlock.ACTIVE)) {
            return STATUS_NO_POWER;
        }
        if (state.getValue(OxygenGeneratorBlock.LEAKING)) {
            return STATUS_LEAKING;
        }
        return state.getValue(OxygenGeneratorBlock.WORKING) ? STATUS_RUNNING : STATUS_STANDBY;
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OxygenGeneratorBlockEntity generator) {
        long now = level.getGameTime();
        // The switch is the redstone signal. Re-read now and then too, so a generator saved switched off
        // by hand (before redstone took over) comes back on by itself.
        if (Math.floorMod(now + pos.asLong(), 20) == 0) {
            boolean enabled = !level.hasNeighborSignal(pos);
            if (state.getValue(OxygenGeneratorBlock.ENABLED) != enabled) {
                state = OxygenGeneratorBlock.switched(state, enabled);
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        }
        boolean enabled = state.getValue(OxygenGeneratorBlock.ENABLED);
        ServerLevel server = (ServerLevel) level;

        // Which rooms it borders is re-asked every couple of seconds (staggered by position); in
        // between, each tick only looks up the rooms holding the cells it found.
        if (generator.fedCells == null || Math.floorMod(now + pos.asLong(), ROOM_CHECK_INTERVAL) == 0) {
            generator.findRooms(server, pos);
        }
        List<AirRoute> rooms = generator.rooms(server);
        boolean urgent = false;
        boolean low = false;
        boolean notFull = false;
        for (AirRoute target : rooms) {
            double pressure = target.room.pressure();
            urgent |= pressure < Tuning.OXYGEN_GENERATOR_URGENT_PRESSURE;
            low |= pressure < Tuning.OXYGEN_GENERATOR_START_PRESSURE;
            notFull |= pressure < Tuning.OXYGEN_GENERATOR_TARGET_PRESSURE - 1.0E-6;
        }
        // Started by a room below 90%, it keeps going until every room it feeds is full.
        if (low) {
            generator.pumping = true;
        }
        if (!notFull) {
            generator.pumping = false;
        }
        boolean tanksWant = generator.tanksNeedMoreThanStored();
        boolean storeWants = generator.oxygen < Tuning.OXYGEN_GENERATOR_O2_BUFFER;
        boolean roomsWant = urgent || generator.pumping;
        boolean storageWants = !roomsWant && !tanksWant && !storeWants && generator.storageWants(server);

        // Nothing to do, or switched off: it draws no power at all, so whatever feeds it banks it.
        boolean working = enabled && (roomsWant || tanksWant || storeWants || storageWants)
                && generator.energy.consume(Tuning.OXYGEN_GENERATOR_COST_PER_TICK);
        if (working) {
            // First rooms below 70%, then the tanks in its slots, then rooms up to full, then its store,
            // then storage tanks.
            if (urgent) {
                feed(server, rooms, Tuning.OXYGEN_GENERATOR_URGENT_PRESSURE);
            } else if (tanksWant) {
                generator.makeStoredAir();
                // Running anyway: top the rooms up to full afterwards too.
                generator.pumping |= notFull;
            } else if (generator.pumping) {
                feed(server, rooms, Tuning.OXYGEN_GENERATOR_TARGET_PRESSURE);
            } else if (storeWants) {
                generator.makeStoredAir();
                generator.pumping |= notFull;
            } else {
                generator.fillStorage(server);
            }
        }
        // Stored air fills tanks even with the power off.
        if (generator.oxygen > 0 && Math.floorMod(now + pos.asLong(), FILL_INTERVAL) == 0) {
            generator.fillTanks(Tuning.OXYGEN_GENERATOR_TANK_FILL_PER_TICK * FILL_INTERVAL);
        }

        // Its face: blue while switched on with power to run, yellow when it has no room to feed.
        boolean powered = enabled
                && (working || generator.energy.getEnergyStored() >= Tuning.OXYGEN_GENERATOR_COST_PER_TICK);
        boolean leaking = powered && generator.noRoom;
        // Only touch the block state when it actually changes. Writing it every tick would resend the
        // block to every nearby client twenty times a second.
        if (state.getValue(OxygenGeneratorBlock.ACTIVE) != powered
                || state.getValue(OxygenGeneratorBlock.LEAKING) != leaking
                || state.getValue(OxygenGeneratorBlock.WORKING) != working) {
            level.setBlock(pos, state.setValue(OxygenGeneratorBlock.ACTIVE, powered)
                    .setValue(OxygenGeneratorBlock.LEAKING, leaking)
                    .setValue(OxygenGeneratorBlock.WORKING, working), Block.UPDATE_ALL);
        }
    }

    /** Lets up to {@code max} units out of its tank store, for a bottle filler. Returns how many. */
    public int drawOxygen(int max) {
        int out = Math.min(max, oxygen);
        if (out > 0) {
            oxygen -= out;
            setChanged();
        }
        return out;
    }

    /** One tick's worth of air into its store, which fills the tanks in its slots. */
    private void makeStoredAir() {
        if (oxygen < Tuning.OXYGEN_GENERATOR_O2_BUFFER) {
            oxygen = Math.min(Tuning.OXYGEN_GENERATOR_O2_BUFFER, oxygen + Tuning.OXYGEN_GENERATOR_O2_PER_TICK);
            setChanged();
        }
    }

    /** Whether the tanks in its slots need more air than it has stored. */
    private boolean tanksNeedMoreThanStored() {
        int wanted = 0;
        for (int slot = 0; slot < TANK_SLOTS; slot++) {
            ItemStack tank = tanks.getStackInSlot(slot);
            if (!tank.isEmpty()) {
                wanted += Tuning.SUIT_TANK_CAPACITY - OxygenTankItem.oxygen(tank);
            }
        }
        return wanted > oxygen;
    }

    /** One tick's air shared between the rooms below {@code below}, filling them no further than full. */
    private static void feed(ServerLevel level, List<AirRoute> rooms, double below) {
        AirRoute.feed(level, rooms, Tuning.OXYGEN_GENERATOR_ROOM_AIR_PER_TICK, below,
                Tuning.OXYGEN_GENERATOR_TARGET_PRESSURE, 0.0);
    }

    /** Whether any storage tank it reaches has room for more air. */
    private boolean storageWants(ServerLevel level) {
        for (BlockPos pos : storage) {
            if (level.isLoaded(pos) && com.redplanet.habitat.StorageTankBlock.tankAt(level, pos) instanceof StorageTankBlockEntity tank && tank.space() > 1.0E-6) {
                return true;
            }
        }
        return false;
    }

    /** One tick's air shared between the storage tanks it reaches that are not full. */
    private void fillStorage(ServerLevel level) {
        List<StorageTankBlockEntity> wanting = new ArrayList<>(storage.size());
        for (BlockPos pos : storage) {
            if (level.isLoaded(pos) && com.redplanet.habitat.StorageTankBlock.tankAt(level, pos) instanceof StorageTankBlockEntity tank && tank.space() > 1.0E-6) {
                wanting.add(tank);
            }
        }
        double left = Tuning.OXYGEN_GENERATOR_ROOM_AIR_PER_TICK;
        for (int i = 0; i < wanting.size() && left > 1.0E-9; i++) {
            left -= wanting.get(i).store(left / (wanting.size() - i), 0.0);
        }
    }

    /**
     * Finds the rooms it borders, one side at a time, making a room of any closed space it touches
     * that nobody has fed before. Each side is asked on its own: a generator set into a wall touches
     * a room on one side and the outdoors on the other.
     */
    private void findRooms(ServerLevel level, BlockPos pos) {
        LongArrayList cells = new LongArrayList(6);
        vents.clear();
        storage.clear();
        boolean anyAir = false;
        for (Direction side : Direction.values()) {
            BlockPos cell = pos.relative(side);
            if (!level.hasChunkAt(cell)) {
                continue;
            }
            BlockState neighbour = level.getBlockState(cell);
            if (DuctNetworks.isDuct(neighbour)) {
                // A disconnected gas face, or a duct face cut with a wrench, sends nothing down it.
                if (!DuctNetworks.joined(level, pos, side)) {
                    continue;
                }
                DuctNetworks.Network network = DuctNetworks.get(level, cell);
                for (BlockPos vent : network.vents()) {
                    if (!vents.contains(vent)) {
                        vents.add(vent);
                    }
                }
                for (BlockPos tank : network.tanks()) {
                    if (!storage.contains(tank)) {
                        storage.add(tank);
                    }
                }
                continue;
            }
            if (neighbour.getBlock() instanceof StorageTankBlock) {
                if (DuctNetworks.joined(level, pos, side)
                        && DuctNetworks.gasMode(level, cell, side.getOpposite()).takesIn()) {
                    BlockPos lower = com.redplanet.habitat.StorageTankBlock.lowerPos(cell, neighbour);
                    if (!storage.contains(lower)) {
                        storage.add(lower);
                    }
                }
                continue;
            }
            if (!SealedRoomCheck.carriesAir(neighbour)) {
                continue;
            }
            anyAir = true;
            if (AirSpaces.roomAt(level, cell) != null) {
                cells.add(cell.asLong());
            }
        }
        // Each vent's room, made if it is a closed space nobody has fed yet.
        int ventRooms = 0;
        for (BlockPos vent : vents) {
            if (level.isLoaded(vent) && level.getBlockEntity(vent) instanceof SupplyVentBlockEntity supply
                    && supply.room(level) != null) {
                ventRooms++;
            }
        }
        fedCells = cells;
        noRoom = RedPlanetDimensions.isAirless(level.dimension()) && cells.isEmpty() && ventRooms == 0
                && (anyAir || !vents.isEmpty());
    }

    /** The rooms it feeds, each once, with how the air gets there. */
    private List<AirRoute> rooms(ServerLevel level) {
        List<AirRoute> rooms = new ArrayList<>(2);
        for (long cell : fedCells) {
            AirSpace room = AirSpaces.trackedAt(level, BlockPos.of(cell));
            if (room != null && !room.leaking()) {
                AirRoute.to(rooms, room).direct = true;
            }
        }
        for (BlockPos pos : vents) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SupplyVentBlockEntity vent) {
                AirSpace room = vent.trackedRoom(level);
                if (room != null) {
                    AirRoute.to(rooms, room).vents.add(vent);
                }
            }
        }
        return rooms;
    }

    /** Moves stored air into the tanks in the slots, up to {@code amount} each, first slot first. */
    private void fillTanks(int amount) {
        for (int slot = 0; slot < TANK_SLOTS && oxygen > 0; slot++) {
            ItemStack tank = tanks.getStackInSlot(slot);
            int held = OxygenTankItem.oxygen(tank);
            int moved = Math.min(oxygen, Math.min(amount, Tuning.SUIT_TANK_CAPACITY - held));
            if (!tank.isEmpty() && moved > 0) {
                ItemStack filled = tank.copy();
                OxygenTankItem.withOxygen(filled, held + moved);
                tanks.setStackInSlot(slot, filled);
                oxygen -= moved;
                setChanged();
            }
        }
    }

    /** The tanks, for spilling when it is broken. */
    public List<ItemStack> contents() {
        List<ItemStack> all = new ArrayList<>(TANK_SLOTS);
        for (int slot = 0; slot < TANK_SLOTS; slot++) {
            all.add(tanks.getStackInSlot(slot));
        }
        return all;
    }

    // --- Menu ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.oxygen_generator");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new OxygenGeneratorMenu(id, inventory, this);
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.putInt("energy", energy.getEnergyStored());
        tag.put("tanks", tanks.serializeNBT(registries));
        tag.putInt("oxygen", oxygen);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        energy.setStored(tag.getInt("energy"));
        oxygen = Math.min(tag.getInt("oxygen"), Tuning.OXYGEN_GENERATOR_O2_BUFFER);
        if (tag.contains("tanks")) {
            tanks.deserializeNBT(registries, tag.getCompound("tanks"));
        }
    }
}

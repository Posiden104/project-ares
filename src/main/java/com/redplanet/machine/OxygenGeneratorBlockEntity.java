package com.redplanet.machine;

import com.redplanet.power.PowerSides;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import com.redplanet.habitat.RoomState;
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
 * <p>While it runs it also fills any tanks in its slots — the only way to refill a tank, since a worn
 * tank no longer tops itself up in a pressurised room.
 */
public class OxygenGeneratorBlockEntity extends PoweredBlockEntity implements MenuProvider, PowerSides.Holder {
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

    /** Accepts power from anything; gives none back. */
    private final MachineEnergy energy = new MachineEnergy(
            Tuning.OXYGEN_GENERATOR_BUFFER, Tuning.OXYGEN_GENERATOR_MAX_INPUT, 0, this::setChanged);

    /**
     * Air made and not yet put in a tank, up to one full tank's worth. It fills while the generator
     * runs and empties into the tank slots fast, so a spent tank swapped in comes out full in seconds.
     */
    private int oxygen;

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

    /** Which faces take power in; a wrench can disconnect any of them. */
    private final PowerSides sides = new PowerSides(this, PowerSides.CONSUMER);

    @Override
    public PowerSides sides() {
        return sides;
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
        return state.getValue(OxygenGeneratorBlock.LEAKING) ? STATUS_LEAKING : STATUS_RUNNING;
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OxygenGeneratorBlockEntity generator) {
        // The switch is the redstone signal. Re-read now and then too, so a generator saved switched off
        // by hand (before redstone took over) comes back on by itself.
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) {
            boolean enabled = !level.hasNeighborSignal(pos);
            if (state.getValue(OxygenGeneratorBlock.ENABLED) != enabled) {
                state = OxygenGeneratorBlock.switched(state, enabled);
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        }

        // Switched off, it draws nothing at all, so whatever feeds it banks the power instead.
        boolean running = state.getValue(OxygenGeneratorBlock.ENABLED)
                && generator.energy.consume(Tuning.OXYGEN_GENERATOR_COST_PER_TICK);

        // Whether it is feeding a sealed room is a flood fill, so it is re-asked every couple of
        // seconds (staggered by position) rather than every tick. Not running, it is never leaking.
        boolean leaking = state.getValue(OxygenGeneratorBlock.LEAKING);
        if (!running) {
            leaking = false;
        } else if (level instanceof ServerLevel server
                && (!state.getValue(OxygenGeneratorBlock.ACTIVE)
                        || Math.floorMod(level.getGameTime() + pos.asLong(), ROOM_CHECK_INTERVAL) == 0)) {
            leaking = !feedsSealedRoom(server, pos);
        }

        if (running && generator.oxygen < Tuning.OXYGEN_GENERATOR_O2_BUFFER) {
            generator.oxygen = Math.min(Tuning.OXYGEN_GENERATOR_O2_BUFFER,
                    generator.oxygen + Tuning.OXYGEN_GENERATOR_O2_PER_TICK);
            generator.setChanged();
        }
        // Stored air fills tanks even with the power off.
        if (generator.oxygen > 0 && Math.floorMod(level.getGameTime() + pos.asLong(), FILL_INTERVAL) == 0) {
            generator.fillTanks(Tuning.OXYGEN_GENERATOR_TANK_FILL_PER_TICK * FILL_INTERVAL);
        }

        // Only touch the block state when it actually changes. Writing it every tick would resend the
        // block to every nearby client twenty times a second.
        if (state.getValue(OxygenGeneratorBlock.ACTIVE) != running || state.getValue(OxygenGeneratorBlock.LEAKING) != leaking) {
            level.setBlock(pos, state.setValue(OxygenGeneratorBlock.ACTIVE, running)
                    .setValue(OxygenGeneratorBlock.LEAKING, leaking), Block.UPDATE_ALL);
        }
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

    /**
     * Whether any space this generator touches is a sealed room.
     *
     * <p>Each side is filled on its own rather than all six together: a generator set into a wall
     * touches the room on one side and the outdoors on the other, and one combined fill would always
     * escape through the outdoor side. An outdoor side gives up at its first cell (it can see the
     * sky), so the extra fills cost little.
     */
    private static boolean feedsSealedRoom(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (SealedRoomCheck.checkFrom(level, pos.relative(side)) != RoomState.OPEN) {
                return true;
            }
        }
        return false;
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

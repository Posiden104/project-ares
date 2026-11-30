package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.power.MachineEnergy;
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
public class OxygenGeneratorBlockEntity extends BlockEntity implements MenuProvider {
    /** Ticks between checks of whether the room it feeds is sealed. */
    private static final int ROOM_CHECK_INTERVAL = 40;
    /** Ticks between refills of the tanks in its slots; each refill is this many ticks' worth. */
    private static final int FILL_INTERVAL = 10;

    public static final int TANK_SLOTS = 4;

    /** Indices into {@link #data}, which the menu mirrors to the client. */
    public static final int DATA_ENERGY = 0;
    public static final int DATA_CAPACITY = 1;
    public static final int DATA_STATUS = 2;
    public static final int DATA_COUNT = 3;

    /** Values of {@link #DATA_STATUS}, the same four looks its face shows. */
    public static final int STATUS_OFF = 0;
    public static final int STATUS_NO_POWER = 1;
    public static final int STATUS_RUNNING = 2;
    public static final int STATUS_LEAKING = 3;

    /** Accepts power from anything; gives none back. */
    private final MachineEnergy energy = new MachineEnergy(
            Tuning.OXYGEN_GENERATOR_BUFFER, Tuning.OXYGEN_GENERATOR_MAX_INPUT, 0, this::setChanged);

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

    public IEnergyStorage energy() {
        return energy;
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

        if (running && Math.floorMod(level.getGameTime() + pos.asLong(), FILL_INTERVAL) == 0) {
            generator.fillTanks(Tuning.SUIT_TANK_REFILL_PER_TICK * FILL_INTERVAL);
        }

        // Only touch the block state when it actually changes. Writing it every tick would resend the
        // block to every nearby client twenty times a second.
        if (state.getValue(OxygenGeneratorBlock.ACTIVE) != running || state.getValue(OxygenGeneratorBlock.LEAKING) != leaking) {
            level.setBlock(pos, state.setValue(OxygenGeneratorBlock.ACTIVE, running)
                    .setValue(OxygenGeneratorBlock.LEAKING, leaking), Block.UPDATE_ALL);
        }
    }

    /** Tops up every tank in the slots by {@code amount}. */
    private void fillTanks(int amount) {
        for (int slot = 0; slot < TANK_SLOTS; slot++) {
            ItemStack tank = tanks.getStackInSlot(slot);
            int oxygen = OxygenTankItem.oxygen(tank);
            if (!tank.isEmpty() && oxygen < Tuning.SUIT_TANK_CAPACITY) {
                ItemStack filled = tank.copy();
                OxygenTankItem.withOxygen(filled, oxygen + amount);
                tanks.setStackInSlot(slot, filled);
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
        tag.putInt("energy", energy.getEnergyStored());
        tag.put("tanks", tanks.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setStored(tag.getInt("energy"));
        if (tag.contains("tanks")) {
            tanks.deserializeNBT(registries, tag.getCompound("tanks"));
        }
    }
}

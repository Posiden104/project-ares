package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.habitat.StorageTankBlock;
import com.redplanet.habitat.StorageTankBlockEntity;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.SuitTankContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The bottle filler: a rack of {@link #TANK_SLOTS} O2 tanks and a store of oxygen big enough to fill
 * every one of them at once ({@link Tuning#BOTTLE_FILLER_CAPACITY}).
 *
 * <p>The store fills from:
 * <ul>
 *   <li>the room its rack faces, down to no less than {@link Tuning#BOTTLE_FILLER_ROOM_FLOOR} pressure,
 *       so it never makes the room unsafe to breathe;</li>
 *   <li>oxygen generators and storage tanks it touches, or on a duct run joined to any other face: a
 *       generator's own tank store, and a storage tank whose face on the run gives gas out.</li>
 * </ul>
 * The store tops up the tanks in the rack as soon as it can.
 *
 * <p>A player using it while sneaking swaps every tank they carry, the worn suit's included, for the
 * fullest tanks in the rack, one for one, as long as the rack's is the fuller. A redstone pulse does the
 * same for whoever stands in front of the rack: a pressure plate or palm reader there makes a station
 * that swaps tanks as you walk up.
 */
public class BottleFillerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int TANK_SLOTS = 6;

    public static final int DATA_OXYGEN = 0;
    public static final int DATA_FULL = 1;
    public static final int DATA_COUNT = 2;

    private final ItemStackHandler tanks = new ItemStackHandler(TANK_SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(RedPlanetItems.OXYGEN_TANK.get());
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            comparatorChanged();
        }
    };

    /** What hoppers and pipes see: tanks go in; only full ones come out. */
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
            return full(tanks.getStackInSlot(slot)) ? tanks.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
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

    /** Oxygen held, in tank units. */
    private int oxygen;
    /** Part of a unit drawn from a room or storage tank and not yet a whole one. */
    private double partial;
    /** The comparator signal last sent. */
    private int sentSignal = -1;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_OXYGEN -> oxygen;
                case DATA_FULL -> fullTanks();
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

    public BottleFillerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.BOTTLE_FILLER.get(), pos, state);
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

    public int oxygen() {
        return oxygen;
    }

    private static boolean full(ItemStack stack) {
        return stack.is(RedPlanetItems.OXYGEN_TANK.get()) && OxygenTankItem.oxygen(stack) >= Tuning.SUIT_TANK_CAPACITY;
    }

    /** Full tanks in the rack. */
    public int fullTanks() {
        int n = 0;
        for (int i = 0; i < TANK_SLOTS; i++) {
            if (full(tanks.getStackInSlot(i))) {
                n++;
            }
        }
        return n;
    }

    /** 0 to 15: how many of the rack's slots hold a full tank. */
    public int comparatorSignal() {
        return fullTanks() * 15 / TANK_SLOTS;
    }

    private void comparatorChanged() {
        if (level != null && !level.isClientSide && comparatorSignal() != sentSignal) {
            sentSignal = comparatorSignal();
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    // --- Ticking ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, BottleFillerBlockEntity filler) {
        ServerLevel server = (ServerLevel) level;
        if (filler.oxygen < Tuning.BOTTLE_FILLER_CAPACITY) {
            filler.draw(server, pos, state.getValue(BottleFillerBlock.FACING));
        }
        if (filler.oxygen > 0) {
            filler.fillTanks();
        }
    }

    /** Tops up the racked tanks from the store, as far as it goes. */
    private void fillTanks() {
        for (int slot = 0; slot < TANK_SLOTS && oxygen > 0; slot++) {
            ItemStack tank = tanks.getStackInSlot(slot);
            if (!tank.is(RedPlanetItems.OXYGEN_TANK.get())) {
                continue;
            }
            int held = OxygenTankItem.oxygen(tank);
            int moved = Math.min(oxygen, Tuning.SUIT_TANK_CAPACITY - held);
            if (moved > 0) {
                ItemStack filled = tank.copy();
                OxygenTankItem.withOxygen(filled, held + moved);
                tanks.setStackInSlot(slot, filled);
                oxygen -= moved;
                setChanged();
            }
        }
    }

    /** One tick's draw into the store: from generators and tanks first, then the room in front. */
    private void draw(ServerLevel level, BlockPos pos, Direction front) {
        int want = Math.min(Tuning.BOTTLE_FILLER_DRAW_PER_TICK, Tuning.BOTTLE_FILLER_CAPACITY - oxygen);
        for (Direction side : Direction.values()) {
            if (side == front || want <= 0) {
                continue;
            }
            BlockPos cell = pos.relative(side);
            if (!level.isLoaded(cell)) {
                continue;
            }
            BlockState neighbour = level.getBlockState(cell);
            List<BlockPos> sources = new ArrayList<>(2);
            if (DuctNetworks.isDuct(neighbour)) {
                if (DuctNetworks.joined(level, pos, side)) {
                    sources.addAll(DuctNetworks.get(level, cell).sources());
                }
            } else if (neighbour.getBlock() instanceof StorageTankBlock || neighbour.getBlock() instanceof OxygenGeneratorBlock) {
                if (DuctNetworks.joined(level, pos, side)) {
                    sources.add(cell);
                }
            }
            for (BlockPos source : sources) {
                if (want <= 0) {
                    break;
                }
                want -= drawFrom(level, source, want);
            }
        }
        if (want > 0) {
            drawFromRoom(level, pos.relative(front), want);
        }
    }

    /** Takes up to {@code want} units from a generator's tank store or a storage tank. Returns how many. */
    private int drawFrom(ServerLevel level, BlockPos source, int want) {
        if (!level.isLoaded(source)) {
            return 0;
        }
        if (level.getBlockEntity(source) instanceof OxygenGeneratorBlockEntity generator) {
            int got = generator.drawOxygen(want);
            oxygen += got;
            if (got > 0) {
                setChanged();
            }
            return got;
        }
        StorageTankBlockEntity tank = StorageTankBlock.tankAt(level, source);
        if (tank != null) {
            // A storage tank holds blocks of air, CO2 and all: only the oxygen in it counts.
            double share = 1.0 - tank.co2Share();
            if (share <= 1.0E-6) {
                return 0;
            }
            double air = (want - partial) / (Tuning.TANK_UNITS_PER_AIR * share);
            double drawn = tank.draw(Math.max(0.0, air));
            return addUnits(drawn * Tuning.TANK_UNITS_PER_AIR * share);
        }
        return 0;
    }

    /** Takes oxygen out of the room in front, leaving it at least {@link Tuning#BOTTLE_FILLER_ROOM_FLOOR} full. */
    private void drawFromRoom(ServerLevel level, BlockPos cell, int want) {
        AirSpace room = AirSpaces.trackedAt(level, cell);
        if (room == null || room.isDead() || room.leaking()) {
            return;
        }
        double spare = room.air() - Tuning.BOTTLE_FILLER_ROOM_FLOOR * room.volume();
        double share = 1.0 - room.co2Fraction();
        if (spare <= 1.0E-6 || share <= 1.0E-6) {
            return;
        }
        double air = Math.min(spare, Math.min(Tuning.BOTTLE_FILLER_ROOM_AIR_PER_TICK,
                (want - partial) / (Tuning.TANK_UNITS_PER_AIR * share)));
        double taken = AirSpaces.takeAir(level, room, Math.max(0.0, air));
        addUnits(taken * Tuning.TANK_UNITS_PER_AIR * share);
    }

    /** Adds drawn oxygen to the store, keeping the part of a unit for next time. Returns whole units added. */
    private int addUnits(double units) {
        if (units <= 0.0) {
            return 0;
        }
        partial += units;
        int whole = (int) Math.floor(partial);
        partial -= whole;
        whole = Math.min(whole, Tuning.BOTTLE_FILLER_CAPACITY - oxygen);
        oxygen += whole;
        setChanged();
        return whole;
    }

    // --- Swapping ---

    /**
     * Swaps the player's tanks (the suit's, then the inventory's) for the fullest tanks in the rack,
     * each only for a fuller one. Tells them how many. Server side.
     */
    public int swap(ServerPlayer player) {
        com.redplanet.oxygen.OxygenSystem.flushTankNow(player);
        List<Container> slots = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        for (boolean spare : new boolean[] {false, true}) {
            SuitTankContainer suit = new SuitTankContainer(player, spare);
            if (suit.available()) {
                slots.add(suit);
                indices.add(0);
            }
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(RedPlanetItems.OXYGEN_TANK.get())) {
                slots.add(inventory);
                indices.add(i);
            }
        }
        int swapped = 0;
        for (int k = 0; k < slots.size(); k++) {
            Container container = slots.get(k);
            int index = indices.get(k);
            ItemStack theirs = container.getItem(index);
            if (!theirs.is(RedPlanetItems.OXYGEN_TANK.get())) {
                continue;
            }
            int best = -1;
            int bestFill = OxygenTankItem.oxygen(theirs);
            for (int slot = 0; slot < TANK_SLOTS; slot++) {
                ItemStack racked = tanks.getStackInSlot(slot);
                if (racked.is(RedPlanetItems.OXYGEN_TANK.get()) && OxygenTankItem.oxygen(racked) > bestFill) {
                    best = slot;
                    bestFill = OxygenTankItem.oxygen(racked);
                }
            }
            if (best < 0) {
                continue;
            }
            ItemStack racked = tanks.getStackInSlot(best).copy();
            tanks.setStackInSlot(best, theirs.copy());
            container.setItem(index, racked);
            swapped++;
        }
        if (swapped > 0) {
            fillTanks();
            inventory.setChanged();
            player.level().playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.8F, 1.1F);
            player.displayClientMessage(Component.translatable("message.redplanet.bottle_filler.swapped", swapped), true);
        } else {
            player.displayClientMessage(Component.translatable("message.redplanet.bottle_filler.none"), true);
        }
        return swapped;
    }

    // --- Menu ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.bottle_filler");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new BottleFillerMenu(id, inventory, this);
    }

    /** The racked tanks, for spilling when it is broken. */
    public List<ItemStack> contents() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < TANK_SLOTS; i++) {
            all.add(tanks.getStackInSlot(i));
        }
        return all;
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tanks", tanks.serializeNBT(registries));
        tag.putInt("oxygen", oxygen);
        tag.putDouble("partial", partial);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("tanks")) {
            tanks.deserializeNBT(registries, tag.getCompound("tanks"));
        }
        oxygen = Math.min(Tuning.BOTTLE_FILLER_CAPACITY, tag.getInt("oxygen"));
        partial = tag.getDouble("partial");
    }
}

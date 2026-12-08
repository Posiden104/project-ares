package com.redplanet.habitat;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * A CO2 scrubber's filter and its scrubbing.
 *
 * <p>Once a second it takes a share of the CO2 out of each room touching one of its faces, or reached
 * through a duct touching it, up to a limit shared between them. The CO2 goes with the air it was part of, so the room's pressure drops a little and the
 * generator eventually makes it up. The filter wears by how much CO2 it took; when it is spent it
 * breaks and scrubbing stops until another is fitted.
 *
 * <p>It runs on power ({@link Tuning#SCRUBBER_COST_PER_TICK}), drawn only for the intervals it
 * actually takes CO2 out, so an idle scrubber costs nothing.
 */
public class Co2ScrubberBlockEntity extends com.redplanet.power.PoweredBlockEntity
        implements com.redplanet.power.MachineSides.Holder {
    /** Ticks between scrubs; each scrub is this many ticks' worth. */
    private static final int SCRUB_INTERVAL = 20;
    /** CO2 one durability point stands for, in blocks of air. */
    private static final double CO2_PER_POINT = Tuning.FILTER_CAPACITY / Tuning.FILTER_DURABILITY;

    /** Its faces: power in, and a filter slot hoppers can fill (or not, if a wrench disconnects it). */
    private final com.redplanet.power.MachineSides sides =
            new com.redplanet.power.MachineSides(this, com.redplanet.power.MachineSides.CONSUMER)
                    .items(com.redplanet.power.MachineSides.INPUT_ONLY);

    private final com.redplanet.power.MachineEnergy energy = new com.redplanet.power.MachineEnergy(
            Tuning.SCRUBBER_BUFFER, Tuning.SCRUBBER_MAX_INPUT, 0, this::setChanged);

    @Override
    public com.redplanet.power.MachineEnergy buffer() {
        return energy;
    }

    /** The power store on a face, or nothing on a disconnected one. */
    public net.neoforged.neoforge.energy.IEnergyStorage energy(Direction side) {
        return sides.connected(side) ? energy : null;
    }

    @Override
    public com.redplanet.power.MachineSides sides() {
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

    /** One filter. A hopper can only put one in when the slot is empty, and can take nothing out. */
    private final ItemStackHandler filter = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(RedPlanetItems.CO2_FILTER.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            wear = 0.0;
            setChanged();
            updateLooks();
            notifyComparators();
        }
    };

    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return filter.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return filter.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return filter.isItemValid(slot, stack);
        }
    };

    /** CO2 taken since the filter last lost a durability point, in points. */
    private double wear;
    /** Whether the last scrub removed anything: the bright light. */
    private boolean working;
    /** Whether it had the power for its last interval. */
    private boolean powered = true;

    public Co2ScrubberBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.CO2_SCRUBBER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, Co2ScrubberBlockEntity scrubber) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), SCRUB_INTERVAL) != 0) {
            return;
        }
        int cost = Tuning.SCRUBBER_COST_PER_TICK * SCRUB_INTERVAL;
        scrubber.powered = scrubber.energy.getEnergyStored() >= cost;
        double removed = scrubber.hasFilter() && scrubber.powered ? scrubber.scrub((ServerLevel) level, pos) : 0.0;
        scrubber.working = removed > 0.0;
        if (removed > 0.0) {
            scrubber.energy.consume(cost);
            scrubber.wearFilter(removed);
        }
        scrubber.updateLooks();
    }

    /** One interval's scrubbing of every room it touches. Returns the CO2 removed. */
    private double scrub(ServerLevel level, BlockPos pos) {
        // Never more than the filter has left in it.
        ItemStack stack = filter.getStackInSlot(0);
        double left = Math.min(Tuning.SCRUBBER_MAX_PER_TICK * SCRUB_INTERVAL,
                ((stack.getMaxDamage() - stack.getDamageValue()) - wear) * CO2_PER_POINT);
        double share = Math.min(1.0, Tuning.SCRUBBER_SHARE_PER_TICK * SCRUB_INTERVAL);
        double removed = 0.0;
        for (AirSpace room : rooms(level, pos)) {
            if (left <= 0.0) {
                break;
            }
            double taken = AirSpaces.scrub(level, room, Math.min(left, room.co2() * share));
            removed += taken;
            left -= taken;
        }
        return removed;
    }

    /**
     * The rooms it cleans, each once: those touching its faces, and those facing the supply vents of any
     * duct run touching it. Ducts carry air both ways, so one scrubber on a duct run can clean every
     * room the run reaches, sharing its usual limit between them.
     */
    private static List<AirSpace> rooms(ServerLevel level, BlockPos pos) {
        List<AirSpace> rooms = new ArrayList<>(2);
        for (Direction side : Direction.values()) {
            BlockPos cell = pos.relative(side);
            if (level.isLoaded(cell) && DuctNetworks.isDuct(level.getBlockState(cell))) {
                if (!DuctNetworks.joined(level, pos, side)) {
                    continue; // a duct face cut with a wrench
                }
                for (BlockPos ventPos : DuctNetworks.get(level, cell).vents()) {
                    if (level.isLoaded(ventPos) && level.getBlockEntity(ventPos) instanceof SupplyVentBlockEntity vent) {
                        add(rooms, AirSpaces.trackedAt(level, vent.front()));
                    }
                }
            } else {
                add(rooms, AirSpaces.trackedAt(level, cell));
            }
        }
        return rooms;
    }

    private static void add(List<AirSpace> rooms, AirSpace room) {
        if (room != null && !room.isDead() && !rooms.contains(room)) {
            rooms.add(room);
        }
    }

    /** Wears the filter by the CO2 it took, breaking it when spent. */
    private void wearFilter(double removed) {
        wear += removed / CO2_PER_POINT;
        int points = (int) wear;
        if (points <= 0) {
            setChanged();
            return;
        }
        wear -= points;
        ItemStack stack = filter.getStackInSlot(0).copy();
        int damage = stack.getDamageValue() + points;
        if (damage >= stack.getMaxDamage()) {
            filter.setStackInSlot(0, ItemStack.EMPTY);
            if (level != null) {
                level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F);
            }
        } else {
            double kept = wear;
            stack.setDamageValue(damage);
            filter.setStackInSlot(0, stack);
            wear = kept;
        }
    }

    /** Sets the face to match: filter or not, scrubbing or not. Only writes the state when it changes. */
    private void updateLooks() {
        if (level == null || level.isClientSide || isRemoved()) {
            return;
        }
        // The world's state, not the cached one: while the block is being broken its filter is taken
        // out, and writing the cached state back would put the scrubber straight back.
        BlockState state = level.getBlockState(worldPosition);
        if (!(state.getBlock() instanceof Co2ScrubberBlock)) {
            return;
        }
        boolean fitted = hasFilter();
        boolean on = fitted && working;
        if (state.getValue(Co2ScrubberBlock.FILTER) != fitted || state.getValue(Co2ScrubberBlock.WORKING) != on
                || state.getValue(Co2ScrubberBlock.POWERED) != powered) {
            level.setBlock(worldPosition, state.setValue(Co2ScrubberBlock.FILTER, fitted)
                    .setValue(Co2ScrubberBlock.WORKING, on)
                    .setValue(Co2ScrubberBlock.POWERED, powered), Block.UPDATE_ALL);
        }
    }

    // --- The filter, for the block and hoppers ---

    public boolean hasFilter() {
        return !filter.getStackInSlot(0).isEmpty();
    }

    /** Takes the filter out, leaving none. */
    public ItemStack takeFilter() {
        ItemStack old = filter.getStackInSlot(0);
        if (!old.isEmpty()) {
            filter.setStackInSlot(0, ItemStack.EMPTY);
        }
        return old;
    }

    /** Fits a filter into the empty slot. */
    public void fitFilter(ItemStack stack) {
        filter.setStackInSlot(0, stack);
    }

    private void notifyComparators() {
        if (level != null) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    public IItemHandler automation() {
        return automation;
    }

    /** How much of the fitted filter is left, from 0 to 1; 0 with none. */
    public float filterLeft() {
        ItemStack stack = filter.getStackInSlot(0);
        if (stack.isEmpty() || stack.getMaxDamage() <= 0) {
            return 0.0F;
        }
        return Math.max(0.0F, (float) ((stack.getMaxDamage() - stack.getDamageValue() - wear) / stack.getMaxDamage()));
    }

    public boolean working() {
        return working && hasFilter();
    }

    public int comparatorSignal() {
        float left = filterLeft();
        return left <= 0.0F ? 0 : Math.max(1, (int) Math.ceil(left * 15.0F));
    }

    /** What using it empty-handed shows: the filter left and the room's CO2. */
    public Component statusMessage() {
        Component co2;
        List<AirSpace> rooms = level instanceof ServerLevel server ? rooms(server, worldPosition) : List.of();
        if (rooms.isEmpty()) {
            co2 = Component.translatable("message.redplanet.co2_scrubber.no_room");
        } else {
            double worst = 0.0;
            for (AirSpace room : rooms) {
                worst = Math.max(worst, room.co2Fraction());
            }
            co2 = Component.translatable("message.redplanet.co2_scrubber.room", String.format("%.1f%%", worst * 100.0));
        }
        if (!hasFilter()) {
            return Component.translatable("message.redplanet.co2_scrubber.no_filter", co2);
        }
        if (!powered) {
            return Component.translatable("message.redplanet.co2_scrubber.no_power", co2);
        }
        return Component.translatable("message.redplanet.co2_scrubber.filter", Math.round(filterLeft() * 100.0F), co2);
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("filter", filter.serializeNBT(registries));
        tag.putDouble("wear", wear);
        tag.putInt("energy", energy.getEnergyStored());
        sides.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("filter")) {
            filter.deserializeNBT(registries, tag.getCompound("filter"));
        }
        wear = tag.getDouble("wear");
        energy.setStored(tag.getInt("energy"));
        sides.load(tag);
    }

    /** Fills its store: the wreck's scrubber starts with a charge, before the RTG is mended. */
    public void charge() {
        energy.setStored(energy.getMaxEnergyStored());
    }
}

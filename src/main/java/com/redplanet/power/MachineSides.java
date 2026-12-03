package com.redplanet.power;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What each face of a machine does, for each kind of thing it can pass: items, power and gas.
 *
 * <p>Each face has one setting per {@link Resource} the machine has: it takes in, gives out, does both,
 * or is disconnected. A wrench in that resource's mode steps a face through the settings the machine
 * allows ({@link #cycle}). A disconnected face answers nothing for that resource: cables, ducts and
 * hoppers do not join it.
 *
 * <p>Power is saved under {@code sides}, as before resources existed, so old saves keep their faces;
 * items and gas under {@code item_sides} and {@code gas_sides}. A missing tag means the defaults.
 */
public final class MachineSides {
    /** What a wrench mode sets. */
    public enum Resource implements StringRepresentable {
        ITEMS("items", "item_sides"),
        POWER("power", "sides"),
        GAS("gas", "gas_sides"),
        FLUIDS("fluids", "fluid_sides");

        private final String name;
        private final String tag;

        Resource(String name, String tag) {
            this.name = name;
            this.tag = tag;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public Component label() {
            return Component.translatable("wrench.redplanet.mode." + name);
        }

        /** The next mode a wrench steps to: items, power, gas, fluids, and round again. */
        public Resource next() {
            return switch (this) {
                case ITEMS -> POWER;
                case POWER -> GAS;
                case GAS -> FLUIDS;
                case FLUIDS -> ITEMS;
            };
        }

        public static final com.mojang.serialization.Codec<Resource> CODEC = StringRepresentable.fromEnum(Resource::values);
    }

    /** A face's setting. Input/output came last, so the saved numbers of the first three keep their meaning. */
    public enum Mode {
        INPUT("input"),
        OUTPUT("output"),
        DISABLED("disabled"),
        INPUT_OUTPUT("input_output");

        private final String key;

        Mode(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("power.redplanet.side." + key);
        }

        /** Whether something can come in through this face. */
        public boolean takesIn() {
            return this == INPUT || this == INPUT_OUTPUT;
        }

        /** Whether something can go out through this face. */
        public boolean givesOut() {
            return this == OUTPUT || this == INPUT_OUTPUT;
        }
    }

    /** Implemented by block entities whose faces a wrench can configure. */
    public interface Holder {
        MachineSides sides();
    }

    /** Power settings of a battery or charge controller. */
    public static final List<Mode> STORAGE = List.of(Mode.INPUT, Mode.OUTPUT, Mode.INPUT_OUTPUT, Mode.DISABLED);
    /** Power settings of a machine that only uses power. */
    public static final List<Mode> CONSUMER = List.of(Mode.INPUT, Mode.DISABLED);
    /** Power settings of a generator. */
    public static final List<Mode> GENERATOR = List.of(Mode.OUTPUT, Mode.DISABLED);
    /** Every setting, starting on both ways: items on a machine, gas on a storage tank. */
    public static final List<Mode> ALL = List.of(Mode.INPUT_OUTPUT, Mode.INPUT, Mode.OUTPUT, Mode.DISABLED);
    /** In only, or disconnected: the scrubber's filter slot. */
    public static final List<Mode> INPUT_ONLY = List.of(Mode.INPUT, Mode.DISABLED);
    /** Nothing: the machine does not have this resource. */
    public static final List<Mode> NONE = List.of();

    private final BlockEntity owner;
    private final Map<Resource, List<Mode>> cycles = new EnumMap<>(Resource.class);
    private final Map<Resource, Mode[]> modes = new EnumMap<>(Resource.class);
    /** What a new machine has, so only settings that differ ride on the item. */
    private final Map<Resource, Mode[]> defaults = new EnumMap<>(Resource.class);
    /** Item views of a handler, one per setting, made when first asked for. */
    private @Nullable IItemHandler itemsFor;
    private final IItemHandler[] itemViews = new IItemHandler[Mode.values().length];

    /** A machine with these power settings (or {@link #NONE}); add others with {@link #items} and {@link #gas}. */
    public MachineSides(BlockEntity owner, List<Mode> power) {
        this.owner = owner;
        with(Resource.POWER, power);
    }

    public MachineSides items(List<Mode> cycle) {
        return with(Resource.ITEMS, cycle);
    }

    public MachineSides gas(List<Mode> cycle) {
        return with(Resource.GAS, cycle);
    }

    public MachineSides fluids(List<Mode> cycle) {
        return with(Resource.FLUIDS, cycle);
    }

    private MachineSides with(Resource resource, List<Mode> cycle) {
        if (cycle.isEmpty()) {
            cycles.remove(resource);
            modes.remove(resource);
            defaults.remove(resource);
            return this;
        }
        cycles.put(resource, cycle);
        Mode[] faces = new Mode[Direction.values().length];
        Arrays.fill(faces, cycle.get(0));
        modes.put(resource, faces);
        defaults.put(resource, faces.clone());
        return this;
    }

    /** Whether the machine has this resource at all. */
    public boolean has(Resource resource) {
        return cycles.containsKey(resource);
    }

    // --- Power, as it always was ---

    public Mode get(Direction side) {
        return get(Resource.POWER, side);
    }

    /** Whether power can pass on this face at all. A null side (an internal query) always can. */
    public boolean connected(@Nullable Direction side) {
        return connected(Resource.POWER, side);
    }

    public void set(Direction side, Mode mode) {
        set(Resource.POWER, side, mode);
    }

    /** Sets a power face for a new machine (a battery's front), so it counts as a default. */
    public void setDefault(Direction side, Mode mode) {
        set(Resource.POWER, side, mode);
        Mode[] base = defaults.get(Resource.POWER);
        if (base != null) {
            base[side.get3DDataValue()] = mode;
        }
    }

    // --- Any resource ---

    /** The face's setting for a resource; disconnected if the machine does not have it. */
    public Mode get(Resource resource, Direction side) {
        Mode[] faces = modes.get(resource);
        return faces == null ? Mode.DISABLED : faces[side.get3DDataValue()];
    }

    /** Whether the resource can pass on this face. A null side (an internal query) can if the machine has it. */
    public boolean connected(Resource resource, @Nullable Direction side) {
        if (!has(resource)) {
            return false;
        }
        return side == null || get(resource, side) != Mode.DISABLED;
    }

    public void set(Resource resource, Direction side, Mode mode) {
        Mode[] faces = modes.get(resource);
        if (faces != null && faces[side.get3DDataValue()] != mode) {
            faces[side.get3DDataValue()] = mode;
            owner.setChanged();
            // Clients show the settings (the wrench's aimed-face readout, Jade), so send them along.
            net.minecraft.world.level.Level level = owner.getLevel();
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(owner.getBlockPos(), owner.getBlockState(), owner.getBlockState(),
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Moves the face to the next setting this machine allows for the resource, and returns it. */
    public Mode cycle(Resource resource, Direction side) {
        List<Mode> cycle = cycles.get(resource);
        int index = cycle.indexOf(get(resource, side));
        Mode next = cycle.get((index + 1) % cycle.size());
        set(resource, side, next);
        return next;
    }

    /** Power: moves the face to the next power setting. */
    public Mode cycle(Direction side) {
        return cycle(Resource.POWER, side);
    }

    // --- Items ---

    /**
     * What hoppers and pipes see of {@code handler} on a face: all of it, only its insert side, only its
     * extract side, or nothing. A null side (an internal query) sees all of it.
     */
    public @Nullable IItemHandler items(IItemHandler handler, @Nullable Direction side) {
        if (side == null || !has(Resource.ITEMS)) {
            return handler;
        }
        Mode mode = get(Resource.ITEMS, side);
        if (mode == Mode.DISABLED) {
            return null;
        }
        if (mode == Mode.INPUT_OUTPUT) {
            return handler;
        }
        if (itemsFor != handler) {
            itemsFor = handler;
            Arrays.fill(itemViews, null);
        }
        IItemHandler view = itemViews[mode.ordinal()];
        if (view == null) {
            view = new Restricted(handler, mode == Mode.INPUT);
            itemViews[mode.ordinal()] = view;
        }
        return view;
    }

    /** A handler that only takes in, or only gives out. */
    private record Restricted(IItemHandler handler, boolean in) implements IItemHandler {
        @Override
        public int getSlots() {
            return handler.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return handler.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return in ? handler.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return in ? ItemStack.EMPTY : handler.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return handler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return in && handler.isItemValid(slot, stack);
        }
    }

    // --- Fluids ---

    /**
     * What pipes see of a fluid {@code handler} on a face: all of it, only filling, only draining, or
     * nothing. A null side (an internal query) sees all of it.
     */
    public @Nullable IFluidHandler fluids(IFluidHandler handler, @Nullable Direction side) {
        if (side == null || !has(Resource.FLUIDS)) {
            return handler;
        }
        Mode mode = get(Resource.FLUIDS, side);
        if (mode == Mode.DISABLED) {
            return null;
        }
        return mode == Mode.INPUT_OUTPUT ? handler : new RestrictedFluids(handler, mode == Mode.INPUT);
    }

    /** A fluid handler that only fills, or only drains. */
    private record RestrictedFluids(IFluidHandler handler, boolean in) implements IFluidHandler {
        @Override
        public int getTanks() {
            return handler.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return handler.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return handler.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return in && handler.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return in ? handler.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return in ? FluidStack.EMPTY : handler.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return in ? FluidStack.EMPTY : handler.drain(maxDrain, action);
        }
    }

    // --- Saving, and riding on the item ---

    public void save(CompoundTag tag) {
        for (Map.Entry<Resource, Mode[]> entry : modes.entrySet()) {
            Mode[] faces = entry.getValue();
            byte[] bytes = new byte[faces.length];
            for (int i = 0; i < faces.length; i++) {
                bytes[i] = (byte) faces[i].ordinal();
            }
            tag.putByteArray(entry.getKey().tag, bytes);
        }
    }

    /** Reads the faces back. A resource missing from the save keeps its defaults. */
    public void load(CompoundTag tag) {
        for (Map.Entry<Resource, Mode[]> entry : modes.entrySet()) {
            Resource resource = entry.getKey();
            if (!tag.contains(resource.tag)) {
                continue;
            }
            List<Mode> cycle = cycles.get(resource);
            Mode[] faces = entry.getValue();
            byte[] bytes = tag.getByteArray(resource.tag);
            for (int i = 0; i < faces.length && i < bytes.length; i++) {
                int ordinal = bytes[i];
                Mode mode = ordinal >= 0 && ordinal < Mode.values().length ? Mode.values()[ordinal] : cycle.get(0);
                faces[i] = cycle.contains(mode) ? mode : cycle.get(0);
            }
        }
    }

    /** What clients are sent of the faces: put it in the machine's update tag. */
    public CompoundTag updateTag() {
        CompoundTag tag = new CompoundTag();
        save(tag);
        return tag;
    }

    /** Whether every face is as on a new machine. */
    public boolean isDefault() {
        for (Map.Entry<Resource, Mode[]> entry : modes.entrySet()) {
            if (!Arrays.equals(entry.getValue(), defaults.get(entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Takes the settings off the item a machine was placed from: pass it the item's
     * {@code MACHINE_SIDES} component, or null for none.
     */
    public void apply(@Nullable CompoundTag tag) {
        if (tag != null) {
            load(tag);
        }
    }

    /** Puts the settings on the item, unless they are all defaults (so the item stacks with new ones). */
    public void collect(net.minecraft.core.component.DataComponentMap.Builder components) {
        if (!isDefault()) {
            CompoundTag tag = new CompoundTag();
            save(tag);
            components.set(com.redplanet.item.RedPlanetDataComponents.MACHINE_SIDES.get(), tag);
        }
    }

    /** Leaves the settings out of the item's block data: the component carries them. */
    public static void removeFrom(CompoundTag tag) {
        for (Resource resource : Resource.values()) {
            tag.remove(resource.tag);
        }
    }
}

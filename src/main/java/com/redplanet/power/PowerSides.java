package com.redplanet.power;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * What each face of a powered block does: takes power in, gives power out, or is disconnected.
 *
 * <p>A wrench used on a face steps it through the modes that block allows ({@link #cycle}). A
 * disconnected face answers no energy capability at all, so cables do not join it and power networks
 * do not reach through it.
 */
public final class PowerSides {
    public enum Mode {
        INPUT("input"),
        OUTPUT("output"),
        DISABLED("disabled");

        private final String key;

        Mode(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("power.redplanet.side." + key);
        }
    }

    /** Implemented by block entities whose faces a wrench can configure. */
    public interface Holder {
        PowerSides sides();
    }

    /** Modes a battery or charge controller steps through. */
    public static final List<Mode> STORAGE = List.of(Mode.INPUT, Mode.OUTPUT, Mode.DISABLED);
    /** Modes a machine that only uses power steps through. */
    public static final List<Mode> CONSUMER = List.of(Mode.INPUT, Mode.DISABLED);
    /** Modes a generator steps through. */
    public static final List<Mode> GENERATOR = List.of(Mode.OUTPUT, Mode.DISABLED);

    private final Mode[] modes = new Mode[Direction.values().length];
    private final List<Mode> cycle;
    private final BlockEntity owner;

    public PowerSides(BlockEntity owner, List<Mode> cycle) {
        this.owner = owner;
        this.cycle = cycle;
        Arrays.fill(modes, cycle.get(0));
    }

    public Mode get(Direction side) {
        return modes[side.get3DDataValue()];
    }

    /** Whether power can pass on this face at all. A null side (an internal query) always can. */
    public boolean connected(@Nullable Direction side) {
        return side == null || get(side) != Mode.DISABLED;
    }

    public void set(Direction side, Mode mode) {
        if (modes[side.get3DDataValue()] != mode) {
            modes[side.get3DDataValue()] = mode;
            owner.setChanged();
        }
    }

    /** Moves the face to the next mode this block allows, and returns it. */
    public Mode cycle(Direction side) {
        int index = cycle.indexOf(get(side));
        Mode next = cycle.get((index + 1) % cycle.size());
        set(side, next);
        return next;
    }

    public void save(CompoundTag tag) {
        byte[] bytes = new byte[modes.length];
        for (int i = 0; i < modes.length; i++) {
            bytes[i] = (byte) modes[i].ordinal();
        }
        tag.putByteArray("sides", bytes);
    }

    /** Reads the faces back. A save from before faces were configurable keeps the defaults. */
    public void load(CompoundTag tag) {
        if (!tag.contains("sides")) {
            return;
        }
        byte[] bytes = tag.getByteArray("sides");
        for (int i = 0; i < modes.length && i < bytes.length; i++) {
            int ordinal = bytes[i];
            Mode mode = ordinal >= 0 && ordinal < Mode.values().length ? Mode.values()[ordinal] : cycle.get(0);
            modes[i] = cycle.contains(mode) ? mode : cycle.get(0);
        }
    }
}

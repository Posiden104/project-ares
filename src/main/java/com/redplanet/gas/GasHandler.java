package com.redplanet.gas;

import com.redplanet.RedPlanet;
import com.redplanet.power.MachineSides;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.jetbrains.annotations.Nullable;

/**
 * Something that holds gas and lets it be put in or taken out: a storage tank, a hydrogen or methane
 * tank. Exposed per face as {@link #BLOCK}, Red Planet's own gas capability, so later machines (and
 * any mod that cares to look for it) can fill and drain tanks without knowing what they are.
 *
 * <p>Amounts are in blocks of air at full pressure, as everywhere else. A handler holds one
 * {@link Gas#kind() kind} of gas: an air tank takes oxygen and CO2 and nothing else, a hydrogen tank
 * only hydrogen.
 */
public interface GasHandler {
    BlockCapability<GasHandler, @Nullable Direction> BLOCK =
            BlockCapability.createSided(RedPlanet.id("gas"), GasHandler.class);

    /** The kind of gas it holds and takes: {@link Gas#O2} for air. */
    Gas kind();

    /** What it holds now. */
    GasStack contents();

    /** The most it can hold. */
    double capacity();

    /**
     * Takes in as much of {@code stack} as it has room for, keeping the stack's mixture. Returns how
     * much it took (or would take, if {@code simulate}). A stack with any gas of another kind is refused
     * whole.
     */
    double insert(GasStack stack, boolean simulate);

    /** Gives out up to {@code amount}, in the mixture it holds. Returns what came out. */
    GasStack extract(double amount, boolean simulate);

    /** Whether every gas in {@code stack} is of {@code kind}. */
    static boolean allOf(GasStack stack, Gas kind) {
        for (Gas gas : stack.amounts().keySet()) {
            if (gas.kind() != kind) {
                return false;
            }
        }
        return true;
    }

    /**
     * What a face shows of {@code handler}, as the face's gas setting says: all of it, in only, out
     * only, or nothing. A null side (an internal query) sees all of it.
     */
    static @Nullable GasHandler onFace(GasHandler handler, MachineSides sides, @Nullable Direction side) {
        if (side == null) {
            return handler;
        }
        MachineSides.Mode mode = sides.get(MachineSides.Resource.GAS, side);
        if (mode == MachineSides.Mode.DISABLED) {
            return null;
        }
        if (mode == MachineSides.Mode.INPUT_OUTPUT) {
            return handler;
        }
        boolean in = mode.takesIn();
        return new GasHandler() {
            @Override
            public Gas kind() {
                return handler.kind();
            }

            @Override
            public GasStack contents() {
                return handler.contents();
            }

            @Override
            public double capacity() {
                return handler.capacity();
            }

            @Override
            public double insert(GasStack stack, boolean simulate) {
                return in ? handler.insert(stack, simulate) : 0.0;
            }

            @Override
            public GasStack extract(double amount, boolean simulate) {
                return in ? GasStack.EMPTY : handler.extract(amount, simulate);
            }
        };
    }
}

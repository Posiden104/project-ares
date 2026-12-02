package com.redplanet.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Generators push rather than wait to be pulled, so a plain machine placed against one just works.
 * Anything next to it that exposes NeoForge's energy capability counts — Red Planet machines, and
 * equally another mod's cable or battery.
 */
public final class EnergyPush {
    private EnergyPush() {}

    /** Offers up to {@code maxPerSide} to each of the six neighbours in turn, spending what they take. */
    public static void toNeighbours(Level level, BlockPos pos, MachineEnergy energy, int maxPerSide) {
        for (Direction side : Direction.values()) {
            if (energy.getEnergyStored() <= 0) {
                return;
            }
            toSide(level, pos, energy, side, maxPerSide);
        }
    }

    /**
     * Offers up to {@code max} to the neighbour on one side, spending what it takes. A regulated push:
     * the target takes what it has room for and nothing it does not.
     */
    public static void toSide(Level level, BlockPos pos, MachineEnergy energy, Direction side, int max) {
        if (energy.getEnergyStored() <= 0) {
            return;
        }
        IEnergyStorage target =
                level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(side), side.getOpposite());
        if (target == null || !target.canReceive()) {
            return;
        }
        int offer = Math.min(energy.getEnergyStored(), max);
        int accepted = target.receiveEnergy(offer, false);
        energy.consume(accepted);
    }

    // --- Storage faces set both ways ---

    /**
     * A storage face set both ways (input/output). Power between two of them only ever evens out:
     * it goes from the fuller to the emptier, never back and forth.
     */
    public interface StorageFace {
        /** How full the storage is, from 0 to 1. */
        double fill();
    }

    /** A plain both-ways storage face: takes and gives, and knows how full it is. */
    public abstract static class BothWays implements IEnergyStorage, StorageFace {
        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }

        @Override
        public double fill() {
            return getMaxEnergyStored() <= 0 ? 1.0 : (double) getEnergyStored() / getMaxEnergyStored();
        }
    }

    /** Difference in fill below which two storages count as even. */
    private static final double EVEN = 0.005;

    /**
     * The fill of the storage pushing from a both-ways face right now, or NaN. A cable network reads it
     * so it hands other both-ways storage no more than evens them out ({@link #evenShare}).
     */
    private static double pushingFill = Double.NaN;

    /**
     * A push from a both-ways face. Anything that only takes power gets it as from an output; other
     * both-ways storage gets only enough to even the two out, and nothing if it is as full or fuller.
     */
    public static void toSideBalanced(Level level, BlockPos pos, MachineEnergy energy, Direction side, int max) {
        if (energy.getEnergyStored() <= 0) {
            return;
        }
        IEnergyStorage target =
                level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(side), side.getOpposite());
        if (target == null || !target.canReceive()) {
            return;
        }
        double fill = energy.getMaxEnergyStored() <= 0 ? 1.0 : (double) energy.getEnergyStored() / energy.getMaxEnergyStored();
        int offer = Math.min(energy.getEnergyStored(), max);
        if (target instanceof StorageFace) {
            offer = Math.min(offer, evenShare(fill, target));
            if (offer <= 0) {
                return;
            }
        }
        double was = pushingFill;
        pushingFill = fill;
        try {
            energy.consume(target.receiveEnergy(offer, false));
        } finally {
            pushingFill = was;
        }
    }

    /**
     * How much a storage at {@code fill} may hand a both-ways storage {@code target} on a cable network
     * right now: no limit for anything else, or when nothing both-ways is pushing.
     */
    static int limitFor(IEnergyStorage target) {
        if (Double.isNaN(pushingFill) || !(target instanceof StorageFace)) {
            return Integer.MAX_VALUE;
        }
        return evenShare(pushingFill, target);
    }

    /** Half the difference in fill, in the target's power: what brings the two closer without crossing. */
    private static int evenShare(double fill, IEnergyStorage target) {
        double diff = fill - ((StorageFace) target).fill();
        if (diff <= EVEN) {
            return 0;
        }
        return Math.max(1, (int) (diff / 2.0 * target.getMaxEnergyStored()));
    }
}

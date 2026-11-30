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
}

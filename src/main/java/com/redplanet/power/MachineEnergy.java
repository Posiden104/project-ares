package com.redplanet.power;

import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * An energy buffer that tells its owner when it changes.
 *
 * <p>This is NeoForge's standard {@link EnergyStorage} — the FE-style interface Mekanism, Powah,
 * Thermal and most other tech mods speak — so another mod's cable can push into or pull out of a
 * Red Planet machine with no compatibility code. The only addition is the callback: when a foreign
 * cable moves power, it calls {@code receiveEnergy} directly, and without a hook the block entity
 * would never be marked dirty and the change would be lost on the next save.
 */
public class MachineEnergy extends EnergyStorage {
    private final Runnable onChanged;

    public MachineEnergy(int capacity, int maxReceive, int maxExtract, Runnable onChanged) {
        super(capacity, maxReceive, maxExtract);
        this.onChanged = onChanged;
    }

    /** Counts what moves in and out, if the owner shows it; null otherwise. */
    private @org.jetbrains.annotations.Nullable FlowMeter meter;

    /** Counts every real receive and extract on {@code meter} from now on. */
    public MachineEnergy meter(FlowMeter meter) {
        this.meter = meter;
        return this;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        int received = super.receiveEnergy(toReceive, simulate);
        if (!simulate && received > 0) {
            if (meter != null) {
                meter.in(received);
            }
            onChanged.run();
        }
        return received;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        int extracted = super.extractEnergy(toExtract, simulate);
        if (!simulate && extracted > 0) {
            if (meter != null) {
                meter.out(extracted);
            }
            onChanged.run();
        }
        return extracted;
    }

    /**
     * Adds energy the machine made itself, ignoring {@code maxReceive}. A generator's own output must
     * not be throttled by the limit that applies to power arriving from outside.
     */
    public int generate(int amount) {
        int added = Math.min(capacity - energy, Math.max(0, amount));
        if (added > 0) {
            energy += added;
            if (meter != null) {
                meter.in(added);
            }
            onChanged.run();
        }
        return added;
    }

    /**
     * Spends energy the machine uses itself, ignoring {@code maxExtract}, which limits what other
     * blocks may pull out. Takes all of {@code amount} or nothing, so a machine never runs on a
     * partial tick's worth of power.
     */
    public boolean consume(int amount) {
        if (energy < amount) {
            return false;
        }
        energy -= amount;
        if (meter != null && amount > 0) {
            meter.out(amount); // pushes out (EnergyPush) are spent this way
        }
        onChanged.run();
        return true;
    }

    /** Sets the stored amount directly, for loading saved data. Clamped to capacity. */
    public void setStored(int amount) {
        energy = Math.max(0, Math.min(capacity, amount));
    }
}

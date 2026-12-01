package com.redplanet.habitat;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * One enclosed body of air: the cells it fills and how much air is in them.
 *
 * <p>Air is counted in blocks of air at full pressure, so pressure is simply {@code air / volume}. CO2
 * is part of that air, not extra to it: it takes up pressure without being breathable. It is carried
 * from the start so stage 2 of the rework (CO2 and scrubbers) needs no change to what is saved.
 *
 * <p>Owned by {@link AirData}; only {@link AirSpaces} changes one.
 */
public final class AirSpace {
    final LongOpenHashSet cells;
    double air;
    double co2;
    /** Merged into another space or vented: no longer in the world's list, and never to be fed. */
    boolean dead;
    /** Game time of its last safety-net re-check. Not saved: a restart simply re-checks it soon. */
    long checkedAt;

    AirSpace(LongOpenHashSet cells, double air, double co2) {
        this.cells = cells;
        this.air = Math.max(0.0, air);
        this.co2 = Math.max(0.0, Math.min(this.air, co2));
    }

    public int volume() {
        return cells.size();
    }

    public double air() {
        return air;
    }

    /** The CO2 in it, in blocks of air. */
    public double co2() {
        return co2;
    }

    /** Total pressure as a fraction of full: 1.0 is a full room. */
    public double pressure() {
        return cells.isEmpty() ? 0.0 : air / cells.size();
    }

    /** Pressure less the CO2's share of it: what breathing goes by. */
    public double o2Pressure() {
        return cells.isEmpty() ? 0.0 : Math.max(0.0, air - co2) / cells.size();
    }

    /** How much of the air is CO2, as a fraction. */
    public double co2Fraction() {
        return air <= 1.0E-9 ? 0.0 : co2 / air;
    }

    /** One of its cells, to say where it is. */
    public long anyCell() {
        return cells.iterator().nextLong();
    }

    public boolean isDead() {
        return dead;
    }

    public AirReading reading() {
        return new AirReading(true, volume(), pressure(), o2Pressure(), co2Fraction());
    }
}

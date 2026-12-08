package com.redplanet.habitat;

import it.unimi.dsi.fastutil.longs.LongArrayList;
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

    /**
     * Open to the outside through a hole, and losing its air a little each tick until it is empty or
     * the hole is patched. Saved; the holes themselves are found again after a restart.
     */
    boolean leaking;
    /** How many faces of its cells open onto the outside: the size of the hole. */
    int holeFaces;
    /** The outside cells just beyond its holes, which the rush of air heads for. A sample, not all. */
    final LongArrayList holes = new LongArrayList();
    /** Game time its holes are next looked for again. */
    long recheckAt;
    /** Low on air with standing water still to boil off around it. Not saved. */
    boolean boilDue;

    AirSpace(LongOpenHashSet cells, double air, double co2) {
        this.cells = cells;
        this.air = Math.max(0.0, air);
        this.co2 = Math.max(0.0, Math.min(this.air, co2));
    }

    /** The cells it fills, packed positions. Read only. */
    public it.unimi.dsi.fastutil.longs.LongSet cells() {
        return it.unimi.dsi.fastutil.longs.LongSets.unmodifiable(cells);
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

    /** Losing its air through a hole to the outside. */
    public boolean leaking() {
        return leaking;
    }

    /** The outside cells just beyond its holes; empty unless it is leaking. */
    public LongArrayList holes() {
        return holes;
    }

    public AirReading reading() {
        return new AirReading(true, volume(), pressure(), o2Pressure(), co2Fraction(), leaking);
    }
}

package com.redplanet;

/**
 * Every balance number in one place.
 *
 * <p>The design rule these are tuned against: <b>medium pressure</b>. The Red Planet should push the
 * player into building a habitat, not kill them before they can. A player caught outside has minutes
 * to react, and then a slow decline they can still run home from — never a sudden death.
 *
 * <p>These are design values, not measurements. Mars is the inspiration for how this world feels,
 * but every number here is chosen because it plays well, and is free to change for that reason
 * alone.
 *
 * <p>Constants rather than a config file on purpose: NeoForge never overwrites a value already
 * present in a user's TOML, so a default that changes later would silently not reach anyone who had
 * already launched the game. A real config comes once the numbers have settled.
 */
public final class Tuning {
    private Tuning() {}

    // --- Oxygen ---

    /** A full tank, in ticks of breathing. 4800 ticks = 4 minutes. */
    public static final int MAX_OXYGEN = 4800;

    /** Oxygen spent per tick while outside a sealed habitat on an airless world. */
    public static final int OXYGEN_DRAIN_PER_TICK = 1;

    /** Oxygen recovered per tick while somewhere breathable. ~1 minute to refill a drained tank. */
    public static final int OXYGEN_REFILL_PER_TICK = 4;

    /** Ticks between damage instances once the tank is empty. */
    public static final int SUFFOCATION_DAMAGE_INTERVAL = 60;

    /** Damage per instance while suffocating. 1.0F = half a heart, so ~20s per heart. */
    public static final float SUFFOCATION_DAMAGE = 1.0F;

    /**
     * How often the server tells a client its own oxygen level, in ticks. The bar only needs to
     * look smooth; a change of sealed state is sent immediately regardless.
     */
    public static final int OXYGEN_SYNC_INTERVAL = 10;

    /**
     * In a sealed room with no running oxygen generator, oxygen is lost once every this many ticks
     * instead of every tick. Sealing buys time — at 4, a full tank lasts 16 minutes rather than 4 —
     * but only a generator actually refills you.
     */
    public static final int SEALED_LEAK_INTERVAL = 4;

    // --- Power (FE, the energy unit Mekanism and most NeoForge tech mods share) ---

    /**
     * Salvaged RTG output, per tick. Matched to one oxygen generator's draw on purpose: the RTG keeps
     * one room alive forever and no more. Growing beyond that is what solar power (M4) is for — and
     * because an RTG does not care about the weather, it is also what keeps that one room breathing
     * through a dust storm.
     */
    public static final int RTG_OUTPUT_PER_TICK = 10;

    /** How much an RTG can store before its output has nowhere to go. */
    public static final int RTG_BUFFER = 4000;

    /** The most an RTG pushes into each neighbour per tick. */
    public static final int RTG_PUSH_PER_TICK = 100;

    /** What an oxygen generator draws while running, per tick. */
    public static final int OXYGEN_GENERATOR_COST_PER_TICK = 10;

    /** How much power an oxygen generator holds, so a brief supply gap does not stop it. */
    public static final int OXYGEN_GENERATOR_BUFFER = 2000;

    /** The most an oxygen generator accepts from outside per tick. */
    public static final int OXYGEN_GENERATOR_MAX_INPUT = 100;

    /**
     * What the fabricator draws while working, per tick. Deliberately a little more than an oxygen
     * generator: one RTG cannot run both, so the first craft means switching the generator off and
     * letting power bank up first. Cheap solar panels make that a short phase.
     */
    public static final int FABRICATOR_COST_PER_TICK = 15;

    /** How much power a fabricator holds — enough to finish most single crafts from a full buffer. */
    public static final int FABRICATOR_BUFFER = 8000;

    /** The most a fabricator accepts from outside per tick. */
    public static final int FABRICATOR_MAX_INPUT = 100;

    /**
     * A basic solar panel's output at full sun, per tick. Cheap to make and weak on its own: a couple
     * of them beside the RTG are what lets the oxygen generator and the fabricator run together in
     * daylight. Output scales down as the sun sets and is nothing at night or under a roof (M4 adds
     * dust storms on top).
     */
    public static final int SOLAR_PEAK_PER_TICK = 8;

    /** A solar panel's own buffer — enough to smooth a cloud, not to carry the night. */
    public static final int SOLAR_BUFFER = 1000;

    /** The most a solar panel pushes into each neighbour per tick. */
    public static final int SOLAR_PUSH_PER_TICK = 100;

    // --- Dust storms ---

    /** Calm before the first storm in a new world: long enough to get a habitat up. 4 in-game days. */
    public static final int STORM_FIRST_CALM = 96000;

    /** Calm between storms, in ticks: 2 to 4 in-game days. */
    public static final int STORM_CALM_MIN = 48000;
    public static final int STORM_CALM_MAX = 96000;

    /** How long a storm takes to build, and to fade. One minute each. */
    public static final int STORM_RAMP = 1200;

    /** How long a storm rages at full strength: 3 to 5 minutes. */
    public static final int STORM_RAGE_MIN = 3600;
    public static final int STORM_RAGE_MAX = 6000;

    /** The share of solar output a full storm takes away. The RTG is untouched. */
    public static final float STORM_SOLAR_PENALTY = 0.75F;

    /**
     * Out in the open, under the sky, in a storm at least half strength, a player loses one extra
     * unit of oxygen every this many ticks; 2 makes it 1.5x the normal drain. Grit in the seals,
     * not a death sentence: it makes the walk home matter.
     */
    public static final int STORM_EXTRA_DRAIN_INTERVAL = 2;

    // --- Habitat sealing ---

    /**
     * How often to re-run the sealed-room test, in ticks. The test is a flood fill, so it is not
     * something to do every tick; one second of lag behind reality is unnoticeable in play.
     */
    public static final int SEAL_CHECK_INTERVAL = 20;

    /**
     * Largest room the sealed-room test will accept, in air blocks. A fill that outgrows this is
     * treated as not sealed, which also bounds the cost of the test.
     *
     * <p>4096 is roughly a 16x16x16 interior — generous for a first habitat, and raisable once the
     * check is cached per room rather than per player.
     */
    public static final int SEAL_MAX_VOLUME = 4096;

    // --- Gravity ---

    /**
     * Surface gravity as a fraction of Earth's, applied as a multiplier on the vanilla gravity
     * attribute. The player jumps noticeably higher and falls slower.
     *
     * <p>Fall damage is compensated separately: Minecraft charges fall damage by distance fallen,
     * not impact speed, so lower gravity on its own would make this world <i>more</i> punishing to
     * jump around in, not less.
     */
    public static final double GRAVITY_FACTOR = 0.379;

    /** Fall damage multiplier — you land at a lower speed, so you take less of it. */
    public static final double FALL_DAMAGE_FACTOR = 0.379;

    /** Extra blocks of free fall, on top of the vanilla 3. */
    public static final double EXTRA_SAFE_FALL_DISTANCE = 6.0;
}

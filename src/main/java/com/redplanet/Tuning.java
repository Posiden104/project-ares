package com.redplanet;

/**
 * Every balance number in one place.
 *
 * <p>The design rule these are tuned against: <b>medium pressure</b>. Mars should push the player
 * into building a habitat, not kill them before they can. A player caught outside has minutes to
 * react, and then a slow decline they can still run home from — never a sudden death.
 *
 * <p>These are constants rather than a config file on purpose: NeoForge never overwrites a value
 * already present in a user's TOML, so a default that changes later would silently not reach
 * anyone who had already launched the game. A real config comes once the numbers have settled.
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

    // --- Gravity ---

    /**
     * Mars surface gravity as a fraction of Earth's. The real figure is 0.379.
     *
     * <p>Applied as a multiplier on the vanilla gravity attribute, so a player jumps noticeably
     * higher and falls slower. Fall damage is compensated separately: Minecraft charges fall damage
     * by distance fallen, not impact speed, so lower gravity on its own would make Mars
     * <i>more</i> punishing to jump around in, not less.
     */
    public static final double MARS_GRAVITY_FACTOR = 0.379;

    /** Fall damage multiplier on Mars — you land at a lower speed, so you take less of it. */
    public static final double MARS_FALL_DAMAGE_FACTOR = 0.379;

    /** Extra blocks of free fall on Mars, on top of the vanilla 3. */
    public static final double MARS_EXTRA_SAFE_FALL_DISTANCE = 6.0;
}

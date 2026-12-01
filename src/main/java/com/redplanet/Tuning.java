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

    /**
     * The air a player holds in their own lungs, in ticks of breathing: 600 = 30 seconds. This is
     * what the HUD bar shows. Without a working space suit it is all there is.
     */
    public static final int PLAYER_MAX_OXYGEN = 600;

    /**
     * A full suit O2 tank, in ticks of breathing: 4800 = 4 minutes. Worn in a complete suit, the
     * tank keeps the player's own air topped up; a broken suit piece doubles what it uses (2 min).
     */
    public static final int SUIT_TANK_CAPACITY = 4800;

    /** How much more a suit with any broken piece takes from its tank. */
    public static final int BROKEN_SUIT_DRAIN_MULTIPLIER = 2;

    /**
     * Space suit durability multiplier, as vanilla's armor materials use it. 15 is iron's: the same
     * durability as iron armor, piece for piece.
     */
    public static final int SPACE_SUIT_DURABILITY = 15;

    /** Oxygen spent per tick while outside a sealed habitat on an airless world. */
    public static final int OXYGEN_DRAIN_PER_TICK = 1;

    /** Oxygen recovered per tick while somewhere breathable: 7.5 s to refill empty lungs. */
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

    /**
     * Air an oxygen generator stores for refilling tanks: exactly one full tank. It makes
     * {@link #OXYGEN_GENERATOR_O2_PER_TICK} while running (a minute to fill the store from empty) and
     * pours it into tanks at {@link #OXYGEN_GENERATOR_TANK_FILL_PER_TICK} (6 s for an empty tank).
     */
    public static final int OXYGEN_GENERATOR_O2_BUFFER = SUIT_TANK_CAPACITY;
    public static final int OXYGEN_GENERATOR_O2_PER_TICK = 4;
    public static final int OXYGEN_GENERATOR_TANK_FILL_PER_TICK = 40;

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
     * What the recycler draws while grinding, per tick. Cheap: it is the way back from a broken
     * pickaxe, so a single RTG must run it comfortably (with the oxygen generator switched off, or
     * with a solar panel helping by day).
     */
    public static final int RECYCLER_COST_PER_TICK = 4;

    /**
     * Ticks to grind one item. A raw iron from regolith (128 items) takes 1024 ticks, about 51
     * seconds; from rust cobblestone (32), about 13.
     */
    public static final int RECYCLER_TICKS_PER_ITEM = 8;

    /** Ticks a full powder meter spends being pressed into its result (half a second). No power. */
    public static final int RECYCLER_COMPACT_TICKS = 10;

    /** How much power a recycler holds. */
    public static final int RECYCLER_BUFFER = 4000;

    /** The most a recycler accepts from outside per tick. */
    public static final int RECYCLER_MAX_INPUT = 100;

    /**
     * A basic solar panel's output at full sun, per tick. Cheap to make and weak on its own: a couple
     * of them beside the RTG are what lets the oxygen generator and the fabricator run together in
     * daylight. Output scales down as the sun sets and is nothing at night or under a roof (M4 adds
     * dust storms on top).
     */
    public static final int SOLAR_PEAK_PER_TICK = 8;

    /** A solar panel's own buffer — enough to smooth a cloud, not to carry the night. */
    public static final int SOLAR_BUFFER = 100;

    /** The most a solar panel pushes into its power network per tick. */
    public static final int SOLAR_PUSH_PER_TICK = 100;

    /**
     * Dust settling on a solar panel, in ticks under open sky per dust level on a calm day: two
     * in-game days. Each level takes {@link #SOLAR_DUST_PENALTY} of the panel's output, up to three.
     */
    public static final int SOLAR_DUST_TICKS_PER_LEVEL = 48000;

    /**
     * How much faster dust settles in a full dust storm. At 26 (x27 in all) a level lands every
     * ~1.5 minutes of raging storm, so one full storm leaves an uncleaned panel at the worst level.
     */
    public static final int SOLAR_DUST_STORM_MULTIPLIER = 26;

    /** The share of a panel's output each dust level takes away. Three levels leave a quarter. */
    public static final float SOLAR_DUST_PENALTY = 0.25F;

    /** The deepest dust gets. Cleaning a panel (use it with an empty hand) takes it back to 0. */
    public static final int SOLAR_DUST_MAX = 3;

    // --- Cables, batteries, lights ---

    /** The most cable blocks one network follows. Past this, the rest of the run is ignored. */
    public static final int CABLE_MAX_NETWORK = 4096;

    /** A battery's capacity when undamaged. Wear shrinks it in proportion to the health lost. */
    public static final int BATTERY_CAPACITY = 40000;

    /** The most a battery takes in, and gives out of its front, per tick. */
    public static final int BATTERY_MAX_INPUT = 100;
    public static final int BATTERY_MAX_OUTPUT = 100;

    /** How many new, empty batteries stack. A charged or worn one never stacks. */
    public static final int BATTERY_STACK = 16;

    /** A battery's health when new. At 0 it is dead: it holds nothing until repaired with a wrench. */
    public static final int BATTERY_MAX_HEALTH = 100;

    /**
     * Ticks of overcharging per point of battery health lost. Solar panels push power into a full
     * battery with nothing to stop them; at 100 a battery left full under a sunny array dies in
     * about eight minutes of sun. A charge controller between them prevents it.
     */
    public static final int BATTERY_OVERCHARGE_TICKS_PER_DAMAGE = 100;

    /** Health one battery cell gives back to a battery. */
    public static final int BATTERY_CELL_REPAIR = 25;

    /** A wrench's durability. It is not spent on setting faces or picking machines up. */
    public static final int WRENCH_DURABILITY = 128;

    /** A charge controller's buffer and its throughput per tick. */
    public static final int CHARGE_CONTROLLER_BUFFER = 1000;
    public static final int CHARGE_CONTROLLER_THROUGHPUT = 200;

    /** What a habitat lamp draws per tick while lit, and how much it holds. */
    public static final int LAMP_COST_PER_TICK = 2;
    public static final int LAMP_BUFFER = 400;
    public static final int LAMP_MAX_INPUT = 20;

    /** The resistor's (test load's) setting when placed, and the most it can be set to, in FE/t. */
    public static final int RESISTOR_DEFAULT = 10;
    public static final int RESISTOR_MAX = 2000;

    /** Glow sticks are softer than a torch (14). */
    public static final int GLOW_STICK_LIGHT = 12;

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

    /**
     * Out in the open in a storm at least half strength, every worn space suit piece takes one point
     * of wear this often. At 120, a whole storm spent outside costs about 50 points a piece — a third
     * of the helmet. The suit never breaks outright; it wears down to broken.
     */
    public static final int STORM_SUIT_WEAR_INTERVAL = 120;

    // --- Meteor showers ---

    /** A new world's first shower comes after a week. */
    public static final int METEOR_FIRST_CALM = 168000;
    /** Then every five to eight days. */
    public static final int METEOR_CALM_MIN = 120000;
    public static final int METEOR_CALM_MAX = 192000;
    /** A shower lasts two to three minutes. */
    public static final int METEOR_SHOWER_MIN = 2400;
    public static final int METEOR_SHOWER_MAX = 3600;
    /** On average, one streak that burns up per this many ticks, per player on the planet. */
    public static final int METEOR_STREAK_EVERY = 25;
    /** On average, one meteor that lands per this many ticks, per player: 6 to 9 a shower. */
    public static final int METEOR_IMPACT_EVERY = 400;
    /** Chance that a landed meteor carries 2–3 ore blocks. Worldgen meteors always do. */
    public static final float METEOR_ORE_CHANCE = 0.35F;
    public static final int METEOR_MAX_DISTANCE = 72;
    /** How high above its landing point a meteor appears, and how fast it falls (blocks per tick). */
    public static final double METEOR_START_HEIGHT = 110.0;
    public static final double METEOR_SPEED = 2.2;
    /** The landing blast's power (a creeper is 3). Breaks no blocks. */
    public static final float METEOR_BLAST = 2.5F;

    /** How close, across the ground, a player in the open has to be for a landing meteor to kill them. */
    public static final double METEOR_DIRECT_HIT_RADIUS = 2.5;
    /** How far from a hit on anything but clear ground blocks can be damaged. */
    public static final int METEOR_DAMAGE_RADIUS = 3;
    /** Each block within that reach: the chance it is damaged. */
    public static final float METEOR_DAMAGE_CHANCE = 0.3F;

    // --- Habitat sealing ---

    /**
     * How often to re-run the sealed-room test, in ticks. The test is a flood fill, so it is not
     * something to do every tick; one second of lag behind reality is unnoticeable in play.
     */
    public static final int SEAL_CHECK_INTERVAL = 20;

    /** How often an open vent checks whether one side has been breached (and shuts if so). */
    public static final int VENT_CHECK_INTERVAL = 20;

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

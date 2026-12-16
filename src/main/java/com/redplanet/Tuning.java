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


    // --- Power (FE, the energy unit Mekanism and most NeoForge tech mods share) ---

    /**
     * Salvaged RTG output, per tick. Matched to one oxygen generator's draw on purpose: the RTG keeps
     * one room alive forever and no more. Growing beyond that is what solar power (M4) is for — and
     * because an RTG does not care about the weather, it is also what keeps that one room breathing
     * through a dust storm.
     */
    /** 12, not 10: the oxygen generator's 10 and the CO2 scrubber's 2 together. */
    public static final int RTG_OUTPUT_PER_TICK = 12;

    /**
     * A uranium RTG's output, per tick (owner, 2026-12-12): about 20 oxygen generators or 13 fabricators.
     * The reward for reaching Vanguard, and what keeps an outpost there running through its eclipses.
     */
    public static final int URANIUM_RTG_OUTPUT_PER_TICK = 200;

    /** How much an RTG can store before its output has nowhere to go. */
    public static final int RTG_BUFFER = 4000;

    /** The most an RTG pushes into each neighbour per tick. */
    public static final int RTG_PUSH_PER_TICK = 400;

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

    /**
     * Air an oxygen generator puts into the rooms it borders while it runs, in blocks of air at full
     * pressure per tick: 4 a second, so an empty 100-block room fills in 25 seconds and a 1000-block
     * base in a little over 4 minutes. Shared between the rooms it is feeding.
     *
     * <p>Set by the starting wreck: its cabin and utility room hold 272 blocks of air, and a new arrival
     * has about two and a half minutes of air (lungs, and a full tank drained twice as fast through the
     * cracked helmet). At this rate, once the RTG is fixed the cabin is thin (40%) in under half a
     * minute and breathable (70%) in under a minute.
     */
    public static final double OXYGEN_GENERATOR_ROOM_AIR_PER_TICK = 0.2;

    /** A generator starts for a room below this pressure... */
    public static final double OXYGEN_GENERATOR_START_PRESSURE = 0.90;
    /** ...and keeps going until every room it feeds reaches this. */
    public static final double OXYGEN_GENERATOR_TARGET_PRESSURE = 1.00;
    /** Rooms below this come before anything else, even the tanks in its slots. */
    public static final double OXYGEN_GENERATOR_URGENT_PRESSURE = 0.70;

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
     * What a motor drive on a recycler draws while it grinds, per tick. Cheap, so a single RTG runs it
     * comfortably. Without a motor the recycler needs no power: its crank is turned by hand.
     */
    public static final int RECYCLER_COST_PER_TICK = 4;

    /**
     * Ticks to grind one item. A raw iron from regolith (128 items) takes 1024 ticks, about 51
     * seconds; from rust cobblestone (32), about 13.
     */
    public static final int RECYCLER_TICKS_PER_ITEM = 8;

    /** Ticks a full powder meter spends being pressed into its result (half a second). No power. */
    public static final int RECYCLER_COMPACT_TICKS = 10;

    /**
     * Grinding ticks one turn of a recycler's crank pays for: two items of regolith, so 64 regolith (a
     * raw iron's worth is 128) takes 32 turns.
     */
    public static final int RECYCLER_CRANK_TICKS = 16;

    /**
     * The most a recycler's crank holds: one turn. A turn is used up as it goes, grinding or not, so
     * the crank has to be kept turning (owner's call, issues.md); it can't be wound up ahead.
     */
    public static final int RECYCLER_CRANK_MAX = RECYCLER_CRANK_TICKS;

    /** Ticks left of a turn when the next can be made, so a held use-key turns it without a stall. */
    public static final int RECYCLER_CRANK_RETURN = 4;

    /** Food exhaustion a turn of the crank costs the player (a sprint jump is 0.2). */
    public static final float RECYCLER_CRANK_EXHAUSTION = 0.1F;

    /** How much power a motor drive holds. It pays {@link #RECYCLER_COST_PER_TICK} for a recycler. */
    public static final int MOTOR_DRIVE_BUFFER = 4000;

    /** The most a motor drive accepts from outside per tick. */
    public static final int MOTOR_DRIVE_MAX_INPUT = 100;

    // --- Suit upgrades and the suit workbench ---

    /** Servo joints: walking speed, as a share of the base speed added. */
    public static final double SUIT_SERVO_SPEED = 0.2;

    /** Servo joints: extra step height, in blocks, so a full block is walked up. */
    public static final double SUIT_SERVO_STEP = 0.5;

    /** Shock absorbers: the share of fall damage they take away. */
    public static final double SUIT_SHOCK_ABSORPTION = 0.75;

    /** Armor plating: armor and toughness it adds to the piece it is on. */
    public static final double SUIT_PLATING_ARMOR = 2.0;
    public static final double SUIT_PLATING_TOUGHNESS = 1.0;
    /**
     * Ablative plating, plating's second tier. On the suit's iron-like base (2/6/5/2) a full set reads
     * 23 armor, 12 toughness and 0.4 knockback resistance: netherite is 20, 12 and 0.4.
     */
    public static final double SUIT_ABLATIVE_ARMOR = 2.0;
    public static final double SUIT_ABLATIVE_TOUGHNESS = 3.0;
    public static final double SUIT_ABLATIVE_KNOCKBACK = 0.1;
    /** Lattice plating, the third tier, a step past netherite: a full set is 27 armor, 16 toughness. */
    public static final double SUIT_LATTICE_ARMOR = 3.0;
    public static final double SUIT_LATTICE_TOUGHNESS = 4.0;
    public static final double SUIT_LATTICE_KNOCKBACK = 0.15;

    /**
     * The rebreather lets one tick in this many go free of the suit's air cost: 4 is a quarter off, so a
     * tank lasts a third longer.
     */
    public static final int SUIT_REBREATHER_FREE_EVERY = 4;

    /** FE the suit workbench spends fitting one upgrade. Taking one out is free. */
    public static final int SUIT_UPGRADE_FIT_COST = 4000;

    public static final int SUIT_WORKBENCH_BUFFER = 20000;
    public static final int SUIT_WORKBENCH_MAX_INPUT = 200;

    // --- Drill rig ---

    /** FE the drill rig spends per tick of digging. */
    public static final int DRILL_COST_PER_TICK = 40;

    /** Ticks of digging per point of a block's hardness: rust stone (1.5) takes 9, about half a second. */
    public static final float DRILL_TICKS_PER_HARDNESS = 6.0F;

    /** The least ticks any block takes. */
    public static final int DRILL_MIN_TICKS = 4;

    public static final int DRILL_BUFFER = 40000;
    public static final int DRILL_MAX_INPUT = 400;

    /** The drill rig's optional coolant tank, in mB. */
    public static final int DRILL_COOLANT_TANK = 4000;

    /** How many times as fast a drill rig digs with coolant in its tank, for the same power a tick. */
    public static final int DRILL_COOLED_SPEED = 2;

    /** A cooled drill rig boils off 1 mB every this many ticks of work: 10 mB a second. */
    public static final int DRILL_COOLANT_TICKS_PER_MB = 2;

    // --- Tier 2 machines ---

    /**
     * The least room pressure a tier 2 machine works in, as a fraction of full. Below breathable, so
     * a room that is a little thin still works, but well above an unfed sealed room.
     */
    public static final double TIER2_MIN_PRESSURE = 0.5;

    /** A tier 2 machine's coolant tank, in mB. */
    public static final int TIER2_COOLANT_TANK = 4000;

    /**
     * Working ticks per mB of coolant boiled off: 5 mB a second while working, so a full tank lasts
     * 40 minutes of work and a bucket about 3.
     */
    public static final int TIER2_COOLANT_TICKS_PER_MB = 4;

    /** Progress the precision assembler makes per working tick: three times a fabricator. */
    public static final int ASSEMBLER_SPEED = 3;

    /**
     * What the precision assembler draws while working, per tick: twice a fabricator's for three
     * times the speed, so a craft costs two thirds of the power.
     */
    public static final int ASSEMBLER_COST_PER_TICK = 30;

    public static final int ASSEMBLER_BUFFER = 20000;
    public static final int ASSEMBLER_MAX_INPUT = 300;

    /** Ticks the reclamation mill takes to grind one item: four times a recycler's pace. */
    public static final int RECLAMATION_MILL_TICKS_PER_ITEM = 2;

    /** What the reclamation mill draws while grinding, per tick: 20 FE an item against a recycler's 32. */
    public static final int RECLAMATION_MILL_COST_PER_TICK = 10;

    /**
     * How much of the metal the reclamation mill gets out, as a percentage of what a recycler gets:
     * a raw iron from 85 regolith instead of 128.
     */
    /** Crafts of one queue line the precision assembler works on at once, each at its full power cost. */
    public static final int ASSEMBLER_PARALLEL = 2;
    public static final int RECLAMATION_MILL_YIELD_PERCENT = 150;
    /** The mill's yield while it has water in its tank (owner's call, issues.md): water is optional. */
    public static final int RECLAMATION_MILL_WATER_YIELD_PERCENT = 200;
    /**
     * Ticks in one of the mill's grinding cycles. It grinds a batch at the end of each, at the same rate
     * as one item per {@link #RECLAMATION_MILL_TICKS_PER_ITEM} ticks, so its progress bar can be followed.
     */
    public static final int RECLAMATION_MILL_CYCLE_TICKS = 40;
    /** Results a mill buffer may hold with nowhere to put them before the mill stops grinding. */
    public static final int RECLAMATION_MILL_BACKLOG = 4;

    public static final int RECLAMATION_MILL_BUFFER = 10000;
    public static final int RECLAMATION_MILL_MAX_INPUT = 200;

    /**
     * A basic solar panel's output at full sun, per tick. Cheap to make and weak on its own: a couple
     * of them beside the RTG are what lets the oxygen generator and the fabricator run together in
     * daylight. Output scales down as the sun sets and is nothing at night or under a roof (M4 adds
     * dust storms on top).
     */
    public static final int SOLAR_PEAK_PER_TICK = 8;

    /** A solar panel's own buffer — enough to smooth a cloud, not to carry the night. */
    public static final int SOLAR_BUFFER = 100;

    /** The multi-junction (tier 2) solar panel's clear-midday output: three times a basic panel. */
    public static final int ADVANCED_SOLAR_PEAK_PER_TICK = 24;

    /** How fast dust settles on a multi-junction panel, against a basic one: its dust shield turns most away. */
    public static final float ADVANCED_SOLAR_DUST_RATE = 0.35F;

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

    /** A panel under a glass roof makes this share of what it would under open sky. */
    public static final float SOLAR_GLASS_FACTOR = 0.85F;

    /** How much faster dust settles on a panel standing straight on regolith, out in the open. */
    public static final int SOLAR_DUST_GROUND_MULTIPLIER = 2;

    /** The deepest dust gets. Cleaning a panel (use it with an empty hand) takes it back to 0. */
    public static final int SOLAR_DUST_MAX = 3;

    // --- Cables, batteries, lights ---

    /** The most cable blocks one network follows. Past this, the rest of the run is ignored. */
    public static final int CABLE_MAX_NETWORK = 4096;

    /**
     * The most power a network of iron cable carries in a tick, in FE: forty solar panels' peak, far
     * more than an early base draws. A network carries as much as its weakest cable.
     */
    public static final int CABLE_THROUGHPUT = 400;

    /** The most power a network of copper cable carries in a tick, in FE: ten times iron. */
    public static final int COPPER_CABLE_THROUGHPUT = 4000;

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

    /**
     * A glow stick held in a hand lights half as far as one set down: enough to see your feet by, not
     * to light a cave. A flashlight is the thing for that.
     */
    public static final int HELD_GLOW_STICK_LIGHT = 6;

    /**
     * How long one capacitor cell runs a flashlight or a flashlight helmet, in ticks of light: 12000 is
     * ten minutes, about one night. A new light comes with a full cell.
     */
    public static final int FLASHLIGHT_CHARGE = 12000;

    /**
     * A flashlight's beam, as lights set along the line it points down: each pair is a distance from
     * the holder's eyes in blocks and the brightness there. Block light falls off by one per block from
     * each, so this lights a band about five wide that fades out around ten blocks out.
     */
    public static final int[][] FLASHLIGHT_BEAM = {{2, 8}, {5, 7}, {8, 5}};

    /** Extra wear a block of dense regolith puts on any shovel but a titanium one. */
    public static final int DENSE_REGOLITH_EXTRA_WEAR = 2;

    /** An iron knife's life in uses; a titanium one has twice this. */
    public static final int KNIFE_DURABILITY = 250;

    /** The chance one pick at oak leaves with a knife finds an apple, and the wait between picks. */
    public static final float KNIFE_APPLE_CHANCE = 0.08F;
    public static final int KNIFE_PICK_COOLDOWN = 10;

    /** The helmet's beam: twice as far and wider, fading out around twenty blocks. */
    public static final int[][] HELMET_BEAM = {{2, 9}, {6, 10}, {11, 10}, {16, 8}, {19, 5}};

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

    /**
     * How much of the sky's light is taken away at midnight, and in a full dust storm (at any hour).
     * Block light is untouched, so lamps, glow sticks and flashlights light the dark as they should.
     */
    public static final float NIGHT_DARKNESS = 0.85F;
    public static final float STORM_DARKNESS = 0.55F;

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
     * of wear this often. At 60, a whole storm spent outside costs about 100 points a piece — two
     * thirds of the helmet. The suit never breaks outright; it wears down to broken.
     */
    public static final int STORM_SUIT_WEAR_INTERVAL = 60;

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
    /**
     * Between showers, the odds each tick, per player, of a lone meteor coming down near them: one in
     * this, about one every four in-game days.
     */
    public static final int METEOR_STRAY_EVERY = 96000;
    /** Chance that a landed meteor carries 2–3 ore blocks. Worldgen meteors always do. */
    public static final float METEOR_ORE_CHANCE = 0.35F;
    public static final int METEOR_MAX_DISTANCE = 72;

    /**
     * How much faster the calm between showers runs out while anyone is in the meteor fields: showers
     * come three times as often there.
     */
    public static final int METEOR_FIELDS_CALM_SPEED = 3;

    /** How much more often shower meteors come down around a player in the meteor fields. */
    public static final int METEOR_FIELDS_IMPACT_FACTOR = 2;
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

    // --- Habitat air ---

    /**
     * Largest space that can hold air, in blocks. A space that outgrows this counts as outside, which
     * also bounds the cost of finding one. Rooms are saved and only re-searched when something
     * changes, so this can be far larger than it once was.
     */
    public static final int SEAL_MAX_VOLUME = 32000;

    /** Sealed caves' trapped gas: its pressure, between these (each cave its own), in full pressures. */
    public static final double CAVE_GAS_MIN_PRESSURE = 0.6;
    public static final double CAVE_GAS_MAX_PRESSURE = 1.2;
    /** How much of a sealed cave's gas is CO2: old atmosphere, not something to breathe. */
    public static final double CAVE_GAS_CO2_SHARE = 0.95;

    /**
     * O2 pressure (room air minus its CO2, as a fraction of full) at or above which a room is fully
     * breathable: lungs refill and a suit's tank is left alone. Crops and liquid water need it too.
     */
    public static final double BREATHABLE_O2_PRESSURE = 0.70;

    /**
     * O2 pressure at or above which the air is thin but helps: below {@link #BREATHABLE_O2_PRESSURE}
     * and down to this, breathing costs half the normal rate. Below it, it is as good as outside.
     */
    public static final double THIN_O2_PRESSURE = 0.40;

    /**
     * The planet's own air, as the helmet's air analyzer reads it outdoors: a trace of pressure that is
     * nearly all CO2, with no oxygen to speak of. Display only; nothing breathes it.
     */
    public static final double PLANET_AIR_PRESSURE = 0.01;
    public static final double PLANET_AIR_CO2 = 0.95;

    /** In thin air one unit of oxygen is spent every this many ticks: half the normal rate. */
    public static final int THIN_AIR_DRAIN_INTERVAL = 2;

    /**
     * An open vent slams shut when a new opening will take more than this much pressure (a fraction
     * of full) from a space on either side, once the pressure has evened out.
     */
    public static final double VENT_TRIP_DROP = 0.12;

    /** ...or when it will take at least this share of the air a space has left. */
    public static final double VENT_TRIP_SHARE = 0.5;

    /**
     * When a block fills a cell of a room, the room's air is squeezed into what is left, up to this
     * pressure; any more is pushed out. Lets a door close and reopen without losing air, without
     * letting a room filled with blocks reach absurd pressures.
     */
    public static final double MAX_COMPRESSION = 1.10;

    // --- CO2 ---

    /**
     * Air a player turns into CO2 each tick, breathing room air at full rate, in blocks of air. One
     * player alone in a 100-block room with no scrubber reaches the nausea level in about one
     * Minecraft day (20 minutes): 4 blocks in 24,000 ticks.
     */
    public static final double CO2_PER_TICK = 4.0 / 24000.0;

    /** CO2 share at which the air monitors turn to their warning colour. Nothing else happens. */
    public static final double CO2_WARNING = 0.02;

    /** CO2 share at which breathing the air causes nausea, and a complete suit takes over. */
    public static final double CO2_NAUSEA = 0.04;

    /** CO2 share at which breathing the air also slows you and slowly hurts. */
    public static final double CO2_HARMFUL = 0.08;

    /** A suit that took over for CO2 hands back to room air once the CO2 drops below this. */
    public static final double CO2_SUIT_RELEASE = 0.03;

    /** Ticks between hurts from harmful CO2. */
    public static final int CO2_DAMAGE_INTERVAL = 80;
    public static final float CO2_DAMAGE = 1.0F;

    /**
     * Share of a room's CO2 one scrubber removes each tick. With one player in a 100-block room the
     * CO2 settles near 0.3%.
     */
    public static final double SCRUBBER_SHARE_PER_TICK = 1.0 / 1800.0;

    /** Most CO2 one scrubber removes in a tick, in blocks of air: enough for eight players. */
    public static final double SCRUBBER_MAX_PER_TICK = 8.0 * CO2_PER_TICK;

    /**
     * The scrubber's power, drawn only while it is taking CO2 out (owner's call, issues.md). Small, so
     * the wreck's RTG still runs the oxygen generator and the scrubber together.
     */
    public static final int SCRUBBER_COST_PER_TICK = 2;
    public static final int SCRUBBER_BUFFER = 4000;
    public static final int SCRUBBER_MAX_INPUT = 20;

    /**
     * CO2 one filter can take before it breaks, in blocks of air: about five Minecraft days for one
     * player.
     */
    public static final double FILTER_CAPACITY = 20.0;

    /** Durability points on a filter; each is {@link #FILTER_CAPACITY} / this much CO2. */
    public static final int FILTER_DURABILITY = 1000;

    // --- Decompression ---

    /**
     * How fast a room loses air through a hole: each tick it loses this times the hole's size (faces
     * open to the outside) over the square root of its volume, as a share of its air. A 50-block room
     * with a one-block hole is nearly empty in about 4 seconds; a 2000-block room takes about 22.
     */
    public static final double LEAK_RATE = 0.4;

    /** The most of its air a leaking room can lose in one tick, however big the hole. */
    public static final double LEAK_MAX_SHARE = 0.25;

    /** A leaking room this empty is gone: its cells are outside now. */
    public static final double LEAK_EMPTY_PRESSURE = 0.005;

    /** Ticks between looks at whether a leaking room's hole has been patched or has grown. */
    public static final int LEAK_RECHECK_INTERVAL = 10;

    /**
     * How hard the rush of air pulls a player toward the hole at full pressure, in blocks per tick
     * added to their speed each tick, one block from the hole. It falls off with the square root of
     * distance: five blocks away on the ground it drags a standing player about a block and a half a
     * second, which they can walk against; beside the hole it carries them through.
     */
    public static final double DECOMPRESSION_PULL = 0.14;

    /**
     * The most air one supply vent lets into its room in a tick, in blocks of air: two generators'
     * worth. Several vents into one room add up.
     */
    public static final double SUPPLY_VENT_MAX_PER_TICK = 0.4;

    /**
     * Air one storage tank holds, in blocks of air: about five small rooms' worth. One generator with
     * nothing else to do fills an empty tank in 100 s.
     */
    public static final double STORAGE_TANK_CAPACITY = 400.0;

    /**
     * The most air a storage tank lets out in a tick, in blocks of air: five generators' worth, so a
     * 75-block room fills from empty in under 4 s. Free. Through a supply vent the vent's limit applies.
     */
    public static final double STORAGE_TANK_RELEASE_PER_TICK = 1.0;

    /** The most air a storage tank pumps out of the rooms it touches in a tick, in blocks of air. */
    public static final double STORAGE_TANK_PUMP_PER_TICK = 0.5;

    /** Power a storage tank uses each tick it pumps, in FE. */
    public static final int STORAGE_TANK_PUMP_COST_PER_TICK = 20;

    /** A storage tank's power buffer, in FE. */
    public static final int STORAGE_TANK_BUFFER = 2000;

    /** The most power a storage tank takes in a tick, in FE. */
    public static final int STORAGE_TANK_MAX_INPUT = 100;

    /**
     * Gas a hydrogen or methane tank holds, in blocks at full pressure: a quarter of an air tank. A
     * placeholder until the electrolyzer and the Sabatier reactor set how much of these a base needs.
     */
    public static final double GAS_TANK_CAPACITY = 100.0;

    /** The most gas a duct run moves between tanks in a tick, for every gas alike. */
    public static final double GAS_FLOW_PER_TICK = 1.0;

    // --- Rocket fuel: propellant tanks, the fuel loader, a launch's cost ---

    /**
     * Oxygen a methane rocket burns for each block of methane: CH4 + 2 O2 -> CO2 + 2 H2O. Gases here are
     * counted by volume, so this is the real mixture. The fuel loader always moves the two in this ratio.
     */
    public static final double PROPELLANT_OXYGEN_PER_METHANE = 2.0;

    /**
     * Methane one launch from the Red Planet's surface burns, in blocks. One Sabatier reactor at its full
     * 0.01 a tick makes 240 a day (24,000 ticks), so a launch is 2.5 days of one reactor, and its oxygen
     * ({@link #LAUNCH_OXYGEN}) a day of one electrolyzer, which also feeds that reactor its hydrogen.
     */
    public static final double LAUNCH_METHANE = 600.0;
    /** Oxygen one launch from the Red Planet burns: {@link #LAUNCH_METHANE} in the burn ratio. */
    public static final double LAUNCH_OXYGEN = LAUNCH_METHANE * PROPELLANT_OXYGEN_PER_METHANE;
    /** What a launch from a moon costs, as a share of a launch from the planet: low gravity, no air. */
    public static final double MOON_LAUNCH_SHARE = 0.25;

    /**
     * Methane a tier 1 or 2 rocket's tanks hold: one launch from the planet and one from a moon, so a rocket
     * fuelled at home can get back. Landing on the planet is free (parachutes). The propellant test stand
     * holds this much until the rocket exists.
     */
    public static final double ROCKET_METHANE_CAPACITY = LAUNCH_METHANE * (1.0 + MOON_LAUNCH_SHARE);
    /** Oxygen a tier 1 or 2 rocket's tanks hold, in the burn ratio. */
    public static final double ROCKET_OXYGEN_CAPACITY = ROCKET_METHANE_CAPACITY * PROPELLANT_OXYGEN_PER_METHANE;

    /**
     * Methane one launch of a tier 3 ship from Vermillion uses. Its nuclear engine heats the methane instead of
     * burning it, so it needs no oxygen, but the ship is far heavier: over three tier 1 launches' worth.
     */
    public static final double NUCLEAR_LAUNCH_METHANE = 2000.0;
    /** A tier 3 ship's tank: one launch from Vermillion plus one from a moon, as the smaller rockets hold. */
    public static final double SHIP_METHANE_CAPACITY = NUCLEAR_LAUNCH_METHANE * (1.0 + MOON_LAUNCH_SHARE);

    /** Ticks from a launch request to ignition: 10 seconds, as the design says. */
    public static final int ROCKET_COUNTDOWN_TICKS = 200;
    /** How far above the world's build height a climbing rocket goes before it counts as in orbit. */
    public static final int ROCKET_ORBIT_ABOVE_BUILD = 64;
    /** How far above the far world's build height an arriving rocket appears, in blocks. */
    public static final int ROCKET_ARRIVAL_ABOVE_BUILD = 16;
    /** The same over the Overworld: higher, so the ship has air to burn through. */
    public static final int REENTRY_ARRIVAL_ABOVE_BUILD = 96;
    /** A ship coming down over the Overworld glows in full above this height, in blocks (y). */
    public static final double REENTRY_FULL_Y = 260.0;
    /** Below this height the glow is gone and the parachutes are out. */
    public static final double REENTRY_END_Y = 180.0;
    /** A climbing rocket's speed grows by this each tick, blocks a tick, up to {@link #ROCKET_CLIMB_MAX_SPEED}. */
    public static final double ROCKET_CLIMB_ACCELERATION = 0.012;
    public static final double ROCKET_CLIMB_MAX_SPEED = 1.6;
    /** A rocket coming down under its parachutes: fast high up, slowing to this over the last blocks. */
    public static final double ROCKET_LANDING_MAX_SPEED = 0.9;
    public static final double ROCKET_LANDING_MIN_SPEED = 0.12;

    /** Methane a methane propellant tank holds, in blocks: a full rocket's worth with a little over. */
    public static final double METHANE_PROPELLANT_TANK_CAPACITY = 800.0;
    /** Oxygen an oxygen propellant tank holds: twice the methane tank, so one of each fills a rocket. */
    public static final double OXYGEN_PROPELLANT_TANK_CAPACITY = METHANE_PROPELLANT_TANK_CAPACITY * PROPELLANT_OXYGEN_PER_METHANE;

    /**
     * Methane the fuel loader moves in a tick, in blocks; oxygen goes in alongside at the burn ratio. An
     * empty tier 1 rocket fills in 1,500 ticks (75 s) from full tanks.
     */
    public static final double FUEL_LOADER_METHANE_PER_TICK = 0.5;

    /** One block of Red Planet gas, in Mekanism's millibuckets of chemical. */
    public static final int MEKANISM_MB_PER_BLOCK = 1000;

    // --- Water: pipes, the ice melter, the electrolyzer, the algae bioreactor ---

    /** Fluid a whole pipe run holds in passing, in mB: one bucket, however long the run. */
    public static final int FLUID_PIPE_BUFFER = 1000;

    /** Water an ice melter holds, in mB. */
    public static final int ICE_MELTER_TANK = 8000;
    /** Water an ice melter makes in a tick while it has ice, in mB. */
    public static final int ICE_MELTER_RATE = 10;

    /** Water in a block of Vanguard's hydrated clay, in mB: a quarter of a block of permafrost. */
    public static final int HYDRATED_CLAY_WATER = 250;

    // --- Vanguard (R5) ---

    /**
     * CO2 a block of dry ice gives a sealed room on each of its random ticks (about once a minute), in blocks.
     * Four of them and it is gone: 16 a block, enough for 16 methane in a Sabatier reactor.
     */
    public static final double DRY_ICE_CO2_PER_STEP = 4.0;
    /** Dry ice stops turning to gas once its room is this full (1.0 is a full room). */
    public static final double DRY_ICE_ROOM_PRESSURE = 1.0;

    /**
     * Vermillion's size in Vanguard's sky, as the half-width of its disc at the sky's distance of 100: about 24
     * degrees across each way. The sun's path crosses it once a day, a little before noon.
     */
    public static final float VERMILLION_DISC_HALF = 45.0F;
    /** Where Vermillion hangs on the sun's path, in degrees from noon (negative: the morning side). */
    public static final float VERMILLION_SKY_ANGLE = -25.0F;

    /** Vermillion's half-width in Sentinel's sky, much further off than Vanguard's view of it. */
    public static final float VERMILLION_DISC_HALF_SENTINEL = 15.0F;
    /** How far off the sun's path it hangs there, in degrees: far enough that the sun never goes behind it. */
    public static final float VERMILLION_SKY_TILT_SENTINEL = 35.0F;
    /** Power an ice melter uses in a tick while melting, in FE. */
    public static final int ICE_MELTER_COST_PER_TICK = 20;

    /** Water an electrolyzer holds, in mB. */
    public static final int ELECTROLYZER_TANK = 4000;
    /** Water an electrolyzer splits in a tick, in mB. */
    public static final int ELECTROLYZER_RATE = 5;
    /** Power an electrolyzer uses in a tick while splitting, in FE. */
    public static final int ELECTROLYZER_COST_PER_TICK = 30;
    /** Oxygen one bucket of water makes, in blocks at full pressure. Hydrogen is twice this. */
    public static final double ELECTROLYZER_O2_PER_BUCKET = 10.0;
    /** Oxygen an electrolyzer holds before it must stop, in blocks. Hydrogen is twice this. */
    public static final double ELECTROLYZER_O2_BUFFER = 50.0;
    /** "Dump excess" vents what goes over this share of a gas tank, so the electrolyzer never stops. */
    public static final double ELECTROLYZER_DUMP_EXCESS_AT = 0.9;

    /**
     * The Sabatier reactor (CO2 + 4 H2 -> CH4 + 2 H2O). At most this much CO2 a tick, in blocks, which
     * needs four times as much hydrogen: 40% of one electrolyzer's output.
     */
    public static final double SABATIER_CO2_PER_TICK = 0.01;
    /** Power it uses while reacting, in FE a tick. */
    public static final int SABATIER_COST_PER_TICK = 10;
    /** Hydrogen and methane it holds, in blocks. */
    public static final double SABATIER_HYDROGEN_BUFFER = 40.0;
    public static final double SABATIER_METHANE_BUFFER = 20.0;
    /** Water it holds, in mB. */
    public static final int SABATIER_TANK = 4000;
    /**
     * Water it makes from each block of CO2, in mB: two waters for the four the electrolyzer split to
     * make its hydrogen, so half that water comes back (the electrolyzer makes 20 hydrogen a bucket).
     */
    public static final double SABATIER_WATER_PER_CO2 = 4.0 * (1000.0 / (2.0 * ELECTROLYZER_O2_PER_BUCKET)) / 2.0;
    /** CO2 it draws from the planet's thin air with its front open to the sky, in blocks a tick. */
    public static final double SABATIER_INTAKE_CO2_PER_TICK = SABATIER_CO2_PER_TICK;

    /**
     * The methane generator. Each block of methane gives this much power: a methane costs about 2,200 FE
     * to make (four hydrogen at 300 FE each from the electrolyzer, and 1,000 in the reactor), so burning
     * it gives back about two thirds. Methane is a fuel to store, not free power.
     */
    public static final int METHANE_FE_PER_BLOCK = 1500;
    public static final int METHANE_GENERATOR_OUTPUT_PER_TICK = 40;
    public static final int METHANE_GENERATOR_BUFFER = 20000;
    public static final int METHANE_GENERATOR_PUSH_PER_TICK = 200;
    /** Methane it holds, in blocks. */
    public static final double METHANE_GENERATOR_TANK = 10.0;
    /**
     * Methane one algae digests into in a methane generator, in blocks: 0.2, so 300 FE. A bioreactor
     * at full light grows one a minute, so algae alone keeps a generator at a trickle, not running.
     */
    public static final double ALGAE_METHANE = 0.2;

    /** Water an algae bioreactor holds, in mB. */
    public static final int BIOREACTOR_TANK = 2000;
    /** Water an algae bioreactor uses in a tick while growing, in mB. */
    public static final int BIOREACTOR_WATER_PER_TICK = 1;
    /** Power each step of its grow lights uses in a tick, in FE; each step cleans one more person's CO2. */
    public static final int BIOREACTOR_LIGHT_COST_PER_TICK = 10;
    /** The most people's breath one bioreactor cleans: daylight is one, grow lights add the rest. */
    public static final int BIOREACTOR_MAX_PEOPLE = 3;
    /** CO2 it turns back into usable air in a tick for each person's worth of light, in blocks. */
    public static final double BIOREACTOR_CO2_PER_PERSON = CO2_PER_TICK;
    /** Ticks of growing for one algae at full light: a minute. At one person's worth, three minutes. */
    public static final int BIOREACTOR_ALGAE_TICKS = 1200;

    /** O2 pressure below which a storage tank set to emergency release lets its air out by itself. */
    public static final double STORAGE_TANK_EMERGENCY_PRESSURE = 0.70;

    /** How long an airlock controller takes to pump its airlock down or fill it: three seconds. */
    public static final int AIRLOCK_CYCLE_TICKS = 60;

    /**
     * How long an airlock controller waits after shutting its open linked doors before it starts
     * cycling, so the doors are closed and the rooms have split before any air moves: half a second.
     */
    public static final int AIRLOCK_CLOSE_TICKS = 10;

    /** The biggest room an airlock controller will cycle, so it can never empty a whole habitat. */
    public static final int AIRLOCK_MAX_VOLUME = 256;

    /**
     * The most the air pressure on a pressure door's two sides may differ, in full pressures, for it to
     * open: 10%. Twice the airlock controller's "matched", so a door it would open always opens.
     */
    public static final double PRESSURE_DOOR_MAX_DIFFERENCE = 0.10;

    /**
     * A door or vent opened between rooms whose pressures differ by at least this much hisses and
     * pushes whoever is beside it toward the emptier side.
     */
    public static final double EQUALISE_MIN_DIFFERENCE = 0.15;

    /** How hard that push is at a full difference of pressure, in blocks per tick. */
    public static final double EQUALISE_PUSH = 0.6;

    /** Ticks between rounds of standing water boiling off around a room low on air. */
    public static final int BOIL_INTERVAL = 20;

    /** Ticks between re-checks of one saved room against the world, a safety net for missed changes. */
    public static final int AIR_VALIDATE_INTERVAL = 100;

    /** How long the answer for a space nobody tracks (outdoors, an empty cave) is reused, in ticks. */
    public static final int AIR_UNTRACKED_CACHE_TICKS = 40;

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

    /**
     * Vanguard's gravity, as a share of the Overworld's: much lower than Vermillion's, so a jump clears a
     * few blocks. Not the real moon's (which is a thousandth), which would make walking impossible. Fall
     * damage on Vanguard scales by the same share.
     */
    public static final double VANGUARD_GRAVITY_FACTOR = 0.2;

    /**
     * Sentinel's gravity, as a share of the Overworld's: half of Vanguard's, so a hard jump goes a long way up and
     * takes seconds to come down. Vanilla's air drag still applies, so nobody can float away.
     */
    public static final double SENTINEL_GRAVITY_FACTOR = 0.1;
    /** How much of their speed a walker keeps on Sentinel's deep dust. */
    public static final float SENTINEL_DUST_SPEED = 0.7F;

    /** Fall damage multiplier — you land at a lower speed, so you take less of it. */
    public static final double FALL_DAMAGE_FACTOR = 0.379;

    /** Extra blocks of free fall, on top of the vanilla 3. */
    public static final double EXTRA_SAFE_FALL_DISTANCE = 6.0;

    // --- Rover ---

    /** The rover's battery pack, in FE. With {@link #ROVER_COST_PER_BLOCK}, about 4,000 blocks. */
    public static final int ROVER_BATTERY = 120000;

    /** Power spent for each block the rover moves, counted along the ground. */
    public static final double ROVER_COST_PER_BLOCK = 30.0;

    /** The headlights' draw while switched on, in FE per tick: the same as a lamp. */
    public static final int ROVER_LIGHT_COST_PER_TICK = 2;

    /** The rover's air tank, in suit-tank units: four full suit tanks. */
    public static final int ROVER_AIR_CAPACITY = 4 * SUIT_TANK_CAPACITY;

    /**
     * While seated, how much the rover puts back into the suit tank each tick on top of the breathing
     * it pays for. 4 refills an empty tank in a minute.
     */
    public static final int ROVER_SUIT_REFILL_PER_TICK = 4;

    /** Top speed as a movement-speed attribute: 2.5 times a player's walking 0.1. */
    public static final double ROVER_SPEED = 0.25;

    /** Reverse is slower than forward, as a share of top speed. */
    public static final float ROVER_REVERSE_SHARE = 0.4F;

    /** How fast the throttle opens, and how fast it closes when the key is let go, per tick. */
    public static final float ROVER_ACCELERATION = 0.04F;
    public static final float ROVER_BRAKING = 0.1F;

    /** Degrees the rover turns per tick at full steering lock. */
    public static final float ROVER_TURN_PER_TICK = 4.0F;

    /** Speed share on loose ground (loose and dense regolith). */
    public static final float ROVER_LOOSE_GROUND_SHARE = 0.7F;

    /** The rover's health. Hull plating repairs {@link #ROVER_PLATING_REPAIR} of it. */
    public static final float ROVER_MAX_HEALTH = 40.0F;
    public static final float ROVER_PLATING_REPAIR = 10.0F;

    /** A battery cell used on the rover adds this much charge: about 300 blocks, enough to limp home. */
    public static final int ROVER_CELL_CHARGE = 9000;

    /** Hitting a wall above this speed, in blocks per tick, damages the rover. */
    public static final double ROVER_CRASH_SPEED = 0.3;

    /** Damage per block per tick of speed over {@link #ROVER_CRASH_SPEED}. */
    public static final float ROVER_CRASH_DAMAGE = 40.0F;

    /** Charging pad: its buffer, how fast cables can fill it, and how fast it charges a rover. */
    public static final int CHARGING_PAD_BUFFER = 4000;
    public static final int CHARGING_PAD_MAX_INPUT = 200;
    public static final int ROVER_CHARGE_PER_TICK = 100;

    /** The hangar's own store, and the most it takes in a tick by cable. */
    public static final int HANGAR_BUFFER = 100_000;
    public static final int HANGAR_MAX_INPUT = 400;
    /** Building a rover: 20 seconds at 150 FE a tick, 60,000 FE in all. */
    public static final int HANGAR_BUILD_TICKS = 400;
    public static final int HANGAR_BUILD_PER_TICK = 150;

    /** How much air the pad draws from the base's storage tanks per tick, in blocks of air. */
    public static final double CHARGING_PAD_AIR_PER_TICK = 1.0;

    /**
     * Suit-tank units in one block of air at full pressure. From the oxygen generator, which makes
     * either 0.2 blocks of room air or 4 units of tank air per tick for the same power.
     */
    public static final int TANK_UNITS_PER_AIR = 20;

    // ---------------------------------------------------------------- Prefab buildings

    /** The largest blueprint, in blocks along each side. */
    public static final int PREFAB_MAX_SIZE = 48;

    // --- Astrogation Mainframe (R3) ---

    /** How fast the mainframe's power-in average follows the real figure, each tick (for its time left). */
    public static final double MAINFRAME_INPUT_SMOOTHING = 0.05;
    /** How often, in ticks, a working mainframe checks its frame is still whole. */
    public static final int MAINFRAME_RECHECK_TICKS = 40;

    /** Blocks a building kit places per tick. */
    public static final int PREFAB_BLOCKS_PER_TICK = 1;

    /** Blocks already in place that a kit may step past in one tick without placing anything. */
    public static final int PREFAB_SKIPS_PER_TICK = 256;

    /** How often a waiting kit recounts what it still needs, in ticks. */
    public static final int PREFAB_RECOUNT_INTERVAL = 20;

    /** How far the rover drops straight onto lower ground when it drives off a ledge, in blocks. */
    public static final double ROVER_SNAP_DOWN = 3.0;

    // --- Pressurised rover ---

    /** Its battery: twice the open rover's. With {@link #PRESSURISED_ROVER_COST_PER_BLOCK}, about 5,300 blocks. */
    public static final int PRESSURISED_ROVER_BATTERY = 240000;

    /** Power per block: heavier than the open rover, and it keeps a cabin pressurised. */
    public static final double PRESSURISED_ROVER_COST_PER_BLOCK = 45.0;

    /** Its air, in suit-tank units: twelve full suit tanks, for the cabin and the riders' suits. */
    public static final int PRESSURISED_ROVER_AIR_CAPACITY = 12 * SUIT_TANK_CAPACITY;

    /** Top speed: twice a player's walking 0.1, slower than the open rover. */
    public static final double PRESSURISED_ROVER_SPEED = 0.2;

    public static final float PRESSURISED_ROVER_MAX_HEALTH = 80.0F;

    /** How long a player who died with a rover bunk waits, after respawning beside it, for the rover to load (ticks). */
    public static final int ROVER_BUNK_SEARCH_TICKS = 60;

    // --- Rovers built by hand (RoverAssembly) ---

    /** The most blocks a hand-built rover can have, and its largest size across, along and up. */
    public static final int BUILT_ROVER_MAX_BLOCKS = 405;
    public static final int BUILT_ROVER_MAX_WIDTH = 9;
    public static final int BUILT_ROVER_MAX_LENGTH = 9;
    public static final int BUILT_ROVER_MAX_HEIGHT = 5;

    /** Top speed, with motors enough for its weight: the open rover's. */
    public static final double BUILT_ROVER_TOP_SPEED = 0.25;

    /** The slowest an underpowered rover crawls. */
    public static final double BUILT_ROVER_MIN_SPEED = 0.05;

    /** How many blocks one motor drive moves at top speed. Fewer motors than that and it is slower. */
    public static final double BUILT_ROVER_BLOCKS_PER_MOTOR = 24.0;

    /** Power per block driven: a base, and a little more for every block it carries. A 40-block rover costs 30, as the open rover does. */
    public static final double BUILT_ROVER_BASE_COST_PER_BLOCK = 10.0;
    public static final double BUILT_ROVER_COST_PER_BLOCK_EACH = 0.5;

    /** Health: one per block, within these. */
    public static final float BUILT_ROVER_MIN_HEALTH = 20.0F;
    public static final float BUILT_ROVER_MAX_HEALTH = 120.0F;

    /** The air one storage tank adds to a hand-built rover, in suit-tank units: what the tank holds. */
    public static final int BUILT_ROVER_AIR_PER_TANK = (int) (STORAGE_TANK_CAPACITY * TANK_UNITS_PER_AIR);

    /** An alloy plating block weighs this share of an ordinary block in a hand-built rover. */
    public static final double BUILT_ROVER_ALLOY_WEIGHT = 0.5;

    // --- Rover upgrades: roof solar panel, fuel cell, alloy chassis ---

    /**
     * The rover's roof panel at clear midday, per tick: half a basic panel, since it is small and lies
     * flat. About a quarter of the open rover's battery in a planet day, a trickle, not a recharge.
     */
    public static final int ROVER_SOLAR_PEAK_PER_TICK = 4;

    /**
     * The fuel cell's tank, in blocks of gas. Methane is the long-range fuel: a full tank is
     * 40 x 1,800 = 72,000 FE, over half the open rover's battery again. Hydrogen is light and goes a
     * quarter as far, the same 40 blocks giving 12,000 FE.
     */
    public static final double ROVER_FUEL_CAPACITY = 40.0;
    /** Power the fuel cell makes from a block of methane: more than the methane generator's 1,500. */
    public static final int ROVER_FUEL_FE_PER_METHANE = 1800;
    /** Power the fuel cell makes from a block of hydrogen: less than the 300 FE it cost to split. */
    public static final int ROVER_FUEL_FE_PER_HYDROGEN = 300;
    /** The most the fuel cell puts into the battery in a tick: a little over what driving flat out uses. */
    public static final int ROVER_FUEL_CELL_PER_TICK = 12;
    /** Gas a charging pad puts in a rover's fuel tank in a tick, in blocks. */
    public static final double CHARGING_PAD_FUEL_PER_TICK = 0.5;

    /** A rover on an alloy chassis is this much faster, and costs this share of the power per block. */
    public static final double ROVER_ALLOY_SPEED = 1.3;
    public static final double ROVER_ALLOY_COST = 0.8;

    /** Repairing a wrecked rover in the hangar: this many hull plating and motors, and half a build's time. */
    public static final int ROVER_REPAIR_PLATING = 8;
    public static final int ROVER_REPAIR_MOTORS = 2;

    // --- Trailer ---

    /** The trailer's cargo: three rows, a chest's worth. */
    public static final int TRAILER_SLOTS = 27;
    /** From the rover's back to the trailer's middle, in blocks, along the tow bar. */
    public static final double TRAILER_TOW_BAR = 2.2;
    /** Extra power per block the rover pays while towing. */
    public static final double TRAILER_COST_PER_BLOCK = 6.0;
    /** How far from a rover's back a trailer can be hitched, in blocks. */
    public static final double TRAILER_HITCH_REACH = 3.5;
    /** If the trailer is caught this far behind where it should be, the hitch lets go. */
    public static final double TRAILER_BREAK_DISTANCE = 4.0;
    public static final float TRAILER_MAX_HEALTH = 30.0F;

    // --- The hangar's bay, and hangar doors ---

    /** The smallest bay, and the biggest it grows to into a bigger room: across, along and up. */
    public static final int HANGAR_MIN_WIDTH = 5;
    public static final int HANGAR_MIN_DEPTH = 8;
    public static final int HANGAR_MIN_HEIGHT = 3;
    public static final int HANGAR_MAX_WIDTH = 11;
    public static final int HANGAR_MAX_DEPTH = 16;
    public static final int HANGAR_MAX_HEIGHT = 6;
    /** A driven rover this close to a hangar's doors, inside or out, opens them. */
    public static final double HANGAR_DOOR_OPEN_REACH = 8.0;
    /** Open doors close this long after the last rover has gone, in ticks. */
    public static final int HANGAR_DOOR_CLOSE_DELAY = 60;
    /** The most hangar door blocks one door opens together. */
    public static final int HANGAR_DOOR_MAX_BLOCKS = 128;
    /** How far, in blocks, a display screen's linked blocks may be from its master panel. */
    public static final double DISPLAY_LINK_RANGE = 32.0;
    /** The most blocks one display screen links to. */
    public static final int DISPLAY_MAX_LINKS = 16;
    /** The most lines one display screen shows. */
    public static final int DISPLAY_MAX_LINES = 16;
    /** The longest title or line label. */
    public static final int DISPLAY_MAX_TEXT = 32;
    /** The most panels a display screen is, across and down. */
    public static final int DISPLAY_MAX_SIZE = 12;
    /** Ticks between a display reading its linked blocks. */
    public static final int DISPLAY_INTERVAL = 20;
    /** A display line's graph: how many samples it keeps, and how many readings ({@link #DISPLAY_INTERVAL}) apart. */
    public static final int DISPLAY_GRAPH_SAMPLES = 60;
    public static final int DISPLAY_GRAPH_EVERY = 5;
    /** A hangar remote's reach, in blocks, to the hangar controller it is linked to. */
    public static final double HANGAR_REMOTE_RANGE = 128.0;
    /** Ticks to pump a hangar bay down, or fill it, whatever its size (with enough tanks). */
    public static final int HANGAR_CYCLE_TICKS = 160;
    /** Ticks after the remote shuts the door before the bay starts filling: for the room to form. */
    public static final int HANGAR_SHUT_TICKS = 10;
    /** At or below this pressure the bay counts as empty: its door opens without pumping. */
    public static final double HANGAR_EMPTY_PRESSURE = 0.05;

    // --- Weather station (WeatherStationBlock) ---

    /** How long before a dust storm or meteor shower the station raises its warning, in ticks: 3 minutes. */
    public static final int WEATHER_STATION_LEAD = 3600;

    /** Power it draws while reading the sky, per tick. */
    public static final int WEATHER_STATION_COST_PER_TICK = 1;
    public static final int WEATHER_STATION_BUFFER = 400;
    public static final int WEATHER_STATION_MAX_INPUT = 20;

    /** How far its warnings are heard, in blocks. */
    public static final int WEATHER_STATION_RANGE = 64;

    // --- Panel sweeper (PanelSweeperBlock) ---

    /** How far a sweeper's arm reaches: this many blocks out each way, and down and up. */
    public static final int SWEEPER_REACH = 4;
    public static final int SWEEPER_REACH_DOWN = 1;
    public static final int SWEEPER_REACH_UP = 2;

    /**
     * How often it checks whether it is time to sweep (each morning, or a storm just ended with a weather
     * station in range), and, while a sweep is under way, how often it carries on with it. In ticks.
     */
    public static final int SWEEPER_INTERVAL = 20;

    /** Power to sweep one panel. */
    public static final int SWEEPER_COST_PER_PANEL = 200;
    public static final int SWEEPER_BUFFER = 4000;
    public static final int SWEEPER_MAX_INPUT = 50;

    // --- Ore scanner (OreScannerItem) ---

    /** How far it looks, in blocks, in every direction. */
    public static final int ORE_SCANNER_RANGE = 24;

    /** Ticks between scans. */
    public static final int ORE_SCANNER_COOLDOWN = 40;

    /** Scans one capacitor cell gives it. */
    public static final int ORE_SCANNER_SCANS_PER_CELL = 25;

    // --- Plants cleaning the air (PlantAir) ---

    /** How often each room counts its plants and they clean its air, in ticks. */
    public static final int PLANT_AIR_INTERVAL = 200;

    /**
     * The CO2 one lit plant turns back into air per tick: a 32nd of what one person breathes out, so a
     * dome needs 32 growing plants for each person living in the base.
     */
    public static final double PLANT_CO2_PER_TICK = CO2_PER_TICK / 32.0;

    /** The least light (sky or lamp) a plant needs to clean the air. Crops need the same to grow. */
    public static final int PLANT_AIR_MIN_LIGHT = 9;

    // --- Suit upgrades, second set ---

    /** The jump jet's upward kick, in blocks per tick: about three blocks higher in planet gravity. */
    public static final double SUIT_JUMP_JET_BOOST = 0.55;

    /** Suit tank air the jump jet burns per use: three seconds of breathing. */
    public static final int SUIT_JUMP_JET_AIR = 60;

    /** How far the magnetic pickup pulls loose items from, in blocks. */
    public static final double SUIT_MAGNET_RANGE = 6.0;

    /** How fast it pulls them, in blocks per tick. */
    public static final double SUIT_MAGNET_PULL = 0.35;
    /** A helmet's auto-feeder feeds the wearer once their hunger is at or below this (20 is full). */
    public static final int AUTO_FEEDER_BELOW = 14;

    /** A bottle filler's oxygen store, in tank units: enough to fill all six of its tanks from empty. */
    public static final int BOTTLE_FILLER_CAPACITY = 6 * SUIT_TANK_CAPACITY;

    /**
     * The most a bottle filler draws into its store a tick, in tank units: a storage tank or generator
     * refills an empty tank in about six seconds.
     */
    public static final int BOTTLE_FILLER_DRAW_PER_TICK = 40;

    /**
     * The most room air a bottle filler takes a tick, in blocks of air: as slow as a generator makes it,
     * so a room with a generator keeps up.
     */
    public static final double BOTTLE_FILLER_ROOM_AIR_PER_TICK = 0.2;

    /** A bottle filler leaves the room it faces at least this full (pressure), so it never makes it unsafe. */
    public static final double BOTTLE_FILLER_ROOM_FLOOR = 0.85;

    /** FE a tick a signal beacon's transmitter draws while it has a mast. */
    public static final int SIGNAL_BEACON_DRAW = 3;

    /**
     * FE a tick a signal beacon's solar cells make in a clear midday sun, falling with the sun as a
     * panel's does: enough to run it with 5 over in full sun, not enough once the sun is low.
     */
    public static final int SIGNAL_BEACON_SOLAR_PEAK = 8;

    /**
     * A signal beacon's battery: about 6,000 ticks of broadcasting, from when the evening sun stops
     * covering it (around tick 12,000) to about midnight (18,000). A clear day fills it with hours to
     * spare.
     */
    public static final int SIGNAL_BEACON_BUFFER = 18000;

    /** The most a signal beacon takes from a cable a tick. */
    public static final int SIGNAL_BEACON_MAX_INPUT = 50;
}

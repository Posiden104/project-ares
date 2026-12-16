package com.redplanet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * Keys for the worlds this mod adds. The dimensions themselves are datapack JSON under
 * {@code data/redplanet/dimension/} — these keys are only how code refers to them.
 */
public final class RedPlanetDimensions {
    private RedPlanetDimensions() {}

    /**
     * Vermillion, the red planet. Its ID is named after vanilla's own {@code the_nether} / {@code the_end} pattern.
     *
     * <p>It is not Mars and is not trying to be. Mars is the inspiration — the colour, the dust, the
     * thin air, the feeling of being somewhere that does not want you — but the rules here are
     * whatever makes the game good, and are not answerable to planetary science.
     */
    public static final ResourceKey<Level> RED_PLANET =
            ResourceKey.create(Registries.DIMENSION, RedPlanet.id("the_red_planet"));

    /** Vermillion's dimension type. */
    public static final ResourceKey<DimensionType> RED_PLANET_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, RedPlanet.id("the_red_planet"));

    /**
     * Vanguard, Vermillion's inner moon (R5): airless, grey, grooved and cratered, with Vermillion hanging
     * still in its sky. Reached by a tier 1 rocket.
     */
    public static final ResourceKey<Level> VANGUARD =
            ResourceKey.create(Registries.DIMENSION, RedPlanet.id("vanguard"));

    /** Vanguard's dimension type. */
    public static final ResourceKey<DimensionType> VANGUARD_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, RedPlanet.id("vanguard"));

    /**
     * Sentinel, the outer moon (R6): small, pale and smooth under deep dust, with the lowest gravity. Reached
     * by a tier 2 rocket.
     */
    public static final ResourceKey<Level> SENTINEL =
            ResourceKey.create(Registries.DIMENSION, RedPlanet.id("sentinel"));

    /** Sentinel's dimension type. */
    public static final ResourceKey<DimensionType> SENTINEL_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, RedPlanet.id("sentinel"));

    /**
     * Whether this world has no breathable atmosphere, so the oxygen system applies: Vermillion and its
     * moons. Keeping the question in one place means every system agrees on the answer.
     */
    public static boolean isAirless(ResourceKey<Level> level) {
        return RED_PLANET.equals(level) || isMoon(level);
    }

    /** Whether this world has reduced gravity. */
    public static boolean hasLowGravity(ResourceKey<Level> level) {
        return gravityFactor(level) < 1.0;
    }

    /** This world's gravity, as a share of the Overworld's. */
    public static double gravityFactor(ResourceKey<Level> level) {
        if (RED_PLANET.equals(level)) {
            return com.redplanet.Tuning.GRAVITY_FACTOR;
        }
        if (VANGUARD.equals(level)) {
            return com.redplanet.Tuning.VANGUARD_GRAVITY_FACTOR;
        }
        if (SENTINEL.equals(level)) {
            return com.redplanet.Tuning.SENTINEL_GRAVITY_FACTOR;
        }
        return 1.0;
    }

    /** Whether this is one of the mod's moons: no pad needed to launch, no weather, its own sky. */
    public static boolean isMoon(ResourceKey<Level> level) {
        return VANGUARD.equals(level) || SENTINEL.equals(level);
    }
}

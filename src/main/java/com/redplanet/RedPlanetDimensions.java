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
     * Whether this world has no breathable atmosphere, so the oxygen system applies.
     *
     * <p>The Moon joins this list in M5. Keeping the question in one place means every system agrees
     * on the answer.
     */
    public static boolean isAirless(ResourceKey<Level> level) {
        return RED_PLANET.equals(level);
    }

    /** Whether this world has reduced gravity. */
    public static boolean hasLowGravity(ResourceKey<Level> level) {
        return RED_PLANET.equals(level);
    }
}

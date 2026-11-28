package com.redplanet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * Keys for the dimensions this mod adds. The dimensions themselves are datapack JSON under
 * {@code data/redplanet/dimension/} — these keys are only how code refers to them.
 */
public final class RedPlanetDimensions {
    private RedPlanetDimensions() {}

    /** The Mars level. */
    public static final ResourceKey<Level> MARS = ResourceKey.create(Registries.DIMENSION, RedPlanet.id("mars"));

    /** Mars' dimension type. */
    public static final ResourceKey<DimensionType> MARS_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, RedPlanet.id("mars"));

    /**
     * Whether this level is somewhere with no breathable atmosphere, so the oxygen system and the
     * low-gravity modifiers apply.
     *
     * <p>The Moon joins this list in M5. Keeping the question in one place means every system agrees
     * on the answer.
     */
    public static boolean isAirless(ResourceKey<Level> level) {
        return MARS.equals(level);
    }

    /** Whether this level has reduced gravity. */
    public static boolean hasLowGravity(ResourceKey<Level> level) {
        return MARS.equals(level);
    }
}

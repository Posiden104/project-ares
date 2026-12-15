package com.redplanet.environment;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * Vanguard's eclipses. Vanguard always keeps the same face to Vermillion, so the planet hangs still in its
 * sky, on the sun's path a little before noon ({@link Tuning#VERMILLION_SKY_ANGLE}). Once a day the sun goes
 * behind it: the light fades over a few minutes, the sun is gone for close to a minute, and it comes back.
 * Solar panels make nothing in the dark; an RTG doesn't care.
 *
 * <p>Worked out from the time of day alone, so the server (solar output) and every client (the sky, the
 * light) agree without anything sent between them.
 */
public final class Eclipse {
    private Eclipse() {}

    /** The vanilla sun's half-width at the sky's distance of 100. */
    private static final float SUN_HALF = 30.0F;
    private static final float SKY_DISTANCE = 100.0F;

    /** How much of the sun Vermillion covers here and now: 0 none, 1 all of it. Always 0 off Vanguard. */
    public static float shade(Level level, float partialTick) {
        if (!RedPlanetDimensions.VANGUARD.equals(level.dimension())) {
            return 0.0F;
        }
        return shadeAt(level.getTimeOfDay(partialTick));
    }

    /** {@link #shade} for a time of day, as {@code Level.getTimeOfDay} gives it (0 at noon, 0.5 at midnight). */
    public static float shadeAt(float timeOfDay) {
        float sun = timeOfDay * 360.0F;
        float apart = Math.abs(Mth.wrapDegrees(sun - Tuning.VERMILLION_SKY_ANGLE));
        float planet = degrees(Tuning.VERMILLION_DISC_HALF);
        float disc = degrees(SUN_HALF);
        return Mth.clamp((planet + disc - apart) / (2.0F * disc), 0.0F, 1.0F);
    }

    /** The angle a square of this half-width at the sky's distance spans from its middle to its edge. */
    private static float degrees(float half) {
        return (float) Math.toDegrees(Math.atan(half / SKY_DISTANCE));
    }
}

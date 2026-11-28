package com.redplanet.client;

import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;

/**
 * How Mars looks: a rusty sky, no clouds, and a sun that still rises and sets.
 *
 * <p>The sky and fog base colours come from the biome JSON; this class decides how that fog reacts
 * to brightness, which is what stops a tinted sky from washing out grey at noon.
 *
 * <p>A real day/night cycle is deliberate rather than a fixed time: solar output and the night
 * penalties in M4 both need one.
 */
public class MarsSpecialEffects extends DimensionSpecialEffects {

    public MarsSpecialEffects() {
        // Float.NaN cloud level = no cloud layer. Mars has no water clouds, and a vanilla cloud
        // deck over a rusty sky reads as an overworld bug rather than a planet.
        super(Float.NaN, true, DimensionSpecialEffects.SkyType.NORMAL, false, false);
    }

    /**
     * Keeps the fog rust-coloured instead of letting it drift grey. Each channel falls off at a
     * different rate, so the horizon warms toward orange as the light drops rather than just dimming.
     */
    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor.multiply(
                brightness * 0.94F + 0.06F,
                brightness * 0.82F + 0.06F,
                brightness * 0.70F + 0.09F);
    }

    /**
     * No permanent ground fog. Dust storms in M4 are a timed, server-driven event rather than a
     * property of the dimension, so they will not be expressed here.
     */
    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }
}

package com.redplanet.client;

import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * How the Red Planet looks: a rusty sky, no clouds, and a sun that still rises and sets.
 *
 * <p>The sky and fog base colours come from the biome JSON; this class decides how that fog reacts
 * to brightness, which is what stops a tinted sky from washing out grey at noon.
 *
 * <p>A real day/night cycle is deliberate rather than a fixed time: solar output and the night
 * penalties in M4 both need one.
 */
public class RedPlanetSkyEffects extends DimensionSpecialEffects {

    public RedPlanetSkyEffects() {
        // Float.NaN cloud level = no cloud layer. A vanilla cloud deck over a rusty sky reads as an
        // overworld bug rather than another world.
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
     * Darker nights and dust storms. The sky's share of the light is cut back, by up to
     * {@link com.redplanet.Tuning#NIGHT_DARKNESS} at midnight and {@link com.redplanet.Tuning#STORM_DARKNESS}
     * in a full storm, while light from blocks (lamps, glow sticks, a flashlight's beam) is left alone. Out
     * in the open at night you need a light of your own.
     *
     * <p>{@code pixelX} is the block light level of this lightmap cell and {@code pixelY} the sky light
     * level; the cut is weighted toward cells lit by the sky and not by blocks.
     */
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker,
            float skyLight, int pixelX, int pixelY, Vector3f colors) {
        // getSkyDarken runs from 1.0 at noon to 0.2 at midnight.
        float night = Mth.clamp((1.0F - skyDarken) / 0.8F, 0.0F, 1.0F);
        float storm = ClientStormState.intensity(partialTicks);
        float darkness = 1.0F - (1.0F - night * com.redplanet.Tuning.NIGHT_DARKNESS)
                * (1.0F - storm * com.redplanet.Tuning.STORM_DARKNESS);
        if (darkness <= 0.0F) {
            return;
        }
        float fromSky = pixelY / 15.0F;
        float notFromBlocks = 1.0F - pixelX / 15.0F;
        float weight = fromSky * notFromBlocks * notFromBlocks;
        colors.mul(1.0F - darkness * weight);
    }

    /**
     * No permanent ground fog. Dust storms in M4 are a timed, server-driven event rather than a
     * property of the world, so they will not be expressed here.
     */
    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }
}

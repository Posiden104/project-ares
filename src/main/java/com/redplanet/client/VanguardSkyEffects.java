package com.redplanet.client;

import com.redplanet.environment.Eclipse;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * How Vanguard looks: no air, so a black sky at noon, no clouds, no sunrise glow and no haze. Nights are
 * as dark as Vermillion's, and the daily eclipse dims the land with them. The sky itself (Vermillion,
 * Sentinel, the stars by day) is {@link VanguardSky}.
 */
public class VanguardSkyEffects extends DimensionSpecialEffects {
    public VanguardSkyEffects() {
        super(Float.NaN, true, DimensionSpecialEffects.SkyType.NORMAL, false, false);
    }

    /** Fog stays near black: there is no air to light up. */
    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor.scale(brightness * 0.9F + 0.1F);
    }

    /** No sunrise or sunset colours without air. */
    @Override
    public float @Nullable [] getSunriseColor(float timeOfDay, float partialTicks) {
        return null;
    }

    /**
     * The sky's share of the light is cut back at night, as on Vermillion, and in the eclipse, while light from
     * blocks is left alone.
     */
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker,
            float skyLight, int pixelX, int pixelY, Vector3f colors) {
        float night = Mth.clamp((1.0F - skyDarken) / 0.8F, 0.0F, 1.0F);
        float eclipse = Eclipse.shade(level, partialTicks);
        float darkness = 1.0F - (1.0F - night * com.redplanet.Tuning.NIGHT_DARKNESS)
                * (1.0F - eclipse * com.redplanet.Tuning.NIGHT_DARKNESS);
        if (darkness <= 0.0F) {
            return;
        }
        float fromSky = pixelY / 15.0F;
        float notFromBlocks = 1.0F - pixelX / 15.0F;
        float weight = fromSky * notFromBlocks * notFromBlocks;
        colors.mul(1.0F - darkness * weight);
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }
}

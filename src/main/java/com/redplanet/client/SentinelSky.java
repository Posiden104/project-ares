package com.redplanet.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Sentinel's sky: Vermillion, a third of the size it is from Vanguard, hanging still well off the sun's path, so
 * it never hides the sun (Sentinel has no eclipses); and Vanguard, a small dark rock swinging from one side of
 * it to the other, in front and then behind. The look of the land is {@link VanguardSkyEffects}, the same
 * airless black.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class SentinelSky {
    private SentinelSky() {}

    private static final ResourceLocation VANGUARD = RedPlanet.id("textures/environment/vanguard.png");
    private static final double VANGUARD_ORBITS_PER_DAY = 2.2;
    /** How far to each side of Vermillion Vanguard swings, in degrees. */
    private static final float VANGUARD_SWING = 24.0F;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !RedPlanetDimensions.SENTINEL.equals(level.dimension())) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        StarField.render(event, level, partialTick);
        // How much of the faces turned this way the sun lights, as on Vanguard.
        float sun = level.getTimeOfDay(partialTick) * 360.0F;
        float lit = (1.0F - Mth.cos(Mth.wrapDegrees(sun - Tuning.VERMILLION_SKY_ANGLE) * Mth.DEG_TO_RAD)) * 0.5F;
        double orbit = (level.getDayTime() + (double) partialTick) / 24000.0 * VANGUARD_ORBITS_PER_DAY * Math.PI * 2.0;
        float vanguard = Tuning.VERMILLION_SKY_ANGLE + VANGUARD_SWING * (float) Math.sin(orbit);
        boolean behind = Math.cos(orbit) < 0.0;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        if (behind) {
            disc(event, VANGUARD, vanguard, 2.5F, lit);
        }
        disc(event, VanguardSky.VERMILLION, Tuning.VERMILLION_SKY_ANGLE, Tuning.VERMILLION_DISC_HALF_SENTINEL, lit);
        if (!behind) {
            disc(event, VANGUARD, vanguard, 2.5F, lit);
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void disc(RenderLevelStageEvent event, ResourceLocation texture, float angle, float half, float lit) {
        float shade = 0.15F + 0.85F * lit;
        RenderSystem.setShaderColor(shade, shade, shade, 1.0F);
        VanguardSky.draw(event, texture, angle, Tuning.VERMILLION_SKY_TILT_SENTINEL, half);
    }
}

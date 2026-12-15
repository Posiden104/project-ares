package com.redplanet.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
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
 * Vanguard's sky: Vermillion, huge and still, on the sun's path a little before noon, and Sentinel, small and
 * far, drifting across. Vermillion is drawn solid, so when the sun goes behind it the sun is hidden: that is
 * the eclipse {@link com.redplanet.environment.Eclipse} works out. Its lit part waxes and wanes with the sun:
 * full at midnight, a dark disc with a bright rim of air at the eclipse.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class VanguardSky {
    private VanguardSky() {}

    private static final ResourceLocation VERMILLION = RedPlanet.id("textures/environment/vermillion.png");
    private static final ResourceLocation SENTINEL = RedPlanet.id("textures/environment/sentinel.png");
    private static final float DISTANCE = 100.0F;
    private static final double SENTINEL_TURNS_PER_DAY = 0.4;

    private static VertexBuffer quad;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !RedPlanetDimensions.VANGUARD.equals(level.dimension())) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        StarField.render(event, level, partialTick);
        float sun = level.getTimeOfDay(partialTick) * 360.0F;
        // How much of the face turned to Vanguard the sun lights: none when the sun is right behind it.
        float apart = Mth.wrapDegrees(sun - Tuning.VERMILLION_SKY_ANGLE) * Mth.DEG_TO_RAD;
        float lit = (1.0F - Mth.cos(apart)) * 0.5F;

        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        // Sentinel first, added as light, so Vermillion covers it when they meet.
        double days = (level.getDayTime() + (double) partialTick) / 24000.0;
        float sentinel = (float) (((days * SENTINEL_TURNS_PER_DAY * 360.0 + 150.0) % 360.0 + 360.0) % 360.0);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        draw(event, SENTINEL, sentinel, -12.0F, 3.0F);

        // Vermillion, solid.
        RenderSystem.defaultBlendFunc();
        float shade = 0.1F + 0.9F * lit;
        RenderSystem.setShaderColor(shade, shade, shade, 1.0F);
        draw(event, VERMILLION, Tuning.VERMILLION_SKY_ANGLE, 0.0F, Tuning.VERMILLION_DISC_HALF);

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** A square {@code 2 * half} across, {@link #DISTANCE} away, on the sun's path at {@code angle}, tilted by {@code tilt}. */
    private static void draw(RenderLevelStageEvent event, ResourceLocation texture, float angle, float tilt, float half) {
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.scale(half, 1.0F, half);
        if (quad == null) {
            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            builder.addVertex(-1.0F, DISTANCE, -1.0F).setUv(0.0F, 0.0F);
            builder.addVertex(1.0F, DISTANCE, -1.0F).setUv(1.0F, 0.0F);
            builder.addVertex(1.0F, DISTANCE, 1.0F).setUv(1.0F, 1.0F);
            builder.addVertex(-1.0F, DISTANCE, 1.0F).setUv(0.0F, 1.0F);
            quad = new VertexBuffer(VertexBuffer.Usage.STATIC);
            quad.bind();
            quad.upload(builder.buildOrThrow());
            VertexBuffer.unbind();
        }
        RenderSystem.setShaderTexture(0, texture);
        quad.bind();
        quad.drawWithShader(pose.last().pose(), event.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();
    }
}

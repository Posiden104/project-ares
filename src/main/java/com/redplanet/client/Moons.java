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
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Vermillion's two moons, in place of vanilla's (which {@code LevelRendererMixin} hides there).
 *
 * <ul>
 *   <li><b>Vanguard</b>: a dark, lumpy rock with a great crater at one end. It orbits faster than the
 *       planet turns, so it crosses the sky the wrong way, rising in the west and setting in the east,
 *       a little over twice a day.
 *   <li><b>Sentinel</b>: small, pale and far out. It drifts the usual way, so slowly that it stays up for
 *       days at a time; from the ground it is not much more than a bright star.
 * </ul>
 *
 * <p>Both ride on paths tilted a little from the sun's, and are drawn additively as vanilla's moon is,
 * so they are faint by day and their dark sides let the sky through. Rain and dust storms hide them.
 * Textures from {@code tools/gen_moons.py}.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class Moons {
    private Moons() {}

    private static final ResourceLocation VANGUARD = RedPlanet.id("textures/environment/vanguard.png");
    private static final ResourceLocation SENTINEL = RedPlanet.id("textures/environment/sentinel.png");
    private static final float DISTANCE = 100.0F;

    /** Sky turns a moon makes per day, against the stars' one: negative is backwards across the sky. */
    private static final double VANGUARD_TURNS_PER_DAY = -2.2;
    private static final double SENTINEL_TURNS_PER_DAY = 0.19;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !RedPlanetDimensions.RED_PLANET.equals(level.dimension())) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float alpha = (1.0F - level.getRainLevel(partialTick)) * (1.0F - 0.9F * ClientStormState.intensity(partialTick));
        if (alpha <= 0.0F) {
            return;
        }
        double days = (level.getDayTime() + (double) partialTick) / 24000.0;

        float vanguard = angle(days, VANGUARD_TURNS_PER_DAY, 40.0);
        float sentinel = angle(days, SENTINEL_TURNS_PER_DAY, 205.0);

        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        // First the moons' shapes blot out the stars behind them (owner's call, issues.md): the sky
        // under each disc is darkened by the disc's alpha, as much as the stars are showing. By day the
        // stars are gone and this does nothing, so a daytime moon still glows over a bright sky.
        float stars = level.getStarBrightness(partialTick) * alpha;
        if (stars > 0.0F) {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Math.min(1.0F, stars * 2.0F));
            draw(event, VANGUARD, vanguard, 18.0F, 9.0F);
            draw(event, SENTINEL, sentinel, -9.0F, 3.0F);
        }

        // Then the moons themselves, added on as light.
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        draw(event, VANGUARD, vanguard, 18.0F, 9.0F);
        draw(event, SENTINEL, sentinel, -9.0F, 3.0F);

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** Where a moon is on its path, in degrees, the same measure as the sun's. */
    private static float angle(double days, double turnsPerDay, double offset) {
        return (float) (((days * turnsPerDay * 360.0 + offset) % 360.0 + 360.0) % 360.0);
    }

    /** One moon: a square {@code 2 * half} across, {@link #DISTANCE} away, on a path tilted by {@code tilt}. */
    private static void draw(RenderLevelStageEvent event, ResourceLocation texture, float angle, float tilt, float half) {
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        pose.mulPose(Axis.XP.rotationDegrees(angle));

        pose.scale(half, 1.0F, half);
        Matrix4f matrix = pose.last().pose();

        if (quad == null) {
            // A unit square up in the sky, scaled per moon: drawn with the event's own matrices, as the
            // star field is, rather than whatever RenderSystem happens to hold at this stage.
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
        quad.drawWithShader(matrix, event.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();
    }

    private static VertexBuffer quad;
}

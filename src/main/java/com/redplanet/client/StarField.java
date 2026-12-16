package com.redplanet.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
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
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * More of the night sky: a thick scatter of faint stars over vanilla's, and a Milky Way, a band of
 * crowded stars and glow across the sky. The Red Planet has almost no air to blur them, and Vanguard none,
 * so there they stay out by day as well.
 *
 * <p>Drawn after the vanilla sky, turning with the sky and fading with it at dawn. Dimmed by weather
 * and dust storms. The stars are a fixed arrangement, made once from a fixed seed, so the sky is the
 * same in every world and every session.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class StarField {
    private StarField() {}

    private static final int SCATTER = 2600;
    private static final int BAND_STARS = 3600;
    private static final int BAND_GLOW = 150;
    private static final float DISTANCE = 100.0F;

    private static VertexBuffer stars;
    private static VertexBuffer glow;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        // On the moons, VanguardSky and SentinelSky draw the stars themselves, before Vermillion, so the planet hides them.
        if (!RedPlanetDimensions.RED_PLANET.equals(level.dimension())) {
            return;
        }
        render(event, level, event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    /** Draws the star field over the sky just drawn. */
    static void render(RenderLevelStageEvent event, ClientLevel level, float partialTick) {
        boolean moon = RedPlanetDimensions.isMoon(level.dimension());
        float brightness;
        if (moon) {
            // No air at all: the stars are out by day too, a little washed out by the sun.
            brightness = Math.max(level.getStarBrightness(partialTick) * 2.0F, 0.55F);
        } else {
            brightness = level.getStarBrightness(partialTick) * (1.0F - level.getRainLevel(partialTick));
            brightness *= 1.0F - ClientStormState.intensity(partialTick);
        }
        if (brightness <= 0.0F) {
            return;
        }
        if (stars == null) {
            build();
        }

        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360.0F));

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        // Vanilla's own stars top out at half; these are faint on purpose, so they lift a little.
        float alpha = Math.min(1.0F, brightness * 1.8F);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        draw(glow, pose, event);
        draw(stars, pose, event);
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void draw(VertexBuffer buffer, PoseStack pose, RenderLevelStageEvent event) {
        buffer.bind();
        buffer.drawWithShader(pose.last().pose(), event.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();
    }

    private static void build() {
        RandomSource rng = RandomSource.create(0x5EED57A2L);
        Tesselator tesselator = Tesselator.getInstance();

        // The plane of the Milky Way, tilted against the celestial equator so it sweeps across the sky.
        Vector3f normal = new Vector3f(0.35F, 0.78F, 0.52F).normalize();
        Vector3f along = new Vector3f(0.0F, 1.0F, 0.0F).cross(normal).normalize();
        Vector3f across = new Vector3f(normal).cross(along).normalize();

        BufferBuilder starBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < SCATTER; i++) {
            Vector3f direction = randomDirection(rng);
            float size = 0.09F + rng.nextFloat() * rng.nextFloat() * 0.22F;
            float strength = 0.25F + rng.nextFloat() * 0.75F;
            star(starBuilder, direction, size, tint(rng, strength), strength);
        }
        for (int i = 0; i < BAND_STARS; i++) {
            Vector3f direction = bandDirection(rng, normal, along, across, 0.2F);
            float size = 0.07F + rng.nextFloat() * rng.nextFloat() * 0.12F;
            float strength = 0.2F + rng.nextFloat() * 0.6F;
            star(starBuilder, direction, size, tint(rng, strength), strength);
        }
        MeshData starMesh = starBuilder.buildOrThrow();
        stars = new VertexBuffer(VertexBuffer.Usage.STATIC);
        stars.bind();
        stars.upload(starMesh);
        VertexBuffer.unbind();

        BufferBuilder glowBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < BAND_GLOW; i++) {
            Vector3f direction = bandDirection(rng, normal, along, across, 0.12F);
            float size = 5.0F + rng.nextFloat() * 9.0F;
            float strength = 0.03F + rng.nextFloat() * 0.035F;
            // Cooler and bluer along the band, with an occasional dusty warm patch.
            float[] colour = rng.nextInt(6) == 0 ? new float[]{0.95F, 0.72F, 0.55F} : new float[]{0.62F, 0.72F, 1.0F};
            soft(glowBuilder, direction, size, colour, strength);
        }
        MeshData glowMesh = glowBuilder.buildOrThrow();
        glow = new VertexBuffer(VertexBuffer.Usage.STATIC);
        glow.bind();
        glow.upload(glowMesh);
        VertexBuffer.unbind();
    }

    /** A direction spread evenly over the sphere. */
    private static Vector3f randomDirection(RandomSource rng) {
        float y = rng.nextFloat() * 2.0F - 1.0F;
        float angle = rng.nextFloat() * (float) (Math.PI * 2.0);
        float ring = (float) Math.sqrt(1.0F - y * y);
        return new Vector3f(ring * (float) Math.cos(angle), y, ring * (float) Math.sin(angle));
    }

    /** A direction near the great circle of the band: uniform along it, bell-shaped across it. */
    private static Vector3f bandDirection(RandomSource rng, Vector3f normal, Vector3f along, Vector3f across, float width) {
        float theta = rng.nextFloat() * (float) (Math.PI * 2.0);
        // Thicker and busier toward the middle of the galaxy, thinner far from it.
        float spread = width * (0.45F + 0.55F * (float) Math.max(0.0, Math.cos(theta)));
        float offset = (float) rng.nextGaussian() * spread;
        Vector3f direction = new Vector3f(along).mul((float) Math.cos(theta))
                .add(new Vector3f(across).mul((float) Math.sin(theta)))
                .mul((float) Math.cos(offset))
                .add(new Vector3f(normal).mul((float) Math.sin(offset)));
        return direction.normalize();
    }

    private static float[] tint(RandomSource rng, float strength) {
        float warm = rng.nextFloat();
        if (warm < 0.18F) {
            return new float[]{1.0F, 0.82F, 0.66F};
        }
        return warm < 0.4F ? new float[]{0.72F, 0.82F, 1.0F} : new float[]{1.0F, 1.0F, 1.0F};
    }

    /** One square standing on the sky at this direction, facing the viewer at the middle of the sphere. */
    private static void star(BufferBuilder builder, Vector3f direction, float size, float[] colour, float alpha) {
        Vector3f up = Math.abs(direction.y) > 0.95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f right = new Vector3f(direction).cross(up).normalize().mul(size);
        Vector3f top = new Vector3f(direction).cross(right).normalize().mul(size);
        Vector3f centre = new Vector3f(direction).mul(DISTANCE);
        corner(builder, centre, right, top, -1, -1, colour, alpha);
        corner(builder, centre, right, top, 1, -1, colour, alpha);
        corner(builder, centre, right, top, 1, 1, colour, alpha);
        corner(builder, centre, right, top, -1, 1, colour, alpha);
    }

    /** A soft patch of glow: brightest at the middle, fading to nothing at the edge of the square. */
    private static void soft(BufferBuilder builder, Vector3f direction, float size, float[] colour, float alpha) {
        Vector3f up = Math.abs(direction.y) > 0.95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f right = new Vector3f(direction).cross(up).normalize().mul(size);
        Vector3f top = new Vector3f(direction).cross(right).normalize().mul(size);
        Vector3f centre = new Vector3f(direction).mul(DISTANCE);
        int[][] quadrants = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int[] q : quadrants) {
            builder.addVertex(centre.x, centre.y, centre.z).setColor(colour[0], colour[1], colour[2], alpha);
            builder.addVertex(centre.x + right.x * q[0], centre.y + right.y * q[0], centre.z + right.z * q[0])
                    .setColor(colour[0], colour[1], colour[2], 0.0F);
            builder.addVertex(centre.x + right.x * q[0] + top.x * q[1], centre.y + right.y * q[0] + top.y * q[1],
                    centre.z + right.z * q[0] + top.z * q[1]).setColor(colour[0], colour[1], colour[2], 0.0F);
            builder.addVertex(centre.x + top.x * q[1], centre.y + top.y * q[1], centre.z + top.z * q[1])
                    .setColor(colour[0], colour[1], colour[2], 0.0F);
        }
    }

    private static void corner(BufferBuilder builder, Vector3f centre, Vector3f right, Vector3f top, int sx, int sy,
            float[] colour, float alpha) {
        builder.addVertex(
                centre.x + right.x * sx + top.x * sy,
                centre.y + right.y * sx + top.y * sy,
                centre.z + right.z * sx + top.z * sy)
                .setColor(colour[0], colour[1], colour[2], alpha);
    }
}

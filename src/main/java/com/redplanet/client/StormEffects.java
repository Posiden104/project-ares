package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.habitat.RoomState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * What a dust storm looks like: the horizon closes in, the air turns the colour of the ground, and
 * dust streams past. Client-side and cosmetic only; the storm's real effects are on the server.
 *
 * <p>Inside a sealed habitat the effect is softened rather than removed. You can still see the storm
 * through the windows, but the room itself is not full of fog.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class StormEffects {
    private StormEffects() {}

    /** How far you can see in a full storm, in blocks. */
    private static final float STORM_VIEW_DISTANCE = 22.0F;
    /** How much of the effect remains indoors. */
    private static final float INDOORS_FACTOR = 0.3F;
    /** The dust's colour at full daylight: the ground, lifted into the air. */
    private static final float DUST_R = 0.66F, DUST_G = 0.40F, DUST_B = 0.25F;
    private static final Vector3f PARTICLE_COLOUR = new Vector3f(0.72F, 0.44F, 0.28F);
    /** The way the wind blows, in blocks per tick at full strength. */
    private static final double WIND_X = 0.55, WIND_Z = 0.18;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientStormState.tick();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused() || minecraft.level == null || minecraft.player == null) {
            return;
        }
        StormWindSound.tickClient();
        SuitAlarms.tickClient();
        float strength = strength(1.0F);
        if (strength > 0.05F) {
            blowDust(minecraft, minecraft.level, minecraft.player, strength);
        }
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE) {
            return; // Under water or in lava, their own fog wins.
        }
        float strength = strength((float) event.getPartialTick());
        if (strength <= 0.001F) {
            return;
        }
        event.setFarPlaneDistance(Mth.lerp(strength, event.getFarPlaneDistance(), STORM_VIEW_DISTANCE));
        event.setNearPlaneDistance(Mth.lerp(strength, event.getNearPlaneDistance(), 0.0F));
        // NeoForge only applies changed fog distances from a cancelled event.
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColour(ViewportEvent.ComputeFogColor event) {
        float strength = strength((float) event.getPartialTick());
        if (strength <= 0.001F || Minecraft.getInstance().level == null) {
            return;
        }
        // Dust lit by whatever light there is: bright orange at noon, dark brown at night.
        float light = 0.2F + 0.8F * Minecraft.getInstance().level.getSkyDarken((float) event.getPartialTick());
        event.setRed(Mth.lerp(strength, event.getRed(), DUST_R * light));
        event.setGreen(Mth.lerp(strength, event.getGreen(), DUST_G * light));
        event.setBlue(Mth.lerp(strength, event.getBlue(), DUST_B * light));
    }

    /** How strongly to draw the storm right now: its intensity, softened indoors. Zero off the planet. */
    private static float strength(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return 0.0F;
        }
        float intensity = ClientStormState.intensity(partialTick);
        boolean indoors = ClientOxygenState.hasState() && ClientOxygenState.room() != RoomState.OPEN;
        return indoors ? intensity * INDOORS_FACTOR : intensity;
    }

    /** Streams of dust across the camera, only where the sky is open: none blows through a roof. */
    private static void blowDust(Minecraft minecraft, ClientLevel level, LocalPlayer player, float strength) {
        ParticleStatus setting = minecraft.options.particles().get();
        if (setting == ParticleStatus.MINIMAL) {
            return;
        }
        int count = Math.round(strength * (setting == ParticleStatus.DECREASED ? 6 : 16));
        RandomSource random = level.getRandom();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (random.nextDouble() - 0.5) * 32.0;
            double y = player.getY() + (random.nextDouble() - 0.3) * 12.0;
            double z = player.getZ() + (random.nextDouble() - 0.5) * 32.0;
            cursor.set(x, y, z);
            if (!level.canSeeSky(cursor) || !level.getBlockState(cursor).isAir()) {
                continue;
            }
            float scale = 0.8F + random.nextFloat() * 1.4F;
            Particle particle = minecraft.particleEngine.createParticle(
                    new DustParticleOptions(PARTICLE_COLOUR, scale), x, y, z, 0.0, 0.0, 0.0);
            if (particle != null) {
                // Set after creation: the constructor scrambles and damps whatever speed it is given.
                double gust = 0.6 + random.nextDouble() * 0.8;
                particle.setParticleSpeed(WIND_X * gust * strength, (random.nextDouble() - 0.5) * 0.04, WIND_Z * gust * strength);
            }
        }
    }
}

package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetSounds;
import com.redplanet.Tuning;
import com.redplanet.network.DecompressionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The local player in a leaking room: pulled toward the hole, with air streaming past, a roar, and a
 * fog of condensation that thins as the air goes.
 *
 * <p>The server says where the nearest hole is and how hard the air is rushing; the pull is applied
 * here because the client moves its own player. It falls off with distance, so near the hole it can
 * drag you through, and further away you can still walk against it.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class ClientDecompression {
    private ClientDecompression() {}

    /** Ticks without word from the server before the rush is taken to have stopped. */
    private static final int STALE_TICKS = 10;
    /** The most speed the pull adds in a tick, however close the hole. */
    private static final double MAX_PULL = 0.15;
    /** How close the fog comes at full strength, in blocks. */
    private static final float FOG_DISTANCE = 7.0F;
    private static final float FOG_R = 0.78F, FOG_G = 0.80F, FOG_B = 0.84F;

    private static Vec3 target = Vec3.ZERO;
    private static float strength;
    private static int age = STALE_TICKS;
    /** What is drawn and heard: follows {@link #strength}, eased so it does not flicker. */
    private static float shown;
    private static float shownBefore;
    private static RushSound sound;

    public static void accept(DecompressionPayload payload) {
        target = new Vec3(payload.x(), payload.y(), payload.z());
        strength = payload.strength();
        age = 0;
    }

    /** How strongly the rush is felt right now, 0 when not at all. */
    private static float current() {
        return age < STALE_TICKS ? strength : 0.0F;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        age++;
        shownBefore = shown;
        shown = Mth.lerp(0.25F, shown, Math.min(1.0F, current()));
        if (minecraft.level == null || minecraft.player == null) {
            strength = 0.0F;
            shown = 0.0F;
            return;
        }
        float now = current();
        if (now > 0.0F) {
            pull(minecraft.player, now);
            stream(minecraft, minecraft.level, minecraft.player, now);
        }
        if (shown > 0.01F && (sound == null || sound.isStopped())) {
            sound = new RushSound();
            minecraft.getSoundManager().play(sound);
        }
    }

    /** Speeds the player toward the hole: hardest beside it, falling off with distance. */
    private static void pull(LocalPlayer player, float now) {
        if (player.isSpectator() || player.getAbilities().flying) {
            return;
        }
        Vec3 centre = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        Vec3 to = target.subtract(centre);
        double distance = to.length();
        if (distance < 0.05) {
            return;
        }
        // Falls off with the square root of distance: strong across a small room, overwhelming by the hole.
        double push = Math.min(MAX_PULL, Tuning.DECOMPRESSION_PULL * now / Math.sqrt(Math.max(1.0, distance)));
        player.setDeltaMovement(player.getDeltaMovement().add(to.scale(push / distance)));
        // Being lifted off the ground resets the fall, as if the air were carrying you.
        if (to.y > 0.0) {
            player.resetFallDistance();
        }
    }

    /** Wisps of air around the player, streaming toward the hole. */
    private static void stream(Minecraft minecraft, ClientLevel level, LocalPlayer player, float now) {
        ParticleStatus setting = minecraft.options.particles().get();
        if (setting == ParticleStatus.MINIMAL) {
            return;
        }
        int count = Math.round(now * (setting == ParticleStatus.DECREASED ? 2 : 5));
        Vec3 eye = player.getEyePosition();
        RandomSource random = level.getRandom();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (random.nextDouble() - 0.5) * 6.0;
            double y = player.getY() + random.nextDouble() * 2.5;
            double z = player.getZ() + (random.nextDouble() - 0.5) * 6.0;
            cursor.set(x, y, z);
            // Not right in front of the camera, where one wisp would fill the screen.
            if (eye.distanceToSqr(x, y, z) < 2.5 * 2.5 || !level.getBlockState(cursor).isAir()) {
                continue;
            }
            Vec3 to = target.subtract(x, y, z);
            double distance = Math.max(0.5, to.length());
            Particle particle = minecraft.particleEngine.createParticle(ParticleTypes.CLOUD, x, y, z, 0.0, 0.0, 0.0);
            if (particle != null) {
                double speed = (0.25 + random.nextDouble() * 0.35) * now;
                particle.setParticleSpeed(to.x / distance * speed, to.y / distance * speed, to.z / distance * speed);
                particle.scale(0.35F);
            }
        }
    }

    private static float fog(float partialTick) {
        return Mth.lerp(partialTick, shownBefore, shown);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE) {
            return;
        }
        float fog = fog((float) event.getPartialTick());
        if (fog <= 0.01F) {
            return;
        }
        // Whichever fog is closer wins, so a dust storm outside still shows through.
        float far = Mth.lerp(fog, event.getFarPlaneDistance(), FOG_DISTANCE);
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), far));
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), Mth.lerp(fog, event.getNearPlaneDistance(), 0.0F)));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColour(ViewportEvent.ComputeFogColor event) {
        float fog = fog((float) event.getPartialTick());
        if (fog <= 0.01F) {
            return;
        }
        event.setRed(Mth.lerp(fog, event.getRed(), FOG_R));
        event.setGreen(Mth.lerp(fog, event.getGreen(), FOG_G));
        event.setBlue(Mth.lerp(fog, event.getBlue(), FOG_B));
    }

    /** The roar of escaping air, following the rush's strength and stopping once it is over. */
    private static final class RushSound extends AbstractTickableSoundInstance {
        RushSound() {
            super(RedPlanetSounds.AIR_RUSH.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.0001F;
        }

        @Override
        public void tick() {
            this.volume = Math.max(0.0001F, shown * 0.9F);
            this.pitch = 0.8F + 0.4F * shown;
            if (shown < 0.01F && current() <= 0.0F) {
                stop();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}

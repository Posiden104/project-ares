package com.redplanet.client;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.RedPlanetSounds;
import com.redplanet.habitat.RoomState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * The wind of a dust storm: one quiet loop that follows the storm's strength, so it rises as a storm
 * builds, is loudest while it rages, and dies away as it passes. Muffled indoors.
 *
 * <p>Played in the Weather category, so the game's own Weather slider governs it on top of
 * {@link RedPlanetClientConfig#STORM_WIND_VOLUME}.
 */
public final class StormWindSound extends AbstractTickableSoundInstance {
    /** Loudness at full storm and full config volume. Kept low: it should sit under the game, not over it. */
    private static final float MAX_VOLUME = 0.6F;
    /** How much of the wind comes through a habitat's walls. */
    private static final float INDOORS = 0.35F;
    /** How fast the volume follows its target each tick, so walking indoors fades it rather than cuts it. */
    private static final float EASE = 0.05F;

    private static StormWindSound playing;

    private StormWindSound() {
        super(RedPlanetSounds.STORM_WIND.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.volume = 0.0001F;
    }

    /** Called once per client tick: starts the loop when a storm begins. It stops itself. */
    static void tickClient() {
        if (playing != null && !playing.isStopped()) {
            return;
        }
        playing = null;
        if (target() > 0.002F) {
            playing = new StormWindSound();
            Minecraft.getInstance().getSoundManager().play(playing);
        }
    }

    /** How loud the wind should be right now. */
    private static float target() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || minecraft.level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return 0.0F;
        }
        float intensity = ClientStormState.intensity(1.0F);
        if (intensity <= 0.0F) {
            return 0.0F;
        }
        boolean indoors = ClientOxygenState.hasState() && ClientOxygenState.room() != RoomState.OPEN;
        // Squared, so the opening and closing minutes of a storm stay soft and the peak stands out.
        float shaped = intensity * intensity;
        return (float) (shaped * MAX_VOLUME * RedPlanetClientConfig.STORM_WIND_VOLUME.get() * (indoors ? INDOORS : 1.0F));
    }

    @Override
    public void tick() {
        float target = target();
        this.volume = Mth.lerp(EASE, this.volume, target);
        if (target <= 0.0F && this.volume < 0.002F) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}

package com.redplanet.client;

import com.redplanet.RedPlanetSounds;
import com.redplanet.rocket.RocketEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The engine's roar, looped and following the rocket up for as long as it climbs. */
public final class RocketSounds {
    private RocketSounds() {}

    public static void playEngine(RocketEntity rocket) {
        Minecraft.getInstance().getSoundManager().play(new Engine(rocket));
    }

    private static final class Engine extends AbstractTickableSoundInstance {
        private final RocketEntity rocket;

        Engine(RocketEntity rocket) {
            super(RedPlanetSounds.ROCKET_ENGINE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.rocket = rocket;
            this.looping = true;
            this.delay = 0;
            // Over 1, a sound carries further: 16 blocks for each.
            this.volume = 6.0F;
            this.x = rocket.getX();
            this.y = rocket.getY();
            this.z = rocket.getZ();
        }

        @Override
        public void tick() {
            if (rocket.isRemoved() || rocket.state() != RocketEntity.CLIMBING) {
                stop();
                return;
            }
            x = rocket.getX();
            y = rocket.getY();
            z = rocket.getZ();
        }
    }
}

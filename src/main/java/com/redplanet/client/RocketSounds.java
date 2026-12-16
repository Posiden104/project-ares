package com.redplanet.client;

import com.redplanet.RedPlanetSounds;
import com.redplanet.rocket.RocketEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The engine's roar as a rocket climbs, and the deeper roar of air round the ship's heat shield. Both loop and follow it. */
public final class RocketSounds {
    private RocketSounds() {}

    public static void playEngine(RocketEntity rocket) {
        Minecraft.getInstance().getSoundManager().play(new Roar(rocket, false));
    }

    public static void playReentry(RocketEntity rocket) {
        Minecraft.getInstance().getSoundManager().play(new Roar(rocket, true));
    }

    private static final class Roar extends AbstractTickableSoundInstance {
        private final RocketEntity rocket;
        private final boolean reentry;

        Roar(RocketEntity rocket, boolean reentry) {
            super(RedPlanetSounds.ROCKET_ENGINE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.rocket = rocket;
            this.reentry = reentry;
            this.looping = true;
            this.delay = 0;
            // Over 1, a sound carries further: 16 blocks for each.
            this.volume = 6.0F;
            this.pitch = reentry ? 0.55F : 1.0F;
            this.x = rocket.getX();
            this.y = rocket.getY();
            this.z = rocket.getZ();
        }

        @Override
        public void tick() {
            if (rocket.isRemoved() || (reentry ? rocket.reentry() <= 0.0F : rocket.state() != RocketEntity.CLIMBING)) {
                stop();
                return;
            }
            if (reentry) {
                volume = 6.0F * rocket.reentry();
            }
            x = rocket.getX();
            y = rocket.getY();
            z = rocket.getZ();
        }
    }
}

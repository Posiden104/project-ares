package com.redplanet.environment;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Phantoms on the Red Planet: a player who goes three nights without sleep gets them, as in the overworld.
 *
 * <p>Vanilla gives the phantom spawner to the overworld only (it is one of the overworld's "custom
 * spawners"), so the planet runs one of its own here. It follows every vanilla rule: the
 * {@code doInsomnia} game rule, night, open sky above the player and time since rest.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class PlanetPhantoms {
    private PlanetPhantoms() {}

    private static final PhantomSpawner SPAWNER = new PhantomSpawner();

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return;
        }
        boolean monsters = level.getDifficulty() != Difficulty.PEACEFUL && level.getServer().isSpawningMonsters();
        SPAWNER.tick(level, monsters, level.getServer().isSpawningAnimals());
    }
}

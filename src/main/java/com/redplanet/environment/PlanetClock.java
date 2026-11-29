package com.redplanet.environment;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/**
 * Makes sleeping on the Red Planet skip the night.
 *
 * <p>Every dimension but the overworld borrows the overworld's clock through {@code DerivedLevelData},
 * whose {@code setDayTime} does nothing. So vanilla's "everyone slept, jump to morning" runs on the
 * Red Planet, wakes everyone, and then quietly fails to move the time. This applies the same jump
 * to the clock the planet actually reads. Lowest priority, so any other mod's change to the wake-up
 * time is respected.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class PlanetClock {
    private PlanetClock() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return;
        }
        ServerLevel overworld = level.getServer().overworld();
        if (overworld.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) {
            overworld.setDayTime(event.getNewTime());
        }
    }
}

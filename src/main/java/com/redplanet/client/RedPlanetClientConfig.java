package com.redplanet.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-player client preferences: how things sound and look on this machine, never how the game
 * plays. Balance stays in {@link com.redplanet.Tuning} (see there for why it is not a config).
 *
 * <p>Edited in game from the mod list's Config button, or in {@code config/redplanet-client.toml}.
 */
public final class RedPlanetClientConfig {
    private RedPlanetClientConfig() {}

    public static final ModConfigSpec SPEC;

    /** The dust storm wind's loudness, before the game's own Weather volume slider. */
    public static final ModConfigSpec.DoubleValue STORM_WIND_VOLUME;

    /** Whether the suit sounds its low-oxygen alarms. */
    public static final ModConfigSpec.BooleanValue SUIT_ALARMS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        STORM_WIND_VOLUME = builder
                .comment("Loudness of the dust storm wind, 0 (off) to 1. The game's Weather volume applies on top.")
                .translation("redplanet.configuration.stormWindVolume")
                .defineInRange("stormWindVolume", 0.5, 0.0, 1.0);
        SUIT_ALARMS = builder
                .comment("Sound an alarm when the suit's O2 tank falls to 25% and to 10%.")
                .translation("redplanet.configuration.suitAlarms")
                .define("suitAlarms", true);
        SPEC = builder.build();
    }
}

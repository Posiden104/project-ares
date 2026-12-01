package com.redplanet.worldgen;

import com.redplanet.RedPlanet;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** World generation features with code behind them. The ores are plain data-driven ore features. */
public final class RedPlanetFeatures {
    private RedPlanetFeatures() {}

    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, RedPlanet.MOD_ID);

    public static final DeferredHolder<Feature<?>, MeteorFeature> METEOR =
            FEATURES.register("meteor", () -> new MeteorFeature(NoneFeatureConfiguration.CODEC));

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }
}

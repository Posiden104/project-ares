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

    /** A meteor buried long ago, deep in the rock of the meteor fields. */
    public static final DeferredHolder<Feature<?>, BuriedMeteorFeature> BURIED_METEOR =
            FEATURES.register("buried_meteor", () -> new BuriedMeteorFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, RockPileFeature> ROCK_PILE =
            FEATURES.register("rock_pile", () -> new RockPileFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, MoundCaveFeature> MOUND_CAVE =
            FEATURES.register("mound_cave", () -> new MoundCaveFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, CopperStainFeature> COPPER_STAIN =
            FEATURES.register("copper_stain", () -> new CopperStainFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, SealedCaveFeature> SEALED_CAVE =
            FEATURES.register("sealed_cave", () -> new SealedCaveFeature(NoneFeatureConfiguration.CODEC));

    /** Dry ice on the floors of the moons' deeper craters, where the sun never reaches. */
    public static final DeferredHolder<Feature<?>, DryIceFeature> DRY_ICE =
            FEATURES.register("dry_ice", () -> new DryIceFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.levelgen.DensityFunction>>
            DENSITY_FUNCTION_TYPES = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, RedPlanet.MOD_ID);

    /** Vanguard's ground: craters, grooves and the great crater. */
    public static final DeferredHolder<com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.levelgen.DensityFunction>,
            com.mojang.serialization.MapCodec<VanguardTerrain>> VANGUARD_TERRAIN =
            DENSITY_FUNCTION_TYPES.register("vanguard_terrain", () -> VanguardTerrain.DATA_CODEC);

    /** Sentinel's ground: soft swells, filled craters and a few young ones. */
    public static final DeferredHolder<com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.levelgen.DensityFunction>,
            com.mojang.serialization.MapCodec<SentinelTerrain>> SENTINEL_TERRAIN =
            DENSITY_FUNCTION_TYPES.register("sentinel_terrain", () -> SentinelTerrain.DATA_CODEC);

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        DENSITY_FUNCTION_TYPES.register(modBus);
    }
}

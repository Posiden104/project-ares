package com.redplanet.weather;

import com.redplanet.RedPlanet;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RedPlanetEntities {
    private RedPlanetEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, RedPlanet.MOD_ID);

    /** Fast and far: position every tick, and tracked out to ten chunks so the fall can be watched. */
    public static final DeferredHolder<EntityType<?>, EntityType<MeteorEntity>> METEOR = ENTITY_TYPES.register("meteor",
            () -> EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("meteor"));

    /** The open rover. Two blocks wide, a block tall; the roll bar is only drawn. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.redplanet.rover.RoverEntity>> ROVER = ENTITY_TYPES.register("rover",
            () -> EntityType.Builder.<com.redplanet.rover.RoverEntity>of(com.redplanet.rover.RoverEntity::new, MobCategory.MISC)
                    .sized(2.0F, 1.0F)
                    .eyeHeight(0.9F)
                    .clientTrackingRange(10)
                    .fireImmune()
                    .build("rover"));

    /** The pressurised rover: three blocks across, its cabin two and a half high. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.redplanet.rover.PressurisedRoverEntity>> PRESSURISED_ROVER =
            ENTITY_TYPES.register("pressurised_rover",
                    () -> EntityType.Builder.<com.redplanet.rover.PressurisedRoverEntity>of(
                                    com.redplanet.rover.PressurisedRoverEntity::new, MobCategory.MISC)
                            .sized(3.0F, 2.5F)
                            .eyeHeight(2.0F)
                            .clientTrackingRange(10)
                            .fireImmune()
                            .build("pressurised_rover"));

    /** A rover built by hand from blocks: its size is its frame's, set once it is assembled. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.redplanet.rover.BuiltRoverEntity>> BUILT_ROVER =
            ENTITY_TYPES.register("built_rover",
                    () -> EntityType.Builder.<com.redplanet.rover.BuiltRoverEntity>of(
                                    com.redplanet.rover.BuiltRoverEntity::new, MobCategory.MISC)
                            .sized(1.0F, 1.0F)
                            .clientTrackingRange(10)
                            .fireImmune()
                            .build("built_rover"));

    /**
     * A tier 1 rocket on its pad: about five blocks tall. Its position goes out every tick while it climbs,
     * and it is tracked out to ten chunks so the whole climb can be watched.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<com.redplanet.rocket.RocketEntity>> ROCKET =
            ENTITY_TYPES.register("rocket",
                    () -> EntityType.Builder.<com.redplanet.rocket.RocketEntity>of(
                                    com.redplanet.rocket.RocketEntity::new, MobCategory.MISC)
                            .sized(1.4F, 5.0F)
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .fireImmune()
                            .build("rocket"));

    /** A rover's cargo trailer: two wheels and a tow bar. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.redplanet.rover.TrailerEntity>> TRAILER =
            ENTITY_TYPES.register("trailer",
                    () -> EntityType.Builder.<com.redplanet.rover.TrailerEntity>of(
                                    com.redplanet.rover.TrailerEntity::new, MobCategory.MISC)
                            .sized(1.6F, 1.0F)
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .fireImmune()
                            .build("trailer"));

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) -> {
            event.put(ROVER.get(), com.redplanet.rover.RoverEntity.createAttributes().build());
            event.put(PRESSURISED_ROVER.get(), com.redplanet.rover.PressurisedRoverEntity.createPressurisedAttributes().build());
            event.put(BUILT_ROVER.get(), com.redplanet.rover.RoverEntity.createAttributes().build());
            event.put(TRAILER.get(), com.redplanet.rover.TrailerEntity.createAttributes().build());
        });
    }
}

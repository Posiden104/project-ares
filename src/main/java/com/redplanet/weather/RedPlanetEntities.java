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

    /** The open rover (docs/rover.md). Two blocks wide, a block tall; the roll bar is only drawn. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.redplanet.rover.RoverEntity>> ROVER = ENTITY_TYPES.register("rover",
            () -> EntityType.Builder.<com.redplanet.rover.RoverEntity>of(com.redplanet.rover.RoverEntity::new, MobCategory.MISC)
                    .sized(2.0F, 1.0F)
                    .eyeHeight(0.9F)
                    .clientTrackingRange(10)
                    .fireImmune()
                    .build("rover"));

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) ->
                event.put(ROVER.get(), com.redplanet.rover.RoverEntity.createAttributes().build()));
    }
}

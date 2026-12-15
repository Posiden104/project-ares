package com.redplanet;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * This mod's own sounds. The files are drawn by {@code tools/gen_sounds.py} and listed in
 * {@code assets/redplanet/sounds.json}.
 */
public final class RedPlanetSounds {
    private RedPlanetSounds() {}

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, RedPlanet.MOD_ID);

    /** A dust storm's wind, looped on the client while a storm blows. */
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_WIND = register("weather.storm_wind");

    /** A Geiger-like crackle. Not used yet: kept for radiation, if it comes. */
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIATION = register("environment.radiation");

    /** A stone striking the visor: a storm just wore the suit. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SUIT_GRIT = register("suit.grit");

    /** The suit's tank is down to a quarter. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SUIT_O2_LOW = register("suit.o2_low");

    /** The suit's tank is nearly empty. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SUIT_O2_CRITICAL = register("suit.o2_critical");

    /** The suit has switched to its own air because the room's CO2 is too high. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SUIT_CO2 = register("suit.co2");

    /** A breach: the bang and roar of a room's air escaping. Heard by everyone nearby. */
    public static final DeferredHolder<SoundEvent, SoundEvent> DECOMPRESSION = register("environment.decompression");

    /** Air rushing out of a leaking room, looped for whoever is inside it. */
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_RUSH = register("environment.air_rush");

    /**
     * A pneumatic door sliding: a smooth electric whoosh. Made here rather than through the register's
     * supplier, because the door's {@code BlockSetType} needs the event itself when blocks are made.
     */
    public static final SoundEvent PNEUMATIC_DOOR_EVENT = SoundEvent.createVariableRangeEvent(RedPlanet.id("block.pneumatic_door"));
    public static final DeferredHolder<SoundEvent, SoundEvent> PNEUMATIC_DOOR =
            SOUNDS.register("block.pneumatic_door", () -> PNEUMATIC_DOOR_EVENT);

    /** Air rushing through a door or vent between rooms of different pressure as they even out. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PRESSURE_EQUALISE = register("environment.pressure_equalise");

    /** An airlock controller pumping its room down or filling it: a long hiss. */
    public static final DeferredHolder<SoundEvent, SoundEvent> AIRLOCK_CYCLE = register("block.airlock_cycle");

    /** Wind-blown grit pattering on glass and on the suit, looped while a storm blows. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIT_ON_GLASS = register("weather.grit_on_glass");

    /** One second of a rocket's countdown. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_COUNTDOWN = register("rocket.countdown");

    /** A rocket's engine lighting: a deep boom into a roar. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_IGNITION = register("rocket.ignition");

    /** A rocket's engine while it climbs, looped on the client and following it up. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_ENGINE = register("rocket.engine");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(RedPlanet.id(name)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}

package com.redplanet.item;

import com.mojang.serialization.Codec;
import com.redplanet.RedPlanet;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Data carried on this mod's item stacks. */
public final class RedPlanetDataComponents {
    private RedPlanetDataComponents() {}

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RedPlanet.MOD_ID);

    /** Oxygen in an O2 tank item, in ticks of breathing. */
    public static final Supplier<DataComponentType<Integer>> TANK_OXYGEN = COMPONENTS.registerComponentType(
            "tank_oxygen",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /**
     * The O2 tank fitted in a suit chest piece, as the oxygen it holds. Absent means the slot is
     * empty. Tanks are interchangeable apart from their fill, so the fill is all there is to keep.
     */
    public static final Supplier<DataComponentType<Integer>> INSTALLED_TANK = COMPONENTS.registerComponentType(
            "installed_tank",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Power held by a battery item, in FE, so breaking a battery does not empty it. */
    public static final Supplier<DataComponentType<Integer>> STORED_ENERGY = COMPONENTS.registerComponentType(
            "stored_energy",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** A battery item's health, so breaking a worn battery does not reset its wear. */
    public static final Supplier<DataComponentType<Integer>> BATTERY_HEALTH = COMPONENTS.registerComponentType(
            "battery_health",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The air in a storage tank item, so picking a tank up does not empty it. */
    public static final Supplier<DataComponentType<StoredAir>> STORED_AIR = COMPONENTS.registerComponentType(
            "stored_air",
            builder -> builder.persistent(StoredAir.CODEC).networkSynchronized(StoredAir.STREAM_CODEC));

    /** Ticks of light left in a flashlight or a flashlight helmet before it needs a fresh cell. */
    public static final Supplier<DataComponentType<Integer>> LIGHT_CHARGE = COMPONENTS.registerComponentType(
            "light_charge",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Whether a flashlight or flashlight helmet is switched on. Absent is off. */
    public static final Supplier<DataComponentType<Boolean>> LIGHT_ON = COMPONENTS.registerComponentType(
            "light_on",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}

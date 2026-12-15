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

    /** The blueprint a prefab kit builds, e.g. {@code redplanet:survey_hut}. */
    public static final Supplier<DataComponentType<net.minecraft.resources.ResourceLocation>> BLUEPRINT = COMPONENTS.registerComponentType(
            "blueprint",
            builder -> builder.persistent(net.minecraft.resources.ResourceLocation.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    /** The route a course plot holds. */
    public static final Supplier<DataComponentType<com.redplanet.mainframe.Route>> ROUTE = COMPONENTS.registerComponentType(
            "route",
            builder -> builder.persistent(com.redplanet.mainframe.Route.CODEC)
                    .networkSynchronized(com.redplanet.mainframe.Route.STREAM_CODEC));

    /** A mainframe terminal item's progress on each route, in FE, so breaking it loses nothing. */
    public static final Supplier<DataComponentType<java.util.Map<com.redplanet.mainframe.Route, Long>>> COURSE_PROGRESS =
            COMPONENTS.registerComponentType("course_progress",
                    builder -> builder.persistent(Codec.unboundedMap(com.redplanet.mainframe.Route.CODEC, Codec.LONG))
                            .networkSynchronized(ByteBufCodecs.map(java.util.HashMap::new,
                                    com.redplanet.mainframe.Route.STREAM_CODEC, ByteBufCodecs.VAR_LONG)));

    /** A rover item's air, in suit-tank units. */
    public static final Supplier<DataComponentType<Integer>> ROVER_AIR = COMPONENTS.registerComponentType(
            "rover_air",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** A damaged rover item's health. Absent is undamaged. */
    public static final Supplier<DataComponentType<Float>> ROVER_HEALTH = COMPONENTS.registerComponentType(
            "rover_health",
            builder -> builder.persistent(Codec.floatRange(0.0F, Float.MAX_VALUE)).networkSynchronized(ByteBufCodecs.FLOAT));

    /** A battery item's health, so breaking a worn battery does not reset its wear. */
    public static final Supplier<DataComponentType<Integer>> BATTERY_HEALTH = COMPONENTS.registerComponentType(
            "battery_health",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /**
     * The gas in a storage tank item, so picking a tank up does not empty it. Still called stored_air,
     * and items saved before gases had names read as that air ({@link com.redplanet.gas.GasStack#CODEC}).
     */
    public static final Supplier<DataComponentType<com.redplanet.gas.GasStack>> STORED_AIR = COMPONENTS.registerComponentType(
            "stored_air",
            builder -> builder.persistent(com.redplanet.gas.GasStack.CODEC)
                    .networkSynchronized(com.redplanet.gas.GasStack.STREAM_CODEC));

    /** Ticks of light left in a flashlight or a flashlight helmet before it needs a fresh cell. */
    public static final Supplier<DataComponentType<Integer>> LIGHT_CHARGE = COMPONENTS.registerComponentType(
            "light_charge",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Whether a flashlight or flashlight helmet is switched on. Absent is off. */
    public static final Supplier<DataComponentType<Boolean>> LIGHT_ON = COMPONENTS.registerComponentType(
            "light_on",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /**
     * A machine's face settings ({@link com.redplanet.power.MachineSides}), so a machine picked up and
     * put down elsewhere needs no setting up again. Absent means the defaults.
     */
    public static final Supplier<DataComponentType<net.minecraft.nbt.CompoundTag>> MACHINE_SIDES =
            COMPONENTS.registerComponentType("machine_sides", builder -> builder
                    .persistent(net.minecraft.nbt.CompoundTag.CODEC).networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** What a wrench sets: items, power or gas. Absent means power, as every wrench did at first. */
    public static final Supplier<DataComponentType<com.redplanet.power.MachineSides.Resource>> WRENCH_MODE =
            COMPONENTS.registerComponentType("wrench_mode", builder -> builder
                    .persistent(com.redplanet.power.MachineSides.Resource.CODEC)
                    .networkSynchronized(ByteBufCodecs.idMapper(
                            i -> com.redplanet.power.MachineSides.Resource.values()[i], Enum::ordinal)));

    /** The suit upgrades fitted to a space suit piece, in slot order ({@link SuitUpgrade}). Absent is none. */
    public static final Supplier<DataComponentType<java.util.List<SuitUpgrade>>> SUIT_UPGRADES =
            COMPONENTS.registerComponentType("suit_upgrades", builder -> builder
                    .persistent(SuitUpgrade.CODEC.listOf(0, SuitUpgrade.SLOTS))
                    .networkSynchronized(SuitUpgrade.STREAM_CODEC.apply(ByteBufCodecs.list(SuitUpgrade.SLOTS))));

    /**
     * The spare O2 tank in a chest piece with {@link SuitUpgrade#TWIN_TANKS}, as the oxygen it holds.
     * Absent means the spare slot is empty. See {@link SuitTanks}.
     */
    public static final Supplier<DataComponentType<Integer>> SPARE_TANK = COMPONENTS.registerComponentType(
            "spare_tank",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /**
     * A wrench in config mode (on top of its item, power, gas and fluid modes): it sets what a machine
     * does rather than how it connects, like which gas each of an electrolyzer's faces gives out, and
     * links airlock controllers to doors.
     */
    public static final Supplier<DataComponentType<Boolean>> WRENCH_CONFIG = COMPONENTS.registerComponentType(
            "wrench_config",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Set on boots whose gravity boots the wearer switched off with the gravity key. */
    public static final Supplier<DataComponentType<Boolean>> GRAVITY_BOOTS_OFF = COMPONENTS.registerComponentType(
            "gravity_boots_off",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** A trimmed panel item's placement mode: an index into its bands, absent for auto. */
    public static final Supplier<DataComponentType<Integer>> TRIM_MODE = COMPONENTS.registerComponentType(
            "trim_mode",
            builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Scans left in an ore scanner's capacitor cell. Absent means a full cell, as it comes from the fabricator. */
    public static final Supplier<DataComponentType<Integer>> SCANNER_CHARGE = COMPONENTS.registerComponentType(
            "scanner_charge",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** A rover item's upgrades, as {@link com.redplanet.rover.RoverUpgrade} bits. Absent is none. */
    public static final Supplier<DataComponentType<Integer>> ROVER_UPGRADES = COMPONENTS.registerComponentType(
            "rover_upgrades",
            builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The gas in a rover item's fuel cell tank. Absent is empty. */
    public static final Supplier<DataComponentType<com.redplanet.gas.GasStack>> ROVER_FUEL = COMPONENTS.registerComponentType(
            "rover_fuel",
            builder -> builder.persistent(com.redplanet.gas.GasStack.CODEC)
                    .networkSynchronized(com.redplanet.gas.GasStack.STREAM_CODEC));

    /** A rocket item's methane and oxygen, so picking a rocket up keeps its fuel. Absent is empty. */
    public static final Supplier<DataComponentType<com.redplanet.rocket.RocketEntity.Propellant>> ROCKET_PROPELLANT =
            COMPONENTS.registerComponentType("rocket_propellant",
                    builder -> builder.persistent(com.redplanet.rocket.RocketEntity.Propellant.CODEC)
                            .networkSynchronized(com.redplanet.rocket.RocketEntity.Propellant.STREAM_CODEC));

    /** The dust on a rover item's roof panel, 0 to 3. Absent is clean. */
    public static final Supplier<DataComponentType<Integer>> ROVER_DUST = COMPONENTS.registerComponentType(
            "rover_dust",
            builder -> builder.persistent(Codec.intRange(0, 3)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The hangar controller a hangar remote or remote panel works. */
    public static final Supplier<DataComponentType<net.minecraft.core.GlobalPos>> HANGAR_LINK = COMPONENTS.registerComponentType(
            "hangar_link",
            builder -> builder.persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}

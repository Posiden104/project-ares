package com.redplanet.block;

import com.redplanet.RedPlanet;
import com.redplanet.machine.ChargeControllerBlockEntity;
import com.redplanet.machine.LampBlock;
import com.redplanet.machine.battery.BatteryBlockEntity;
import com.redplanet.machine.OxygenGeneratorBlockEntity;
import com.redplanet.machine.RtgBlockEntity;
import com.redplanet.machine.SolarPanelBlockEntity;
import com.redplanet.machine.fabricator.FabricatorBlockEntity;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Block entity types. */
public final class RedPlanetBlockEntities {
    private RedPlanetBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RedPlanet.MOD_ID);

    public static final Supplier<BlockEntityType<SupplyLockerBlockEntity>> SUPPLY_LOCKER = BLOCK_ENTITY_TYPES.register(
            "supply_locker",
            // null: no data fixer type. Mods have none, and this is what every modded type passes.
            () -> BlockEntityType.Builder.of(SupplyLockerBlockEntity::new, RedPlanetBlocks.SUPPLY_LOCKER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<RtgBlockEntity>> RTG = BLOCK_ENTITY_TYPES.register(
            "rtg",
            () -> BlockEntityType.Builder.of(RtgBlockEntity::new, RedPlanetBlocks.RTG.get(),
                    RedPlanetBlocks.URANIUM_RTG.get()).build(null));

    public static final Supplier<BlockEntityType<OxygenGeneratorBlockEntity>> OXYGEN_GENERATOR = BLOCK_ENTITY_TYPES.register(
            "oxygen_generator",
            () -> BlockEntityType.Builder.of(OxygenGeneratorBlockEntity::new, RedPlanetBlocks.OXYGEN_GENERATOR.get())
                    .build(null));

    public static final Supplier<BlockEntityType<FabricatorBlockEntity>> FABRICATOR = BLOCK_ENTITY_TYPES.register(
            "fabricator",
            () -> BlockEntityType.Builder.of(FabricatorBlockEntity::new, RedPlanetBlocks.FABRICATOR.get()).build(null));

    public static final Supplier<BlockEntityType<RecyclerBlockEntity>> RECYCLER = BLOCK_ENTITY_TYPES.register(
            "recycler",
            () -> BlockEntityType.Builder.of(RecyclerBlockEntity::new, RedPlanetBlocks.RECYCLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.recycler.MotorDriveBlock.Entity>> MOTOR_DRIVE =
            BLOCK_ENTITY_TYPES.register("motor_drive", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.recycler.MotorDriveBlock.Entity::new, RedPlanetBlocks.MOTOR_DRIVE.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.tier2.AssemblerBlockEntity>> ASSEMBLER =
            BLOCK_ENTITY_TYPES.register("assembler", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.tier2.AssemblerBlockEntity::new, RedPlanetBlocks.ASSEMBLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.tier2.MillBlockEntity>> RECLAMATION_MILL =
            BLOCK_ENTITY_TYPES.register("reclamation_mill", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.tier2.MillBlockEntity::new, RedPlanetBlocks.RECLAMATION_MILL.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.workbench.SuitWorkbenchBlockEntity>> SUIT_WORKBENCH =
            BLOCK_ENTITY_TYPES.register("suit_workbench", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.workbench.SuitWorkbenchBlockEntity::new, RedPlanetBlocks.SUIT_WORKBENCH.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.hangar.HangarBlockEntity>> HANGAR =
            BLOCK_ENTITY_TYPES.register("hangar_controller", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.hangar.HangarBlockEntity::new, RedPlanetBlocks.HANGAR_CONTROLLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.drill.DrillRigBlockEntity>> DRILL_RIG =
            BLOCK_ENTITY_TYPES.register("drill_rig", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.drill.DrillRigBlockEntity::new, RedPlanetBlocks.DRILL_RIG.get()).build(null));

    public static final Supplier<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL = BLOCK_ENTITY_TYPES.register(
            "solar_panel",
            () -> BlockEntityType.Builder.of(SolarPanelBlockEntity::new, RedPlanetBlocks.SOLAR_PANEL.get(),
                    RedPlanetBlocks.ADVANCED_SOLAR_PANEL.get()).build(null));

    public static final Supplier<BlockEntityType<BatteryBlockEntity>> BATTERY = BLOCK_ENTITY_TYPES.register(
            "battery",
            () -> BlockEntityType.Builder.of(BatteryBlockEntity::new, RedPlanetBlocks.BATTERY.get()).build(null));

    public static final Supplier<BlockEntityType<ChargeControllerBlockEntity>> CHARGE_CONTROLLER = BLOCK_ENTITY_TYPES.register(
            "charge_controller",
            () -> BlockEntityType.Builder.of(ChargeControllerBlockEntity::new, RedPlanetBlocks.CHARGE_CONTROLLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.rover.ChargingPadBlock.Entity>> CHARGING_PAD = BLOCK_ENTITY_TYPES.register(
            "charging_pad",
            () -> BlockEntityType.Builder.of(com.redplanet.rover.ChargingPadBlock.Entity::new, RedPlanetBlocks.CHARGING_PAD.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.prefab.PrefabKitBlockEntity>> PREFAB_KIT = BLOCK_ENTITY_TYPES.register(
            "prefab_kit",
            () -> BlockEntityType.Builder.of(com.redplanet.prefab.PrefabKitBlockEntity::new, RedPlanetBlocks.PREFAB_KIT.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.WeatherStationBlock.Entity>> WEATHER_STATION =
            BLOCK_ENTITY_TYPES.register("weather_station", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.WeatherStationBlock.Entity::new, RedPlanetBlocks.WEATHER_STATION.get()).build(null));
    public static final Supplier<BlockEntityType<com.redplanet.machine.PanelSweeperBlock.Entity>> PANEL_SWEEPER =
            BLOCK_ENTITY_TYPES.register("panel_sweeper", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.PanelSweeperBlock.Entity::new, RedPlanetBlocks.PANEL_SWEEPER.get()).build(null));
    public static final Supplier<BlockEntityType<LampBlock.Entity>> LAMP = BLOCK_ENTITY_TYPES.register(
            "lamp",
            () -> BlockEntityType.Builder.of(LampBlock.Entity::new, RedPlanetBlocks.LAMP.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.ResistorBlockEntity>> RESISTOR = BLOCK_ENTITY_TYPES.register(
            "resistor",
            () -> BlockEntityType.Builder.of(com.redplanet.machine.ResistorBlockEntity::new, RedPlanetBlocks.RESISTOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.habitat.AirMonitorBlockEntity>> AIR_MONITOR =
            BLOCK_ENTITY_TYPES.register("air_monitor", () -> BlockEntityType.Builder.of(
                    com.redplanet.habitat.AirMonitorBlockEntity::new, RedPlanetBlocks.AIR_MONITOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.habitat.Co2ScrubberBlockEntity>> CO2_SCRUBBER =
            BLOCK_ENTITY_TYPES.register("co2_scrubber", () -> BlockEntityType.Builder.of(
                    com.redplanet.habitat.Co2ScrubberBlockEntity::new, RedPlanetBlocks.CO2_SCRUBBER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.BottleFillerBlockEntity>> BOTTLE_FILLER =
            BLOCK_ENTITY_TYPES.register("bottle_filler", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.BottleFillerBlockEntity::new, RedPlanetBlocks.BOTTLE_FILLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.beacon.SignalBeaconBlockEntity>> SIGNAL_BEACON =
            BLOCK_ENTITY_TYPES.register("signal_beacon", () -> BlockEntityType.Builder.of(
                    com.redplanet.beacon.SignalBeaconBlockEntity::new, RedPlanetBlocks.SIGNAL_BEACON.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.habitat.SupplyVentBlockEntity>> SUPPLY_VENT =
            BLOCK_ENTITY_TYPES.register("supply_vent", () -> BlockEntityType.Builder.of(
                    com.redplanet.habitat.SupplyVentBlockEntity::new, RedPlanetBlocks.SUPPLY_VENT.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.habitat.GasTankBlockEntity>> GAS_TANK =
            BLOCK_ENTITY_TYPES.register("gas_tank", () -> BlockEntityType.Builder.of(
                    com.redplanet.habitat.GasTankBlockEntity::new,
                    RedPlanetBlocks.HYDROGEN_TANK.get(), RedPlanetBlocks.METHANE_TANK.get(),
                    RedPlanetBlocks.METHANE_PROPELLANT_TANK.get(), RedPlanetBlocks.OXYGEN_PROPELLANT_TANK.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.water.IceMelterBlockEntity>> ICE_MELTER =
            BLOCK_ENTITY_TYPES.register("ice_melter", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.water.IceMelterBlockEntity::new, RedPlanetBlocks.ICE_MELTER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.water.ElectrolyzerBlockEntity>> ELECTROLYZER =
            BLOCK_ENTITY_TYPES.register("electrolyzer", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.water.ElectrolyzerBlockEntity::new, RedPlanetBlocks.ELECTROLYZER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.water.SabatierReactorBlockEntity>> SABATIER_REACTOR =
            BLOCK_ENTITY_TYPES.register("sabatier_reactor", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.water.SabatierReactorBlockEntity::new, RedPlanetBlocks.SABATIER_REACTOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.MethaneGeneratorBlockEntity>> METHANE_GENERATOR =
            BLOCK_ENTITY_TYPES.register("methane_generator", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.MethaneGeneratorBlockEntity::new, RedPlanetBlocks.METHANE_GENERATOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.water.AlgaeBioreactorBlockEntity>> ALGAE_BIOREACTOR =
            BLOCK_ENTITY_TYPES.register("algae_bioreactor", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.water.AlgaeBioreactorBlockEntity::new, RedPlanetBlocks.ALGAE_BIOREACTOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.habitat.StorageTankBlockEntity>> STORAGE_TANK =
            BLOCK_ENTITY_TYPES.register("storage_tank", () -> BlockEntityType.Builder.of(
                    com.redplanet.habitat.StorageTankBlockEntity::new, RedPlanetBlocks.STORAGE_TANK.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.display.DisplayPanelBlockEntity>> DISPLAY_PANEL =
            BLOCK_ENTITY_TYPES.register("display_panel", () -> BlockEntityType.Builder.of(
                    com.redplanet.display.DisplayPanelBlockEntity::new, RedPlanetBlocks.DISPLAY_PANEL.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.machine.hangar.HangarRemotePanelBlockEntity>> HANGAR_REMOTE_PANEL =
            BLOCK_ENTITY_TYPES.register("hangar_remote_panel", () -> BlockEntityType.Builder.of(
                    com.redplanet.machine.hangar.HangarRemotePanelBlockEntity::new, RedPlanetBlocks.HANGAR_REMOTE_PANEL.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.habitat.AirlockControllerBlockEntity>> AIRLOCK_CONTROLLER =
            BLOCK_ENTITY_TYPES.register("airlock_controller", () -> BlockEntityType.Builder.of(
                    com.redplanet.habitat.AirlockControllerBlockEntity::new, RedPlanetBlocks.AIRLOCK_CONTROLLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.crash.EmergencyOxygenTankBlockEntity>> EMERGENCY_OXYGEN_TANK =
            BLOCK_ENTITY_TYPES.register("emergency_oxygen_tank", () -> BlockEntityType.Builder.of(
                    com.redplanet.crash.EmergencyOxygenTankBlockEntity::new, RedPlanetBlocks.EMERGENCY_OXYGEN_TANK.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.rocket.LaunchPadBlockEntity>> LAUNCH_PAD =
            BLOCK_ENTITY_TYPES.register("launch_pad", () -> BlockEntityType.Builder.of(
                    com.redplanet.rocket.LaunchPadBlockEntity::new, RedPlanetBlocks.LAUNCH_PAD.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.rocket.LandingBeaconBlockEntity>> LANDING_BEACON =
            BLOCK_ENTITY_TYPES.register("landing_beacon", () -> BlockEntityType.Builder.of(
                    com.redplanet.rocket.LandingBeaconBlockEntity::new, RedPlanetBlocks.LANDING_BEACON.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.rocket.FuelLoaderBlockEntity>> FUEL_LOADER =
            BLOCK_ENTITY_TYPES.register("fuel_loader", () -> BlockEntityType.Builder.of(
                    com.redplanet.rocket.FuelLoaderBlockEntity::new, RedPlanetBlocks.FUEL_LOADER.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.rocket.PropellantTestStandBlockEntity>> PROPELLANT_TEST_STAND =
            BLOCK_ENTITY_TYPES.register("propellant_test_stand", () -> BlockEntityType.Builder.of(
                    com.redplanet.rocket.PropellantTestStandBlockEntity::new, RedPlanetBlocks.PROPELLANT_TEST_STAND.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.mainframe.MainframeTerminalBlockEntity>> MAINFRAME_TERMINAL =
            BLOCK_ENTITY_TYPES.register("mainframe_terminal", () -> BlockEntityType.Builder.of(
                    com.redplanet.mainframe.MainframeTerminalBlockEntity::new, RedPlanetBlocks.MAINFRAME_TERMINAL.get()).build(null));

    public static final Supplier<BlockEntityType<com.redplanet.mainframe.MainframePortBlockEntity>> MAINFRAME_POWER_PORT =
            BLOCK_ENTITY_TYPES.register("mainframe_power_port", () -> BlockEntityType.Builder.of(
                    com.redplanet.mainframe.MainframePortBlockEntity::new, RedPlanetBlocks.MAINFRAME_POWER_PORT.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCK_ENTITY_TYPES.register(modBus);
    }
}

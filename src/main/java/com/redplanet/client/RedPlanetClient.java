package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.SpaceSuitItem;
import com.redplanet.machine.RedPlanetMenus;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.machine.battery.BatteryItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-side registration. Nothing here affects gameplay. */
// No explicit bus: NeoForge routes each handler by whether its event implements IModBusEvent, and
// naming the bus is deprecated for removal in 21.1.x.
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class RedPlanetClient {
    private RedPlanetClient() {}

    /**
     * The Red Planet's sky.
     *
     * <p>Keyed by the {@code effects} value in the dimension type JSON, not by the dimension id —
     * vanilla looks these up through {@code DimensionType.effectsLocation()}. A dimension whose
     * effects id is not registered silently falls back to the overworld sky, so this must match
     * {@code data/redplanet/dimension_type/the_red_planet.json}.
     */
    @SubscribeEvent
    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(RedPlanet.id("the_red_planet"), new RedPlanetSkyEffects());
        event.register(RedPlanet.id("vanguard"), new VanguardSkyEffects());
        event.register(RedPlanet.id("sentinel"), new VanguardSkyEffects());
    }

    /** Lets a broken suit piece's item model switch to its cracked texture, and the wrench show its mode. */
    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var piece : java.util.List.of(RedPlanetItems.SPACE_SUIT_HELMET, RedPlanetItems.SPACE_SUIT_CHESTPLATE,
                    RedPlanetItems.SPACE_SUIT_LEGGINGS, RedPlanetItems.SPACE_SUIT_BOOTS,
                    RedPlanetItems.FLASHLIGHT_HELMET)) {
                ItemProperties.register(piece.get(), RedPlanet.id("broken"),
                        (stack, level, entity, seed) -> SpaceSuitItem.isBroken(stack) ? 1.0F : 0.0F);
            }
            // The wrench's band follows its mode: 0 items, 1 power, 2 gas, 3 fluids.
            ItemProperties.register(RedPlanetItems.WRENCH.get(), RedPlanet.id("mode"),
                    (stack, level, entity, seed) -> switch (com.redplanet.item.WrenchItem.mode(stack)) {
                        case ITEMS -> 0.0F;
                        case POWER -> 1.0F;
                        case GAS -> 2.0F;
                        case FLUIDS -> 3.0F;
                    });
        });
    }

    @SubscribeEvent
    public static void registerLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RoverModel.LAYER, RoverModel::createLayer);
        event.registerLayerDefinition(PressurisedRoverModel.LAYER, PressurisedRoverModel::createLayer);
        event.registerLayerDefinition(TrailerModel.LAYER, TrailerModel::createLayer);
        event.registerLayerDefinition(RocketModel.LAYER, RocketModel::createLayer);
        event.registerLayerDefinition(RocketModel.SHIP_LAYER, RocketModel::createShipLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.redplanet.weather.RedPlanetEntities.METEOR.get(), MeteorRenderer::new);
        event.registerEntityRenderer(com.redplanet.weather.RedPlanetEntities.ROVER.get(), RoverRenderer::new);
        event.registerEntityRenderer(com.redplanet.weather.RedPlanetEntities.PRESSURISED_ROVER.get(), PressurisedRoverRenderer::new);
        event.registerEntityRenderer(com.redplanet.weather.RedPlanetEntities.BUILT_ROVER.get(), BuiltRoverRenderer::new);
        event.registerEntityRenderer(com.redplanet.weather.RedPlanetEntities.TRAILER.get(), TrailerRenderer::new);
        event.registerEntityRenderer(com.redplanet.weather.RedPlanetEntities.ROCKET.get(), RocketRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.AIR_MONITOR.get(), AirMonitorRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.DISPLAY_PANEL.get(), DisplayPanelRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.PREFAB_KIT.get(), PrefabGhostRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.ASSEMBLER.get(), Tier2MachineRenderer.Assembler::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.DRILL_RIG.get(), DrillRigRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.SUIT_WORKBENCH.get(), SuitWorkbenchRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.HANGAR.get(), HangarRenderer::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.RECLAMATION_MILL.get(), Tier2MachineRenderer.Mill::new);
        event.registerBlockEntityRenderer(com.redplanet.block.RedPlanetBlockEntities.RECYCLER.get(), RecyclerCrankRenderer::new);
    }

    /** The handheld air monitor and the O2 tank draw live text on their screens. */
    @SubscribeEvent
    public static void registerItemExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            private LcdItemRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new LcdItemRenderer();
                }
                return renderer;
            }
        }, RedPlanetItems.HANDHELD_AIR_MONITOR.get(), RedPlanetItems.OXYGEN_TANK.get());
    }

    /** The flat models those two items draw under their text. */
    @SubscribeEvent
    public static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        event.register(LcdItemRenderer.MONITOR_BASE);
        event.register(LcdItemRenderer.TANK_BASE);
        event.register(Tier2MachineRenderer.GANTRY);
        event.register(Tier2MachineRenderer.BEAM);
        event.register(Tier2MachineRenderer.ROLLER);
        event.register(Tier2MachineRenderer.FLYWHEEL);
        event.register(RecyclerCrankRenderer.CRANK);
        event.register(DrillRigRenderer.PIPE);
        event.register(DrillRigRenderer.BIT);
        event.register(DrillRigRenderer.HEAD);
    }

    /** The O2 tank's segmented gauge in inventory slots. */
    @SubscribeEvent
    public static void registerDecorations(net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent event) {
        event.register(RedPlanetItems.OXYGEN_TANK.get(), new TankGaugeDecorator());
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(RedPlanetMenus.FABRICATOR.get(), FabricatorScreen::new);
        event.register(RedPlanetMenus.ORE_SCANNER.get(), OreScannerScreen::new);
        event.register(RedPlanetMenus.RECYCLER.get(), RecyclerScreen::new);
        event.register(RedPlanetMenus.OXYGEN_GENERATOR.get(), OxygenGeneratorScreen::new);
        event.register(RedPlanetMenus.RESISTOR.get(), ResistorScreen::new);
        event.register(RedPlanetMenus.MAINFRAME.get(), MainframeScreen::new);
        event.register(RedPlanetMenus.SUIT_WORKBENCH.get(), SuitWorkbenchScreen::new);
        event.register(RedPlanetMenus.RECLAMATION_MILL.get(), MillScreen::new);
        event.register(RedPlanetMenus.ELECTROLYZER.get(), ElectrolyzerScreen::new);
        event.register(RedPlanetMenus.DRILL_RIG.get(), DrillRigScreen::new);
        event.register(RedPlanetMenus.BOTTLE_FILLER.get(), BottleFillerScreen::new);
        event.register(RedPlanetMenus.HANGAR.get(), HangarScreen::new);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        // A broken helmet's cracked visor: over the world, under every other part of the HUD.
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, RedPlanet.id("visor_crack"), VisorCrackHud::render);
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, RedPlanet.id("oxygen_gauge"), OxygenHud::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, RedPlanet.id("beacon_markers"), BeaconHud::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, RedPlanet.id("visor_compass"), CompassHud::render);
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, RedPlanet.id("rover_dashboard"), RoverHud::render);
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, RedPlanet.id("rocket_panel"), RocketHud::render);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, RedPlanet.id("prefab_materials"), PrefabHud::render);
    }

    /** One-line hints for blocks whose use is not obvious from the name. */
    private static final java.util.Map<net.minecraft.world.item.Item, String> BLOCK_HINTS = new java.util.IdentityHashMap<>();

    @SubscribeEvent
    public static void hintsReady(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.AIRLOCK_CONTROLLER.asItem(), "tooltip.redplanet.airlock_controller");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.MOTOR_DRIVE.asItem(), "tooltip.redplanet.motor_drive");
            BLOCK_HINTS.put(RedPlanetItems.ALGAE.get(), "tooltip.redplanet.algae");
            BLOCK_HINTS.put(RedPlanetItems.BIOPLASTIC.get(), "tooltip.redplanet.bioplastic");
            BLOCK_HINTS.put(RedPlanetItems.ROVER_CHASSIS.get(), "tooltip.redplanet.rover_part");
            BLOCK_HINTS.put(RedPlanetItems.ROVER_WHEEL.get(), "tooltip.redplanet.rover_wheel");
            BLOCK_HINTS.put(RedPlanetItems.ROVER_BATTERY_PACK.get(), "tooltip.redplanet.rover_part");
            BLOCK_HINTS.put(RedPlanetItems.ROVER_CONSOLE.get(), "tooltip.redplanet.rover_console");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.LARGE_ROVER_WHEEL.get().asItem(), "tooltip.redplanet.large_rover_wheel");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.ROVER_SEAT.get().asItem(), "tooltip.redplanet.rover_seat");
            BLOCK_HINTS.put(RedPlanetItems.ROVER_CABIN.get(), "tooltip.redplanet.rover_cabin");
            BLOCK_HINTS.put(RedPlanetItems.ALLOY_ROVER_CHASSIS.get(), "tooltip.redplanet.alloy_rover_chassis");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.HANGAR_DOOR.get().asItem(), "tooltip.redplanet.hangar_door");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.DISPLAY_PANEL.get().asItem(), "tooltip.redplanet.display_panel");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.ALLOY_PLATING.get().asItem(), "tooltip.redplanet.alloy_plating");
            BLOCK_HINTS.put(RedPlanetItems.PRESSURISED_ROVER.get(), "tooltip.redplanet.pressurised_rover");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.PRESSURE_DOOR.asItem(), "tooltip.redplanet.pressure_door");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.RECYCLER.asItem(), "tooltip.redplanet.recycler");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.PALM_READER.asItem(), "tooltip.redplanet.palm_reader");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SIGNAL_WIRE.asItem(), "tooltip.redplanet.signal_wire");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SEALED_SIGNAL_WIRE.asItem(), "tooltip.redplanet.sealed_signal_wire");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SEALED_ACCESS_PANEL.asItem(), "tooltip.redplanet.sealed_access_panel");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SOLAR_SCAFFOLD.asItem(), "tooltip.redplanet.solar_scaffold");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.WEATHER_STATION.asItem(), "tooltip.redplanet.weather_station");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.PANEL_SWEEPER.asItem(), "tooltip.redplanet.panel_sweeper");
            BLOCK_HINTS.put(RedPlanetItems.ORE_SCANNER.get(), "tooltip.redplanet.ore_scanner");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SOLAR_TRACKER.asItem(), "tooltip.redplanet.solar_tracker");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SIGNAL_BEACON.asItem(), "tooltip.redplanet.signal_beacon");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.HANGAR_CONTROLLER.asItem(), "tooltip.redplanet.hangar_controller");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.ANTENNA_DISH.asItem(), "tooltip.redplanet.antenna_dish");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.SALVAGE_PANEL.asItem(), "tooltip.redplanet.salvage_panel");
            BLOCK_HINTS.put(com.redplanet.item.RedPlanetItems.SCRAP_METAL.get(), "tooltip.redplanet.scrap_metal");
            BLOCK_HINTS.put(com.redplanet.item.RedPlanetItems.CIRCUIT_SCRAP.get(), "tooltip.redplanet.circuit_scrap");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.EMERGENCY_LIGHT.asItem(), "tooltip.redplanet.emergency_light");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.HABITAT_WALL_PANEL_TRIM.asItem(), "tooltip.redplanet.habitat_wall_panel_trim");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.PNEUMATIC_DOOR.asItem(), "tooltip.redplanet.pneumatic_door");
            BLOCK_HINTS.put(com.redplanet.block.RedPlanetBlocks.PNEUMATIC_VIEWPORT.asItem(), "tooltip.redplanet.pneumatic_door");
        });
    }

    /** Any block carrying stored power says so. The battery already shows its own, with its capacity. */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.AIR_MONITOR.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.air_monitor").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(RedPlanetItems.NUTRIENT_PASTE.get())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.nutrient_paste").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(RedPlanetItems.HANDHELD_AIR_MONITOR.get())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.handheld_air_monitor").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.CO2_SCRUBBER.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.co2_scrubber").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.DUCT.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.duct").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.SEALED_DUCT.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.sealed_duct").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.SUPPLY_VENT.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.supply_vent").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.STORAGE_TANK.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.storage_tank").withStyle(ChatFormatting.GRAY));
            com.redplanet.gas.GasStack air = event.getItemStack().get(RedPlanetDataComponents.STORED_AIR.get());
            if (air != null) {
                event.getToolTip().add(Component.translatable("tooltip.redplanet.storage_tank.stored",
                        Math.round(air.air() * 100.0 / com.redplanet.Tuning.STORAGE_TANK_CAPACITY),
                        String.format("%.1f", air.air() <= 1.0E-9 ? 0.0 : air.co2() * 100.0 / air.air()))
                        .withStyle(ChatFormatting.AQUA));
            }
        } else if (event.getItemStack().getItem() instanceof net.minecraft.world.item.BlockItem block
                && block.getBlock() instanceof com.redplanet.habitat.GasTankBlock tank) {
            boolean propellant = tank.capacity() > com.redplanet.Tuning.GAS_TANK_CAPACITY;
            event.getToolTip().add(Component.translatable(propellant
                    ? "tooltip.redplanet." + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(tank).getPath()
                    : "tooltip.redplanet.gas_tank").withStyle(ChatFormatting.GRAY));
            com.redplanet.gas.GasStack gas = event.getItemStack().get(RedPlanetDataComponents.STORED_AIR.get());
            if (gas != null) {
                event.getToolTip().add(Component.translatable("tooltip.redplanet.gas_tank.stored",
                        Math.round(gas.get(tank.gas())), Math.round(tank.capacity()),
                        tank.gasLabel()).withStyle(ChatFormatting.AQUA));
            }
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.FUEL_LOADER.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.fuel_loader",
                    String.format("%.0f", com.redplanet.Tuning.PROPELLANT_OXYGEN_PER_METHANE)).withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.PROPELLANT_TEST_STAND.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.propellant_test_stand").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.MAINFRAME_TERMINAL.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.mainframe_terminal").withStyle(ChatFormatting.GRAY));
            java.util.Map<com.redplanet.mainframe.Route, Long> saved =
                    event.getItemStack().get(RedPlanetDataComponents.COURSE_PROGRESS.get());
            if (saved != null) {
                saved.forEach((route, fe) -> event.getToolTip().add(Component.translatable(
                        "tooltip.redplanet.mainframe_terminal.progress", route.title(),
                        String.format("%.1f", Math.min(100.0, fe * 100.0 / route.defaultCost()))).withStyle(ChatFormatting.AQUA)));
            }
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.MAINFRAME_CASING.asItem())
                || event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.MAINFRAME_GLASS.asItem())
                || event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.MAINFRAME_POWER_PORT.asItem())
                || event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.LAUNCH_PAD.asItem())
                || event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.LANDING_BEACON.asItem())
                || event.getItemStack().is(com.redplanet.item.RedPlanetItems.BLANK_DATA_CHIP.get())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet."
                    + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).getPath())
                    .withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().getItem() instanceof net.minecraft.world.item.BlockItem block
                && block.getBlock() instanceof com.redplanet.power.CableBlock cable) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.cable.throughput", cable.throughput())
                    .withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.FLUID_PIPE.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.fluid_pipe").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.SEALED_FLUID_PIPE.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.sealed_fluid_pipe").withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.ICE_MELTER.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.ice_melter",
                    com.redplanet.Tuning.ICE_MELTER_COST_PER_TICK).withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.ELECTROLYZER.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.electrolyzer",
                    com.redplanet.Tuning.ELECTROLYZER_COST_PER_TICK).withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.SABATIER_REACTOR.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.sabatier_reactor",
                    com.redplanet.Tuning.SABATIER_COST_PER_TICK).withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.METHANE_GENERATOR.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.methane_generator",
                    com.redplanet.Tuning.METHANE_GENERATOR_OUTPUT_PER_TICK).withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(com.redplanet.block.RedPlanetBlocks.ALGAE_BIOREACTOR.asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.algae_bioreactor",
                    com.redplanet.Tuning.BIOREACTOR_LIGHT_COST_PER_TICK).withStyle(ChatFormatting.GRAY));
        } else if (event.getItemStack().is(RedPlanetItems.CO2_FILTER.get())) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.co2_filter").withStyle(ChatFormatting.GRAY));
        } else {
            String hint = BLOCK_HINTS.get(event.getItemStack().getItem());
            if (hint != null) {
                event.getToolTip().add(Component.translatable(hint).withStyle(ChatFormatting.GRAY));
            }
        }
        Integer stored = event.getItemStack().get(RedPlanetDataComponents.STORED_ENERGY.get());
        if (stored != null && !(event.getItemStack().getItem() instanceof BatteryItem)) {
            event.getToolTip().add(Component.translatable("tooltip.redplanet.stored_power", stored)
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}

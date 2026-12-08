package com.redplanet.block;

import com.redplanet.RedPlanet;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** One tab for everything this mod adds. */
public final class RedPlanetCreativeTab {
    private RedPlanetCreativeTab() {}

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RedPlanet.MOD_ID);

    /** Listed in play order: the wreck, then machines, then the ground and what is in it. */
    private static final List<Supplier<? extends ItemLike>> CONTENTS = List.of(
            RedPlanetBlocks.HULL_PLATING,
            RedPlanetBlocks.HULL_PLATING_STAIRS,
            RedPlanetBlocks.HULL_PLATING_SLAB,
            RedPlanetBlocks.HULL_PLATING_WALL,
            RedPlanetBlocks.SCORCHED_HULL_PLATING,
            RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS,
            RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB,
            RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL,
            RedPlanetBlocks.RIBBED_HULL_PLATING,
            RedPlanetBlocks.RIBBED_HULL_PLATING_STAIRS,
            RedPlanetBlocks.RIBBED_HULL_PLATING_SLAB,
            RedPlanetBlocks.RIBBED_HULL_PLATING_WALL,
            RedPlanetBlocks.RIVETED_HULL_PLATING,
            RedPlanetBlocks.RIVETED_HULL_PLATING_STAIRS,
            RedPlanetBlocks.RIVETED_HULL_PLATING_SLAB,
            RedPlanetBlocks.RIVETED_HULL_PLATING_WALL,
            RedPlanetBlocks.HABITAT_WALL_PANEL,
            RedPlanetBlocks.HABITAT_WALL_PANEL_SEAM,
            RedPlanetBlocks.HABITAT_WALL_PANEL_TRIM,
            RedPlanetBlocks.REINFORCED_BULKHEAD,
            RedPlanetBlocks.TORN_HULL_PLATING,
            RedPlanetBlocks.HULL_FRAME,
            RedPlanetBlocks.CRACKED_VIEWPORT,
            RedPlanetBlocks.CRYO_BUNK,
            RedPlanetBlocks.SUPPLY_LOCKER,
            RedPlanetBlocks.SHIP_DOOR,
            RedPlanetBlocks.PRESSURE_DOOR,
            RedPlanetBlocks.BULKHEAD_VIEWPORT,
            RedPlanetBlocks.PNEUMATIC_DOOR,
            RedPlanetBlocks.PNEUMATIC_VIEWPORT,
            RedPlanetBlocks.AIRLOCK_CONTROLLER,
            RedPlanetBlocks.PALM_READER,
            RedPlanetBlocks.VENT,
            RedPlanetBlocks.AIR_MONITOR,
            RedPlanetItems.HANDHELD_AIR_MONITOR,
            RedPlanetItems.ORE_SCANNER,
            RedPlanetBlocks.CO2_SCRUBBER,
            RedPlanetBlocks.DUCT,
            RedPlanetBlocks.SUPPLY_VENT,
            RedPlanetBlocks.STORAGE_TANK,
            RedPlanetBlocks.HYDROGEN_TANK,
            RedPlanetBlocks.METHANE_TANK,
            RedPlanetBlocks.FLUID_PIPE,
            RedPlanetBlocks.ICE_MELTER,
            RedPlanetBlocks.ELECTROLYZER,
            RedPlanetBlocks.ALGAE_BIOREACTOR,
            RedPlanetBlocks.SABATIER_REACTOR,
            RedPlanetBlocks.METHANE_GENERATOR,
            RedPlanetItems.CO2_FILTER,
            RedPlanetBlocks.MACHINE_BLOCK,
            RedPlanetItems.COPPER_WIRE,
            RedPlanetItems.SILICA,
            RedPlanetItems.TECH_FABRIC,
            RedPlanetItems.SILICON_WAFER,
            RedPlanetItems.CIRCUIT_BOARD,
            RedPlanetItems.MICROPROCESSOR,
            RedPlanetItems.MOTOR,
            RedPlanetBlocks.OXYGEN_GENERATOR,
            RedPlanetBlocks.FABRICATOR,
            RedPlanetBlocks.RECYCLER,
            RedPlanetBlocks.MOTOR_DRIVE,
            RedPlanetBlocks.ASSEMBLER,
            RedPlanetBlocks.RECLAMATION_MILL,
            RedPlanetBlocks.SUIT_WORKBENCH,
            RedPlanetBlocks.DRILL_RIG,
            RedPlanetBlocks.HANGAR_CONTROLLER,
            RedPlanetBlocks.SOLAR_PANEL,
            RedPlanetBlocks.ADVANCED_SOLAR_PANEL,
            RedPlanetBlocks.SOLAR_SCAFFOLD,
            RedPlanetBlocks.SOLAR_TRACKER,
            RedPlanetBlocks.SIGNAL_BEACON,
            RedPlanetBlocks.ANTENNA_DISH,
            RedPlanetBlocks.RTG,
            RedPlanetBlocks.BROKEN_RTG,
            RedPlanetBlocks.CABLE,
            RedPlanetBlocks.COPPER_CABLE,
            RedPlanetBlocks.SEALED_ACCESS_PANEL,
            RedPlanetBlocks.SIGNAL_WIRE,
            RedPlanetBlocks.CHARGE_CONTROLLER,
            RedPlanetBlocks.BATTERY,
            RedPlanetBlocks.LAMP,
            RedPlanetBlocks.WEATHER_STATION,
            RedPlanetBlocks.PANEL_SWEEPER,
            RedPlanetItems.BATTERY_CELL,
            RedPlanetBlocks.RESISTOR,
            RedPlanetBlocks.GLOW_STICK,
            RedPlanetItems.FLASHLIGHT,
            RedPlanetItems.WRENCH,
            RedPlanetItems.ROVER,
            RedPlanetItems.PRESSURISED_ROVER,
            RedPlanetItems.ROVER_CHASSIS,
            RedPlanetItems.ROVER_WHEEL,
            RedPlanetItems.ROVER_BATTERY_PACK,
            RedPlanetItems.ROVER_CONSOLE,
            RedPlanetItems.ROVER_CABIN,
            RedPlanetBlocks.LARGE_ROVER_WHEEL,
            RedPlanetBlocks.ROVER_SEAT,
            RedPlanetBlocks.CHARGING_PAD,
            RedPlanetBlocks.REGOLITH,
            RedPlanetBlocks.HABITAT_SOIL,
            RedPlanetBlocks.RUST_STONE,
            RedPlanetBlocks.RUST_STONE_STAIRS,
            RedPlanetBlocks.RUST_STONE_SLAB,
            RedPlanetBlocks.RUST_STONE_WALL,
            RedPlanetBlocks.RUST_COBBLESTONE,
            RedPlanetBlocks.RUST_COBBLESTONE_STAIRS,
            RedPlanetBlocks.RUST_COBBLESTONE_SLAB,
            RedPlanetBlocks.RUST_COBBLESTONE_WALL,
            RedPlanetBlocks.RUST_STONE_BRICKS,
            RedPlanetBlocks.RUST_STONE_BRICK_STAIRS,
            RedPlanetBlocks.RUST_STONE_BRICK_SLAB,
            RedPlanetBlocks.RUST_STONE_BRICK_WALL,
            RedPlanetBlocks.RUST_STONE_TILES,
            RedPlanetBlocks.RUST_STONE_TILE_STAIRS,
            RedPlanetBlocks.RUST_STONE_TILE_SLAB,
            RedPlanetBlocks.RUST_STONE_TILE_WALL,
            RedPlanetBlocks.RUST_STONE_PILLAR,
            RedPlanetBlocks.CHISELED_RUST_STONE,
            RedPlanetBlocks.SINTERED_REGOLITH_BRICKS,
            RedPlanetBlocks.SINTERED_REGOLITH_BRICK_STAIRS,
            RedPlanetBlocks.SINTERED_REGOLITH_BRICK_SLAB,
            RedPlanetBlocks.SINTERED_REGOLITH_BRICK_WALL,
            RedPlanetBlocks.HEMATITE_ORE,
            RedPlanetBlocks.ILMENITE_ORE,
            RedPlanetBlocks.COPPER_ORE,
            RedPlanetBlocks.STAINED_RUST_STONE,
            RedPlanetBlocks.SILICA_DEPOSIT,
            RedPlanetBlocks.DENSE_ROCK,
            RedPlanetBlocks.DENSE_STONE,
            RedPlanetBlocks.DENSE_REGOLITH,
            RedPlanetBlocks.LOOSE_REGOLITH,
            RedPlanetBlocks.PERMAFROST,
            RedPlanetItems.SPACE_SUIT_HELMET,
            RedPlanetItems.SPACE_SUIT_CHESTPLATE,
            RedPlanetItems.SPACE_SUIT_LEGGINGS,
            RedPlanetItems.SPACE_SUIT_BOOTS,
            RedPlanetItems.UPGRADE_HELMET_LIGHTS,
            RedPlanetItems.UPGRADE_AIR_ANALYZER,
            RedPlanetItems.UPGRADE_TWIN_TANKS,
            RedPlanetItems.UPGRADE_REBREATHER,
            RedPlanetItems.UPGRADE_MAGNETIC_PICKUP,
            RedPlanetItems.UPGRADE_JUMP_JET,
            RedPlanetItems.UPGRADE_HUD_COMPASS,
            RedPlanetItems.UPGRADE_SERVO_JOINTS,
            RedPlanetItems.UPGRADE_GRAVITY_BOOTS,
            RedPlanetItems.UPGRADE_SHOCK_ABSORBERS,
            RedPlanetItems.UPGRADE_ARMOR_PLATING,
            RedPlanetItems.UPGRADE_GRIT_SEALS,
            RedPlanetItems.UPGRADE_ABLATIVE_PLATING,
            RedPlanetItems.UPGRADE_LATTICE_PLATING,
            RedPlanetItems.OXYGEN_TANK,
            RedPlanetItems.SUIT_REPAIR_KIT,
            RedPlanetItems.RAW_TITANIUM,
            RedPlanetItems.TITANIUM_INGOT,
            RedPlanetItems.TITANIUM_PICKAXE,
            RedPlanetItems.TITANIUM_SHOVEL,
            RedPlanetItems.KNIFE,
            RedPlanetItems.TITANIUM_KNIFE,
            RedPlanetItems.NUTRIENT_BAR,
            RedPlanetItems.ALGAE,
            RedPlanetBlocks.SCORCHED_REGOLITH,
            RedPlanetBlocks.IMPACT_SLAG,
            RedPlanetBlocks.DEAD_CONSOLE,
            RedPlanetBlocks.FLICKERING_CONSOLE,
            RedPlanetBlocks.CABLE_BUNDLE,
            RedPlanetBlocks.EMERGENCY_LIGHT,
            RedPlanetBlocks.WRECKED_SEAT,
            RedPlanetBlocks.SPARKING_WIRE,
            RedPlanetBlocks.SHIP_DEBRIS,
            RedPlanetBlocks.OXYGEN_LEAK_VENT,
            RedPlanetBlocks.EMERGENCY_OXYGEN_TANK,
            RedPlanetBlocks.DAMAGED_AIRLOCK_DOOR,
            RedPlanetBlocks.SALVAGE_PANEL,
            RedPlanetBlocks.BLACK_BOX_RECORDER,
            RedPlanetItems.SCRAP_METAL,
            RedPlanetItems.CIRCUIT_SCRAP);

    public static final Supplier<CreativeModeTab> MAIN = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.redplanet"))
                    .icon(() -> new ItemStack(RedPlanetBlocks.HULL_PLATING.get()))
                    .displayItems((parameters, output) -> {
                        CONTENTS.forEach(entry -> output.accept(entry.get()));
                        // One kit per shipped blueprint, after the rover and its pad.
                        for (net.minecraft.resources.ResourceLocation blueprint : com.redplanet.prefab.Prefabs.SHIPPED) {
                            output.accept(com.redplanet.prefab.PrefabKitItem.of(RedPlanetBlocks.PREFAB_KIT.asItem(), blueprint));
                        }
                    })
                    .build());

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}

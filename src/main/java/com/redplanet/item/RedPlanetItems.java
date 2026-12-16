package com.redplanet.item;

import com.redplanet.RedPlanet;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Items that are not just a block's item form. */
public final class RedPlanetItems {
    private RedPlanetItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RedPlanet.MOD_ID);

    /** What ilmenite ore breaks into. Smelts to a titanium ingot. */
    public static final DeferredItem<Item> RAW_TITANIUM = ITEMS.registerSimpleItem("raw_titanium");

    /**
     * Titanium: the planet's own structural metal. Tagged {@code c:ingots/titanium} so other mods that
     * use titanium accept it.
     */
    public static final DeferredItem<Item> TITANIUM_INGOT = ITEMS.registerSimpleItem("titanium_ingot");

    // --- Electronics ---

    /** What a silica deposit breaks into. Wafers, and with copper wire, redstone. */
    public static final DeferredItem<Item> SILICA = ITEMS.registerSimpleItem("silica");
    /** Glass-fibre cloth woven with copper thread: what space suit pieces are sewn from. */
    public static final DeferredItem<Item> TECH_FABRIC = ITEMS.registerSimpleItem("tech_fabric");

    /** Two silica, slowly refined. The bottleneck for circuit boards. */
    public static final DeferredItem<Item> SILICON_WAFER = ITEMS.registerSimpleItem("silicon_wafer");

    /** Six from a copper ingot: the cheap part of every circuit and motor. */
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerSimpleItem("copper_wire");

    /** Wire, a wafer and iron. The machines that think need one. */
    public static final DeferredItem<Item> CIRCUIT_BOARD = ITEMS.registerSimpleItem("circuit_board");

    /**
     * A board, wafers and fine wire, made on the precision assembler: the brains of the tier 2 machines
     * and the suit upgrades that think for themselves.
     */
    public static final DeferredItem<Item> MICROPROCESSOR = ITEMS.registerSimpleItem("microprocessor");

    /** Wire wound on iron, with a titanium shaft. For the machines to come that move. */
    public static final DeferredItem<Item> MOTOR = ITEMS.registerSimpleItem("motor");

    /** Salvaged from the wreck and ship debris. The repair material for the damaged airlock door. */
    public static final DeferredItem<Item> SCRAP_METAL = ITEMS.registerSimpleItem("scrap_metal");

    /** Rare salvage: an early-crafting part from the wreck. */
    public static final DeferredItem<Item> CIRCUIT_SCRAP = ITEMS.registerSimpleItem("circuit_scrap");

    // --- Space suit ---

    public static final DeferredItem<SpaceSuitItem> SPACE_SUIT_HELMET = ITEMS.registerItem(
            "space_suit_helmet", props -> new SpaceSuitItem(ArmorItem.Type.HELMET, props));
    /** Has the slot for an O2 tank. */
    public static final DeferredItem<SpaceSuitItem> SPACE_SUIT_CHESTPLATE = ITEMS.registerItem(
            "space_suit_chestplate", props -> new SpaceSuitItem(ArmorItem.Type.CHESTPLATE, props));
    public static final DeferredItem<SpaceSuitItem> SPACE_SUIT_LEGGINGS = ITEMS.registerItem(
            "space_suit_leggings", props -> new SpaceSuitItem(ArmorItem.Type.LEGGINGS, props));
    public static final DeferredItem<SpaceSuitItem> SPACE_SUIT_BOOTS = ITEMS.registerItem(
            "space_suit_boots", props -> new SpaceSuitItem(ArmorItem.Type.BOOTS, props));

    /** Fits in the suit chest piece. Made empty; filled in an oxygen generator's tank slots. */
    public static final DeferredItem<OxygenTankItem> OXYGEN_TANK = ITEMS.registerItem("oxygen_tank", OxygenTankItem::new);

    /** Hold it to read the air around you on its screen. */
    public static final DeferredItem<HandheldAirMonitorItem> HANDHELD_AIR_MONITOR = ITEMS.registerItem(
            "handheld_air_monitor", props -> new HandheldAirMonitorItem(props.stacksTo(1)));

    /** Points the way to the nearest block of a chosen ore. */
    public static final DeferredItem<OreScannerItem> ORE_SCANNER = ITEMS.registerItem(
            "ore_scanner", props -> new OreScannerItem(props.stacksTo(1)));

    /** Fits in a CO2 scrubber; wears as it takes CO2 out of the air, and breaks when spent. */
    public static final DeferredItem<Item> CO2_FILTER = ITEMS.registerItem(
            "co2_filter", props -> new Item(props.durability(com.redplanet.Tuning.FILTER_DURABILITY)));

    /** Fully repairs one suit piece. */
    public static final DeferredItem<SuitRepairKitItem> SUIT_REPAIR_KIT = ITEMS.registerItem(
            "suit_repair_kit", props -> new SuitRepairKitItem(props.stacksTo(16)));

    /** Fresh cells for a worn battery. */
    public static final DeferredItem<BatteryCellItem> BATTERY_CELL = ITEMS.registerItem(
            "battery_cell", props -> new BatteryCellItem(props.stacksTo(16)));

    /** Sets machine faces and picks machines up. Tagged {@code c:tools/wrench}, like every tech mod's wrench. */
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.registerItem(
            "wrench", props -> new WrenchItem(props.durability(com.redplanet.Tuning.WRENCH_DURABILITY)));

    // --- Suit upgrades: fitted at a suit workbench. See SuitUpgrade. ---

    public static final DeferredItem<SuitUpgradeItem> UPGRADE_HELMET_LIGHTS = upgrade("suit_upgrade_helmet_lights");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_AIR_ANALYZER = upgrade("suit_upgrade_air_analyzer");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_TWIN_TANKS = upgrade("suit_upgrade_twin_tanks");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_REBREATHER = upgrade("suit_upgrade_rebreather");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_SERVO_JOINTS = upgrade("suit_upgrade_servo_joints");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_GRAVITY_BOOTS = upgrade("suit_upgrade_gravity_boots");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_SHOCK_ABSORBERS = upgrade("suit_upgrade_shock_absorbers");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_ARMOR_PLATING = upgrade("suit_upgrade_armor_plating");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_GRIT_SEALS = upgrade("suit_upgrade_grit_seals");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_ABLATIVE_PLATING = upgrade("suit_upgrade_ablative_plating");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_LATTICE_PLATING = upgrade("suit_upgrade_lattice_plating");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_JUMP_JET = upgrade("suit_upgrade_jump_jet");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_HUD_COMPASS = upgrade("suit_upgrade_hud_compass");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_MAGNETIC_PICKUP = upgrade("suit_upgrade_magnetic_pickup");
    public static final DeferredItem<SuitUpgradeItem> UPGRADE_AUTO_FEEDER = upgrade("suit_upgrade_auto_feeder");

    private static DeferredItem<SuitUpgradeItem> upgrade(String name) {
        return ITEMS.registerItem(name, props -> new SuitUpgradeItem(props.stacksTo(16)));
    }

    // --- Food ---

    /**
     * Ration bar: a quarter of the hunger bar, but as filling as a feast. Saturation is capped at the
     * hunger level, so this asks for the most there is.
     */
    public static final DeferredItem<Item> NUTRIENT_BAR = ITEMS.registerItem("nutrient_bar", props -> new Item(props
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationModifier(2.0F).build())));

    /**
     * Nutrient paste: food scraps and algae ground down in the recycler. It feeds exactly like a
     * nutrient bar, and a helmet's auto-feeder can feed it to the wearer through the suit.
     */
    public static final DeferredItem<Item> NUTRIENT_PASTE = ITEMS.registerItem("nutrient_paste", props -> new Item(props
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationModifier(2.0F).build())));

    /**
     * Algae, grown in an algae bioreactor: a little food, eaten fast. Compostable. Also fertiliser, fuel
     * for a methane generator, and bioplastic (see {@link AlgaeItem}).
     */
    public static final DeferredItem<Item> ALGAE = ITEMS.registerItem("algae", props -> new AlgaeItem(props
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast().build())));

    /** Bioplastic, pressed from algae in the fabricator: a crafting material (tech fabric). */
    public static final DeferredItem<Item> BIOPLASTIC = ITEMS.registerSimpleItem("bioplastic");

    /** The four parts a hangar builds a rover from (see HangarBlockEntity.PARTS). */
    public static final DeferredItem<Item> ROVER_CHASSIS = ITEMS.registerSimpleItem("rover_chassis");
    /** Also a block, for a rover built by hand. */
    public static final DeferredItem<Item> ROVER_WHEEL = ITEMS.register("rover_wheel",
            () -> new net.minecraft.world.item.BlockItem(com.redplanet.block.RedPlanetBlocks.ROVER_WHEEL.get(), new Item.Properties()));
    public static final DeferredItem<Item> ROVER_BATTERY_PACK = ITEMS.registerSimpleItem("rover_battery_pack");
    /** Also a block: the console a hand-built rover is steered from, and assembled with a wrench. */
    public static final DeferredItem<Item> ROVER_CONSOLE = ITEMS.register("rover_console",
            () -> new net.minecraft.world.item.BlockItem(com.redplanet.block.RedPlanetBlocks.ROVER_CONSOLE.get(), new Item.Properties()));
    /** Added to the four parts, the hangar builds the pressurised rover instead. */
    public static final DeferredItem<Item> ROVER_CABIN = ITEMS.registerSimpleItem("rover_cabin");
    /** In place of the chassis, the hangar builds a lighter, faster rover ({@link com.redplanet.rover.RoverUpgrade#ALLOY}). */
    public static final DeferredItem<Item> ALLOY_ROVER_CHASSIS = ITEMS.registerSimpleItem("alloy_rover_chassis");

    /** Rover upgrades: use on an open or pressurised rover to fit. */
    public static final DeferredItem<com.redplanet.rover.RoverUpgradeItem> ROVER_SOLAR_ROOF = ITEMS.registerItem(
            "rover_solar_roof", props -> new com.redplanet.rover.RoverUpgradeItem(props, com.redplanet.rover.RoverUpgrade.SOLAR));
    public static final DeferredItem<com.redplanet.rover.RoverUpgradeItem> ROVER_FUEL_CELL = ITEMS.registerItem(
            "rover_fuel_cell", props -> new com.redplanet.rover.RoverUpgradeItem(props, com.redplanet.rover.RoverUpgrade.FUEL_CELL));

    /** A two-wheeled cargo trailer, folded up. */
    public static final DeferredItem<com.redplanet.rover.TrailerItem> TRAILER = ITEMS.registerItem(
            "trailer", com.redplanet.rover.TrailerItem::new);

    /** Pumps a hangar bay down and opens its door, or shuts it and fills the bay. */
    public static final DeferredItem<com.redplanet.machine.hangar.HangarRemoteItem> HANGAR_REMOTE = ITEMS.registerItem(
            "hangar_remote", com.redplanet.machine.hangar.HangarRemoteItem::new);

    // --- Aluminium ---

    /** From bauxite ore, high in the mesas. */
    public static final DeferredItem<Item> RAW_BAUXITE = ITEMS.registerSimpleItem("raw_bauxite");
    public static final DeferredItem<Item> ALUMINIUM_INGOT = ITEMS.registerSimpleItem("aluminium_ingot");
    /** Aluminium hardened with titanium, in the fabricator: light rover parts. */
    public static final DeferredItem<Item> ALLOY_INGOT = ITEMS.registerSimpleItem("alloy_ingot");

    // --- Tools ---

    /**
     * Titanium tools: tougher than iron and able to mine what diamond can, since there are no diamonds
     * here.
     */
    public static final net.minecraft.world.item.Tier TITANIUM_TIER = new net.neoforged.neoforge.common.SimpleTier(
            net.minecraft.tags.BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 750, 7.0F, 2.5F, 12,
            () -> net.minecraft.world.item.crafting.Ingredient.of(com.redplanet.RedPlanetTags.INGOTS_TITANIUM));

    public static final DeferredItem<net.minecraft.world.item.PickaxeItem> TITANIUM_PICKAXE = ITEMS.registerItem(
            "titanium_pickaxe", props -> new net.minecraft.world.item.PickaxeItem(TITANIUM_TIER, props.attributes(
                    net.minecraft.world.item.PickaxeItem.createAttributes(TITANIUM_TIER, 1.0F, -2.8F))));

    public static final DeferredItem<net.minecraft.world.item.ShovelItem> TITANIUM_SHOVEL = ITEMS.registerItem(
            "titanium_shovel", props -> new net.minecraft.world.item.ShovelItem(TITANIUM_TIER, props.attributes(
                    net.minecraft.world.item.ShovelItem.createAttributes(TITANIUM_TIER, 1.5F, -3.0F))));

    /** Cuts leaves whole and picks apples. See {@link KnifeItem}. */
    public static final DeferredItem<KnifeItem> KNIFE = ITEMS.registerItem(
            "knife", props -> new KnifeItem(props.durability(com.redplanet.Tuning.KNIFE_DURABILITY)));
    public static final DeferredItem<KnifeItem> TITANIUM_KNIFE = ITEMS.registerItem(
            "titanium_knife", props -> new KnifeItem(props.durability(com.redplanet.Tuning.KNIFE_DURABILITY * 2)));

    // --- Light ---

    public static final DeferredItem<FlashlightItem> FLASHLIGHT = ITEMS.registerItem(
            "flashlight", props -> new FlashlightItem(props.stacksTo(1)));

    public static final DeferredItem<FlashlightHelmetItem> FLASHLIGHT_HELMET = ITEMS.registerItem(
            "flashlight_helmet", FlashlightHelmetItem::new);

    // --- Rover ---

    /** The open rover, folded up. Use it on the ground to set it down. */
    public static final DeferredItem<com.redplanet.rover.RoverItem> ROVER = ITEMS.registerItem(
            "rover", com.redplanet.rover.RoverItem::open);

    /** The pressurised rover, folded up: a cabin with air, seats for four and a bunk. */
    public static final DeferredItem<com.redplanet.rover.RoverItem> PRESSURISED_ROVER = ITEMS.registerItem(
            "pressurised_rover", com.redplanet.rover.RoverItem::pressurised);

    /** What a wrecked rover leaves: a hangar repairs it. */
    public static final DeferredItem<com.redplanet.rover.WreckedRoverItem> WRECKED_ROVER = ITEMS.registerItem(
            "wrecked_rover", props -> new com.redplanet.rover.WreckedRoverItem(props, () -> ROVER.get()));
    public static final DeferredItem<com.redplanet.rover.WreckedRoverItem> WRECKED_PRESSURISED_ROVER = ITEMS.registerItem(
            "wrecked_pressurised_rover", props -> new com.redplanet.rover.WreckedRoverItem(props, () -> PRESSURISED_ROVER.get()));

    // --- Astrogation Mainframe and rocket parts (R3) ---

    /** A circuit board and a silicon wafer: what a mainframe prints a course plot into. */
    public static final DeferredItem<Item> BLANK_DATA_CHIP = ITEMS.registerSimpleItem("blank_data_chip");

    /** A route, plotted by the mainframe. Never used up. */
    public static final DeferredItem<com.redplanet.mainframe.CoursePlotItem> COURSE_PLOT = ITEMS.registerItem(
            "course_plot", com.redplanet.mainframe.CoursePlotItem::new);

    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> NOSE_CONE = ITEMS.registerItem(
            "nose_cone", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> ROCKET_FUEL_TANK = ITEMS.registerItem(
            "rocket_fuel_tank", com.redplanet.rocket.RocketPartItem::new);
    /** The gate item: the most titanium of any part. */
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> ROCKET_ENGINE = ITEMS.registerItem(
            "rocket_engine", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> ROCKET_FINS = ITEMS.registerItem(
            "rocket_fins", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> FLIGHT_COMPUTER = ITEMS.registerItem(
            "flight_computer", com.redplanet.rocket.RocketPartItem::new);
    /** A tier 1 rocket, assembled from the five parts. Placed only on a finished launch pad. */
    public static final DeferredItem<com.redplanet.rocket.RocketItem> ROCKET = ITEMS.registerItem(
            "rocket", props -> new com.redplanet.rocket.RocketItem(props, 1));

    // --- Vanguard (R5): nickel, uranium, nitinol, the uranium RTG, tier 2 parts ---

    /** What pentlandite ore breaks into. Smelts to a nickel ingot. */
    public static final DeferredItem<Item> RAW_NICKEL = ITEMS.registerSimpleItem("raw_nickel");
    public static final DeferredItem<Item> NICKEL_INGOT = ITEMS.registerSimpleItem("nickel_ingot");
    /** What uraninite ore breaks into. The fabricator presses it into pellets; a furnace can't. */
    public static final DeferredItem<Item> RAW_URANIUM = ITEMS.registerSimpleItem("raw_uranium");
    public static final DeferredItem<Item> URANIUM_PELLET = ITEMS.registerSimpleItem("uranium_pellet");
    /** Titanium and nickel, in the fabricator: the tier 2 rocket's metal. */
    public static final DeferredItem<Item> NITINOL_INGOT = ITEMS.registerSimpleItem("nitinol_ingot");
    /** The shielded shell a uranium RTG is built in. */
    public static final DeferredItem<Item> RTG_CASING = ITEMS.registerSimpleItem("rtg_casing");

    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> NITINOL_NOSE_CONE = ITEMS.registerItem(
            "nitinol_nose_cone", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> NITINOL_FUEL_TANK = ITEMS.registerItem(
            "nitinol_fuel_tank", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> NITINOL_ROCKET_ENGINE = ITEMS.registerItem(
            "nitinol_rocket_engine", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> NITINOL_FINS = ITEMS.registerItem(
            "nitinol_fins", com.redplanet.rocket.RocketPartItem::new);
    /** A flight computer that knows the way to Sentinel. */
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> ADVANCED_FLIGHT_COMPUTER = ITEMS.registerItem(
            "advanced_flight_computer", com.redplanet.rocket.RocketPartItem::new);
    /** A tier 2 rocket, from the nitinol parts: reaches Sentinel. */
    public static final DeferredItem<com.redplanet.rocket.RocketItem> TIER_2_ROCKET = ITEMS.registerItem(
            "tier_2_rocket", props -> new com.redplanet.rocket.RocketItem(props, 2));

    // --- Sentinel (R6): tungsten, triad alloy, the tier 3 ship ---

    /** What wolframite ore breaks into. No furnace is hot enough: the fabricator sinters it. */
    public static final DeferredItem<Item> RAW_TUNGSTEN = ITEMS.registerSimpleItem("raw_tungsten");
    public static final DeferredItem<Item> TUNGSTEN_INGOT = ITEMS.registerSimpleItem("tungsten_ingot");
    /** Titanium, nickel and tungsten, one metal from each world: the tier 3 ship's. */
    public static final DeferredItem<Item> TRIAD_ALLOY_INGOT = ITEMS.registerSimpleItem("triad_alloy_ingot");

    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> TRIAD_NOSE_CONE = ITEMS.registerItem(
            "triad_nose_cone", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> TRIAD_FUEL_TANK = ITEMS.registerItem(
            "triad_fuel_tank", com.redplanet.rocket.RocketPartItem::new);
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> TRIAD_FINS = ITEMS.registerItem(
            "triad_fins", com.redplanet.rocket.RocketPartItem::new);
    /** Tungsten tiles, for the Overworld's thick air. */
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> HEAT_SHIELD = ITEMS.registerItem(
            "heat_shield", com.redplanet.rocket.RocketPartItem::new);
    /** A uranium core that heats methane, and a tungsten nozzle to throw it out of. Burns no oxygen. */
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> NUCLEAR_METHANE_ENGINE = ITEMS.registerItem(
            "nuclear_methane_engine", com.redplanet.rocket.RocketPartItem::new);
    /** A flight computer that knows the way to the Overworld. */
    public static final DeferredItem<com.redplanet.rocket.RocketPartItem> INTERPLANETARY_FLIGHT_COMPUTER = ITEMS.registerItem(
            "interplanetary_flight_computer", com.redplanet.rocket.RocketPartItem::new);
    /** The tier 3 ship. Stands only on a heavy launch pad. */
    public static final DeferredItem<com.redplanet.rocket.RocketItem> TIER_3_ROCKET = ITEMS.registerItem(
            "tier_3_rocket", props -> new com.redplanet.rocket.RocketItem(props, 3));

    /** The rocket item for a tier. */
    public static Item rocket(int tier) {
        if (tier >= com.redplanet.rocket.RocketEntity.SHIP_TIER) {
            return TIER_3_ROCKET.get();
        }
        return tier >= 2 ? TIER_2_ROCKET.get() : ROCKET.get();
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}

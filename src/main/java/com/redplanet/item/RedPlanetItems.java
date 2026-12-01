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
    public static final DeferredItem<Item> HANDHELD_AIR_MONITOR = ITEMS.registerItem(
            "handheld_air_monitor", props -> new Item(props.stacksTo(1)));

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

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}

package com.redplanet.item;

import com.redplanet.RedPlanet;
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

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}

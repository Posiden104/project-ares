package com.redplanet.machine;

import com.redplanet.RedPlanet;
import com.redplanet.machine.fabricator.FabricatorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Menu types. Their screens are registered on the client, in {@code RedPlanetClient}. */
public final class RedPlanetMenus {
    private RedPlanetMenus() {}

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RedPlanet.MOD_ID);

    public static final Supplier<MenuType<FabricatorMenu>> FABRICATOR =
            MENUS.register("fabricator", () -> IMenuTypeExtension.create(FabricatorMenu::fromNetwork));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}

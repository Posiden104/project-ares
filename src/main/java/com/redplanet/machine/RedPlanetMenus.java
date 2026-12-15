package com.redplanet.machine;

import com.redplanet.RedPlanet;
import com.redplanet.machine.fabricator.FabricatorMenu;
import com.redplanet.machine.recycler.RecyclerMenu;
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

    public static final Supplier<MenuType<RecyclerMenu>> RECYCLER =
            MENUS.register("recycler", () -> IMenuTypeExtension.create(RecyclerMenu::fromNetwork));

    public static final Supplier<MenuType<OxygenGeneratorMenu>> OXYGEN_GENERATOR =
            MENUS.register("oxygen_generator", () -> IMenuTypeExtension.create(OxygenGeneratorMenu::fromNetwork));

    public static final Supplier<MenuType<ResistorMenu>> RESISTOR =
            MENUS.register("resistor", () -> IMenuTypeExtension.create(ResistorMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.machine.workbench.SuitWorkbenchMenu>> SUIT_WORKBENCH =
            MENUS.register("suit_workbench", () -> IMenuTypeExtension.create(
                    com.redplanet.machine.workbench.SuitWorkbenchMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.machine.hangar.HangarMenu>> HANGAR =
            MENUS.register("hangar_controller", () -> IMenuTypeExtension.create(com.redplanet.machine.hangar.HangarMenu::fromNetwork));

    public static final Supplier<MenuType<BottleFillerMenu>> BOTTLE_FILLER =
            MENUS.register("bottle_filler", () -> IMenuTypeExtension.create(BottleFillerMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.machine.drill.DrillRigMenu>> DRILL_RIG =
            MENUS.register("drill_rig", () -> IMenuTypeExtension.create(com.redplanet.machine.drill.DrillRigMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.machine.tier2.MillMenu>> RECLAMATION_MILL =
            MENUS.register("reclamation_mill", () -> IMenuTypeExtension.create(com.redplanet.machine.tier2.MillMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.machine.water.ElectrolyzerMenu>> ELECTROLYZER =
            MENUS.register("electrolyzer", () -> IMenuTypeExtension.create(com.redplanet.machine.water.ElectrolyzerMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.item.OreScannerMenu>> ORE_SCANNER =
            MENUS.register("ore_scanner", () -> IMenuTypeExtension.create(com.redplanet.item.OreScannerMenu::fromNetwork));

    public static final Supplier<MenuType<com.redplanet.mainframe.MainframeMenu>> MAINFRAME =
            MENUS.register("mainframe_terminal", () -> IMenuTypeExtension.create(com.redplanet.mainframe.MainframeMenu::fromNetwork));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}

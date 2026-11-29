package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.machine.RedPlanetMenus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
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
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(RedPlanetMenus.FABRICATOR.get(), FabricatorScreen::new);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, RedPlanet.id("oxygen_gauge"), OxygenHud::render);
    }
}

package com.redplanet.client;

import com.redplanet.RedPlanet;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** The client half of the mod's entry point: its client config and the config screen for it. */
@Mod(value = RedPlanet.MOD_ID, dist = Dist.CLIENT)
public final class RedPlanetClientMod {
    public RedPlanetClientMod(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, RedPlanetClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}

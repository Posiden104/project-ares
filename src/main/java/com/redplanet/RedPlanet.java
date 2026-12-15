package com.redplanet;

import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.block.RedPlanetCreativeTab;
import com.redplanet.item.RedPlanetArmorMaterials;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.machine.RedPlanetMenus;
import com.redplanet.machine.RedPlanetRecipes;
import com.redplanet.network.RedPlanetPayloads;
import com.redplanet.oxygen.RedPlanetAttachments;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Project Ares: a world that does not want you on it, and the habitat you build anyway.
 *
 * <p>Everything that decides outcomes — oxygen, gravity, habitat sealing, weather — runs on the
 * server. The client is told what happened so it can draw it. Nothing in this mod reads client
 * state to make a gameplay decision, so it behaves the same in single player and on a server.
 */
@Mod(RedPlanet.MOD_ID)
public class RedPlanet {
    public static final String MOD_ID = "redplanet";
    public static final Logger LOGGER = LoggerFactory.getLogger("Project Ares");

    public RedPlanet(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, RedPlanetServerConfig.SPEC);
        RedPlanetAttachments.ATTACHMENT_TYPES.register(modBus);
        RedPlanetBlocks.register(modBus);
        RedPlanetDataComponents.register(modBus);
        RedPlanetArmorMaterials.register(modBus);
        RedPlanetItems.register(modBus);
        RedPlanetBlockEntities.register(modBus);
        RedPlanetRecipes.register(modBus);
        RedPlanetMenus.register(modBus);
        RedPlanetCreativeTab.register(modBus);
        RedPlanetSounds.register(modBus);
        com.redplanet.worldgen.RedPlanetFeatures.register(modBus);
        com.redplanet.weather.RedPlanetEntities.register(modBus);
        com.redplanet.advancement.Milestones.register(modBus);
        modBus.addListener(RedPlanetPayloads::register);
    }

    /** A {@link ResourceLocation} in this mod's namespace. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

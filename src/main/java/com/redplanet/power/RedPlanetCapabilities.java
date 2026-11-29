package com.redplanet.power;

import com.redplanet.RedPlanet;
import com.redplanet.block.RedPlanetBlockEntities;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Exposes our machines' power to the world through NeoForge's standard energy capability.
 *
 * <p>This registration is the entire Mekanism / Powah / Thermal power integration. Their cables look
 * for {@code Capabilities.EnergyStorage.BLOCK}; we answer it, so they connect to and trade power with
 * Red Planet machines without either side knowing the other exists.
 *
 * <p>Every side answers the same way. Machines do not yet have input or output faces.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class RedPlanetCapabilities {
    private RedPlanetCapabilities() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.RTG.get(),
                (rtg, side) -> rtg.energy());

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.OXYGEN_GENERATOR.get(),
                (generator, side) -> generator.energy());

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.SOLAR_PANEL.get(),
                (panel, side) -> panel.energy());

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.FABRICATOR.get(),
                (fabricator, side) -> fabricator.energy());

        // Items too: hoppers, pipes and other mods' logistics feed the inputs and drain the output.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.FABRICATOR.get(),
                (fabricator, side) -> fabricator.automation());
    }
}

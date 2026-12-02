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
 * <p>Item handlers answer each face as its item setting says ({@link MachineSides#items}): all of
 * it, in only, out only, or nothing.
 *
 * <p>Most machines answer the same way on every side. Batteries and charge controllers have a front
 * that gives power out and other faces that take it in.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class RedPlanetCapabilities {
    private RedPlanetCapabilities() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.RTG.get(),
                (rtg, side) -> rtg.energy(side));

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.OXYGEN_GENERATOR.get(),
                (generator, side) -> generator.energy(side));

        // Its tank slots: hoppers feed it tanks and take back only full ones.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.OXYGEN_GENERATOR.get(),
                (generator, side) -> generator.sides().items(generator.automation(), side));

        // Its filter slot: a hopper can fit a new filter once the old one has broken.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.CO2_SCRUBBER.get(),
                (scrubber, side) -> scrubber.sides().items(scrubber.automation(), side));

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.STORAGE_TANK.get(),
                (tank, side) -> tank.energy(side));

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.RESISTOR.get(),
                (resistor, side) -> resistor.energy(side));

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.SOLAR_PANEL.get(),
                (panel, side) -> side == net.minecraft.core.Direction.UP ? null : panel.energy());

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.FABRICATOR.get(),
                (fabricator, side) -> fabricator.energy(side));

        // Items too: hoppers, pipes and other mods' logistics feed the inputs and drain the output.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.FABRICATOR.get(),
                (fabricator, side) -> fabricator.sides().items(fabricator.automation(), side));

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.RECYCLER.get(),
                (recycler, side) -> recycler.energy(side));

        // Batteries and charge controllers answer differently on their front (power out) and on
        // their other faces (power in).
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.BATTERY.get(),
                (battery, side) -> battery.energy(side));
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.CHARGE_CONTROLLER.get(),
                (controller, side) -> controller.energy(side));
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.LAMP.get(),
                (lamp, side) -> lamp.energy(side));

        // Cables have no block entity: each face is a view onto the network the cable belongs to.
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> CableBlock.energy(level, pos, side),
                com.redplanet.block.RedPlanetBlocks.CABLE.get());
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> SealedCableBlock.energy(level, pos, state, side),
                com.redplanet.block.RedPlanetBlocks.SEALED_CABLE.get());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.RECYCLER.get(),
                (recycler, side) -> recycler.sides().items(recycler.automation(), side));
    }
}

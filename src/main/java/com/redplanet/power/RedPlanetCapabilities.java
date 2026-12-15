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

        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.CO2_SCRUBBER.get(),
                (scrubber, side) -> scrubber.energy(side));

        // Its filter slot: a hopper can fit a new filter once the old one has broken.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.CO2_SCRUBBER.get(),
                (scrubber, side) -> scrubber.sides().items(scrubber.automation(), side));

        // A storage tank answers on both halves, for its lower half (which holds everything).
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    var tank = com.redplanet.habitat.StorageTankBlock.tankAt(level, pos);
                    return tank == null ? null : tank.energy(side);
                },
                com.redplanet.block.RedPlanetBlocks.STORAGE_TANK.get());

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
                RedPlanetBlockEntities.MOTOR_DRIVE.get(),
                (motor, side) -> motor.energy(side));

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
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.WEATHER_STATION.get(),
                (station, side) -> station.energy(side));
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.PANEL_SWEEPER.get(),
                (sweeper, side) -> sweeper.energy(side));

        // A bottle filler's rack: tanks go in on any face; only full ones come out.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.BOTTLE_FILLER.get(),
                (filler, side) -> filler.automation());
        // A signal beacon takes power from a cable on any face, into its battery.
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.SIGNAL_BEACON.get(),
                (beacon, side) -> beacon.energy());
        // A drill rig answers on both halves, for its lower half (which holds everything).
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    var drill = com.redplanet.machine.drill.DrillRigBlock.drillAt(level, pos);
                    return drill == null ? null : drill.energy(side);
                },
                com.redplanet.block.RedPlanetBlocks.DRILL_RIG.get());
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.HANGAR.get(),
                (hangar, side) -> hangar.energy(side));
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.HANGAR.get(),
                (hangar, side) -> hangar.items());
        event.registerBlock(
                Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    var drill = com.redplanet.machine.drill.DrillRigBlock.drillAt(level, pos);
                    return drill == null ? null : drill.automation();
                },
                com.redplanet.block.RedPlanetBlocks.DRILL_RIG.get());
        // Optional coolant: water piped in makes it dig faster. Not through the shaft below.
        event.registerBlock(
                Capabilities.FluidHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    var drill = com.redplanet.machine.drill.DrillRigBlock.drillAt(level, pos);
                    return drill == null || (side == net.minecraft.core.Direction.DOWN
                            && !com.redplanet.machine.drill.DrillRigBlock.isUpper(state)) ? null : drill.coolant();
                },
                com.redplanet.block.RedPlanetBlocks.DRILL_RIG.get());

        // Tier 2 machines: both blocks answer for the head, which holds everything.
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> switch (com.redplanet.machine.tier2.LongMachineBlock.headEntity(level, pos)) {
                    case com.redplanet.machine.tier2.AssemblerBlockEntity assembler -> assembler.energy(side);
                    case com.redplanet.machine.tier2.MillBlockEntity mill -> mill.energy(side);
                    case com.redplanet.machine.workbench.SuitWorkbenchBlockEntity bench -> bench.energy(side);
                    case null, default -> null;
                },
                com.redplanet.block.RedPlanetBlocks.ASSEMBLER.get(), com.redplanet.block.RedPlanetBlocks.RECLAMATION_MILL.get(),
                com.redplanet.block.RedPlanetBlocks.SUIT_WORKBENCH.get());
        event.registerBlock(
                Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> switch (com.redplanet.machine.tier2.LongMachineBlock.headEntity(level, pos)) {
                    case com.redplanet.machine.tier2.AssemblerBlockEntity assembler -> assembler.sides().items(assembler.automation(), side);
                    case com.redplanet.machine.tier2.MillBlockEntity mill -> mill.sides().items(mill.automation(), side);
                    case null, default -> null;
                },
                com.redplanet.block.RedPlanetBlocks.ASSEMBLER.get(), com.redplanet.block.RedPlanetBlocks.RECLAMATION_MILL.get());
        event.registerBlock(
                Capabilities.FluidHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> switch (com.redplanet.machine.tier2.LongMachineBlock.headEntity(level, pos)) {
                    case com.redplanet.machine.tier2.AssemblerBlockEntity assembler -> assembler.fluids(side);
                    case com.redplanet.machine.tier2.MillBlockEntity mill -> mill.fluids(side);
                    case null, default -> null;
                },
                com.redplanet.block.RedPlanetBlocks.ASSEMBLER.get(), com.redplanet.block.RedPlanetBlocks.RECLAMATION_MILL.get());

        // Every block of the 2x2 pad takes power, into the one store in its heart.
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    com.redplanet.rover.ChargingPadBlock.Entity pad = com.redplanet.rover.ChargingPadBlock.padAt(level, pos);
                    return pad == null ? null : pad.energy(side);
                },
                com.redplanet.block.RedPlanetBlocks.CHARGING_PAD.get());

        // Cables have no block entity: each face is a view onto the network the cable belongs to.
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> CableBlock.energy(level, pos, side),
                com.redplanet.block.RedPlanetBlocks.CABLE.get(), com.redplanet.block.RedPlanetBlocks.COPPER_CABLE.get());
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> SealedCableBlock.energy(level, pos, state, side),
                com.redplanet.block.RedPlanetBlocks.SEALED_CABLE.get());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.RECYCLER.get(),
                (recycler, side) -> recycler.sides().items(recycler.automation(), side));

        // Gas: Red Planet's own capability, so tanks can be filled and drained by face.
        event.registerBlock(
                com.redplanet.gas.GasHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    var tank = com.redplanet.habitat.StorageTankBlock.tankAt(level, pos);
                    return tank == null ? null : tank.gas(side);
                },
                com.redplanet.block.RedPlanetBlocks.STORAGE_TANK.get());
        event.registerBlockEntity(
                com.redplanet.gas.GasHandler.BLOCK,
                RedPlanetBlockEntities.GAS_TANK.get(),
                (tank, side) -> tank.gas(side));
        event.registerBlockEntity(
                com.redplanet.gas.GasHandler.BLOCK,
                RedPlanetBlockEntities.ELECTROLYZER.get(),
                (electrolyzer, side) -> electrolyzer.gas(side));
        // The mainframe's power ports pass everything to their terminal.
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.MAINFRAME_POWER_PORT.get(),
                (port, side) -> port);
        // Rocket fuel: what a fuel loader fills.
        event.registerBlockEntity(
                com.redplanet.rocket.PropellantHandler.BLOCK,
                RedPlanetBlockEntities.PROPELLANT_TEST_STAND.get(),
                (stand, side) -> stand);
        event.registerEntity(
                com.redplanet.rocket.PropellantHandler.ENTITY,
                com.redplanet.weather.RedPlanetEntities.ROCKET.get(),
                (rocket, context) -> rocket);

        event.registerBlockEntity(
                com.redplanet.gas.GasHandler.BLOCK,
                RedPlanetBlockEntities.SABATIER_REACTOR.get(),
                (reactor, side) -> reactor.gas(side));
        event.registerBlockEntity(
                com.redplanet.gas.GasHandler.BLOCK,
                RedPlanetBlockEntities.METHANE_GENERATOR.get(),
                (generator, side) -> generator.gas(side));
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                RedPlanetBlockEntities.METHANE_GENERATOR.get(),
                (generator, side) -> generator.energy(side));
        // Algae as bio-fuel: hoppers can feed it in.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                RedPlanetBlockEntities.METHANE_GENERATOR.get(),
                (generator, side) -> generator.algaeInput());

        // Water: the machines' tanks by face, and every pipe as a view of its run's buffer. Pipe runs
        // live on the server; clients get nothing rather than a second copy of the run.
        for (var type : java.util.List.of(RedPlanetBlockEntities.ICE_MELTER.get(), RedPlanetBlockEntities.ELECTROLYZER.get(),
                RedPlanetBlockEntities.ALGAE_BIOREACTOR.get(), RedPlanetBlockEntities.SABATIER_REACTOR.get())) {
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type, (machine, side) -> machine.energy(side));
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, (machine, side) -> machine.fluids(side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (machine, side) -> machine.items(side));
        }
        event.registerBlock(
                Capabilities.FluidHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> level.isClientSide || (side != null
                        && com.redplanet.habitat.DuctBlock.isCut(state, side))
                        ? null : com.redplanet.fluid.FluidNetworks.handler(level, pos),
                com.redplanet.block.RedPlanetBlocks.FLUID_PIPE.get(), com.redplanet.block.RedPlanetBlocks.SEALED_FLUID_PIPE.get());

        // Mekanism's chemical tubes and machines: oxygen and hydrogen cross; only when it is installed.
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            com.redplanet.compat.mekanism.MekanismGas.register(event);
        }
    }
}

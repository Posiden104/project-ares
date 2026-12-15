package com.redplanet.compat.jade;

import com.redplanet.RedPlanet;
import com.redplanet.compat.MachineTooltips;
import com.redplanet.machine.ChargeControllerBlock;
import com.redplanet.machine.LampBlock;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.machine.battery.BatteryBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import java.util.List;
import java.util.function.Function;
import com.redplanet.machine.RtgBlock;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.fabricator.FabricatorBlock;
import com.redplanet.machine.recycler.RecyclerBlock;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade integration.
 *
 * <p>Found by Jade itself, which scans loaded mods for the {@link WailaPlugin} annotation. Nothing in
 * Red Planet references this class, so without Jade installed it is never loaded and its Jade imports
 * never resolve. That is the whole of what makes the integration optional.
 *
 * <p>Client components only: everything shown comes from the block state, and the power bar comes
 * from Jade's own energy-capability provider.
 */
@WailaPlugin
public class RedPlanetJadePlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(OxygenGeneratorProvider.INSTANCE, OxygenGeneratorBlock.class);
        registration.registerBlockComponent(RtgProvider.INSTANCE, RtgBlock.class);
        registration.registerBlockComponent(FabricatorProvider.INSTANCE, FabricatorBlock.class);
        registration.registerBlockComponent(RecyclerProvider.INSTANCE, RecyclerBlock.class);
        registration.registerBlockComponent(SolarPanelProvider.INSTANCE, SolarPanelBlock.class);
        registration.registerBlockComponent(new Detailed(RedPlanet.id("battery"), MachineTooltips::battery), BatteryBlock.class);
        registration.registerBlockComponent(
                new Detailed(RedPlanet.id("charge_controller"), MachineTooltips::chargeController), ChargeControllerBlock.class);
        registration.registerBlockComponent(new Lines(RedPlanet.id("lamp"), MachineTooltips::lamp), LampBlock.class);
        registration.registerBlockComponent(new Lines(RedPlanet.id("co2_scrubber"), MachineTooltips::co2Scrubber),
                com.redplanet.habitat.Co2ScrubberBlock.class);
        registration.registerBlockComponent(new Lines(RedPlanet.id("supply_vent"), MachineTooltips::supplyVent),
                com.redplanet.habitat.SupplyVentBlock.class);
        registration.registerBlockComponent(new Lines(RedPlanet.id("storage_tank"), MachineTooltips::storageTank),
                com.redplanet.habitat.StorageTankBlock.class);
        registration.registerBlockComponent(GasTankProvider.INSTANCE, com.redplanet.habitat.GasTankBlock.class);
        registration.registerBlockComponent(RocketFuelProvider.INSTANCE, com.redplanet.rocket.FuelLoaderBlock.class);
        registration.registerBlockComponent(RocketFuelProvider.INSTANCE, com.redplanet.rocket.PropellantTestStandBlock.class);
        registration.registerBlockComponent(RocketFuelProvider.INSTANCE, com.redplanet.mainframe.MainframeTerminalBlock.class);
        registration.registerBlockComponent(WaterProvider.INSTANCE, com.redplanet.machine.water.WaterMachineBlock.class);
        registration.registerBlockComponent(Tier2Provider.INSTANCE, com.redplanet.machine.tier2.LongMachineBlock.class);
        registration.registerBlockComponent(DrillProvider.INSTANCE, com.redplanet.machine.drill.DrillRigBlock.class);
        registration.registerBlockComponent(new Lines(RedPlanet.id("methane_generator"), MachineTooltips::methaneGenerator),
                com.redplanet.machine.MethaneGeneratorBlock.class);
    }

    private enum DrillProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("drill_rig");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.drillRig(accessor.getBlockEntity()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum RocketFuelProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("rocket_fuel");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.rocketFuel(accessor.getBlockEntity()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum GasTankProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("gas_tank");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.gasTank(accessor.getBlockState(), accessor.getBlockEntity()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum WaterProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("water_machine");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.waterMachine(accessor.getBlockEntity()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    /** A tier 2 machine, from either block: the head holds what it shows. */
    private enum Tier2Provider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("tier2_machine");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.tier2(accessor.getBlockState(),
                    com.redplanet.machine.tier2.LongMachineBlock.headEntity(accessor.getLevel(), accessor.getPosition()))
                    .forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    /** Lines from the block state and block entity, with more while the player sneaks. */
    private record Detailed(ResourceLocation getUid, MachineTooltips.Detailed lines) implements IBlockComponentProvider {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            lines.lines(accessor.getBlockState(), accessor.getBlockEntity(), accessor.getPlayer().isShiftKeyDown())
                    .forEach(tooltip::add);
        }
    }

    /** Lines read from the block state alone. */
    private record Lines(ResourceLocation getUid, Function<BlockState, List<Component>> lines)
            implements IBlockComponentProvider {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            lines.apply(accessor.getBlockState()).forEach(tooltip::add);
        }
    }

    private enum SolarPanelProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("solar_panel");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.solarPanel(accessor.getBlockState(), accessor.getBlockEntity(),
                    accessor.getPlayer().isShiftKeyDown()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum FabricatorProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("fabricator");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.fabricator(accessor.getBlockState()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum RecyclerProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("recycler");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.recycler(accessor.getBlockState()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum OxygenGeneratorProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("oxygen_generator");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.oxygenGenerator(accessor.getBlockState()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum RtgProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = RedPlanet.id("rtg");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.rtg(accessor.getBlockState()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}

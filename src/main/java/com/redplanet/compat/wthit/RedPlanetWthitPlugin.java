package com.redplanet.compat.wthit;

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
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;

/**
 * WTHIT integration.
 *
 * <p>Found by WTHIT through {@code waila_plugins.json} at the root of this mod's jar, which names this
 * class as a client entrypoint. Nothing in Red Planet references it, so without WTHIT it is never
 * loaded and its imports never resolve — and the JSON file is just an unread resource.
 *
 * <p>Same lines as the Jade plugin, from {@link MachineTooltips}. The power bar comes from WTHIT's own
 * energy-capability provider.
 */
public class RedPlanetWthitPlugin implements IWailaClientPlugin {

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(OxygenGeneratorProvider.INSTANCE, OxygenGeneratorBlock.class);
        registrar.body(RtgProvider.INSTANCE, RtgBlock.class);
        registrar.body(FabricatorProvider.INSTANCE, FabricatorBlock.class);
        registrar.body(RecyclerProvider.INSTANCE, RecyclerBlock.class);
        registrar.body(SolarPanelProvider.INSTANCE, SolarPanelBlock.class);
        registrar.body(new Detailed(MachineTooltips::battery), BatteryBlock.class);
        registrar.body(new Detailed(MachineTooltips::chargeController), ChargeControllerBlock.class);
        registrar.body(new Lines(MachineTooltips::lamp), LampBlock.class);
        registrar.body(new Lines(MachineTooltips::co2Scrubber), com.redplanet.habitat.Co2ScrubberBlock.class);
        registrar.body(new Lines(MachineTooltips::supplyVent), com.redplanet.habitat.SupplyVentBlock.class);
        registrar.body(new Lines(MachineTooltips::storageTank), com.redplanet.habitat.StorageTankBlock.class);
        registrar.body(GasTankProvider.INSTANCE, com.redplanet.habitat.GasTankBlock.class);
        registrar.body(RocketFuelProvider.INSTANCE, com.redplanet.rocket.FuelLoaderBlock.class);
        registrar.body(RocketFuelProvider.INSTANCE, com.redplanet.rocket.PropellantTestStandBlock.class);
        registrar.body(RocketFuelProvider.INSTANCE, com.redplanet.mainframe.MainframeTerminalBlock.class);
        registrar.body(WaterProvider.INSTANCE, com.redplanet.machine.water.WaterMachineBlock.class);
        registrar.body(Tier2Provider.INSTANCE, com.redplanet.machine.tier2.LongMachineBlock.class);
        registrar.body(DrillProvider.INSTANCE, com.redplanet.machine.drill.DrillRigBlock.class);
        registrar.body(new Lines(MachineTooltips::methaneGenerator), com.redplanet.machine.MethaneGeneratorBlock.class);
    }

    private enum DrillProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.drillRig(accessor.getBlockEntity()).forEach(tooltip::addLine);
        }
    }

    /** A tier 2 machine, from either block: the head holds what it shows. */
    private enum Tier2Provider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.tier2(accessor.getBlockState(),
                    com.redplanet.machine.tier2.LongMachineBlock.headEntity(accessor.getWorld(), accessor.getPosition()))
                    .forEach(tooltip::addLine);
        }
    }

    private enum RocketFuelProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.rocketFuel(accessor.getBlockEntity()).forEach(tooltip::addLine);
        }
    }

    private enum GasTankProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.gasTank(accessor.getBlockState(), accessor.getBlockEntity()).forEach(tooltip::addLine);
        }
    }

    private enum WaterProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.waterMachine(accessor.getBlockEntity()).forEach(tooltip::addLine);
        }
    }

    /** Lines from the block state and block entity, with more while the player sneaks. */
    private record Detailed(MachineTooltips.Detailed lines) implements IBlockComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            lines.lines(accessor.getBlockState(), accessor.getBlockEntity(), accessor.getPlayer().isShiftKeyDown())
                    .forEach(tooltip::addLine);
        }
    }

    /** Lines read from the block state alone. */
    private record Lines(Function<BlockState, List<Component>> lines) implements IBlockComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            lines.apply(accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }

    private enum SolarPanelProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.solarPanel(accessor.getBlockState(), accessor.getBlockEntity(),
                    accessor.getPlayer().isShiftKeyDown()).forEach(tooltip::addLine);
        }
    }

    private enum FabricatorProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.fabricator(accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }

    private enum RecyclerProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.recycler(accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }

    private enum OxygenGeneratorProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.oxygenGenerator(accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }

    private enum RtgProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.rtg(accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }
}

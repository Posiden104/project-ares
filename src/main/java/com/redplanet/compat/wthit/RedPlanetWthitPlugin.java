package com.redplanet.compat.wthit;

import com.redplanet.compat.MachineTooltips;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.machine.RtgBlock;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.fabricator.FabricatorBlock;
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
        registrar.body(SolarPanelProvider.INSTANCE, SolarPanelBlock.class);
    }

    private enum SolarPanelProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.solarPanel(accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }

    private enum FabricatorProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            MachineTooltips.fabricator(accessor.getBlockState()).forEach(tooltip::addLine);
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
            MachineTooltips.rtg().forEach(tooltip::addLine);
        }
    }
}

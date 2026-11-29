package com.redplanet.compat;

import com.redplanet.Tuning;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.fabricator.FabricatorBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * What the look-at tooltip mods (Jade, WTHIT) say about Red Planet machines.
 *
 * <p>Kept free of either mod's API, so the wording lives in one place and each mod's plugin is a thin
 * adapter that only that mod ever loads.
 *
 * <p>Power is deliberately absent here: both Jade and WTHIT read NeoForge's energy capability on
 * their own and draw a power bar for any block that exposes it, which ours do. These lines are only
 * what that bar cannot tell you.
 *
 * <p>Everything here is read from the block state the client already has, so no server data is
 * involved.
 */
public final class MachineTooltips {
    private MachineTooltips() {}

    public static List<Component> oxygenGenerator(BlockState state) {
        if (!state.getValue(OxygenGeneratorBlock.ENABLED)) {
            return List.of(Component.translatable("tooltip.redplanet.oxygen_generator.off")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (state.getValue(OxygenGeneratorBlock.ACTIVE) && state.getValue(OxygenGeneratorBlock.LEAKING)) {
            return List.of(Component.translatable("tooltip.redplanet.oxygen_generator.leaking")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (state.getValue(OxygenGeneratorBlock.ACTIVE)) {
            return List.of(Component.translatable("tooltip.redplanet.oxygen_generator.running")
                    .withStyle(ChatFormatting.AQUA));
        }
        return List.of(Component.translatable(
                        "tooltip.redplanet.oxygen_generator.idle", Tuning.OXYGEN_GENERATOR_COST_PER_TICK)
                .withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> fabricator(BlockState state) {
        if (state.getValue(FabricatorBlock.ACTIVE)) {
            return List.of(Component.translatable("tooltip.redplanet.fabricator.working")
                    .withStyle(ChatFormatting.GOLD));
        }
        return List.of(Component.translatable(
                        "tooltip.redplanet.fabricator.idle", Tuning.FABRICATOR_COST_PER_TICK)
                .withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> solarPanel(BlockState state) {
        if (state.getValue(SolarPanelBlock.GENERATING)) {
            return List.of(Component.translatable("tooltip.redplanet.solar_panel.generating", Tuning.SOLAR_PEAK_PER_TICK)
                    .withStyle(ChatFormatting.YELLOW));
        }
        return List.of(Component.translatable("tooltip.redplanet.solar_panel.dark").withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> rtg() {
        return List.of(Component.translatable("tooltip.redplanet.rtg.output", Tuning.RTG_OUTPUT_PER_TICK)
                .withStyle(ChatFormatting.GOLD));
    }
}

package com.redplanet.compat;

import com.redplanet.Tuning;
import com.redplanet.machine.ChargeControllerBlock;
import com.redplanet.machine.LampBlock;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.SolarPanelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import com.redplanet.machine.battery.BatteryBlock;
import com.redplanet.machine.fabricator.FabricatorBlock;
import com.redplanet.machine.recycler.RecyclerBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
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
        if (state.getValue(OxygenGeneratorBlock.WORKING)) {
            return List.of(Component.translatable("tooltip.redplanet.oxygen_generator.running")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (state.getValue(OxygenGeneratorBlock.ACTIVE)) {
            return List.of(Component.translatable("tooltip.redplanet.oxygen_generator.standby")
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

    public static List<Component> recycler(BlockState state) {
        if (state.getValue(RecyclerBlock.ACTIVE)) {
            return List.of(Component.translatable("tooltip.redplanet.recycler.working")
                    .withStyle(ChatFormatting.GOLD));
        }
        return List.of(Component.translatable("tooltip.redplanet.recycler.idle").withStyle(ChatFormatting.GRAY));
    }

    /**
     * One line: how much sun the panel gets, with "Dusty" in front if it needs a wipe. Crouching
     * expands it with the exact output and what the dust is costing.
     *
     * <p>The sun reading comes from the panel's block entity, which the server keeps synced (it only
     * changes as the sun moves); without one, the block state's generating flag stands in.
     */
    public static List<Component> solarPanel(BlockState state, @Nullable BlockEntity blockEntity, boolean detailed) {
        List<Component> lines = new ArrayList<>(3);
        SolarPanelBlockEntity panel = blockEntity instanceof SolarPanelBlockEntity p ? p : null;
        int sun = panel != null ? panel.sunPercent() : state.getValue(SolarPanelBlock.GENERATING) ? 50 : 0;
        int dust = state.getValue(SolarPanelBlock.DUST);

        String sunKey = sun >= 95 ? "full_sun" : sun > 0 ? "partial_sun" : "no_sun";
        ChatFormatting colour = sun >= 95 ? ChatFormatting.YELLOW : sun > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY;
        Component reading = Component.translatable("tooltip.redplanet.solar_panel." + sunKey);
        if (dust > 0) {
            reading = Component.translatable("tooltip.redplanet.solar_panel.dusty", reading);
        }
        lines.add(reading.copy().withStyle(colour));

        if (detailed) {
            if (panel != null) {
                lines.add(Component.translatable("tooltip.redplanet.solar_panel.generating", panel.output())
                        .withStyle(ChatFormatting.GRAY));
            }
            if (dust > 0) {
                lines.add(Component.translatable("tooltip.redplanet.solar_panel.dust",
                        Math.round(dust * Tuning.SOLAR_DUST_PENALTY * 100)).withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }

    public static List<Component> battery(BlockState state) {
        List<Component> lines = new ArrayList<>(2);
        int condition = state.getValue(BatteryBlock.CONDITION);
        lines.add(Component.translatable("tooltip.redplanet.battery.condition." + condition)
                .withStyle(condition == 0 ? ChatFormatting.GREEN : condition == 1 ? ChatFormatting.YELLOW : ChatFormatting.RED));
        if (state.getValue(BatteryBlock.OVERCHARGING)) {
            lines.add(Component.translatable("tooltip.redplanet.battery.overcharging").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    public static List<Component> chargeController(BlockState state) {
        return List.of(state.getValue(ChargeControllerBlock.ACTIVE)
                ? Component.translatable("tooltip.redplanet.charge_controller.active").withStyle(ChatFormatting.AQUA)
                : Component.translatable("tooltip.redplanet.charge_controller.idle").withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> lamp(BlockState state) {
        return List.of(state.getValue(LampBlock.LIT)
                ? Component.translatable("tooltip.redplanet.lamp.lit").withStyle(ChatFormatting.YELLOW)
                : Component.translatable("tooltip.redplanet.lamp.unlit").withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> co2Scrubber(BlockState state) {
        if (!state.getValue(com.redplanet.habitat.Co2ScrubberBlock.FILTER)) {
            return List.of(Component.translatable("tooltip.redplanet.co2_scrubber.no_filter").withStyle(ChatFormatting.RED));
        }
        return List.of(state.getValue(com.redplanet.habitat.Co2ScrubberBlock.WORKING)
                ? Component.translatable("tooltip.redplanet.co2_scrubber.working").withStyle(ChatFormatting.GREEN)
                : Component.translatable("tooltip.redplanet.co2_scrubber.idle").withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> supplyVent(BlockState state) {
        return List.of(switch (state.getValue(com.redplanet.habitat.SupplyVentBlock.STATUS)) {
            case FLOWING -> Component.translatable("tooltip.redplanet.supply_vent.flowing").withStyle(ChatFormatting.AQUA);
            case BLOCKED -> Component.translatable("tooltip.redplanet.supply_vent.blocked").withStyle(ChatFormatting.RED);
            case IDLE -> Component.translatable("tooltip.redplanet.supply_vent.idle").withStyle(ChatFormatting.GRAY);
        });
    }

    public static List<Component> storageTank(BlockState state) {
        int fill = state.getValue(com.redplanet.habitat.StorageTankBlock.FILL);
        Component gauge = Component.translatable("tooltip.redplanet.storage_tank.gauge." + fill).withStyle(ChatFormatting.GRAY);
        return List.of(gauge, switch (state.getValue(com.redplanet.habitat.StorageTankBlock.ACTION)) {
            case RELEASING -> Component.translatable("tooltip.redplanet.storage_tank.releasing").withStyle(ChatFormatting.AQUA);
            case PUMPING -> Component.translatable("tooltip.redplanet.storage_tank.pumping").withStyle(ChatFormatting.GOLD);
            case IDLE -> Component.translatable("tooltip.redplanet.storage_tank.idle").withStyle(ChatFormatting.GRAY);
        });
    }

    /**
     * With a wrench in hand: the block's faces in the wrench's mode, grouped by setting ("Input: North,
     * East"). Nothing if the wrench does nothing to this block in that mode. The client has the face
     * settings, since machines send them along.
     */
    public static List<Component> wrenchFaces(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos,
            BlockState state, net.minecraft.world.entity.player.Player player) {
        net.minecraft.world.item.ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof com.redplanet.item.WrenchItem)) {
            return List.of();
        }
        com.redplanet.power.MachineSides.Resource mode = com.redplanet.item.WrenchItem.mode(held);
        java.util.Map<String, List<Component>> bySetting = new java.util.LinkedHashMap<>();
        java.util.Map<String, Component> labels = new java.util.HashMap<>();
        for (net.minecraft.core.Direction face : net.minecraft.core.Direction.values()) {
            Component setting = com.redplanet.item.WrenchItem.faceSetting(level, pos, state, face, mode);
            if (setting == null) {
                return List.of();
            }
            String key = setting.getString();
            labels.putIfAbsent(key, setting);
            bySetting.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(Component.translatable("power.redplanet.face." + face.getSerializedName()));
        }
        List<Component> lines = new ArrayList<>(bySetting.size() + 1);
        lines.add(Component.translatable("tooltip.redplanet.wrench.faces_title",
                mode.label().copy().withStyle(com.redplanet.item.WrenchItem.colour(mode))).withStyle(ChatFormatting.GRAY));
        bySetting.forEach((key, faces) -> lines.add(Component.translatable("tooltip.redplanet.wrench.faces",
                labels.get(key), net.minecraft.network.chat.ComponentUtils.formatList(faces, Component.literal(", ")))
                .withStyle(ChatFormatting.GRAY)));
        return lines;
    }

    /** How full a hydrogen or methane tank is, and whether its duct run mixes gases. */
    /** An ice melter, electrolyzer or algae bioreactor: what it is doing and the water it holds; the electrolyzer's gases too. */
    public static List<Component> waterMachine(@Nullable BlockEntity blockEntity) {
        if (!(blockEntity instanceof com.redplanet.machine.water.WaterMachineBlockEntity machine)) {
            return List.of();
        }
        return machine.lookLines();
    }

    public static List<Component> gasTank(BlockState state, @Nullable BlockEntity blockEntity) {
        List<Component> lines = new ArrayList<>(2);
        if (blockEntity instanceof com.redplanet.habitat.GasTankBlockEntity tank) {
            lines.add(Component.translatable("tooltip.redplanet.gas_tank.held", Math.round(tank.amount()),
                    Math.round(Tuning.GAS_TANK_CAPACITY), tank.kind().kindLabel()).withStyle(ChatFormatting.GRAY));
        }
        if (state.getValue(com.redplanet.habitat.GasTankBlock.BLOCKED)) {
            lines.add(Component.translatable("tooltip.redplanet.gas_tank.blocked").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    public static List<Component> rtg() {
        return List.of(Component.translatable("tooltip.redplanet.rtg.output", Tuning.RTG_OUTPUT_PER_TICK)
                .withStyle(ChatFormatting.GOLD));
    }
}

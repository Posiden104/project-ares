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

    /** Lines that read the block entity too, and say more while the player sneaks. */
    @FunctionalInterface
    public interface Detailed {
        List<Component> lines(BlockState state, @Nullable BlockEntity blockEntity, boolean detailed);
    }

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

    /**
     * A tier 2 machine, from either of its blocks: working or why not, then its air and coolant.
     * {@code head} is the head's block entity, which the server keeps synced; null leaves only the
     * first line.
     */
    public static List<Component> tier2(BlockState state, @Nullable BlockEntity head) {
        if (state.getBlock() instanceof com.redplanet.machine.workbench.SuitWorkbenchBlock) {
            return List.of(); // a bench, not a machine that works
        }
        List<Component> lines = new java.util.ArrayList<>(3);
        boolean active = state.hasProperty(FabricatorBlock.ACTIVE) ? state.getValue(FabricatorBlock.ACTIVE)
                : state.hasProperty(RecyclerBlock.ACTIVE) && state.getValue(RecyclerBlock.ACTIVE);
        String why = null;
        if (head instanceof com.redplanet.machine.tier2.AssemblerBlockEntity assembler) {
            why = switch (assembler.shownStatus()) {
                case com.redplanet.machine.fabricator.FabricatorBlockEntity.STATUS_NO_AIR -> "gui.redplanet.tier2.no_air";
                case com.redplanet.machine.fabricator.FabricatorBlockEntity.STATUS_NO_COOLANT -> "gui.redplanet.tier2.no_coolant";
                case com.redplanet.machine.fabricator.FabricatorBlockEntity.STATUS_NO_POWER -> "gui.redplanet.fabricator.status.no_power";
                case com.redplanet.machine.fabricator.FabricatorBlockEntity.STATUS_OUTPUT_FULL -> "gui.redplanet.fabricator.status.output_full";
                default -> null;
            };
        } else if (head instanceof com.redplanet.machine.tier2.MillBlockEntity mill) {
            why = switch (mill.shownBlocked()) {
                case com.redplanet.machine.recycler.RecyclerBlockEntity.BLOCKED_NO_AIR -> "gui.redplanet.tier2.no_air";
                case com.redplanet.machine.tier2.MillBlockEntity.BLOCKED_OUTPUT_FULL -> "gui.redplanet.fabricator.status.output_full";
                default -> null;
            };
        }
        if (active) {
            lines.add(Component.translatable("tooltip.redplanet.fabricator.working").withStyle(ChatFormatting.GOLD));
        } else if (why != null) {
            lines.add(Component.translatable(why).withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.translatable("tooltip.redplanet.recycler.idle").withStyle(ChatFormatting.GRAY));
        }
        if (head instanceof com.redplanet.machine.tier2.Tier2Support.Holder holder) {
            lines.addAll(holder.support().lookLines());
        }
        return lines;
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

    /** The capacitor bank, and with {@code detailed} (sneaking) the power in and out. */
    public static List<Component> battery(BlockState state, @Nullable BlockEntity blockEntity, boolean detailed) {
        List<Component> lines = new ArrayList<>(battery(state));
        if (detailed) {
            lines.addAll(flow(blockEntity));
        }
        return lines;
    }

    /** The charge controller, and with {@code detailed} (sneaking) the power in and out. */
    public static List<Component> chargeController(BlockState state, @Nullable BlockEntity blockEntity, boolean detailed) {
        List<Component> lines = new ArrayList<>(chargeController(state));
        if (detailed) {
            lines.addAll(flow(blockEntity));
        }
        return lines;
    }

    /** "In: 12 FE/t" and "Out: 10 FE/t", averaged over the last second, from the server's update. */
    private static List<Component> flow(@Nullable BlockEntity blockEntity) {
        if (!(blockEntity instanceof com.redplanet.power.FlowMeter.Holder holder)) {
            return List.of();
        }
        com.redplanet.power.FlowMeter flow = holder.flow();
        return List.of(
                Component.translatable("tooltip.redplanet.power.fe_in", com.redplanet.power.FlowMeter.format(flow.inRate()))
                        .withStyle(ChatFormatting.GREEN),
                Component.translatable("tooltip.redplanet.power.fe_out", com.redplanet.power.FlowMeter.format(flow.outRate()))
                        .withStyle(ChatFormatting.GOLD));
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
        if (!state.getValue(com.redplanet.habitat.Co2ScrubberBlock.POWERED)) {
            return List.of(Component.translatable("tooltip.redplanet.co2_scrubber.no_power").withStyle(ChatFormatting.RED));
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
            Component label = state.getBlock() instanceof com.redplanet.habitat.GasTankBlock block
                    ? block.gasLabel() : tank.kind().kindLabel();
            lines.add(Component.translatable("tooltip.redplanet.gas_tank.held", Math.round(tank.amount()),
                    Math.round(tank.capacity()), label).withStyle(ChatFormatting.GRAY));
        }
        if (state.getValue(com.redplanet.habitat.GasTankBlock.BLOCKED)) {
            lines.add(Component.translatable("tooltip.redplanet.gas_tank.blocked").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    /** The drill rig: what it is doing, where its bit is, and how much it has dug. */
    public static List<Component> drillRig(@Nullable BlockEntity blockEntity) {
        if (!(blockEntity instanceof com.redplanet.machine.drill.DrillRigBlockEntity drill)) {
            return List.of();
        }
        int status = drill.status();
        String key = switch (status) {
            case com.redplanet.machine.drill.DrillRigBlockEntity.STATUS_NO_POWER -> "gui.redplanet.drill_rig.status.no_power";
            case com.redplanet.machine.drill.DrillRigBlockEntity.STATUS_FULL -> "gui.redplanet.drill_rig.status.full";
            case com.redplanet.machine.drill.DrillRigBlockEntity.STATUS_DONE -> "gui.redplanet.drill_rig.status.done";
            default -> "gui.redplanet.drill_rig.status.working";
        };
        ChatFormatting colour = switch (status) {
            case com.redplanet.machine.drill.DrillRigBlockEntity.STATUS_NO_POWER,
                    com.redplanet.machine.drill.DrillRigBlockEntity.STATUS_FULL -> ChatFormatting.RED;
            case com.redplanet.machine.drill.DrillRigBlockEntity.STATUS_DONE -> ChatFormatting.GRAY;
            default -> ChatFormatting.GREEN;
        };
        return List.of(Component.translatable(key).withStyle(colour),
                Component.translatable("gui.redplanet.drill_rig.depth", drill.drillY()).withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.redplanet.drill_rig.mined", drill.mined()).withStyle(ChatFormatting.GRAY),
                Component.translatable(drill.cooled() ? "tooltip.redplanet.drill_rig.cooled" : "tooltip.redplanet.drill_rig.uncooled")
                        .withStyle(drill.cooled() ? ChatFormatting.AQUA : ChatFormatting.GRAY));
    }

    /** A fuel loader: what it is doing and what the rocket in front holds; or the test stand's fill. */
    public static List<Component> rocketFuel(@Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof com.redplanet.rocket.FuelLoaderBlockEntity loader) {
            var status = loader.status();
            ChatFormatting colour = switch (status) {
                case LOADING -> ChatFormatting.GREEN;
                case FULL -> ChatFormatting.AQUA;
                case NO_METHANE, NO_OXYGEN -> ChatFormatting.YELLOW;
                default -> ChatFormatting.GRAY;
            };
            List<Component> lines = new ArrayList<>(3);
            lines.add(Component.translatable(status.key()).withStyle(colour));
            if (status != com.redplanet.rocket.FuelLoaderBlockEntity.Status.NO_TARGET) {
                lines.add(propellantLine("methane", loader.targetMethane(), loader.targetMethaneCapacity()));
                if (loader.targetOxygenCapacity() > 0.0) {
                    lines.add(propellantLine("oxygen", loader.targetOxygen(), loader.targetOxygenCapacity()));
                }
            }
            return lines;
        }
        if (blockEntity instanceof com.redplanet.mainframe.MainframeTerminalBlockEntity terminal) {
            int status = terminal.status();
            ChatFormatting colour = status == com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_CALCULATING
                    ? ChatFormatting.GREEN
                    : status == com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_UNFORMED
                            || status == com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_NO_POWER
                            ? ChatFormatting.RED : ChatFormatting.YELLOW;
            return List.of(Component.translatable(com.redplanet.mainframe.MainframeTerminalBlockEntity.statusKey(status)).withStyle(colour),
                    Component.translatable("tooltip.redplanet.mainframe_terminal.progress", terminal.route().title(),
                            String.format("%.1f", terminal.syncedPercent())).withStyle(ChatFormatting.AQUA));
        }
        if (blockEntity instanceof com.redplanet.rocket.PropellantTestStandBlockEntity stand) {
            return List.of(propellantLine("methane", stand.methane(), stand.methaneCapacity()),
                    propellantLine("oxygen", stand.oxygen(), stand.oxygenCapacity()));
        }
        return List.of();
    }

    private static Component propellantLine(String gas, double held, double capacity) {
        return Component.translatable("tooltip.redplanet.propellant." + gas, Math.round(held), Math.round(capacity))
                .withStyle(ChatFormatting.GRAY);
    }

    public static List<Component> methaneGenerator(BlockState state) {
        return List.of(state.getValue(com.redplanet.machine.MethaneGeneratorBlock.LIT)
                ? Component.translatable("tooltip.redplanet.methane_generator.burning").withStyle(ChatFormatting.GREEN)
                : Component.translatable("tooltip.redplanet.methane_generator.idle").withStyle(ChatFormatting.GRAY));
    }

    public static List<Component> rtg(BlockState state) {
        int output = state.is(com.redplanet.block.RedPlanetBlocks.URANIUM_RTG.get())
                ? Tuning.URANIUM_RTG_OUTPUT_PER_TICK : Tuning.RTG_OUTPUT_PER_TICK;
        return List.of(Component.translatable("tooltip.redplanet.rtg.output", output)
                .withStyle(ChatFormatting.GOLD));
    }
}

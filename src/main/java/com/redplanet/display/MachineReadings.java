package com.redplanet.display;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.display.DisplayReadings.Value;
import com.redplanet.machine.SolarPanelBlockEntity;
import com.redplanet.machine.WeatherStationBlock;
import com.redplanet.machine.drill.DrillRigBlockEntity;
import com.redplanet.machine.fabricator.FabricatingRecipe;
import com.redplanet.machine.fabricator.FabricatorBlockEntity;
import com.redplanet.machine.fabricator.FabricatorPlanner;
import com.redplanet.machine.hangar.HangarBlockEntity;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import com.redplanet.machine.tier2.MillBlockEntity;
import com.redplanet.weather.DustStorm;
import com.redplanet.weather.MeteorShower;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Readings only Red Planet's own machines offer, on top of the ones anything with energy, items, fluid
 * or gas has ({@link DisplayReadings}): what a machine is doing, how far along its work is, the
 * fabricator's queue, the hangar bay's air and door, the drill's depth, a solar panel's output and the
 * weather station's forecast.
 */
public final class MachineReadings {
    private MachineReadings() {}

    static final String STATUS = "status";
    static final String PROGRESS = "progress";
    static final String QUEUE = "queue";
    static final String BAY_AIR = "bay_air";
    static final String BAY_DOOR = "bay_door";
    static final String DEPTH = "depth";
    static final String MINED = "mined";
    static final String SOLAR_OUTPUT = "solar_output";
    static final String SUN = "sun";
    static final String STORM = "storm";
    static final String METEORS = "meteors";
    static final String TIME_LEFT = "time_left";

    /** Adds the machine readings the block entity offers. */
    static void available(BlockEntity entity, List<String> out) {
        switch (entity) {
            case FabricatorBlockEntity fabricator -> out.addAll(List.of(STATUS, PROGRESS, QUEUE));
            case HangarBlockEntity hangar -> out.addAll(List.of(STATUS, PROGRESS, BAY_AIR, BAY_DOOR));
            case DrillRigBlockEntity drill -> out.addAll(List.of(STATUS, DEPTH, MINED));
            case MillBlockEntity mill -> out.add(PROGRESS);
            case RecyclerBlockEntity recycler -> out.add(PROGRESS);
            case SolarPanelBlockEntity panel -> out.addAll(List.of(SOLAR_OUTPUT, SUN));
            case WeatherStationBlock.Entity station -> out.addAll(List.of(STORM, METEORS));
            case com.redplanet.mainframe.MainframeTerminalBlockEntity terminal -> out.addAll(List.of(STATUS, PROGRESS, TIME_LEFT));
            default -> {
            }
        }
    }

    /** Reads a machine reading, or null if this block doesn't have it. */
    static @Nullable Value read(ServerLevel level, BlockPos pos, BlockEntity entity, String reading) {
        return switch (reading) {
            case STATUS -> status(level, entity);
            case PROGRESS -> progress(entity);
            case QUEUE -> entity instanceof FabricatorBlockEntity fabricator ? queue(level, fabricator) : null;
            case BAY_AIR -> {
                if (!(entity instanceof HangarBlockEntity hangar)) {
                    yield null;
                }
                double pressure = hangar.bayPressure(level);
                if (pressure < 0.0) {
                    yield new Value(text("display.redplanet.bay.open"), 0.0F, DisplayReadings.OFFLINE, 0.0);
                }
                float fraction = (float) Math.min(1.0, pressure);
                yield new Value(Math.round(pressure * 100.0) + "%", fraction,
                        pressure > Tuning.HANGAR_EMPTY_PRESSURE ? DisplayReadings.NORMAL : DisplayReadings.WARNING,
                        Math.round(pressure * 100.0));
            }
            case BAY_DOOR -> {
                if (!(entity instanceof HangarBlockEntity hangar)) {
                    yield null;
                }
                Boolean open = hangar.doorState(level);
                if (open == null) {
                    yield new Value(text("display.redplanet.door.none"), -1.0F, DisplayReadings.OFFLINE, Double.NaN);
                }
                yield new Value(text(open ? "display.redplanet.door.open" : "display.redplanet.door.shut"), open ? 1.0F : 0.0F,
                        open ? DisplayReadings.WARNING : DisplayReadings.NORMAL, open ? 1 : 0);
            }
            case DEPTH -> {
                if (!(entity instanceof DrillRigBlockEntity drill)) {
                    yield null;
                }
                int y = drill.drillY();
                float fraction = (float) (pos.getY() - y) / Math.max(1, pos.getY() - level.getMinBuildHeight());
                yield new Value("Y " + y, Math.min(1.0F, fraction), DisplayReadings.NORMAL, y);
            }
            case MINED -> entity instanceof DrillRigBlockEntity drill
                    ? new Value(DisplayReadings.number(drill.mined()), -1.0F, DisplayReadings.NORMAL, drill.mined())
                    : null;
            case SOLAR_OUTPUT -> entity instanceof SolarPanelBlockEntity panel
                    ? new Value(panel.output() + " FE/t", -1.0F,
                            panel.output() > 0 ? DisplayReadings.NORMAL : DisplayReadings.OFFLINE, panel.output())
                    : null;
            case SUN -> entity instanceof SolarPanelBlockEntity panel
                    ? new Value(panel.sunPercent() + "%", panel.sunPercent() / 100.0F,
                            panel.sunPercent() > 0 ? DisplayReadings.NORMAL : DisplayReadings.OFFLINE, panel.sunPercent())
                    : null;
            case TIME_LEFT -> entity instanceof com.redplanet.mainframe.MainframeTerminalBlockEntity terminal ? timeLeft(terminal) : null;
            case STORM, METEORS -> entity instanceof WeatherStationBlock.Entity ? weather(level, entity.getBlockState(), reading) : null;
            default -> null;
        };
    }

    private static @Nullable Value status(ServerLevel level, BlockEntity entity) {
        switch (entity) {
            case FabricatorBlockEntity fabricator -> {
                int status = fabricator.status();
                String key = switch (status) {
                    case FabricatorBlockEntity.STATUS_WORKING -> "gui.redplanet.fabricator.status.working";
                    case FabricatorBlockEntity.STATUS_MISSING -> "gui.redplanet.fabricator.status.missing";
                    case FabricatorBlockEntity.STATUS_OUTPUT_FULL -> "gui.redplanet.fabricator.status.output_full";
                    case FabricatorBlockEntity.STATUS_NO_POWER -> "gui.redplanet.fabricator.status.no_power";
                    case FabricatorBlockEntity.STATUS_NO_AIR -> "gui.redplanet.tier2.no_air";
                    case FabricatorBlockEntity.STATUS_NO_COOLANT -> "gui.redplanet.tier2.no_coolant";
                    default -> "gui.redplanet.fabricator.status.idle";
                };
                int colour = switch (status) {
                    case FabricatorBlockEntity.STATUS_WORKING -> DisplayReadings.NORMAL;
                    case FabricatorBlockEntity.STATUS_IDLE -> DisplayReadings.OFFLINE;
                    case FabricatorBlockEntity.STATUS_OUTPUT_FULL -> DisplayReadings.WARNING;
                    default -> DisplayReadings.DANGER;
                };
                return new Value(text(key), -1.0F, colour, status);
            }
            case HangarBlockEntity hangar -> {
                int status = hangar.status();
                String key = switch (status) {
                    case HangarBlockEntity.STATUS_READY -> "display.redplanet.hangar.ready";
                    case HangarBlockEntity.STATUS_NO_FLOOR -> "display.redplanet.hangar.no_floor";
                    case HangarBlockEntity.STATUS_NO_ROOF -> "display.redplanet.hangar.no_roof";
                    case HangarBlockEntity.STATUS_BLOCKED -> "display.redplanet.hangar.blocked";
                    case HangarBlockEntity.STATUS_BUILDING -> "display.redplanet.hangar.building";
                    default -> "display.redplanet.hangar.no_power";
                };
                int colour = status == HangarBlockEntity.STATUS_READY || status == HangarBlockEntity.STATUS_BUILDING
                        ? DisplayReadings.NORMAL
                        : status == HangarBlockEntity.STATUS_NO_POWER ? DisplayReadings.DANGER : DisplayReadings.WARNING;
                return new Value(text(key), -1.0F, colour, status);
            }
            case DrillRigBlockEntity drill -> {
                int status = drill.status();
                String key = switch (status) {
                    case DrillRigBlockEntity.STATUS_WORKING -> "gui.redplanet.drill_rig.status.working";
                    case DrillRigBlockEntity.STATUS_NO_POWER -> "gui.redplanet.drill_rig.status.no_power";
                    case DrillRigBlockEntity.STATUS_FULL -> "gui.redplanet.drill_rig.status.full";
                    default -> "gui.redplanet.drill_rig.status.done";
                };
                int colour = switch (status) {
                    case DrillRigBlockEntity.STATUS_WORKING -> DisplayReadings.NORMAL;
                    case DrillRigBlockEntity.STATUS_NO_POWER -> DisplayReadings.DANGER;
                    case DrillRigBlockEntity.STATUS_FULL -> DisplayReadings.WARNING;
                    default -> DisplayReadings.OFFLINE;
                };
                return new Value(text(key), -1.0F, colour, status);
            }
            case com.redplanet.mainframe.MainframeTerminalBlockEntity terminal -> {
                int status = terminal.status();
                int colour = switch (status) {
                    case com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_CALCULATING -> DisplayReadings.NORMAL;
                    case com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_NEEDS_CHIP,
                            com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_OUTPUT_FULL,
                            com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_PAUSED,
                            com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_LIMIT_ZERO -> DisplayReadings.WARNING;
                    case com.redplanet.mainframe.MainframeTerminalBlockEntity.STATUS_UNFORMED -> DisplayReadings.OFFLINE;
                    default -> DisplayReadings.DANGER;
                };
                return new Value(text(com.redplanet.mainframe.MainframeTerminalBlockEntity.statusKey(status)), -1.0F, colour, status);
            }
            default -> {
                return null;
            }
        }
    }

    /** The mainframe's time left on its route at the power coming in now. */
    private static Value timeLeft(com.redplanet.mainframe.MainframeTerminalBlockEntity terminal) {
        long ticks = terminal.ticksLeft();
        if (ticks < 0) {
            return new Value(text("display.redplanet.time_left.never"), -1.0F, DisplayReadings.OFFLINE, Double.NaN);
        }
        long minutes = (ticks + 1199) / 1200;
        return new Value(duration(ticks), -1.0F, DisplayReadings.NORMAL, minutes);
    }

    /** How far along the work in hand is, from the machine's own progress figures. */
    private static @Nullable Value progress(BlockEntity entity) {
        int done;
        int needed;
        switch (entity) {
            case FabricatorBlockEntity fabricator -> {
                ContainerData data = fabricator.data();
                done = data.get(FabricatorBlockEntity.DATA_PROGRESS);
                needed = data.get(FabricatorBlockEntity.DATA_MAX_PROGRESS);
            }
            case HangarBlockEntity hangar -> {
                done = hangar.building() ? hangar.progress() : 0;
                needed = Tuning.HANGAR_BUILD_TICKS;
            }
            case MillBlockEntity mill -> {
                done = mill.data().get(MillBlockEntity.DATA_PROGRESS);
                needed = mill.data().get(MillBlockEntity.DATA_MAX_PROGRESS);
            }
            case RecyclerBlockEntity recycler -> {
                done = recycler.data().get(RecyclerBlockEntity.DATA_PROGRESS);
                needed = recycler.data().get(RecyclerBlockEntity.DATA_MAX_PROGRESS);
            }
            case com.redplanet.mainframe.MainframeTerminalBlockEntity terminal -> {
                // Per mille, so a 100 million FE route still moves visibly.
                done = (int) Math.round(terminal.fraction() * 1000.0);
                needed = 1000;
            }
            default -> {
                return null;
            }
        }
        float fraction = needed <= 0 ? 0.0F : Math.min(1.0F, (float) done / needed);
        return new Value(Math.round(fraction * 100.0F) + "%", fraction,
                done > 0 ? DisplayReadings.NORMAL : DisplayReadings.OFFLINE, Math.round(fraction * 100.0F));
    }

    /** The queue: how many crafts are waiting, and what the next one makes. */
    private static Value queue(ServerLevel level, FabricatorBlockEntity fabricator) {
        List<FabricatorPlanner.QueueEntry> queue = fabricator.queue();
        int total = 0;
        for (FabricatorPlanner.QueueEntry entry : queue) {
            total += entry.count();
        }
        if (queue.isEmpty()) {
            return new Value(text("display.redplanet.queue.empty"), -1.0F, DisplayReadings.OFFLINE, 0);
        }
        FabricatorPlanner.QueueEntry head = queue.get(0);
        String name = level.getRecipeManager().byKey(head.recipe())
                .map(holder -> holder.value() instanceof FabricatingRecipe recipe ? recipe.result().getHoverName().getString() : "?")
                .orElse("?");
        String text = head.count() + " " + name + (total > head.count() ? " +" + (total - head.count()) : "");
        return new Value(text, (float) queue.size() / FabricatorBlockEntity.MAX_QUEUE, DisplayReadings.NORMAL, total);
    }

    /** The forecast, as the weather station's own use gives it: dark without power or off the planet. */
    private static Value weather(ServerLevel level, BlockState station, String reading) {
        if (level.dimension() != RedPlanetDimensions.RED_PLANET
                || station.getValue(WeatherStationBlock.ALERT) == WeatherStationBlock.Alert.OFF) {
            return new Value(text("display.redplanet.weather.off"), -1.0F, DisplayReadings.OFFLINE, Double.NaN);
        }
        if (reading.equals(STORM)) {
            DustStorm storm = DustStorm.get(level);
            int minutes = minutes(storm.remaining());
            return switch (storm.phase()) {
                case CALM -> new Value(text("display.redplanet.weather.in", minutes), storm.intensity(),
                        storm.remaining() <= Tuning.WEATHER_STATION_LEAD ? DisplayReadings.WARNING : DisplayReadings.NORMAL,
                        minutes);
                case RISING -> new Value(text("display.redplanet.weather.storm_rising"), storm.intensity(),
                        DisplayReadings.DANGER, 0);
                case RAGING -> new Value(text("display.redplanet.weather.storm_raging", minutes), storm.intensity(),
                        DisplayReadings.DANGER, 0);
                case FADING -> new Value(text("display.redplanet.weather.storm_fading"), storm.intensity(),
                        DisplayReadings.WARNING, 0);
            };
        }
        MeteorShower shower = MeteorShower.get(level);
        int minutes = minutes(shower.remaining());
        if (shower.active()) {
            return new Value(text("display.redplanet.weather.meteors_now", minutes), 1.0F, DisplayReadings.DANGER, 0);
        }
        return new Value(text("display.redplanet.weather.in", minutes), 0.0F,
                shower.remaining() <= Tuning.WEATHER_STATION_LEAD ? DisplayReadings.WARNING : DisplayReadings.NORMAL, minutes);
    }

    /** Real time from ticks, at 20 a second: "2h 05m", "14m 30s", "40s". */
    public static String duration(long ticks) {
        long seconds = (ticks + 19) / 20;
        long hours = seconds / 3600;
        long minutes = seconds / 60 % 60;
        if (hours > 0) {
            return String.format("%dh %02dm", hours, minutes);
        }
        if (minutes > 0) {
            return String.format("%dm %02ds", minutes, seconds % 60);
        }
        return seconds + "s";
    }

    /** Ticks as whole minutes, at least one: as the weather station says them. */
    private static int minutes(int ticks) {
        return Math.max(1, (ticks + 600) / 1200);
    }

    private static String text(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }
}

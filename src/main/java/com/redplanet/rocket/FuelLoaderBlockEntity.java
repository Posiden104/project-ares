package com.redplanet.rocket;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasPorts;
import com.redplanet.gas.GasStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Moves methane and oxygen into a rocket, always in the burn ratio
 * ({@link Tuning#PROPELLANT_OXYGEN_PER_METHANE} oxygen for each methane).
 *
 * <ul>
 *   <li>It fills whatever is in front of its nozzle that takes propellant ({@link PropellantHandler#BLOCK}):
 *       the propellant test stand now, the rocket later.
 *   <li>It draws from what touches its other five faces with Red Planet's gas capability: methane from
 *       methane and methane propellant tanks or a Sabatier reactor's top; oxygen from oxygen propellant
 *       tanks, an electrolyzer, or air storage tanks, whose CO2 it leaves behind. With Mekanism installed,
 *       oxygen also comes from anything holding Mekanism oxygen. Methane never does: Mekanism has none.
 *   <li>Up to {@link Tuning#FUEL_LOADER_METHANE_PER_TICK} methane a tick, never more of either gas than
 *       the other can match, so a rocket can't end up with fuel it can't burn. A redstone signal holds it.
 *   <li>A target with no oxygen tank (the tier 3 ship, whose nuclear engine burns none) gets methane alone.
 * </ul>
 *
 * <p>It holds no gas itself: what it takes out of a tank goes straight into the rocket in the same tick,
 * on the server. Two players watching it can't make it move anything twice.
 */
public class FuelLoaderBlockEntity extends BlockEntity {
    /** Ticks between moves; each move is this many ticks' worth. */
    private static final int INTERVAL = 5;
    /** More than any tank holds: what to ask for to see everything a source has. */
    private static final double ALL = 1.0E6;

    /** What it is doing, for the look-at line and the readout. */
    public enum Status {
        NO_TARGET, HELD, NO_METHANE, NO_OXYGEN, FULL, LOADING;

        public String key() {
            return "status.redplanet.fuel_loader." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private Status status = Status.NO_TARGET;
    /** What the thing in front held at the last move, for the look-at lines. */
    private double targetMethane;
    private double targetOxygen;
    private double targetMethaneCapacity;
    private double targetOxygenCapacity;
    private int signal;

    public FuelLoaderBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.FUEL_LOADER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FuelLoaderBlockEntity loader) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), INTERVAL) != 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        Status before = loader.status;
        int signalBefore = loader.signal;
        double methaneBefore = loader.targetMethane;
        loader.status = loader.move(server, pos, state);
        boolean loading = loader.status == Status.LOADING;
        if (state.getValue(FuelLoaderBlock.LOADING) != loading) {
            level.setBlock(pos, state.setValue(FuelLoaderBlock.LOADING, loading), Block.UPDATE_CLIENTS);
        }
        if (loader.signal != signalBefore) {
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
        if (loader.status != before || Math.abs(loader.targetMethane - methaneBefore) >= 1.0) {
            loader.setChanged();
            level.sendBlockUpdated(pos, loader.getBlockState(), loader.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** One move: from the tanks on its sides into what is in front. Returns what it is doing now. */
    private Status move(ServerLevel level, BlockPos pos, BlockState state) {
        Direction front = state.getValue(FuelLoaderBlock.FACING);
        PropellantHandler target = target(level, pos, front);
        if (target == null) {
            targetMethane = targetOxygen = targetMethaneCapacity = targetOxygenCapacity = 0.0;
            signal = 0;
            return Status.NO_TARGET;
        }
        targetMethaneCapacity = target.methaneCapacity();
        targetOxygenCapacity = target.oxygenCapacity();
        Status result = load(level, pos, front, target, state.getValue(FuelLoaderBlock.POWERED));
        targetMethane = target.methane();
        targetOxygen = target.oxygen();
        signal = signal(target);
        return result;
    }

    /** Methane alone, for an engine that burns no oxygen. */
    private static Status loadMethane(ServerLevel level, BlockPos pos, Direction front, PropellantHandler target,
            boolean held) {
        double room = target.methaneSpace();
        if (room <= 1.0E-6) {
            return Status.FULL;
        }
        if (held) {
            return Status.HELD;
        }
        double got = draw(sources(level, pos, front, Gas.CH4), Gas.CH4,
                Math.min(Tuning.FUEL_LOADER_METHANE_PER_TICK * INTERVAL, room));
        if (got <= 1.0E-9) {
            return Status.NO_METHANE;
        }
        target.fill(got, 0.0);
        return Status.LOADING;
    }

    private Status load(ServerLevel level, BlockPos pos, Direction front, PropellantHandler target, boolean held) {
        if (target.oxygenCapacity() <= 0.0) {
            return loadMethane(level, pos, front, target, held);
        }
        double ratio = Tuning.PROPELLANT_OXYGEN_PER_METHANE;
        // How much methane this move can carry: the rate, then what the rocket has room for of both.
        double room = Math.min(target.methaneSpace(), target.oxygenSpace() / ratio);
        if (room <= 1.0E-6) {
            return Status.FULL;
        }
        if (held) {
            return Status.HELD;
        }
        List<GasHandler> methaneSources = sources(level, pos, front, Gas.CH4);
        List<GasHandler> oxygenSources = sources(level, pos, front, Gas.O2);
        double methaneThere = available(methaneSources, Gas.CH4);
        double oxygenThere = available(oxygenSources, Gas.O2);
        if (methaneThere <= 1.0E-6) {
            return Status.NO_METHANE;
        }
        if (oxygenThere <= 1.0E-6) {
            return Status.NO_OXYGEN;
        }
        double methane = Math.min(Math.min(Tuning.FUEL_LOADER_METHANE_PER_TICK * INTERVAL, room),
                Math.min(methaneThere, oxygenThere / ratio));
        if (methane <= 1.0E-6) {
            return Status.NO_METHANE;
        }
        double gotMethane = draw(methaneSources, Gas.CH4, methane);
        double gotOxygen = draw(oxygenSources, Gas.O2, gotMethane * ratio);
        // The tanks said they had it; if one came up short, the other gas goes back where it can.
        double burnable = Math.min(gotMethane, gotOxygen / ratio);
        giveBack(methaneSources, Gas.CH4, gotMethane - burnable);
        giveBack(oxygenSources, Gas.O2, gotOxygen - burnable * ratio);
        if (burnable > 1.0E-9) {
            target.fill(burnable, burnable * ratio);
        }
        return Status.LOADING;
    }

    /** What is in front of the nozzle that takes propellant. */
    private static @Nullable PropellantHandler target(ServerLevel level, BlockPos pos, Direction front) {
        BlockPos cell = pos.relative(front);
        if (!level.isLoaded(cell)) {
            return null;
        }
        PropellantHandler block = level.getCapability(PropellantHandler.BLOCK, cell, front.getOpposite());
        if (block != null) {
            return block;
        }
        // A rocket standing in front of the nozzle: on a pad its body reaches over the pad's edge. On a heavy pad
        // it stands a block further in, so the hose reaches on over the pad.
        PropellantHandler near = rocketAt(level, cell);
        if (near != null || !LaunchPads.isPad(level, cell.below())) {
            return near;
        }
        BlockPos further = cell.relative(front);
        return level.isLoaded(further) && LaunchPads.isPad(level, further.below()) ? rocketAt(level, further) : null;
    }

    private static @Nullable PropellantHandler rocketAt(ServerLevel level, BlockPos cell) {
        for (net.minecraft.world.entity.Entity entity : level.getEntities((net.minecraft.world.entity.Entity) null,
                new net.minecraft.world.phys.AABB(cell).inflate(0.5))) {
            PropellantHandler handler = entity.getCapability(PropellantHandler.ENTITY);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    /** What touches its five other faces and gives out {@code kind}. */
    private static List<GasHandler> sources(ServerLevel level, BlockPos pos, Direction front, Gas kind) {
        List<GasHandler> out = new ArrayList<>(2);
        for (Direction side : Direction.values()) {
            if (side == front) {
                continue;
            }
            BlockPos cell = pos.relative(side);
            if (!level.isLoaded(cell)) {
                continue;
            }
            GasHandler handler = GasPorts.neighbour(level, cell, side.getOpposite(), kind);
            if (handler != null) {
                out.add(handler);
            }
        }
        return out;
    }

    /** How much of {@code gas} the sources could give now: oxygen only, out of air. */
    private static double available(List<GasHandler> sources, Gas gas) {
        double total = 0.0;
        for (GasHandler source : sources) {
            total += source.extract(ALL, true).get(gas);
        }
        return total;
    }

    /**
     * Takes up to {@code wanted} of {@code gas} from the sources, in turn. Out of air, it takes enough of
     * the mixture to get that much oxygen and puts the CO2 back.
     */
    private static double draw(List<GasHandler> sources, Gas gas, double wanted) {
        double got = 0.0;
        for (GasHandler source : sources) {
            double left = wanted - got;
            if (left <= 1.0E-9) {
                break;
            }
            GasStack there = source.extract(ALL, true);
            double share = there.get(gas);
            if (share <= 1.0E-9) {
                continue;
            }
            double ask = Math.min(there.total(), left * there.total() / share);
            GasStack out = source.extract(ask, false);
            got += out.get(gas);
            double rest = out.total() - out.get(gas);
            if (rest > 1.0E-9) {
                Map<Gas, Double> back = new java.util.EnumMap<>(Gas.class);
                out.amounts().forEach((g, amount) -> {
                    if (g != gas) {
                        back.put(g, amount);
                    }
                });
                source.insert(new GasStack(back), false);
            }
        }
        return got;
    }

    /** Puts {@code amount} of {@code gas} back into the first sources with room. */
    private static void giveBack(List<GasHandler> sources, Gas gas, double amount) {
        for (GasHandler source : sources) {
            if (amount <= 1.0E-9) {
                return;
            }
            amount -= source.insert(new GasStack(Map.of(gas, amount)), false);
        }
    }

    /** A propellant handler's fill as a comparator signal: 0 empty, 15 full, 1 for any fuel at all. */
    public static int signal(PropellantHandler handler) {
        double fraction = handler.fraction();
        if (fraction >= 1.0 - 1.0E-6) {
            return 15;
        }
        return handler.methane() <= 1.0E-6 && handler.oxygen() <= 1.0E-6 ? 0 : Math.max(1, (int) Math.floor(fraction * 14.0));
    }

    public int comparatorSignal() {
        return signal;
    }

    public Status status() {
        return status;
    }

    public double targetMethane() {
        return targetMethane;
    }

    public double targetOxygen() {
        return targetOxygen;
    }

    public double targetMethaneCapacity() {
        return targetMethaneCapacity;
    }

    public double targetOxygenCapacity() {
        return targetOxygenCapacity;
    }

    /** "Loading · Methane 300 / 750 · Oxygen 600 / 1,500" */
    public Component readout() {
        Component what = Component.translatable(status.key());
        if (status == Status.NO_TARGET) {
            return what;
        }
        if (targetOxygenCapacity <= 0.0) {
            return Component.translatable("message.redplanet.fuel_loader.readout_methane", what,
                    Math.round(targetMethane), Math.round(targetMethaneCapacity));
        }
        return Component.translatable("message.redplanet.fuel_loader.readout", what,
                Math.round(targetMethane), Math.round(targetMethaneCapacity),
                Math.round(targetOxygen), Math.round(targetOxygenCapacity));
    }

    // --- Saving and syncing: only what it last saw, for players to read ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSeen(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int index = tag.getInt("status");
        status = Status.values()[Mth.clamp(index, 0, Status.values().length - 1)];
        targetMethane = tag.getDouble("methane");
        targetOxygen = tag.getDouble("oxygen");
        targetMethaneCapacity = tag.getDouble("methane_capacity");
        targetOxygenCapacity = tag.getDouble("oxygen_capacity");
        signal = tag.getInt("signal");
    }

    private void writeSeen(CompoundTag tag) {
        tag.putInt("status", status.ordinal());
        tag.putDouble("methane", targetMethane);
        tag.putDouble("oxygen", targetOxygen);
        tag.putDouble("methane_capacity", targetMethaneCapacity);
        tag.putDouble("oxygen_capacity", targetOxygenCapacity);
        tag.putInt("signal", signal);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeSeen(tag);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

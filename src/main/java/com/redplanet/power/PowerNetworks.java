package com.redplanet.power;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.battery.BatteryBlockEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Power networks: runs of cable and fields of solar panels that carry power as one.
 *
 * <p>A <b>conduit</b> is a block that passes power along to its own kind: a {@link CableBlock} or a
 * {@link SolarPanelBlock}. Touching conduits form one network. Anything else touching the network that
 * answers NeoForge's energy capability — our machines, a battery, another mod's cable — is an
 * <b>endpoint</b>, and power put into the network is shared out between the endpoints.
 *
 * <p>Cables hold no power themselves. Power pushed into one (by an RTG, a battery, another mod's
 * generator) is handed straight on to the endpoints, minus whoever pushed it. That keeps a cable
 * network free of buffers that could slosh power back and forth.
 *
 * <p>Solar panels are conduits too, which is how a field of panels feeds a machine that touches only
 * one of them. Their power goes out once per tick per network, pooled (see {@link #pushSolar}), and it
 * is <b>unregulated</b>: a battery that is full when the sun keeps pushing takes damage
 * ({@link BatteryBlockEntity#overcharge}). A charge controller between the panels and the battery is
 * the fix — its own output is regulated.
 *
 * <p>Networks are found by a flood fill and cached per level. Any change next to a conduit, and any
 * chunk loading or unloading, drops the cached network; it is rebuilt the next time it is used.
 * Server side only.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class PowerNetworks {
    private PowerNetworks() {}

    /** A network: its conduits, its solar panels, and the blocks it can deliver to (with the faces it touches). */
    public static final class Network {
        final List<BlockPos> nodes = new ArrayList<>();
        final List<BlockPos> panels = new ArrayList<>();
        final Map<BlockPos, List<Direction>> endpoints = new LinkedHashMap<>();

        public List<BlockPos> panels() {
            return panels;
        }

        public int size() {
            return nodes.size();
        }
    }

    private static final Map<LevelAccessor, Long2ObjectOpenHashMap<Network>> CACHE = new WeakHashMap<>();

    /** Guards against a foreign block pushing back into our network while it is delivering. */
    private static boolean delivering;

    /** Whether this block passes power along to its neighbours of the same kind. */
    public static boolean isConduit(BlockState state) {
        return state.getBlock() instanceof CableBlock || state.getBlock() instanceof SolarPanelBlock;
    }

    /** The network the conduit at {@code pos} belongs to, building it if needed. */
    public static Network get(Level level, BlockPos pos) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        Network network = cache.get(pos.asLong());
        if (network == null) {
            network = build(level, pos);
            for (BlockPos node : network.nodes) {
                cache.put(node.asLong(), network);
            }
        }
        return network;
    }

    /**
     * Forgets the cached network at {@code pos} and at each of its neighbours. Called when a conduit is
     * placed, removed, or sees a neighbour change.
     */
    public static void invalidate(LevelAccessor level, BlockPos pos) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.get(level);
        if (cache == null || cache.isEmpty()) {
            return;
        }
        forget(cache, pos);
        for (Direction side : Direction.values()) {
            forget(cache, pos.relative(side));
        }
    }

    private static void forget(Long2ObjectOpenHashMap<Network> cache, BlockPos pos) {
        Network network = cache.remove(pos.asLong());
        if (network != null) {
            for (BlockPos node : network.nodes) {
                cache.remove(node.asLong());
            }
        }
    }

    private static Network build(Level level, BlockPos start) {
        Network network = new Network();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet visited = new LongOpenHashSet();
        queue.enqueue(start.asLong());
        visited.add(start.asLong());
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();

        while (!queue.isEmpty() && network.nodes.size() < Tuning.CABLE_MAX_NETWORK) {
            BlockPos pos = BlockPos.of(queue.dequeueLong());
            BlockState state = level.getBlockState(pos);
            if (!isConduit(state)) {
                continue;
            }
            network.nodes.add(pos);
            if (state.getBlock() instanceof SolarPanelBlock) {
                network.panels.add(pos);
            }
            for (Direction side : Direction.values()) {
                next.setWithOffset(pos, side);
                // Never load a chunk to follow a cable. A network that crosses into unloaded ground stops
                // there, and is rebuilt when that chunk loads.
                if (!level.isLoaded(next)) {
                    continue;
                }
                BlockState neighbour = level.getBlockState(next);
                if (isConduit(neighbour)) {
                    if (visited.add(next.asLong())) {
                        queue.enqueue(next.asLong());
                    }
                } else if (!neighbour.isAir()
                        && level.getCapability(Capabilities.EnergyStorage.BLOCK, next, side.getOpposite()) != null) {
                    network.endpoints.computeIfAbsent(next.immutable(), p -> new ArrayList<>(2)).add(side.getOpposite());
                }
            }
        }
        return network;
    }

    /**
     * Shares {@code amount} out between the network's endpoints, skipping {@code exclude} (whoever
     * pushed it in). Returns how much was taken.
     *
     * <p>Each endpoint is offered an even share of what is left, so one that takes less leaves more for
     * the rest. With {@code unregulated}, a full battery among the endpoints is overcharged.
     */
    public static int deliver(Level level, Network network, int amount, @Nullable BlockPos exclude,
            boolean unregulated, boolean simulate) {
        if (amount <= 0 || delivering || network.endpoints.isEmpty()) {
            return 0;
        }
        delivering = true;
        try {
            List<IEnergyStorage> targets = new ArrayList<>(network.endpoints.size());
            for (Map.Entry<BlockPos, List<Direction>> entry : network.endpoints.entrySet()) {
                BlockPos pos = entry.getKey();
                if (pos.equals(exclude) || !level.isLoaded(pos)) {
                    continue;
                }
                for (Direction face : entry.getValue()) {
                    IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                    if (target != null && target.canReceive()) {
                        targets.add(target);
                        break;
                    }
                }
            }

            int remaining = amount;
            for (int i = 0; i < targets.size() && remaining > 0; i++) {
                IEnergyStorage target = targets.get(i);
                int left = targets.size() - i;
                int share = (remaining + left - 1) / left;
                if (unregulated && !simulate && target instanceof BatteryBlockEntity.Input input) {
                    // A battery offered solar power it has no room for is being overcharged.
                    remaining -= input.receiveUnregulated(share);
                } else {
                    remaining -= target.receiveEnergy(share, simulate);
                }
            }
            return amount - remaining;
        } finally {
            delivering = false;
        }
    }

    /**
     * Sends the network's solar power out for this tick: what every panel has buffered (up to
     * {@link Tuning#SOLAR_PUSH_PER_TICK} each), pooled and delivered once, then taken back from the
     * panels in order. Run by the network's first panel only, so a field of panels costs one delivery
     * a tick rather than one per panel.
     */
    public static void pushSolar(Level level, BlockPos leader, Network network) {
        if (network.panels.isEmpty() || !network.panels.get(0).equals(leader)) {
            return;
        }
        int total = 0;
        List<com.redplanet.machine.SolarPanelBlockEntity> panels = new ArrayList<>(network.panels.size());
        for (BlockPos pos : network.panels) {
            if (level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof com.redplanet.machine.SolarPanelBlockEntity panel) {
                panels.add(panel);
                total += panel.buffer().getEnergyStored();
            }
        }
        if (total <= 0) {
            return;
        }
        int pooled = Math.min(total, Tuning.SOLAR_PUSH_PER_TICK * panels.size());
        int taken = deliver(level, network, pooled, null, true, false);
        if (taken <= 0 && evenlySpread(panels, total)) {
            return;
        }
        // The field is one big buffer: what is left is shared out evenly, so every panel charges and
        // drains together instead of the first few emptying while the rest sit full.
        int left = total - taken;
        int each = left / panels.size();
        int extra = left % panels.size();
        for (int i = 0; i < panels.size(); i++) {
            panels.get(i).setBuffered(each + (i < extra ? 1 : 0));
        }
    }

    /** Whether the panels' buffers already differ by at most one, i.e. there is nothing to even out. */
    private static boolean evenlySpread(List<com.redplanet.machine.SolarPanelBlockEntity> panels, int total) {
        int each = total / panels.size();
        for (com.redplanet.machine.SolarPanelBlockEntity panel : panels) {
            int stored = panel.buffer().getEnergyStored();
            if (stored != each && stored != each + 1) {
                return false;
            }
        }
        return true;
    }

    // --- Keep the cache honest ---

    /** A chunk coming or going can join or split a network; drop the level's cache and rebuild on demand. */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.getLevel().isClientSide()) {
            clear(event.getLevel());
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!event.getLevel().isClientSide()) {
            clear(event.getLevel());
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        CACHE.remove(event.getLevel());
    }

    private static void clear(LevelAccessor level) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.get(level);
        if (cache != null) {
            cache.clear();
        }
    }
}

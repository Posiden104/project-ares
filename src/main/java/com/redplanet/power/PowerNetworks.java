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
 * <p>A solar stand under a panel is that panel's post, and a conduit open on every face, so cables
 * plug into the post's foot.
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
        /** The most it carries in a tick: its weakest cable's {@link CableBlock#throughput()}. */
        int limit = Integer.MAX_VALUE;
        /** The tick {@link #used} counts for, and how much it has carried in it. */
        long tick = Long.MIN_VALUE;
        int used;

        public List<BlockPos> panels() {
            return panels;
        }

        /** The most it carries in a tick, in FE. */
        public int limit() {
            return limit;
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
        return state.getBlock() instanceof CableBlock || state.getBlock() instanceof SolarPanelBlock
                || state.getBlock() instanceof SealedCableBlock
                || (state.getBlock() instanceof com.redplanet.machine.SolarScaffoldBlock
                        && state.getValue(com.redplanet.machine.SolarScaffoldBlock.MOUNTED));
    }

    /**
     * Whether a conduit lets power through this face. A solar panel's top is its cells, never a
     * connection; a sealed cable's faces are whatever the wrench last set them to.
     */
    public static boolean opens(BlockState state, Direction face) {
        if (state.getBlock() instanceof SolarPanelBlock) {
            return face != Direction.UP;
        }
        if (state.getBlock() instanceof SealedCableBlock) {
            return SealedCableBlock.isOpen(state, face);
        }
        return true;
    }

    /**
     * How much a conduit lets a network carry in a tick: its tier for a cable, iron's for a sealed
     * cable, no limit for a solar panel (a field of panels is wired together inside).
     */
    public static int throughputOf(BlockState state) {
        if (state.getBlock() instanceof CableBlock cable) {
            return cable.throughput();
        }
        if (state.getBlock() instanceof SealedCableBlock) {
            return state.getValue(SealedCableBlock.COPPER) ? Tuning.COPPER_CABLE_THROUGHPUT : Tuning.CABLE_THROUGHPUT;
        }
        return Integer.MAX_VALUE;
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
            network.limit = Math.min(network.limit, throughputOf(state));
            if (state.getBlock() instanceof SolarPanelBlock) {
                network.panels.add(pos);
            }
            for (Direction side : Direction.values()) {
                if (!opens(state, side)) {
                    continue;
                }
                next.setWithOffset(pos, side);
                // Never load a chunk to follow a cable. A network that crosses into unloaded ground stops
                // there, and is rebuilt when that chunk loads.
                if (!level.isLoaded(next)) {
                    continue;
                }
                BlockState neighbour = level.getBlockState(next);
                if (isConduit(neighbour)) {
                    if (opens(neighbour, side.getOpposite()) && visited.add(next.asLong())) {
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
        // No more than the weakest cable carries in a tick, all pushes into the network together.
        long now = level.getGameTime();
        if (network.tick != now) {
            network.tick = now;
            network.used = 0;
        }
        amount = Math.min(amount, Math.max(0, network.limit - network.used));
        if (amount <= 0) {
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

            // Shared out in rounds: each endpoint still taking power is offered an even share of what
            // is left, and what one cannot use goes round again to the rest. One pass alone left a
            // big load starved beside a small one — a resistor beside a lamp got half the power.
            int remaining = amount;
            List<IEnergyStorage> open = targets;
            while (remaining > 0 && !open.isEmpty()) {
                List<IEnergyStorage> stillTaking = new ArrayList<>(open.size());
                int before = remaining;
                for (int i = 0; i < open.size() && remaining > 0; i++) {
                    IEnergyStorage target = open.get(i);
                    int left = open.size() - i;
                    int share = (remaining + left - 1) / left;
                    // Pushed from a both-ways face: other both-ways storage only gets evened out.
                    int limit = EnergyPush.limitFor(target);
                    boolean limited = limit < share;
                    share = Math.min(share, limit);
                    if (share <= 0) {
                        continue;
                    }
                    int taken;
                    if (unregulated && !simulate && target instanceof BatteryBlockEntity.Input input) {
                        // A battery offered solar power it has no room for is being overcharged.
                        taken = input.receiveUnregulated(share);
                    } else {
                        taken = target.receiveEnergy(share, simulate);
                    }
                    remaining -= taken;
                    if (taken == share && !limited) {
                        stillTaking.add(target);
                    }
                }
                if (remaining == before || simulate) {
                    break; // nobody took anything more (a simulation cannot see what a real round would leave)
                }
                open = stillTaking;
            }
            if (!simulate) {
                network.used += amount - remaining;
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

package com.redplanet.habitat;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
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
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Duct networks: touching {@link DuctBlock ducts} carry air as one, from any oxygen generator touching
 * them to every {@link SupplyVentBlock supply vent} they reach, and between them and any
 * {@link StorageTankBlock storage tanks} touching them. Air goes both ways: a tank pumping through a duct
 * draws the rooms its vents face, and a {@link Co2ScrubberBlock scrubber} on a duct cleans them.
 *
 * <p>Found by a flood fill and cached per level, like {@link com.redplanet.power.PowerNetworks}: any change
 * next to a duct, and any chunk loading or unloading, drops the cached network. Server side only.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class DuctNetworks {
    private DuctNetworks() {}

    /** A network: its ducts, the supply vents it feeds and the storage tanks it touches. */
    public static final class Network {
        final List<BlockPos> ducts = new ArrayList<>();
        final List<BlockPos> vents = new ArrayList<>();
        final List<BlockPos> tanks = new ArrayList<>();

        public List<BlockPos> vents() {
            return vents;
        }

        public List<BlockPos> tanks() {
            return tanks;
        }

        public int size() {
            return ducts.size();
        }
    }

    private static final Map<LevelAccessor, Long2ObjectOpenHashMap<Network>> CACHE = new WeakHashMap<>();

    /** Whether this block carries air along a duct run: a duct, or a sealed duct in a wall. */
    public static boolean isDuct(BlockState state) {
        return state.getBlock() instanceof DuctBlock || state.getBlock() instanceof SealedDuctBlock;
    }

    /** The network the duct at {@code pos} belongs to, building it if needed. */
    public static Network get(Level level, BlockPos pos) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        Network network = cache.get(pos.asLong());
        if (network == null) {
            network = build(level, pos);
            for (BlockPos duct : network.ducts) {
                cache.put(duct.asLong(), network);
            }
        }
        return network;
    }

    /** Forgets the cached network at {@code pos} and its neighbours. */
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
            for (BlockPos duct : network.ducts) {
                cache.remove(duct.asLong());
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
        while (!queue.isEmpty() && network.ducts.size() < Tuning.CABLE_MAX_NETWORK) {
            BlockPos pos = BlockPos.of(queue.dequeueLong());
            if (!isDuct(level.getBlockState(pos))) {
                continue;
            }
            network.ducts.add(pos);
            for (Direction side : Direction.values()) {
                next.setWithOffset(pos, side);
                // Never load a chunk to follow a duct.
                if (!level.isLoaded(next) || !visited.add(next.asLong())) {
                    continue;
                }
                BlockState neighbour = level.getBlockState(next);
                if (isDuct(neighbour)) {
                    queue.enqueue(next.asLong());
                } else if (neighbour.getBlock() instanceof SupplyVentBlock && DuctBlock.joins(neighbour, side)) {
                    network.vents.add(next.immutable());
                } else if (neighbour.getBlock() instanceof StorageTankBlock) {
                    network.tanks.add(next.immutable());
                } else {
                    // Seen, but not part of the network; another duct may reach it from a side that joins.
                    visited.remove(next.asLong());
                }
            }
        }
        return network;
    }

    // --- Keep the cache honest ---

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

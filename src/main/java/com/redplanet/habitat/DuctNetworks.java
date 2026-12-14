package com.redplanet.habitat;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.power.MachineSides;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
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
 * <p>Joins follow the wrench's gas settings: a duct face cut with a wrench, or a machine's gas face set
 * to disconnected, joins nothing ({@link #gasFace}). Both ends have to let gas through.
 *
 * <p>Found by a flood fill and cached per level, like {@link com.redplanet.power.PowerNetworks}: any change
 * next to a duct, and any chunk loading or unloading, drops the cached network. Server side only.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class DuctNetworks {
    private DuctNetworks() {}

    /**
     * A network: its ducts, the supply vents it feeds, the air tanks it can fill, the hydrogen and
     * methane tanks on it, and the kinds of gas the things it joins hold.
     *
     * <p>A run carries one kind of gas. One that joins two kinds (an oxygen generator and a hydrogen
     * tank, say) carries nothing at all: it reports no vents and no tanks until it is cut apart.
     */
    public static final class Network {
        final List<BlockPos> ducts = new ArrayList<>();
        final List<BlockPos> vents = new ArrayList<>();
        final List<BlockPos> tanks = new ArrayList<>();
        final List<BlockPos> gasTanks = new ArrayList<>();
        final List<BlockPos> sources = new ArrayList<>();
        final java.util.EnumSet<com.redplanet.gas.Gas> kinds = java.util.EnumSet.noneOf(com.redplanet.gas.Gas.class);

        /** The supply vents it feeds; none if it mixes gases. */
        public List<BlockPos> vents() {
            return mixed() ? List.of() : vents;
        }

        /** The air storage tanks that take gas in from it; none if it mixes gases. */
        public List<BlockPos> tanks() {
            return mixed() ? List.of() : tanks;
        }

        /** The hydrogen and methane tanks that take gas in from it; none if it mixes gases. */
        /**
         * What a bottle filler on the run can draw oxygen from: oxygen generators (their tank store) and
         * storage tanks whose face on the run gives gas out (their lower halves).
         */
        public List<BlockPos> sources() {
            return sources;
        }

        public List<BlockPos> gasTanks() {
            return mixed() ? List.of() : gasTanks;
        }

        /** Whether it joins more than one kind of gas, and so carries nothing. */
        public boolean mixed() {
            return kinds.size() > 1;
        }

        /** The kind of gas it carries ({@link com.redplanet.gas.Gas#O2} for air), or null if none yet or mixed. */
        public @org.jetbrains.annotations.Nullable com.redplanet.gas.Gas kind() {
            return kinds.size() == 1 ? kinds.iterator().next() : null;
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

    /**
     * Whether the block at {@code pos} lets gas through its {@code face}: a duct's face that is not cut,
     * a supply vent's back and sides (never its grille), a machine's gas face that is not disconnected
     * ({@link MachineSides.Resource#GAS}), and any face of a CO2 scrubber.
     */
    public static boolean gasFace(BlockGetter level, BlockPos pos, BlockState state, Direction face) {
        if (isDuct(state)) {
            return !DuctBlock.isCut(state, face);
        }
        if (state.getBlock() instanceof SupplyVentBlock) {
            return state.getValue(SupplyVentBlock.FACING) != face;
        }
        if (state.getBlock() instanceof Co2ScrubberBlock) {
            return true;
        }
        // A bottle filler joins ducts on every face but its rack.
        if (state.getBlock() instanceof com.redplanet.machine.BottleFillerBlock) {
            return state.getValue(com.redplanet.machine.BottleFillerBlock.FACING) != face;
        }
        // Fixed faces: the Sabatier reactor's hydrogen back and methane top; a methane generator all round.
        if (state.getBlock() instanceof com.redplanet.machine.water.SabatierReactorBlock) {
            return com.redplanet.machine.water.SabatierReactorBlock.gasAt(state, face) != null;
        }
        if (state.getBlock() instanceof com.redplanet.machine.MethaneGeneratorBlock) {
            return true;
        }
        if (level.getBlockEntity(pos) instanceof com.redplanet.machine.water.ElectrolyzerBlockEntity electrolyzer
                && electrolyzer.gasOut(face) == null) {
            return false; // set to give out nothing here (wrench, config mode)
        }
        if (state.getBlock() instanceof OxygenGeneratorBlock || state.getBlock() instanceof StorageTankBlock
                || state.getBlock() instanceof GasTankBlock
                || state.getBlock() instanceof com.redplanet.machine.water.ElectrolyzerBlock) {
            // Not there yet while it is being placed: a new machine's faces are all connected. A storage
            // tank's upper half answers with its lower half's settings.
            BlockPos owner = state.getBlock() instanceof StorageTankBlock ? StorageTankBlock.lowerPos(pos, state) : pos;
            return !(level.getBlockEntity(owner) instanceof MachineSides.Holder holder)
                    || holder.sides().connected(MachineSides.Resource.GAS, face);
        }
        return false;
    }

    /** Whether the block at {@code pos} and its neighbour on {@code side} both let gas through where they touch. */
    public static boolean joined(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        return gasFace(level, pos, level.getBlockState(pos), side)
                && gasFace(level, next, level.getBlockState(next), side.getOpposite());
    }

    /**
     * The kind of gas a block that joins ducts holds or uses on its {@code face}: its own gas for a gas
     * tank, hydrogen out of an electrolyzer's back and oxygen out of its other faces, air for the rest.
     */
    public static @org.jetbrains.annotations.Nullable com.redplanet.gas.Gas kindOf(BlockGetter level, BlockPos pos,
            BlockState state, Direction face) {
        if (level.getBlockEntity(pos) instanceof com.redplanet.machine.water.ElectrolyzerBlockEntity electrolyzer) {
            return electrolyzer.gasOut(face);
        }
        if (state.getBlock() instanceof com.redplanet.machine.water.ElectrolyzerBlock) {
            return com.redplanet.machine.water.ElectrolyzerBlock.gasOut(state, face);
        }
        if (state.getBlock() instanceof com.redplanet.machine.water.SabatierReactorBlock) {
            return com.redplanet.machine.water.SabatierReactorBlock.gasAt(state, face);
        }
        if (state.getBlock() instanceof com.redplanet.machine.MethaneGeneratorBlock) {
            return com.redplanet.gas.Gas.CH4;
        }
        return kindOf(state);
    }

    /** The kind of gas a block that joins ducts holds or uses: its own gas for a gas tank, air for the rest. */
    public static @org.jetbrains.annotations.Nullable com.redplanet.gas.Gas kindOf(BlockState state) {
        if (state.getBlock() instanceof GasTankBlock tank) {
            return tank.gas().kind();
        }
        if (state.getBlock() instanceof SupplyVentBlock || state.getBlock() instanceof Co2ScrubberBlock
                || state.getBlock() instanceof OxygenGeneratorBlock || state.getBlock() instanceof StorageTankBlock
                || state.getBlock() instanceof com.redplanet.machine.BottleFillerBlock) {
            return com.redplanet.gas.Gas.O2;
        }
        return null;
    }

    /** A machine's gas setting on a face, or input/output for anything without settings. */
    public static MachineSides.Mode gasMode(BlockGetter level, BlockPos pos, Direction face) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof StorageTankBlock) {
            pos = StorageTankBlock.lowerPos(pos, state);
        }
        return level.getBlockEntity(pos) instanceof MachineSides.Holder holder
                && holder.sides().has(MachineSides.Resource.GAS)
                ? holder.sides().get(MachineSides.Resource.GAS, face) : MachineSides.Mode.INPUT_OUTPUT;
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
            BlockState here = level.getBlockState(pos);
            network.ducts.add(pos);
            for (Direction side : Direction.values()) {
                if (DuctBlock.isCut(here, side)) {
                    continue;
                }
                next.setWithOffset(pos, side);
                // Never load a chunk to follow a duct.
                if (!level.isLoaded(next) || !visited.add(next.asLong())) {
                    continue;
                }
                BlockState neighbour = level.getBlockState(next);
                boolean open = gasFace(level, next, neighbour, side.getOpposite());
                com.redplanet.gas.Gas kind = open ? kindOf(level, next, neighbour, side.getOpposite()) : null;
                if (kind != null) {
                    network.kinds.add(kind);
                }
                if (open && neighbour.getBlock() instanceof OxygenGeneratorBlock && !network.sources.contains(next)) {
                    network.sources.add(next.immutable());
                } else if (open && neighbour.getBlock() instanceof StorageTankBlock
                        && gasMode(level, next, side.getOpposite()).givesOut()) {
                    BlockPos lower = StorageTankBlock.lowerPos(next, neighbour).immutable();
                    if (!network.sources.contains(lower)) {
                        network.sources.add(lower);
                    }
                }
                if (isDuct(neighbour) && open) {
                    queue.enqueue(next.asLong());
                } else if (neighbour.getBlock() instanceof SupplyVentBlock && open) {
                    network.vents.add(next.immutable());
                } else if (neighbour.getBlock() instanceof StorageTankBlock && open
                        && gasMode(level, next, side.getOpposite()).takesIn()) {
                    // Only tanks that take gas in on this face: generators fill these. Kept by the lower
                    // half, which holds the air, once however many of its faces touch the run.
                    BlockPos lower = StorageTankBlock.lowerPos(next, neighbour).immutable();
                    if (!network.tanks.contains(lower)) {
                        network.tanks.add(lower);
                    }
                } else if (neighbour.getBlock() instanceof GasTankBlock && open
                        && gasMode(level, next, side.getOpposite()).takesIn()) {
                    // Hydrogen and methane tanks that take gas in: the others on the run share with these.
                    network.gasTanks.add(next.immutable());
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

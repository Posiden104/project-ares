package com.redplanet.fluid;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.habitat.DuctBlock;
import com.redplanet.habitat.SealedRoomCheck;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Fluid pipe networks: touching {@link FluidPipeBlock pipes} and {@link SealedFluidPipeBlock sealed
 * pipes} carry one fluid as one, between everything they touch that answers NeoForge's fluid capability
 * (our water machines, other mods' tanks and pipes).
 *
 * <p>Each network holds a small buffer, {@link Tuning#FLUID_PIPE_BUFFER} mB for the whole run (not per
 * pipe). Anything pushing into a pipe fills the buffer; every tick the buffer is shared out between the
 * network's endpoints that take fluid in. One fluid at a time: a run holding water takes no lava.
 *
 * <p><b>Water boils</b> on the Red Planet outside a pressurised room, in pipes too: a run whose open
 * pipes pass through anywhere below the breathable line loses its water, with a hiss of steam. Sealed
 * pipes are lagged and inside a wall, so they never boil.
 *
 * <p>Joins follow the wrench's fluids setting: a pipe face cut with a wrench joins nothing. Networks are
 * found by a flood fill and cached per level like duct networks. A network dropped from the cache keeps
 * its buffer for when it is found again.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class FluidNetworks {
    private FluidNetworks() {}

    /** Ticks between checks of whether a run's water is boiling. */
    private static final int BOIL_INTERVAL = 40;
    /** Open pipes looked at per boil check, spread evenly along a long run. */
    private static final int BOIL_SAMPLE = 64;

    public static final class Network {
        final List<BlockPos> pipes = new ArrayList<>();
        final List<BlockPos> openPipes = new ArrayList<>();
        final Map<BlockPos, List<Direction>> endpoints = new LinkedHashMap<>();
        final FluidTank buffer = new FluidTank(Tuning.FLUID_PIPE_BUFFER);
        /** An open pipe of the run is outside a pressurised room: water put in it boils at once. */
        boolean exposed;
        /** Game time of the last look at whether it is exposed; -1 for never. */
        long checkedAt = -1;

        public FluidStack contents() {
            return buffer.getFluid();
        }

        public int size() {
            return pipes.size();
        }
    }

    private static final Map<LevelAccessor, Long2ObjectOpenHashMap<Network>> CACHE = new WeakHashMap<>();
    /** Buffers of networks dropped from the cache, by one of their pipes, waiting to be found again. */
    private static final Map<LevelAccessor, Long2ObjectOpenHashMap<FluidStack>> LEFTOVERS = new WeakHashMap<>();

    public static boolean isPipe(BlockState state) {
        return state.getBlock() instanceof FluidPipeBlock || state.getBlock() instanceof SealedFluidPipeBlock;
    }

    /** Whether the block at {@code pos} passes fluid through its {@code face}: a pipe face not cut, or a fluid handler. */
    public static boolean fluidFace(BlockGetter level, BlockPos pos, BlockState state, Direction face) {
        if (isPipe(state)) {
            return !DuctBlock.isCut(state, face);
        }
        return !state.isAir() && level instanceof Level world
                && world.getCapability(Capabilities.FluidHandler.BLOCK, pos, state, null, face) != null;
    }

    /** The network the pipe at {@code pos} belongs to, building it if needed. */
    public static Network get(Level level, BlockPos pos) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        Network network = cache.get(pos.asLong());
        if (network == null) {
            network = build(level, pos);
            for (BlockPos pipe : network.pipes) {
                cache.put(pipe.asLong(), network);
            }
        }
        return network;
    }

    public static void invalidate(LevelAccessor level, BlockPos pos) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.get(level);
        if (cache == null || cache.isEmpty()) {
            return;
        }
        forget(level, cache, pos);
        for (Direction side : Direction.values()) {
            forget(level, cache, pos.relative(side));
        }
    }

    private static void forget(LevelAccessor level, Long2ObjectOpenHashMap<Network> cache, BlockPos pos) {
        Network network = cache.remove(pos.asLong());
        if (network != null) {
            for (BlockPos pipe : network.pipes) {
                cache.remove(pipe.asLong());
            }
            stash(level, network);
        }
    }

    /** Keeps a dropped network's fluid, by its first pipe, for whichever network finds that pipe next. */
    private static void stash(LevelAccessor level, Network network) {
        if (!network.buffer.isEmpty() && !network.pipes.isEmpty()) {
            LEFTOVERS.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>())
                    .put(network.pipes.get(0).asLong(), network.buffer.getFluid().copy());
        }
    }

    private static Network build(Level level, BlockPos start) {
        Network network = new Network();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet visited = new LongOpenHashSet();
        queue.enqueue(start.asLong());
        visited.add(start.asLong());
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        Long2ObjectOpenHashMap<FluidStack> leftovers = LEFTOVERS.get(level);
        while (!queue.isEmpty() && network.pipes.size() < Tuning.CABLE_MAX_NETWORK) {
            BlockPos pos = BlockPos.of(queue.dequeueLong());
            BlockState here = level.getBlockState(pos);
            if (!isPipe(here)) {
                continue;
            }
            network.pipes.add(pos);
            if (here.getBlock() instanceof FluidPipeBlock) {
                network.openPipes.add(pos);
            }
            if (leftovers != null) {
                FluidStack kept = leftovers.remove(pos.asLong());
                if (kept != null) {
                    network.buffer.fill(kept, IFluidHandler.FluidAction.EXECUTE);
                }
            }
            for (Direction side : Direction.values()) {
                if (DuctBlock.isCut(here, side)) {
                    continue;
                }
                next.setWithOffset(pos, side);
                if (!level.isLoaded(next)) {
                    continue;
                }
                BlockState neighbour = level.getBlockState(next);
                if (!fluidFace(level, next, neighbour, side.getOpposite())) {
                    continue;
                }
                if (isPipe(neighbour)) {
                    if (visited.add(next.asLong())) {
                        queue.enqueue(next.asLong());
                    }
                } else {
                    network.endpoints.computeIfAbsent(next.immutable(), p -> new ArrayList<>(2)).add(side.getOpposite());
                }
            }
        }
        return network;
    }

    /** What a pipe answers on any face: the network's buffer, to fill or drain. */
    public static IFluidHandler handler(Level level, BlockPos pos) {
        return new IFluidHandler() {
            private FluidTank tank() {
                return get(level, pos).buffer;
            }

            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                return tank().getFluid();
            }

            @Override
            public int getTankCapacity(int tank) {
                return tank().getCapacity();
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return true;
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return tank().fill(resource, action);
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return tank().drain(resource, action);
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return tank().drain(maxDrain, action);
            }
        };
    }

    // --- Every tick: share out, and boil ---

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // Find again the networks whose fluid is waiting, so it is not stranded.
        Long2ObjectOpenHashMap<FluidStack> leftovers = LEFTOVERS.get(level);
        if (leftovers != null && !leftovers.isEmpty()) {
            for (long key : leftovers.keySet().toLongArray()) {
                BlockPos pos = BlockPos.of(key);
                if (!level.isLoaded(pos) || !isPipe(level.getBlockState(pos))) {
                    leftovers.remove(key);
                } else {
                    get(level, pos);
                }
            }
        }
        Long2ObjectOpenHashMap<Network> cache = CACHE.get(level);
        if (cache == null || cache.isEmpty()) {
            return;
        }
        Set<Network> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        boolean planet = RedPlanetDimensions.RED_PLANET.equals(level.dimension());
        for (Network network : new ArrayList<>(cache.values())) {
            if (!seen.add(network) || network.buffer.isEmpty()) {
                continue;
            }
            if (planet && boils(level, network)) {
                continue;
            }
            share(level, network);
        }
    }

    /** Shares the buffer out between the endpoints that take it, an even share each. */
    private static void share(ServerLevel level, Network network) {
        List<IFluidHandler> targets = new ArrayList<>(network.endpoints.size());
        for (Map.Entry<BlockPos, List<Direction>> entry : network.endpoints.entrySet()) {
            if (!level.isLoaded(entry.getKey())) {
                continue;
            }
            for (Direction face : entry.getValue()) {
                IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, entry.getKey(), face);
                if (target != null && target.fill(network.buffer.getFluid(), IFluidHandler.FluidAction.SIMULATE) > 0) {
                    targets.add(target);
                    break;
                }
            }
        }
        for (int i = 0; i < targets.size() && !network.buffer.isEmpty(); i++) {
            int left = targets.size() - i;
            int share = (network.buffer.getFluidAmount() + left - 1) / left;
            FluidStack offer = network.buffer.getFluid().copyWithAmount(share);
            int taken = targets.get(i).fill(offer, IFluidHandler.FluidAction.EXECUTE);
            if (taken > 0) {
                network.buffer.drain(taken, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    /**
     * Whether the run's water boiled away just now. A run is exposed while any of its open pipes is
     * outside a pressurised room; that is looked at again every {@link #BOIL_INTERVAL} ticks. While
     * exposed, water put into the run boils off before it gets anywhere, with a hiss now and then.
     */
    private static boolean boils(ServerLevel level, Network network) {
        if (!network.buffer.getFluid().is(Fluids.WATER) || network.openPipes.isEmpty()) {
            return false;
        }
        long now = level.getGameTime();
        BlockPos outside = null;
        if (network.checkedAt < 0 || now - network.checkedAt >= BOIL_INTERVAL) {
            network.checkedAt = now;
            network.exposed = false;
            for (int i = 0; i < Math.min(BOIL_SAMPLE, network.openPipes.size()); i++) {
                BlockPos pipe = network.openPipes.get(i * network.openPipes.size() / Math.min(BOIL_SAMPLE, network.openPipes.size()));
                if (level.isLoaded(pipe) && !SealedRoomCheck.water(level, pipe).breathable()) {
                    network.exposed = true;
                    outside = pipe;
                    break;
                }
            }
        }
        if (!network.exposed) {
            return false;
        }
        network.buffer.setFluid(FluidStack.EMPTY);
        if (outside != null) {
            level.playSound(null, outside, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.2F);
            level.sendParticles(ParticleTypes.CLOUD, outside.getX() + 0.5, outside.getY() + 0.5, outside.getZ() + 0.5,
                    4, 0.2, 0.2, 0.2, 0.01);
        }
        return true;
    }

    /** The fluid a pipe's network holds, for the look-at tooltips. Server side. */
    public static @Nullable FluidStack contentsAt(Level level, BlockPos pos) {
        return isPipe(level.getBlockState(pos)) ? get(level, pos).contents() : null;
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
        LEFTOVERS.remove(event.getLevel());
    }

    private static void clear(LevelAccessor level) {
        Long2ObjectOpenHashMap<Network> cache = CACHE.get(level);
        if (cache != null && !cache.isEmpty()) {
            Set<Network> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            for (Network network : cache.values()) {
                if (seen.add(network)) {
                    stash(level, network);
                }
            }
            cache.clear();
        }
    }
}

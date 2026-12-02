package com.redplanet.power;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Signal wire: redstone that does not fade. Every touching piece of signal wire (and sealed signal
 * wire) is one network, and the whole network carries the strongest signal fed into any part of it, at
 * full strength, however long the run.
 *
 * <p>Worked out again whenever anything around a piece of the network changes: walk the network, read
 * the signal every block beside it is giving it, and if the result differs from what the network
 * holds, set every piece to it and tell the blocks around them. While reading, the wires themselves
 * give nothing, so a network can never hold itself on.
 */
public final class SignalNetworks {
    private SignalNetworks() {}

    /** The signal a piece of wire is carrying: the whole network's. */
    public static final IntegerProperty POWER = BlockStateProperties.POWER;

    /** The most wire one network follows. */
    private static final int MAX_NETWORK = 4096;

    /** Set while a network reads its inputs, so wires answer 0 and cannot feed themselves. */
    private static boolean reading;
    /** Set while a network is being changed, so the updates it sends do not start another walk. */
    private static boolean updating;

    public static boolean isWire(BlockState state) {
        return state.getBlock() instanceof SignalWireBlock || state.getBlock() instanceof SealedSignalWireBlock;
    }

    /** What a piece of wire gives the block beside it. */
    public static int signal(BlockState state) {
        return reading ? 0 : state.getValue(POWER);
    }

    /** Re-reads the network holding {@code start}, if it is wire. */
    public static void update(Level level, BlockPos start) {
        if (level.isClientSide || updating || !isWire(level.getBlockState(start))) {
            return;
        }
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayList wires = new LongArrayList();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(start.asLong());
        queue.enqueue(start.asLong());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int input = 0;
        reading = true;
        try {
            while (!queue.isEmpty() && wires.size() < MAX_NETWORK) {
                long cell = queue.dequeueLong();
                wires.add(cell);
                for (Direction side : Direction.values()) {
                    cursor.set(cell).move(side);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    BlockState there = level.getBlockState(cursor);
                    if (isWire(there)) {
                        if (seen.add(cursor.asLong())) {
                            queue.enqueue(cursor.asLong());
                        }
                    } else if (input < 15) {
                        input = Math.max(input, level.getSignal(cursor, side));
                    }
                }
            }
        } finally {
            reading = false;
        }
        int power = input;
        if (level.getBlockState(start).getValue(POWER) == power && allAt(level, wires, power)) {
            return;
        }
        updating = true;
        try {
            for (long cell : wires) {
                BlockPos pos = BlockPos.of(cell);
                BlockState state = level.getBlockState(pos);
                if (isWire(state) && state.getValue(POWER) != power) {
                    level.setBlock(pos, state.setValue(POWER, power), Block.UPDATE_CLIENTS);
                }
            }
            for (long cell : wires) {
                BlockPos pos = BlockPos.of(cell);
                // Only the blocks it touches: unlike dust it never powers through a block, so a run of it
                // along a wall does not switch whatever is on the other side.
                level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
            }
        } finally {
            updating = false;
        }
    }

    private static boolean allAt(Level level, LongArrayList wires, int power) {
        for (long cell : wires) {
            BlockState state = level.getBlockState(BlockPos.of(cell));
            if (isWire(state) && state.getValue(POWER) != power) {
                return false;
            }
        }
        return true;
    }

    /** After a piece of wire is removed: each network left touching the gap is read again. */
    public static void removed(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            update(level, pos.relative(side));
        }
        level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
    }
}

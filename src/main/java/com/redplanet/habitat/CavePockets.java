package com.redplanet.habitat;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sealed caves full of trapped gas ({@link com.redplanet.worldgen.SealedCaveFeature}): the moment a
 * cell beside one opens (a wall mined through, a blast), the cave becomes a room of the air system,
 * already at pressure. The air system then does the rest as for any room: a breach to the outside is a
 * blowout, with its bang and rush of gas; a breach into a habitat pools the two, CO2 and all.
 *
 * <p>The gas is old atmosphere, nearly all CO2, at {@link Tuning#CAVE_GAS_MIN_PRESSURE} to
 * {@link Tuning#CAVE_GAS_MAX_PRESSURE} (fixed for each cave by where it is). Once released, the
 * {@link RedPlanetBlocks#TRAPPED_GAS} blocks become cave air, so a cave only ever bursts once.
 */
final class CavePockets {
    private CavePockets() {}

    private static final Direction[] DIRECTIONS = Direction.values();
    /** Far bigger than any cave the feature makes; a cap so a runaway fill cannot stall the server. */
    private static final int MAX_CELLS = 4096;

    /**
     * Called for a cell that has just started carrying air and is not in a room: if a sealed cave is
     * beside it, makes the cave a room at its pressure. Returns whether it did.
     */
    static boolean release(ServerLevel level, AirData data, BlockPos opened) {
        for (Direction side : DIRECTIONS) {
            BlockPos next = opened.relative(side);
            if (level.hasChunkAt(next) && level.getBlockState(next).is(RedPlanetBlocks.TRAPPED_GAS.get())) {
                makeRoom(level, data, next);
                return true;
            }
        }
        return false;
    }

    private static void makeRoom(ServerLevel level, AirData data, BlockPos start) {
        LongOpenHashSet cells = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        cells.add(start.asLong());
        queue.enqueue(start.asLong());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && cells.size() < MAX_CELLS) {
            long cell = queue.dequeueLong();
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(cell, direction);
                if (cells.contains(next)) {
                    continue;
                }
                cursor.set(next);
                if (level.hasChunkAt(cursor) && level.getBlockState(cursor).is(RedPlanetBlocks.TRAPPED_GAS.get())) {
                    cells.add(next);
                    queue.enqueue(next);
                }
            }
        }
        // The gas is let go: from now on these are cells of a room like any other.
        BlockState caveAir = Blocks.CAVE_AIR.defaultBlockState();
        for (long cell : cells) {
            cursor.set(cell);
            level.setBlock(cursor, caveAir, Block.UPDATE_CLIENTS);
            data.forgetUntracked(cell);
        }
        double pressure = Mth.lerp(Math.floorMod(Mth.getSeed(start), 1000) / 999.0,
                Tuning.CAVE_GAS_MIN_PRESSURE, Tuning.CAVE_GAS_MAX_PRESSURE);
        double air = pressure * cells.size();
        data.add(new AirSpace(cells, air, air * Tuning.CAVE_GAS_CO2_SHARE));
        data.setDirty();
    }
}

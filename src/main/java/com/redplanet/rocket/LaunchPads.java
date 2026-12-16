package com.redplanet.rocket;

import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Finding a launch pad: a square of {@linkplain RedPlanetBlocks#LAUNCH_PAD pad blocks}, all at one height.
 * An ordinary pad is 3×3, which tier 1 and 2 rockets need. A heavy pad is 5×5: the tier 3 ship stands only on
 * one, and the smaller rockets fit in its middle. A pad counts as finished only when every block is in place.
 */
public final class LaunchPads {
    private LaunchPads() {}

    public static final int SIZE = 3;
    public static final int HEAVY_SIZE = 5;

    /** What was found around a pad block: the middle of a finished pad, or how close the best one came. */
    public record Found(@Nullable BlockPos centre, int best, int size) {
        public boolean finished() {
            return centre != null;
        }

        /** Pad blocks a finished pad of this size has. */
        public int needed() {
            return size * size;
        }
    }

    public static boolean isPad(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(RedPlanetBlocks.LAUNCH_PAD.get());
    }

    /** The pad size a rocket of this tier needs. */
    public static int sizeFor(int tier) {
        return tier >= RocketEntity.SHIP_TIER ? HEAVY_SIZE : SIZE;
    }

    /** Where a rocket of this tier stands when used on {@code pos}: the middle of a heavy pad if there is one. */
    public static Found findToPlace(Level level, BlockPos pos, int tier) {
        Found heavy = find(level, pos, HEAVY_SIZE);
        return heavy.finished() || sizeFor(tier) == HEAVY_SIZE ? heavy : find(level, pos, SIZE);
    }

    /**
     * The finished pad of this size that {@code pos} is part of, or the most pad blocks any such square around it
     * has. One with {@code pos} in its middle wins, so a rocket standing on a wide field of pad blocks finds its own.
     */
    public static Found find(Level level, BlockPos pos, int size) {
        if (count(level, pos, size) == size * size) {
            return new Found(pos, size * size, size);
        }
        int reach = size / 2;
        int best = 0;
        for (int cx = -reach; cx <= reach; cx++) {
            for (int cz = -reach; cz <= reach; cz++) {
                BlockPos centre = pos.offset(cx, 0, cz);
                int count = count(level, centre, size);
                if (count == size * size) {
                    return new Found(centre, count, size);
                }
                best = Math.max(best, count);
            }
        }
        return new Found(null, best, size);
    }

    /** Pad blocks in the square of this size around {@code centre}. */
    public static int count(Level level, BlockPos centre, int size) {
        int reach = size / 2;
        int count = 0;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (isPad(level, centre.offset(dx, 0, dz))) {
                    count++;
                }
            }
        }
        return count;
    }
}

package com.redplanet.rocket;

import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Finding a launch pad: a 3×3 square of {@linkplain RedPlanetBlocks#LAUNCH_PAD pad blocks}, all at one
 * height. A pad counts as finished only when all nine are in place.
 */
public final class LaunchPads {
    private LaunchPads() {}

    public static final int SIZE = 3;

    /** What was found around a pad block: the middle of a finished pad, or how close the best one came. */
    public record Found(@Nullable BlockPos centre, int best) {
        public boolean finished() {
            return centre != null;
        }
    }

    public static boolean isPad(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(RedPlanetBlocks.LAUNCH_PAD.get());
    }

    /** The finished pad {@code pos} is part of, or the most pad blocks any 3×3 around it has. */
    public static Found find(Level level, BlockPos pos) {
        int best = 0;
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                BlockPos centre = pos.offset(cx, 0, cz);
                int count = count(level, centre);
                if (count == SIZE * SIZE) {
                    return new Found(centre, count);
                }
                best = Math.max(best, count);
            }
        }
        return new Found(null, best);
    }

    /** Pad blocks in the 3×3 around {@code centre}. */
    public static int count(Level level, BlockPos centre) {
        int count = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (isPad(level, centre.offset(dx, 0, dz))) {
                    count++;
                }
            }
        }
        return count;
    }
}

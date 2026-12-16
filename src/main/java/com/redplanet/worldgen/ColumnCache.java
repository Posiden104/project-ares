package com.redplanet.worldgen;

import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * Remembers a terrain's height for the last columns worked out, so it is worked out once for each column and not
 * once for each block.
 *
 * <p>{@code minecraft:cache_2d} can't do that here: it remembers only the last column asked for, and the game
 * fills a chunk layer by layer, going round its columns at every height. Without this a moon's chunk took half a
 * second to generate. One for each thread, as chunks generate on several; big enough for a chunk and those beside
 * it. The values are the same with and without it.
 */
final class ColumnCache {
    private static final int SIDE = 64;

    interface Height {
        double at(int x, int z);
    }

    /** The world's seeded noise these heights belong to: another world's are not the same. */
    private @Nullable Object owner;
    private final long[] keys = new long[SIDE * SIDE];
    private final boolean[] known = new boolean[SIDE * SIDE];
    private final double[] heights = new double[SIDE * SIDE];

    double get(@Nullable Object world, int x, int z, Height height) {
        if (owner != world) {
            owner = world;
            Arrays.fill(known, false);
        }
        int slot = (x & SIDE - 1) * SIDE + (z & SIDE - 1);
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        if (!known[slot] || keys[slot] != key) {
            heights[slot] = height.at(x, z);
            keys[slot] = key;
            known[slot] = true;
        }
        return heights[slot];
    }
}

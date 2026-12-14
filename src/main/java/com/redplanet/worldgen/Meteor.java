package com.redplanet.worldgen;

import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A meteor's crater: a scorched bowl with glass and glowing slag fused into its floor, a low rim of
 * thrown-out dust with slag scattered through it, and in the middle the meteor itself: a lump of dense
 * rock, veined with rust stone, half buried in the floor, sometimes with a few ore blocks at its heart.
 *
 * <p>Dense rock needs an iron pickaxe and is slow even then; the rust stone through it is the quicker
 * way in to the ore.
 *
 * <p>Shared by world generation ({@link MeteorFeature}, old meteors lying on the plains) and the
 * meteor shower (new ones, as they land). Works on any {@link WorldGenLevel}, which a live
 * {@code ServerLevel} also is.
 *
 * <p>A crater is only ever dug in undisturbed ground: {@link #siteIsClear} refuses anywhere that is
 * not the planet's own rock and dust all the way down past the crater's depth, so digging one never
 * breaks into a habitat, a dug-out shelter or a cave. A shower meteor that comes down anywhere else
 * does a different kind of damage (see {@code MeteorImpact}).
 */
public final class Meteor {
    private Meteor() {}

    /** Placed without neighbour updates; this is terrain, not a player's build. */
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    /** How far below the surface the ground must be solid and natural for a crater of this size. */
    private static int clearDepth(int radius) {
        return radius + 3;
    }

    /** The planet's own ground: what a meteor may dig into. */
    public static boolean isNatural(BlockState state) {
        return state.is(RedPlanetBlocks.REGOLITH.get())
                || state.is(RedPlanetBlocks.RUST_STONE.get())
                || state.is(RedPlanetBlocks.RUST_COBBLESTONE.get())
                || state.is(RedPlanetBlocks.SCORCHED_REGOLITH.get())
                || state.is(RedPlanetBlocks.IMPACT_SLAG.get())
                || state.is(RedPlanetBlocks.DENSE_ROCK.get())
                || state.is(RedPlanetBlocks.DENSE_STONE.get())
                || state.is(RedPlanetBlocks.DENSE_REGOLITH.get())
                || state.is(RedPlanetBlocks.LOOSE_REGOLITH.get())
                || state.is(RedPlanetBlocks.COPPER_ORE.get())
                || state.is(RedPlanetBlocks.SILICA_DEPOSIT.get())
                || state.is(RedPlanetBlocks.PERMAFROST.get())
                || state.is(RedPlanetBlocks.HEMATITE_ORE.get())
                || state.is(RedPlanetBlocks.ILMENITE_ORE.get());
    }

    /** The top solid block of a column, by the given heightmap. */
    private static int top(WorldGenLevel level, Heightmap.Types heightmap, int x, int z) {
        return level.getHeight(heightmap, x, z) - 1;
    }

    /**
     * Whether a crater of this radius can go here: level enough ground, and under every column of it
     * nothing but natural rock and dust (no air, no placed blocks) down past the crater's depth.
     */
    public static boolean siteIsClear(WorldGenLevel level, Heightmap.Types heightmap, int cx, int cz, int radius) {
        int centre = top(level, heightmap, cx, cz);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int reach = radius + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                int t = top(level, heightmap, x, z);
                if (Math.abs(t - centre) > 3) {
                    return false;
                }
                // Nothing at all may stand above the ground here (a glow stick, a cable, a panel).
                if (!level.getBlockState(cursor.set(x, t + 1, z)).isAir()) {
                    return false;
                }
                for (int y = t; y >= t - clearDepth(radius); y--) {
                    if (!isNatural(level.getBlockState(cursor.set(x, y, z)))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Digs the crater and sets the meteor in it.
     *
     * @param radius   the bowl's radius, 3 to 5
     * @param ore      whether the meteor carries ore (2 or 3 blocks inside it)
     */
    public static void strike(WorldGenLevel level, Heightmap.Types heightmap, int cx, int cz, int radius,
            boolean ore, RandomSource rng) {
        BlockState scorched = RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState();
        BlockState slag = RedPlanetBlocks.IMPACT_SLAG.get().defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        int centreTop = top(level, heightmap, cx, cz);
        int centreFloor = centreTop;
        int reach = radius + 2;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                double d = Math.sqrt(dx * dx + dz * dz) + (rng.nextDouble() - 0.5) * 0.8;
                int t = top(level, heightmap, x, z);
                if (d <= radius) {
                    double f = d / radius;
                    int depth = (int) Math.round((1.0 - f * f) * radius * 0.6);
                    int floor = t - depth;
                    for (int y = floor + 1; y <= t; y++) {
                        level.setBlock(cursor.set(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                    // The heat fused the dust: slag in the floor, and here and there a pane of glass.
                    float roll = rng.nextFloat();
                    level.setBlock(cursor.set(x, floor, z), roll < 0.14F ? slag : roll < 0.22F ? glass : scorched, FLAGS);
                    if (dx == 0 && dz == 0) {
                        centreFloor = floor;
                    }
                } else if (d <= radius + 1.4) {
                    // The rim: dust thrown out of the bowl, a block high, scorched near the edge.
                    if (rng.nextFloat() < 0.7F) {
                        float kind = rng.nextFloat();
                        BlockState rim = kind < 0.18F ? slag : kind < 0.82F ? scorched
                                : RedPlanetBlocks.REGOLITH.get().defaultBlockState();
                        level.setBlock(cursor.set(x, t + 1, z), rim, FLAGS);
                    }
                } else if (rng.nextFloat() < 0.5F && isNatural(level.getBlockState(cursor.set(x, t, z)))) {
                    // Scorch marks beyond the rim. The site check does not reach this far out, so
                    // only natural ground takes them.
                    level.setBlock(cursor.set(x, t, z), rng.nextFloat() < 0.12F ? slag : scorched, FLAGS);
                }
            }
        }

        // The meteor: its middle a block above the floor.
        body(level, new BlockPos(cx, centreFloor + 1, cz), ore, rng);
    }

    /**
     * The meteor itself: a rough ball of dense rock about five across round {@code core}, veined with
     * rust stone, with two or three ore blocks at its heart if it carries ore. For a meteor in its
     * crater, and for one buried long ago (the meteor fields).
     */
    public static void body(WorldGenLevel level, BlockPos core, boolean ore, RandomSource rng) {
        BlockState dense = RedPlanetBlocks.DENSE_ROCK.get().defaultBlockState();
        BlockState rust = RedPlanetBlocks.RUST_STONE.get().defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.2 + dz * dz);
                    if (d <= 1.6 || d <= 2.3 && rng.nextFloat() < 0.55F) {
                        level.setBlock(cursor.set(core.getX() + dx, core.getY() + dy, core.getZ() + dz),
                                rng.nextFloat() < 0.25F ? rust : dense, FLAGS);
                    }
                }
            }
        }
        if (ore) {
            // Two or three ore blocks at the heart, where the rock closes over them.
            int count = 2 + rng.nextInt(2);
            BlockPos[] heart = {core, core.above(), core.below(), core.north(), core.south(), core.east(), core.west()};
            for (int i = 0; i < count; i++) {
                BlockPos at = i == 0 ? core : heart[1 + rng.nextInt(heart.length - 1)];
                BlockState kind = rng.nextFloat() < 0.65F
                        ? RedPlanetBlocks.HEMATITE_ORE.get().defaultBlockState()
                        : RedPlanetBlocks.ILMENITE_ORE.get().defaultBlockState();
                level.setBlock(at, kind, FLAGS);
            }
        }
    }
}

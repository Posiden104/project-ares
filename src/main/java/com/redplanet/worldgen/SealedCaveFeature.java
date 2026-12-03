package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A sealed cave: a lumpy hollow deep in the rock, walled all round, holding gas trapped under pressure
 * since long before anyone landed. Break into it and the gas bursts out (see
 * {@link com.redplanet.habitat.CavePockets}).
 *
 * <p>The hollow is filled with {@link RedPlanetBlocks#TRAPPED_GAS}, an invisible air block that marks
 * it as pressurised. A shell of rust stone is laid wherever the rock round it is not solid (another
 * cave, a pocket of loose ground), so nothing joins it to the surface. Built around the middle of its
 * chunk, at least {@link #MIN_COVER} blocks under the surface. Placed by
 * {@code placed_feature/sealed_cave.json}.
 */
public class SealedCaveFeature extends Feature<NoneFeatureConfiguration> {
    private static final int MIN_RADIUS = 3;
    private static final int MAX_RADIUS = 6;
    private static final int MIN_HEIGHT = 2;
    private static final int MAX_HEIGHT = 4;
    /** Rock between the top of the cave and the surface. */
    private static final int MIN_COVER = 6;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    public SealedCaveFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        int rx = MIN_RADIUS + rng.nextInt(MAX_RADIUS - MIN_RADIUS + 1);
        int rz = MIN_RADIUS + rng.nextInt(MAX_RADIUS - MIN_RADIUS + 1);
        int ry = MIN_HEIGHT + rng.nextInt(MAX_HEIGHT - MIN_HEIGHT + 1);
        BlockPos centre = new BlockPos((context.origin().getX() & ~15) + 8, context.origin().getY(),
                (context.origin().getZ() & ~15) + 8);
        if (centre.getY() - ry - 2 <= level.getMinBuildHeight()) {
            return false;
        }
        // Deep enough everywhere over it.
        for (int dx = -rx - 1; dx <= rx + 1; dx += 2) {
            for (int dz = -rz - 1; dz <= rz + 1; dz += 2) {
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, centre.getX() + dx, centre.getZ() + dz);
                if (centre.getY() + ry + 1 + MIN_COVER > surface) {
                    return false;
                }
            }
        }
        // A wobble on each axis per layer, so it is not a perfect egg.
        double wobble = 0.15 + rng.nextDouble() * 0.2;
        double phase = rng.nextDouble() * Math.PI * 2.0;
        BlockState gas = RedPlanetBlocks.TRAPPED_GAS.get().defaultBlockState();
        BlockState rock = RedPlanetBlocks.RUST_STONE.get().defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        // Walls first, then the hollow, so the hollow is never walled over.
        for (int pass = 0; pass < 2; pass++) {
            for (int dy = -ry - 1; dy <= ry + 1; dy++) {
                for (int dx = -rx - 1; dx <= rx + 1; dx++) {
                    for (int dz = -rz - 1; dz <= rz + 1; dz++) {
                        double shape = 1.0 + wobble * Math.sin(phase + dx * 0.9 + dz * 0.7 + dy * 1.3);
                        double d = sq(dx / (double) rx) + sq(dy / (double) ry) + sq(dz / (double) rz);
                        boolean inside = d <= shape;
                        at.setWithOffset(centre, dx, dy, dz);
                        if (pass == 0) {
                            // The shell: one block round the hollow, solid whatever was there.
                            double grown = sq(dx / (rx + 1.5)) + sq(dy / (ry + 1.5)) + sq(dz / (rz + 1.5));
                            if (!inside && grown <= shape && !sealsAlready(level.getBlockState(at))) {
                                level.setBlock(at, rock, FLAGS);
                            }
                        } else if (inside && !level.getBlockState(at).is(Blocks.BEDROCK)) {
                            level.setBlock(at, gas, FLAGS);
                        }
                    }
                }
            }
        }
        return true;
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Whether a wall block already holds gas in: anything solid that does not leak air (loose ground does). */
    private static boolean sealsAlready(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.canBeReplaced()
                && !state.is(com.redplanet.RedPlanetTags.LEAKS_AIR) && !state.is(RedPlanetBlocks.TRAPPED_GAS.get());
    }
}

package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Dry ice on a deep crater floor: a patch of it in place of the dust, where the ground {@link #RIM_DISTANCE}
 * blocks away in all four directions stands at least {@link #MIN_DEPTH} higher. That is a bowl deep enough to
 * stay in shadow, which is where CO2 frost keeps. Tries a few columns in its chunk and places at the first
 * one that is deep enough; anywhere else nothing. Placed by {@code placed_feature/dry_ice.json}.
 */
public class DryIceFeature extends Feature<NoneFeatureConfiguration> {
    private static final int RIM_DISTANCE = 9;
    private static final int MIN_DEPTH = 5;
    /** The same two for Sentinel, whose few young craters are wider for their depth than Vanguard's. */
    private static final int SENTINEL_RIM_DISTANCE = 11;
    private static final int SENTINEL_MIN_DEPTH = 3;
    private static final int TRIES = 12;

    public DryIceFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        boolean sentinel = com.redplanet.RedPlanetDimensions.SENTINEL.equals(level.getLevel().dimension());
        int distance = sentinel ? SENTINEL_RIM_DISTANCE : RIM_DISTANCE;
        int depth = sentinel ? SENTINEL_MIN_DEPTH : MIN_DEPTH;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            BlockPos at = context.origin().offset(rng.nextInt(16), 0, rng.nextInt(16));
            int floor = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, at.getX(), at.getZ()) - 1;
            boolean deep = true;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos rim = at.relative(side, distance);
                if (level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, rim.getX(), rim.getZ()) - 1 < floor + depth) {
                    deep = false;
                    break;
                }
            }
            if (deep) {
                patch(level, rng, at.atY(floor));
                return true;
            }
        }
        return false;
    }

    private static void patch(WorldGenLevel level, RandomSource rng, BlockPos centre) {
        BlockState ice = RedPlanetBlocks.DRY_ICE.get().defaultBlockState();
        int radius = 2 + rng.nextInt(3);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius + rng.nextInt(3)) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, centre.getX() + dx, centre.getZ() + dz) - 1;
                BlockPos pos = new BlockPos(centre.getX() + dx, top, centre.getZ() + dz);
                if (Math.abs(top - centre.getY()) <= 1 && dust(level.getBlockState(pos))) {
                    level.setBlock(pos, ice, Block.UPDATE_CLIENTS);
                    if (rng.nextInt(3) == 0 && dust(level.getBlockState(pos.below()))) {
                        level.setBlock(pos.below(), ice, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Either moon's loose ground. */
    private static boolean dust(BlockState state) {
        return state.is(RedPlanetBlocks.VANGUARD_REGOLITH.get()) || state.is(RedPlanetBlocks.SENTINEL_DUST.get());
    }
}

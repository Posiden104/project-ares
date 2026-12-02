package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import com.redplanet.block.RedPlanetBlocks;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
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

import java.util.ArrayList;
import java.util.List;

/**
 * A surface rock: a lumpy heap of 10 to 50 rust stone blocks of no particular shape, standing on the
 * plains. One in five has a vein of hematite or ilmenite showing in it.
 *
 * <p>Grown block by block from a seed on the surface, each new block stuck onto a random old one, so
 * the shape is different every time. Placed only over air and loose ground, and never near the crash
 * site. Placed by {@code placed_feature/rock_pile.json}.
 */
public class RockPileFeature extends Feature<NoneFeatureConfiguration> {
    /** How far from the seed a rock may spread sideways. */
    private static final int SPREAD = 6;
    /** How far below and above the seed's surface it may reach. */
    private static final int DEPTH = 1;
    private static final int HEIGHT = 6;
    /** Nothing is placed this close to the world origin, where the ship comes down. */
    private static final int SPAWN_CLEARANCE = 64;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    public RockPileFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        BlockPos origin = context.origin();
        if (Math.abs(origin.getX()) < SPAWN_CLEARANCE && Math.abs(origin.getZ()) < SPAWN_CLEARANCE) {
            return false;
        }
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ()) - 1;
        BlockPos seed = new BlockPos(origin.getX(), surface + 1, origin.getZ());
        if (!canReplace(level.getBlockState(seed))) {
            return false;
        }

        int target = 10 + rng.nextInt(41);
        List<BlockPos> blocks = new ArrayList<>();
        LongOpenHashSet taken = new LongOpenHashSet();
        blocks.add(seed);
        taken.add(seed.asLong());
        Direction[] directions = Direction.values();
        for (int attempts = target * 10; attempts > 0 && blocks.size() < target; attempts--) {
            BlockPos from = blocks.get(rng.nextInt(blocks.size()));
            BlockPos next = from.relative(directions[rng.nextInt(directions.length)]);
            if (Math.abs(next.getX() - seed.getX()) > SPREAD || Math.abs(next.getZ() - seed.getZ()) > SPREAD
                    || next.getY() < surface + 1 - DEPTH || next.getY() > surface + HEIGHT
                    || taken.contains(next.asLong()) || !canReplace(level.getBlockState(next))) {
                continue;
            }
            blocks.add(next);
            taken.add(next.asLong());
        }

        BlockState stone = RedPlanetBlocks.RUST_STONE.get().defaultBlockState();
        for (BlockPos pos : blocks) {
            level.setBlock(pos, stone, FLAGS);
        }
        // Where the ground falls away under the rock, carry it down so it stands on something.
        for (BlockPos pos : blocks) {
            BlockPos.MutableBlockPos below = pos.mutable().move(Direction.DOWN);
            for (int i = 0; i < 8 && level.getBlockState(below).isAir(); i++) {
                level.setBlock(below, stone, FLAGS);
                below.move(Direction.DOWN);
            }
        }
        if (rng.nextInt(5) == 0) {
            BlockState ore = (rng.nextInt(10) < 7 ? RedPlanetBlocks.HEMATITE_ORE : RedPlanetBlocks.ILMENITE_ORE)
                    .get().defaultBlockState();
            int veins = 1 + rng.nextInt(Math.max(1, Math.min(4, blocks.size() / 5)));
            for (int i = 0; i < veins; i++) {
                level.setBlock(blocks.get(rng.nextInt(blocks.size())), ore, FLAGS);
            }
        }
        return true;
    }

    /** Free to build in: nothing there, or loose dust. A rock never replaces rock or anything placed. */
    private static boolean canReplace(BlockState state) {
        return state.isAir()
                || state.is(RedPlanetBlocks.REGOLITH.get())
                || state.is(RedPlanetBlocks.SCORCHED_REGOLITH.get())
                || state.is(RedPlanetBlocks.LOOSE_REGOLITH.get());
    }
}

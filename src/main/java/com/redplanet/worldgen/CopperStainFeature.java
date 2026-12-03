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
 * Green copper stains down a mesa cliff, and the copper behind them.
 *
 * <p>Looks at up to {@link #SEARCH} surface columns around where it is placed for a drop of at least
 * {@link #MIN_DROP} blocks to one side: the top of a cliff. At the first one found, it streaks the cliff face below the edge with
 * {@link RedPlanetBlocks#STAINED_RUST_STONE}, a few blocks wide and a few to several long, the way
 * weathering copper washes down a rock face. Then it buries a vein of copper ore a few blocks into
 * the cliff behind the stain, so the stain is a clue worth following. Anywhere else it places nothing.
 * Placed by {@code placed_feature/copper_stain.json}.
 */
public class CopperStainFeature extends Feature<NoneFeatureConfiguration> {
    /** How far the ground beside it must fall away for it to count as a cliff. */
    private static final int MIN_DROP = 4;
    /** How many columns it looks at for a cliff edge before giving up. */
    private static final int SEARCH = 64;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    public CopperStainFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        // Cliff edges are thin lines, so a random column rarely sits on one: try up to SEARCH columns
        // around where it was placed and take the first edge found.
        BlockPos origin = null;
        Direction face = null;
        int drop = 0;
        int top = 0;
        for (int attempt = 0; attempt < SEARCH && face == null; attempt++) {
            BlockPos at = context.origin().offset(rng.nextInt(16) - 8, 0, rng.nextInt(16) - 8);
            int height = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, at.getX(), at.getZ()) - 1;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = at.relative(side);
                int below = height - (level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, beside.getX(), beside.getZ()) - 1);
                if (below >= MIN_DROP && below > drop) {
                    drop = below;
                    face = side;
                    origin = at;
                    top = height;
                }
            }
        }
        if (face == null) {
            return false;
        }

        // Streaks down the face, a few wide, each its own length, starting just under the regolith cap.
        BlockState stain = RedPlanetBlocks.STAINED_RUST_STONE.get().defaultBlockState();
        Direction along = face.getClockWise();
        int width = 1 + rng.nextInt(3);
        int start = top - 1;
        int placed = 0;
        int middle = start;
        for (int w = -width / 2; w <= width - 1 - width / 2; w++) {
            int length = 3 + rng.nextInt(Math.max(1, Math.min(drop - 1, 8) - 2));
            BlockPos.MutableBlockPos pos = origin.mutable().setY(start).move(along, w);
            for (int i = 0; i < length; i++, pos.move(Direction.DOWN)) {
                // Only ground that is actually showing on the face (rock, or the dust capping it, which the
                // stain shows through as stained rock), and now and then a gap in the streak.
                BlockState here = level.getBlockState(pos);
                if ((here.is(RedPlanetBlocks.RUST_STONE.get()) || here.is(RedPlanetBlocks.REGOLITH.get()))
                        && level.getBlockState(pos.relative(face)).isAir() && rng.nextInt(6) != 0) {
                    level.setBlock(pos, stain, FLAGS);
                    placed++;
                }
            }
            middle = start - length / 2;
        }
        if (placed == 0) {
            return false;
        }

        // The copper that stained it, a few blocks into the cliff and below the dust cap.
        BlockState ore = RedPlanetBlocks.COPPER_ORE.get().defaultBlockState();
        BlockPos.MutableBlockPos vein = origin.mutable().setY(Math.min(middle, top - 4) - rng.nextInt(3)).move(face.getOpposite(), 3 + rng.nextInt(4));
        Direction[] directions = Direction.values();
        for (int i = 6 + rng.nextInt(7); i > 0; i--) {
            if (level.getBlockState(vein).is(RedPlanetBlocks.RUST_STONE.get())) {
                level.setBlock(vein, ore, FLAGS);
            }
            Direction step = directions[rng.nextInt(directions.length)];
            // Keep it inside the cliff, never walking out towards the face.
            vein.move(step == face ? face.getOpposite() : step);
        }
        return true;
    }
}

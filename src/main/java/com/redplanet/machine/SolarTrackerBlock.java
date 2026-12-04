package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The solar tracker: a motor housing that goes directly under a solar panel, on the ground or on top of
 * a tower of solar stands. It turns the panel through the day to face the sun (east in the morning,
 * straight up at midday, west in the afternoon) and the panel makes {@link #BONUS} FE a tick more
 * whenever it is making any power at all. In the dark there is nothing to track and no bonus.
 *
 * <p>Under a panel it is a power conduit like a mounted stand ({@link SolarScaffoldBlock#MOUNTED}), with
 * the same sleeves out to cables on the ground beside it, and the stands beneath it become post too.
 * The turning itself is done by the panel ({@link SolarPanelBlockEntity}).
 */
public class SolarTrackerBlock extends SolarScaffoldBlock {
    public static final MapCodec<SolarTrackerBlock> CODEC = simpleCodec(SolarTrackerBlock::new);
    /** Extra FE per tick for a tracked panel making any power. */
    public static final int BONUS = 2;

    /** A squat motor housing with the panel's shaft rising out of it. */
    private static final VoxelShape BODY = Shapes.or(Block.box(3, 0, 3, 13, 11, 13), Block.box(6, 11, 6, 10, 16, 10));

    public SolarTrackerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /** Only a panel straight on top makes the tracker a mount. */
    @Override
    protected boolean carries(BlockState above) {
        return above.getBlock() instanceof SolarPanelBlock;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return withSleeves(state, BODY);
    }

    /** Whether the panel at {@code panelPos} stands on a tracker. */
    public static boolean under(BlockGetter level, BlockPos panelPos) {
        return level.getBlockState(panelPos.below()).getBlock() instanceof SolarTrackerBlock;
    }

    /**
     * Where a tracked panel points at this moment: its cells toward {@link Direction#EAST} or
     * {@link Direction#WEST}, or {@code null} for flat, straight up. From the sun's angle: the morning
     * third of the day east, the middle third up, the afternoon west. Overnight it waits facing east for
     * the sunrise.
     */
    public static @Nullable Direction aim(Level level) {
        // 0 at noon, 0.25 at sunset, 0.5 at midnight, 0.75 at sunrise.
        float sun = level.getTimeOfDay(1.0F);
        if (sun >= 0.917F || sun < 0.083F) {
            return null;
        }
        if (sun < 0.25F) {
            return Direction.WEST;
        }
        return Direction.EAST;
    }
}

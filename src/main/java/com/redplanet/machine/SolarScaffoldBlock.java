package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.power.PowerNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The solar stand. On its own it is an open frame. With a solar panel on top it becomes that panel's
 * post ({@link #MOUNTED}): the two read as one standing panel, and the post carries the panel's power
 * down to its foot, so cables plug into the stand instead of reaching up to the tilted panel. Stands
 * stacked under a panel all become post.
 *
 * <p>A mounted stand is a power conduit ({@link PowerNetworks#isConduit}) open on every face, so a
 * cable beside it, a cable under it, or another mounted stand next to it joins the panel's network.
 */
public class SolarScaffoldBlock extends Block {
    public static final MapCodec<SolarScaffoldBlock> CODEC = simpleCodec(SolarScaffoldBlock::new);
    /** A panel stands on it (or on the stands above it), so it is drawn as a post and carries power. */
    public static final BooleanProperty MOUNTED = BooleanProperty.create("mounted");

    /** The post: a cable-thick column with a foot plate. Cable arms meet it at their own height. */
    private static final VoxelShape POST = Shapes.or(Block.box(6, 0, 6, 10, 16, 10), Block.box(4, 0, 4, 12, 1, 12));

    public SolarScaffoldBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MOUNTED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MOUNTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(MOUNTED,
                carries(context.getLevel().getBlockState(context.getClickedPos().above())));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.UP) {
            return state.setValue(MOUNTED, carries(neighbour));
        }
        return state;
    }

    /** Whether the block above makes this stand a post: a panel, or a stand that is already one. */
    private static boolean carries(BlockState above) {
        return above.getBlock() instanceof SolarPanelBlock
                || (above.getBlock() instanceof SolarScaffoldBlock && above.getValue(MOUNTED));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(MOUNTED) ? POST : Shapes.block();
    }

    // --- Keep the power network cache honest ---

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PowerNetworks.invalidate(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        PowerNetworks.invalidate(level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        PowerNetworks.invalidate(level, pos);
    }
}

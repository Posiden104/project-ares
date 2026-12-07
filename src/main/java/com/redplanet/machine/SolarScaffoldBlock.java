package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.power.CableBlock;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * The solar stand. On its own it is an open frame. With a solar panel on top it becomes that panel's
 * post ({@link #MOUNTED}): the two read as one standing panel, and the post carries the panel's power
 * down to its foot, so cables plug into the stand instead of reaching up to the tilted panel. Stands
 * stacked under a panel all become post.
 *
 * <p>A mounted stand is a power conduit ({@link PowerNetworks#isConduit}) open on every face, so a
 * cable beside it, a cable under it, or another mounted stand next to it joins the panel's network.
 * The post stands on a junction box, and a cable lying beside it plugs into the box through a short
 * sleeve on that side ({@link #NORTH} and the rest), at the cable's own height on the ground.
 */
public class SolarScaffoldBlock extends Block {
    public static final MapCodec<SolarScaffoldBlock> CODEC = simpleCodec(SolarScaffoldBlock::new);
    /** A panel stands on it (or on the stands above it), so it is drawn as a post and carries power. */
    public static final BooleanProperty MOUNTED = BooleanProperty.create("mounted");
    /** A cable is plugged into the junction box on this side. Only ever true on a mounted stand. */
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final Map<Direction, BooleanProperty> SIDES = new EnumMap<>(Map.of(
            Direction.NORTH, NORTH, Direction.EAST, EAST, Direction.SOUTH, SOUTH, Direction.WEST, WEST));

    /** The post: a cable-thick column on a junction box. */
    private static final VoxelShape POST = Shapes.or(Block.box(6, 5, 6, 10, 16, 10), Block.box(4, 0, 4, 12, 5, 12));
    /** The sleeve from the junction box (or the tracker's housing) out to a cable on that side. */
    private static final Map<Direction, VoxelShape> SLEEVE = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(6, 0, 0, 10, 4, 4),
            Direction.SOUTH, Block.box(6, 0, 12, 10, 4, 16),
            Direction.WEST, Block.box(0, 0, 6, 4, 4, 10),
            Direction.EAST, Block.box(12, 0, 6, 16, 4, 10)));

    public SolarScaffoldBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState().setValue(MOUNTED, false);
        for (BooleanProperty side : SIDES.values()) {
            state = state.setValue(side, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MOUNTED, NORTH, EAST, SOUTH, WEST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(context.getLevel(), context.getClickedPos(), defaultBlockState().setValue(MOUNTED,
                carries(context.getLevel().getBlockState(context.getClickedPos().above()))));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.UP) {
            state = state.setValue(MOUNTED, carries(neighbour));
        }
        return connect(level, pos, state);
    }

    /**
     * Sleeves toward the cables beside a mounted stand, and toward another mounted stand beside it when
     * both are the foot of their post: the two sleeves meet as a wire between the junction boxes. None on
     * a bare frame.
     */
    private static BlockState connect(LevelAccessor level, BlockPos pos, BlockState state) {
        boolean mounted = state.getValue(MOUNTED);
        boolean foot = isFoot(level, pos);
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            BlockPos next = pos.relative(side.getKey());
            BlockState neighbour = level.getBlockState(next);
            boolean wired = neighbour.getBlock() instanceof CableBlock
                    || (foot && neighbour.getBlock() instanceof SolarScaffoldBlock && neighbour.getValue(MOUNTED)
                            && isFoot(level, next));
            state = state.setValue(side.getValue(), mounted && wired);
        }
        return state;
    }

    /** The bottom of a post: no stand or tracker under it. */
    private static boolean isFoot(LevelAccessor level, BlockPos pos) {
        return !(level.getBlockState(pos.below()).getBlock() instanceof SolarScaffoldBlock);
    }

    /** Whether the block above makes this stand a post: a panel, or a stand or tracker that is a mount. */
    protected boolean carries(BlockState above) {
        return above.getBlock() instanceof SolarPanelBlock
                || (above.getBlock() instanceof SolarScaffoldBlock && above.getValue(MOUNTED));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(MOUNTED) ? withSleeves(state, POST) : Shapes.block();
    }

    /** {@code body} plus a sleeve toward each connected side. */
    protected static VoxelShape withSleeves(BlockState state, VoxelShape body) {
        VoxelShape shape = body;
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            if (state.getValue(side.getValue())) {
                shape = Shapes.or(shape, SLEEVE.get(side.getKey()));
            }
        }
        return shape;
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

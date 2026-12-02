package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import com.redplanet.machine.OxygenGeneratorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * An air duct: carries air from oxygen generators to {@link SupplyVentBlock supply vents}, as one
 * {@link DuctNetworks network}. It holds no air itself; what a generator sends arrives at once.
 *
 * <p>Like every block that is not open, a duct holds air back, so a run of duct can go straight through
 * a habitat wall without leaving a hole. Air never leaks out of one along the way.
 *
 * <p>The six connection properties are only for the model and the hitbox. What the network reaches is
 * worked out from the blocks around it.
 */
public class DuctBlock extends Block {
    public static final MapCodec<DuctBlock> CODEC = simpleCodec(DuctBlock::new);

    public static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = new EnumMap<>(Map.of(
            Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST,
            Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN));

    // Hitboxes, in pixels: an 8-pixel core and an arm toward each connected side.
    private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(4, 4, 0, 12, 12, 4),
            Direction.SOUTH, Block.box(4, 4, 12, 12, 12, 16),
            Direction.WEST, Block.box(0, 4, 4, 4, 12, 12),
            Direction.EAST, Block.box(12, 4, 4, 16, 12, 12),
            Direction.UP, Block.box(4, 12, 4, 12, 16, 12),
            Direction.DOWN, Block.box(4, 0, 4, 12, 4, 12)));

    private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

    public DuctBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty property : PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
        for (BlockState each : stateDefinition.getPossibleStates()) {
            VoxelShape shape = CORE;
            for (Direction side : Direction.values()) {
                if (each.getValue(PROPERTY_BY_DIRECTION.get(side))) {
                    shape = Shapes.or(shape, ARM.get(side));
                }
            }
            shapes.put(each, shape.optimize());
        }
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH,
                BlockStateProperties.WEST, BlockStateProperties.UP, BlockStateProperties.DOWN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.values()) {
            BlockState neighbour = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            state = state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(neighbour, side));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbourState,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(neighbourState, side));
    }

    /**
     * Whether a duct joins what is on its {@code side}: another duct, an oxygen generator, a storage
     * tank, a CO2 scrubber, or a supply vent on any face but its grille.
     */
    public static boolean joins(BlockState neighbour, Direction side) {
        if (DuctNetworks.isDuct(neighbour) || neighbour.getBlock() instanceof OxygenGeneratorBlock
                || neighbour.getBlock() instanceof StorageTankBlock || neighbour.getBlock() instanceof Co2ScrubberBlock) {
            return true;
        }
        return neighbour.getBlock() instanceof SupplyVentBlock
                && neighbour.getValue(SupplyVentBlock.FACING) != side.getOpposite();
    }

    // --- Keep the network cache honest ---

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            DuctNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            DuctNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        DuctNetworks.invalidate(level, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}

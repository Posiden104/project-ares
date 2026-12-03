package com.redplanet.fluid;

import com.mojang.serialization.MapCodec;
import com.redplanet.habitat.DuctBlock;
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
 * A fluid pipe: carries water (or any one fluid) between tanks and machines, as one
 * {@link FluidNetworks network}. Thinner than a duct. A wrench in fluids mode cuts a face.
 *
 * <p>An open pipe is cold metal: on the Red Planet, water in a run that passes anywhere outside a
 * pressurised room boils away. Build {@link SealedFluidPipeBlock sealed pipe} where a run must cross
 * the outside.
 */
public class FluidPipeBlock extends Block {
    public static final MapCodec<FluidPipeBlock> CODEC = simpleCodec(FluidPipeBlock::new);

    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5),
            Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11),
            Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.UP, Block.box(5, 11, 5, 11, 16, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11)));

    private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

    public FluidPipeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty property : DuctBlock.PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        for (BooleanProperty property : DuctBlock.CUT_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
        for (BlockState each : stateDefinition.getPossibleStates()) {
            VoxelShape shape = CORE;
            for (Direction side : Direction.values()) {
                if (each.getValue(DuctBlock.PROPERTY_BY_DIRECTION.get(side))) {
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
        builder.add(DuctBlock.CUT_BY_DIRECTION.values().toArray(new BooleanProperty[0]));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.values()) {
            BlockPos next = context.getClickedPos().relative(side);
            state = state.setValue(DuctBlock.PROPERTY_BY_DIRECTION.get(side),
                    FluidNetworks.fluidFace(context.getLevel(), next, context.getLevel().getBlockState(next), side.getOpposite()));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbourState,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(DuctBlock.PROPERTY_BY_DIRECTION.get(side), !DuctBlock.isCut(state, side)
                && FluidNetworks.fluidFace(level, neighbourPos, neighbourState, side.getOpposite()));
    }

    /** The wrench in fluids mode: cuts one face of a pipe or sealed pipe, or joins it again. Returns whether it is now joined. */
    public static boolean toggle(Level level, BlockPos pos, BlockState state, Direction face) {
        boolean cut = !DuctBlock.isCut(state, face);
        BlockState next = state.setValue(DuctBlock.CUT_BY_DIRECTION.get(face), cut);
        if (next.hasProperty(DuctBlock.PROPERTY_BY_DIRECTION.get(face))) {
            BlockPos there = pos.relative(face);
            next = next.setValue(DuctBlock.PROPERTY_BY_DIRECTION.get(face),
                    !cut && FluidNetworks.fluidFace(level, there, level.getBlockState(there), face.getOpposite()));
        }
        level.setBlock(pos, next, Block.UPDATE_ALL);
        FluidNetworks.invalidate(level, pos);
        return !cut;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            FluidNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            FluidNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        FluidNetworks.invalidate(level, pos);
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

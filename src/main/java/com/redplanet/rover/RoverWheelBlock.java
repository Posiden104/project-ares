package com.redplanet.rover;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rover wheel as a block, for a rover built by hand ({@link RoverAssembly}). The same item is one of
 * the hangar's four wheels. The large wheel climbs 2-block steps; the small one climbs 1.
 *
 * <p>{@link #AXIS} is the axle. Placed, it runs across the way the player looks; assembled, every
 * wheel's axle is turned across the rover anyway, so it never matters how they were placed.
 */
public class RoverWheelBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    private static final VoxelShape SMALL_X = Block.box(5, 0, 2, 11, 12, 14);
    private static final VoxelShape SMALL_Z = Block.box(2, 0, 5, 14, 12, 11);
    private static final VoxelShape LARGE_X = Block.box(4, 0, 0, 12, 16, 16);
    private static final VoxelShape LARGE_Z = Block.box(0, 0, 4, 16, 16, 12);

    private final boolean large;

    public RoverWheelBlock(boolean large, BlockBehaviour.Properties properties) {
        super(properties);
        this.large = large;
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    public static RoverWheelBlock small(BlockBehaviour.Properties properties) {
        return new RoverWheelBlock(false, properties);
    }

    public static RoverWheelBlock large(BlockBehaviour.Properties properties) {
        return new RoverWheelBlock(true, properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return large ? simpleCodec(RoverWheelBlock::large) : simpleCodec(RoverWheelBlock::small);
    }

    /** Whether it is the large wheel, which climbs 2-block steps. */
    public boolean large() {
        return large;
    }

    /** The wheel's radius in blocks, for turning it as the rover rolls. */
    public float radius() {
        return large ? 0.5F : 0.375F;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS,
                    state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        return large ? (x ? LARGE_X : LARGE_Z) : (x ? SMALL_X : SMALL_Z);
    }
}

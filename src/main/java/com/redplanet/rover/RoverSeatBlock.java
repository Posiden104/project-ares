package com.redplanet.rover;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rover seat, for a rover built by hand ({@link RoverAssembly}). {@link #FACING} is the way its
 * rider looks: placed, the way the player was looking. The seat behind the control console is the
 * driver's.
 */
public class RoverSeatBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RoverSeatBlock> CODEC = simpleCodec(RoverSeatBlock::new);

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        VoxelShape cushion = Block.box(1, 0, 1, 15, 8, 15);
        // Facing north, the back rises along the south edge.
        SHAPES.put(Direction.NORTH, Shapes.or(cushion, Block.box(1, 8, 12, 15, 16, 15)));
        SHAPES.put(Direction.SOUTH, Shapes.or(cushion, Block.box(1, 8, 1, 15, 16, 4)));
        SHAPES.put(Direction.WEST, Shapes.or(cushion, Block.box(12, 8, 1, 15, 16, 15)));
        SHAPES.put(Direction.EAST, Shapes.or(cushion, Block.box(1, 8, 1, 4, 16, 15)));
    }

    public RoverSeatBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
}

package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wrecked-ship piece with a facing and a box-shaped body: consoles, the emergency light, the seat, the
 * black box. The box is given for the north face and turned for the others.
 */
public class CrashDecorBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CrashDecorBlock> CODEC = simpleCodec(p -> new CrashDecorBlock(p, 0, 0, 0, 16, 16, 16));

    private final VoxelShape[] shapes = new VoxelShape[4];

    /** {@code x1,y1,z1,x2,y2,z2} in pixels, for a block facing north. */
    public CrashDecorBlock(BlockBehaviour.Properties properties, double x1, double y1, double z1, double x2, double y2, double z2) {
        super(properties);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            shapes[facing.get2DDataValue()] = turned(facing, x1, y1, z1, x2, y2, z2);
        }
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** The north box turned to face {@code facing}; the same mapping the wall airlock panel uses. */
    static VoxelShape turned(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (facing) {
            case NORTH -> Block.box(x1, y1, z1, x2, y2, z2);
            case SOUTH -> Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case WEST -> Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1);
            default -> Block.box(16 - z2, y1, x1, 16 - z1, y2, x2);
        };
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
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).get2DDataValue()];
    }
}

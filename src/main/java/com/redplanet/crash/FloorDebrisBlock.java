package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A thin layer you walk over or past: cable bundles, ship debris, sparking wire, a leak. It lies on
 * whatever face it was placed against, floor, wall or ceiling ({@link #FACING} points away from that
 * surface). No collision and no seal (it is on the leak list), so a room with one on its floor still
 * leaks as if the floor were open there.
 */
public class FloorDebrisBlock extends Block {
    public static final MapCodec<FloorDebrisBlock> CODEC = simpleCodec(FloorDebrisBlock::new);
    /** The way the layer faces: up on a floor, down on a ceiling, out of a wall. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> LAYER = new EnumMap<>(Map.of(
            Direction.UP, Block.box(0, 0, 0, 16, 1, 16),
            Direction.DOWN, Block.box(0, 15, 0, 16, 16, 16),
            Direction.NORTH, Block.box(0, 0, 15, 16, 16, 16),
            Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 1),
            Direction.WEST, Block.box(15, 0, 0, 16, 16, 16),
            Direction.EAST, Block.box(0, 0, 0, 1, 16, 16)));

    public FloorDebrisBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Flat against the face it was placed on. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    /**
     * A random point on the layer, a little out from the surface it lies on: where its particles start.
     * {@code spread} is how far from the middle of the face, in blocks.
     */
    public static net.minecraft.world.phys.Vec3 onLayer(BlockState state, BlockPos pos, net.minecraft.util.RandomSource random,
            double spread) {
        Direction facing = state.getValue(FACING);
        double out = -0.4;
        double x = 0.5 + facing.getStepX() * out + (facing.getStepX() == 0 ? (random.nextDouble() - 0.5) * 2 * spread : 0);
        double y = 0.5 + facing.getStepY() * out + (facing.getStepY() == 0 ? (random.nextDouble() - 0.5) * 2 * spread : 0);
        double z = 0.5 + facing.getStepZ() * out + (facing.getStepZ() == 0 ? (random.nextDouble() - 0.5) * 2 * spread : 0);
        return new net.minecraft.world.phys.Vec3(pos.getX() + x, pos.getY() + y, pos.getZ() + z);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LAYER.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}

package com.redplanet.rover;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.Wrenchable;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The rover's control console as a block: a dashboard with a steering wheel. The same item is one of
 * the hangar's parts. {@link #FACING} is the way the rover drives: placed, the way the player looked.
 *
 * <p>Built into a rover, the seat right behind it is the driver's. A wrench on it assembles the
 * rover ({@link RoverAssembly}).
 */
public class RoverConsoleBlock extends HorizontalDirectionalBlock implements Wrenchable {
    public static final MapCodec<RoverConsoleBlock> CODEC = simpleCodec(RoverConsoleBlock::new);

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        // Facing north: the dash along the north edge, the wheel column leaning back toward the driver.
        SHAPES.put(Direction.NORTH, Shapes.or(Block.box(0, 0, 0, 16, 12, 6), Block.box(3, 8, 6, 13, 16, 12)));
        SHAPES.put(Direction.SOUTH, Shapes.or(Block.box(0, 0, 10, 16, 12, 16), Block.box(3, 8, 4, 13, 16, 10)));
        SHAPES.put(Direction.WEST, Shapes.or(Block.box(0, 0, 0, 6, 12, 16), Block.box(6, 8, 3, 12, 16, 13)));
        SHAPES.put(Direction.EAST, Shapes.or(Block.box(10, 0, 0, 16, 12, 16), Block.box(4, 8, 3, 10, 16, 13)));
    }

    public RoverConsoleBlock(BlockBehaviour.Properties properties) {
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

    /** The wrench assembles the rover this console is part of. */
    @Override
    public void wrench(Level level, BlockPos pos, BlockState state, Player player, Direction face) {
        if (level instanceof ServerLevel server) {
            RoverAssembly.assemble(server, pos, player);
        }
    }
}

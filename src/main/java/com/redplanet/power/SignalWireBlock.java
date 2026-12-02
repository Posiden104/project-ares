package com.redplanet.power;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Signal wire: a thin copper line that carries a redstone signal any distance without fading (see
 * {@link SignalNetworks}). It gives its signal to every block it touches, on all six sides, and takes
 * a signal from any of them.
 *
 * <p>Like the power cable it is a strip, not a wall: air passes it.
 *
 * <p>The six side properties only draw the arms. A side has an arm toward more wire, and toward
 * anything that gives or takes a signal (a lever, a door, a lamp, a vent); the signal goes to every
 * side either way.
 */
public class SignalWireBlock extends Block {
    public static final MapCodec<SignalWireBlock> CODEC = simpleCodec(SignalWireBlock::new);

    public static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = new EnumMap<>(Map.of(
            Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST,
            Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN));

    private static final VoxelShape CORE = Block.box(7, 7, 7, 9, 9, 9);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(7, 7, 0, 9, 9, 7),
            Direction.SOUTH, Block.box(7, 7, 9, 9, 9, 16),
            Direction.WEST, Block.box(0, 7, 7, 7, 9, 9),
            Direction.EAST, Block.box(9, 7, 7, 16, 9, 9),
            Direction.UP, Block.box(7, 9, 7, 9, 16, 9),
            Direction.DOWN, Block.box(7, 0, 7, 9, 7, 9)));

    private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

    public SignalWireBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(SignalNetworks.POWER, 0);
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
                BlockStateProperties.WEST, BlockStateProperties.UP, BlockStateProperties.DOWN, SignalNetworks.POWER);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.values()) {
            BlockPos neighbour = context.getClickedPos().relative(side);
            state = state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(context.getLevel().getBlockState(neighbour)));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbourState,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(neighbourState));
    }

    /** Whether an arm is drawn toward this neighbour. */
    static boolean joins(BlockState neighbour) {
        Block block = neighbour.getBlock();
        return SignalNetworks.isWire(neighbour) || neighbour.isSignalSource()
                || block instanceof DoorBlock || block instanceof TrapDoorBlock
                || block instanceof com.redplanet.habitat.VentBlock
                || block instanceof net.minecraft.world.level.block.RedstoneLampBlock
                || block instanceof net.minecraft.world.level.block.piston.PistonBaseBlock
                || block instanceof net.minecraft.world.level.block.NoteBlock
                || block instanceof net.minecraft.world.level.block.DispenserBlock;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return SignalNetworks.signal(state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(state.getBlock())) {
            SignalNetworks.update(level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        SignalNetworks.update(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            SignalNetworks.removed(level, pos);
        }
    }
}

package com.redplanet.mainframe;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.block.Wrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The Astrogation Mainframe's terminal (see {@link MainframeTerminalBlockEntity}). Its screen faces the
 * player who placed it, out of the frame. Use it to open the screen; use a wrench on it to check the frame
 * and bring it online. A redstone signal pauses the calculation.
 */
public class MainframeTerminalBlock extends BaseEntityBlock implements Wrenchable {
    public static final MapCodec<MainframeTerminalBlock> CODEC = simpleCodec(MainframeTerminalBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** The frame around it is complete. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** Power is coming in and a route is being plotted: the screen scrolls. */
    public static final BooleanProperty WORKING = BooleanProperty.create("working");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public MainframeTerminalBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FORMED, false)
                .setValue(WORKING, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED, WORKING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MainframeTerminalBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, RedPlanetBlockEntities.MAINFRAME_TERMINAL.get(), MainframeTerminalBlockEntity::serverTick);
    }

    @Override
    public void wrench(Level level, BlockPos pos, BlockState state, Player player, Direction face) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof MainframeTerminalBlockEntity terminal) {
            terminal.assemble(server, player);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof MainframeTerminalBlockEntity terminal && player instanceof ServerPlayer server) {
            server.openMenu(terminal, buf -> {
                buf.writeBlockPos(pos);
                buf.writeVarInt(terminal.route().ordinal());
                buf.writeVarInt(terminal.limitIndex());
            });
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos from,
            boolean moving) {
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MainframeTerminalBlockEntity terminal) {
            for (ItemStack stack : terminal.contents()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            terminal.releasePorts(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** The picked route's progress, 0 to 15. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MainframeTerminalBlockEntity terminal
                ? (int) Math.floor(terminal.fraction() * 15.0) : 0;
    }
}

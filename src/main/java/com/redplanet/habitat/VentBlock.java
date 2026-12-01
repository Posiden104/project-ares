package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An air vent: a grille in a wall that lets air through while it is open, so one oxygen generator can
 * feed rooms on both sides of a closed door. Shut, it is as airtight as any wall.
 *
 * <p>Use it to open or shut it. A redstone signal shuts it and holds it shut; when the signal goes,
 * it opens again — like a trapdoor, the last of the two to act wins.
 *
 * <p>{@link SealedRoomCheck} treats an open vent as a passage, the way it treats an open door.
 *
 * <p>An open vent is also a safety valve. Once a second it asks what each side would be with the vent
 * shut; if one side now reaches open sky and another still holds air, it slams shut, so a breach on
 * one side does not drain the room on the other. It never opens by itself.
 */
public class VentBlock extends Block {
    public static final MapCodec<VentBlock> CODEC = simpleCodec(VentBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public VentBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, true).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, POWERED);
    }

    /** Whether this state is a vent that air passes through. */
    public static boolean isOpen(BlockState state) {
        return state.getBlock() instanceof VentBlock && state.getValue(OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean powered = context.getLevel().hasNeighborSignal(context.getClickedPos());
        return defaultBlockState().setValue(POWERED, powered).setValue(OPEN, !powered);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!level.isClientSide) {
            boolean open = !state.getValue(OPEN);
            level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_ALL);
            sound(level, pos, open);
            player.displayClientMessage(Component.translatable(
                    open ? "message.redplanet.vent.opened" : "message.redplanet.vent.closed"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        if (level.isClientSide) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) {
            // A signal arriving shuts it; the signal going opens it.
            BlockState next = state.setValue(POWERED, powered).setValue(OPEN, !powered);
            if (next.getValue(OPEN) != state.getValue(OPEN)) {
                sound(level, pos, next.getValue(OPEN));
            }
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && state.getValue(OPEN) && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, Tuning.VENT_CHECK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) {
            return;
        }
        if (oneSideBreached(level, pos)) {
            level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_ALL);
            sound(level, pos, false);
            return;
        }
        level.scheduleTick(pos, this, Tuning.VENT_CHECK_INTERVAL);
    }

    /** Whether, with this vent shut, one side would be open to the sky and another would hold air. */
    private static boolean oneSideBreached(ServerLevel level, BlockPos pos) {
        boolean open = false;
        boolean held = false;
        for (Direction side : Direction.values()) {
            BlockPos cell = pos.relative(side);
            if (!level.hasChunkAt(cell) || !SealedRoomCheck.carriesAir(level.getBlockState(cell))) {
                continue;
            }
            if (SealedRoomCheck.checkFromWithout(level, cell, pos) == RoomState.OPEN) {
                open = true;
            } else {
                held = true;
            }
            if (open && held) {
                return true;
            }
        }
        return false;
    }

    private static void sound(Level level, BlockPos pos, boolean open) {
        level.playSound(null, pos, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, 0.7F, open ? 1.2F : 1.0F);
    }
}

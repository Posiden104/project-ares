package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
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
 * <p>An open vent is also a safety valve. When a breach would take a sudden drop of pressure from the
 * rooms either side, {@link AirSpaces} shuts every open vent around the leaking part before any air
 * moves ({@link #trip}), and a small red light comes on in the corner of a vent that shut itself. It
 * never opens by itself; opening it again, by hand or by redstone, puts the light out.
 */
public class VentBlock extends Block {
    public static final MapCodec<VentBlock> CODEC = simpleCodec(VentBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Shut itself to stop a leak: shows the red light. */
    public static final BooleanProperty TRIPPED = BooleanProperty.create("tripped");

    public VentBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, true).setValue(POWERED, false).setValue(TRIPPED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, POWERED, TRIPPED);
    }

    /** Whether this state is a vent that air passes through. */
    public static boolean isOpen(BlockState state) {
        return state.getBlock() instanceof VentBlock && state.getValue(OPEN);
    }

    /** Slams an open vent shut to stop a leak, and lights its red light. */
    public static void trip(Level level, BlockPos pos, BlockState state) {
        if (!isOpen(state)) {
            return;
        }
        level.setBlock(pos, state.setValue(OPEN, false).setValue(TRIPPED, true), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.7F);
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
            level.setBlock(pos, state.setValue(OPEN, open).setValue(TRIPPED, false), Block.UPDATE_ALL);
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
            // A signal arriving shuts it; the signal going opens it. Either way the light goes out.
            BlockState next = state.setValue(POWERED, powered).setValue(OPEN, !powered).setValue(TRIPPED, false);
            if (next.getValue(OPEN) != state.getValue(OPEN)) {
                sound(level, pos, next.getValue(OPEN));
            }
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }

    private static void sound(Level level, BlockPos pos, boolean open) {
        level.playSound(null, pos, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, 0.7F, open ? 1.2F : 1.0F);
    }
}

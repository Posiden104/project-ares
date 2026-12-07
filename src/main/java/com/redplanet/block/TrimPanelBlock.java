package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * The trimmed habitat panel: a white panel with a blue band along one edge of its faces.
 *
 * <p>{@link #FACING} is the edge the band runs along: {@link Direction#DOWN} is a skirting line round
 * the bottom of the four sides (top and bottom plain), {@link Direction#UP} a ceiling line round the top,
 * and a side direction stands the band upright along that side, for a vertical trim. It is placed like a
 * slab, skirting or ceiling line, or as a trimmed panel beside it is, or in the band its item is set to
 * ({@link TrimPanelItem}); a wrench turns it through all six.
 */
public class TrimPanelBlock extends Block implements Wrenchable {
    public static final MapCodec<TrimPanelBlock> CODEC = simpleCodec(TrimPanelBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** The wrench's order, and the item's placement modes after auto. */
    static final Direction[] CYCLE = {
            Direction.DOWN, Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    public TrimPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        Direction set = TrimPanelItem.mode(context.getItemInHand());
        if (set != null) {
            return defaultBlockState().setValue(FACING, set);
        }
        // Auto: follow the trimmed panel it is placed against, else one beside it.
        BlockState against = context.getLevel().getBlockState(pos.relative(face.getOpposite()));
        if (against.getBlock() == this) {
            return defaultBlockState().setValue(FACING, against.getValue(FACING));
        }
        for (Direction side : new Direction[] {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.EAST,
                Direction.SOUTH, Direction.WEST}) {
            BlockState beside = context.getLevel().getBlockState(pos.relative(side));
            if (beside.getBlock() == this) {
                return defaultBlockState().setValue(FACING, beside.getValue(FACING));
            }
        }
        boolean top = face == Direction.DOWN
                || (face != Direction.UP && context.getClickLocation().y - pos.getY() > 0.5);
        return defaultBlockState().setValue(FACING, top ? Direction.UP : Direction.DOWN);
    }

    @Override
    public void wrench(Level level, BlockPos pos, BlockState state, Player player, Direction face) {
        Direction now = state.getValue(FACING);
        int i = 0;
        while (CYCLE[i] != now) {
            i++;
        }
        Direction next = CYCLE[(i + 1) % CYCLE.length];
        level.setBlock(pos, state.setValue(FACING, next), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4F, 1.6F);
        player.displayClientMessage(Component.translatable("message.redplanet.trim.band",
                Component.translatable("trim.redplanet.band." + next.getSerializedName())), true);
    }
}

package com.redplanet.rocket;

import com.mojang.serialization.MapCodec;
import com.redplanet.mainframe.CoursePlotItem;
import com.redplanet.mainframe.Route;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A launch pad block. Any one of them can hold a course plot: use the plot on it, and take it back with an empty
 * hand. Every rocket standing on that pad can fly the plots in it ({@link RocketEntity#courses}), so one plot serves
 * a whole fleet and a pad with several plots offers several destinations. The plot stays in the pad, though: a
 * rocket still needs one aboard, or in a pad at the far end, to fly back.
 *
 * <p>Only a block holding a plot has a block entity, so a bare pad costs nothing.
 */
public class LaunchPadBlock extends Block implements EntityBlock {
    public static final MapCodec<LaunchPadBlock> CODEC = simpleCodec(LaunchPadBlock::new);
    /** Whether a course plot is in it. */
    public static final BooleanProperty COURSE = BooleanProperty.create("course");

    public LaunchPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COURSE, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COURSE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(COURSE) ? new LaunchPadBlockEntity(pos, state) : null;
    }

    /** The routes of every plot in the square of this size around {@code centre}. */
    public static Set<Route> routes(Level level, BlockPos centre, int size) {
        Set<Route> routes = new LinkedHashSet<>();
        int reach = size / 2;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (level.getBlockEntity(centre.offset(dx, 0, dz)) instanceof LaunchPadBlockEntity slot
                        && CoursePlotItem.route(slot.plot()) != null) {
                    routes.add(CoursePlotItem.route(slot.plot()));
                }
            }
        }
        return routes;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        Route route = stack.getItem() instanceof CoursePlotItem ? CoursePlotItem.route(stack) : null;
        if (route == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            ItemStack in = stack.split(1);
            // Whatever plot was there comes out: a swap.
            ItemStack old = take(level, pos, state);
            level.setBlock(pos, defaultBlockState().setValue(COURSE, true), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof LaunchPadBlockEntity slot) {
                slot.setPlot(in);
            }
            give(player, old);
            player.displayClientMessage(Component.translatable("message.redplanet.launch_pad.plot_in", route.title())
                    .withStyle(ChatFormatting.AQUA), true);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** An empty hand only: a rocket item used on a pad with a plot in it must still stand the rocket up. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(COURSE) || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack out = take(level, pos, state);
            level.setBlock(pos, defaultBlockState(), Block.UPDATE_ALL);
            give(player, out);
            player.displayClientMessage(Component.translatable("message.redplanet.rocket.plot_out"), true);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Takes the plot out. The slot's block entity goes with the block's new state when that is a bare pad; the caller
     * sets that state. A block entity left behind would outlive it, since the block itself doesn't change.
     */
    private static ItemStack take(Level level, BlockPos pos, BlockState state) {
        if (!state.getValue(COURSE) || !(level.getBlockEntity(pos) instanceof LaunchPadBlockEntity slot)) {
            return ItemStack.EMPTY;
        }
        ItemStack out = slot.plot();
        slot.setPlot(ItemStack.EMPTY);
        level.setBlock(pos, state.setValue(COURSE, false), Block.UPDATE_CLIENTS);
        level.removeBlockEntity(pos);
        return out;
    }

    private static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && level.getBlockEntity(pos) instanceof LaunchPadBlockEntity slot) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), slot.plot());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}

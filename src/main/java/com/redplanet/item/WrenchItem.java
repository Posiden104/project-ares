package com.redplanet.item;

import com.redplanet.RedPlanetTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * A wrench. Tagged {@code c:tools/wrench}, like the wrenches of other tech mods, so theirs work on our
 * machines and ours on theirs wherever they check the tag.
 *
 * <ul>
 *   <li><b>Use</b> on a machine's side: turns it to face that way. For a battery or charge controller
 *       that moves the power output to the face you used. A battery's own front is where a wrench
 *       repairs it (see {@link com.redplanet.machine.battery.BatteryBlock}).
 *   <li><b>Sneak-use</b> on any Red Planet machine ({@link RedPlanetTags#WRENCH_PICKUP}): picks it up
 *       at once, into your inventory, with whatever it carries as an item (a battery's charge).
 * </ul>
 */
public class WrenchItem extends Item {
    public WrenchItem(Item.Properties properties) {
        super(properties);
    }

    /**
     * Runs before the block's own use, so a wrench turns a fabricator instead of opening its screen.
     * Batteries are the exception: they handle a wrench themselves, so any mod's wrench can repair or
     * turn one.
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (player == null || !state.is(RedPlanetTags.WRENCH_PICKUP)) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            if (!level.isClientSide && level instanceof ServerLevel server) {
                pickUp(server, pos, state, (ServerPlayer) player, stack);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(state.getBlock() instanceof com.redplanet.machine.battery.BatteryBlock)
                && turn(level, pos, state, context.getClickedFace(), player)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    /**
     * Turns a machine with a horizontal facing toward {@code face}, or a quarter turn if the face is
     * its top or bottom. Returns false if the block has no facing to turn.
     */
    public static boolean turn(Level level, BlockPos pos, BlockState state, Direction face, Player player) {
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return false;
        }
        if (level.isClientSide) {
            return true;
        }
        Direction current = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction next = face.getAxis().isHorizontal() && face != current ? face : current.getClockWise();
        level.setBlock(pos, state.setValue(BlockStateProperties.HORIZONTAL_FACING, next), Block.UPDATE_ALL);
        level.invalidateCapabilities(pos); // a charge controller's output face moved with it
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.4F);
        player.displayClientMessage(Component.translatable("message.redplanet.wrench.turned"), true);
        return true;
    }

    /**
     * Picks a machine up whole: its own drops (with their components, so a battery keeps its charge)
     * go straight into the inventory, or at the player's feet if it is full. A machine's stored items
     * spill as they would if it were mined.
     */
    private static void pickUp(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, ItemStack wrench) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, wrench);
        // Removing the block runs its onRemove, which empties any inventory into the world.
        if (!level.removeBlock(pos, false)) {
            return;
        }
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        level.levelEvent(2001, pos, Block.getId(state)); // the break particles and sound
        if (!player.isCreative()) {
            for (ItemStack drop : drops) {
                if (!player.getInventory().add(drop)) {
                    player.drop(drop, false);
                }
            }
        }
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.wrench").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.wrench.pickup").withStyle(ChatFormatting.GRAY));
    }
}

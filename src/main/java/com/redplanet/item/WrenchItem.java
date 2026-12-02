package com.redplanet.item;

import com.redplanet.RedPlanetTags;
import com.redplanet.power.PowerNetworks;
import com.redplanet.power.PowerSides;
import com.redplanet.power.SealedCableBlock;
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
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * A wrench. Tagged {@code c:tools/wrench}, like the wrenches of other tech mods, so theirs work on our
 * machines and ours on theirs wherever they check the tag.
 *
 * <ul>
 *   <li><b>Use</b> on a machine's face: steps that face through what it can do — in, out, or
 *       disconnected ({@link PowerSides}). On a sealed cable it connects or disconnects the face.
 *       A disconnected face takes no cable and joins no network.
 *   <li><b>Sneak-use</b> on any Red Planet machine ({@link RedPlanetTags#WRENCH_PICKUP}): picks it up
 *       at once, into your inventory, with whatever it carries as an item (a battery's charge).
 * </ul>
 */
public class WrenchItem extends Item {
    public WrenchItem(Item.Properties properties) {
        super(properties);
    }

    /**
     * Runs before the block's own use, so a wrench sets a fabricator's face instead of opening it.
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (player != null && !player.isSecondaryUseActive()
                && state.getBlock() instanceof com.redplanet.block.SupplyLockerBlock) {
            // A locker: step what it does for the machines beside it.
            if (!level.isClientSide) {
                com.redplanet.block.SupplyLockerBlock.Link link =
                        state.getValue(com.redplanet.block.SupplyLockerBlock.LINK).next();
                level.setBlock(pos, state.setValue(com.redplanet.block.SupplyLockerBlock.LINK, link), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1.4F);
                player.displayClientMessage(Component.translatable("message.redplanet.locker.link",
                        Component.translatable("locker.redplanet.link." + link.getSerializedName())), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player == null || !state.is(RedPlanetTags.WRENCH_PICKUP)) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            if (!level.isClientSide && level instanceof ServerLevel server) {
                pickUp(server, pos, state, (ServerPlayer) player, stack);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        Direction face = context.getClickedFace();
        if (state.getBlock() instanceof SealedCableBlock) {
            if (!level.isClientSide) {
                boolean open = SealedCableBlock.toggle(level, pos, state, face);
                feedback(level, pos, player, face, open
                        ? PowerSides.Mode.INPUT.label() : PowerSides.Mode.DISABLED.label(), open);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.getBlockEntity(pos) instanceof PowerSides.Holder holder) {
            if (!level.isClientSide) {
                PowerSides.Mode mode = holder.sides().cycle(face);
                refreshFace(level, pos, face);
                feedback(level, pos, player, face, mode.label(), mode != PowerSides.Mode.DISABLED);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    /**
     * After a face changes: other mods' capability caches, our network cache, and the cable on that
     * face (whose arm depends on whether this face answers) all need to look again.
     */
    private static void refreshFace(Level level, BlockPos pos, Direction face) {
        level.invalidateCapabilities(pos);
        PowerNetworks.invalidate(level, pos);
        BlockPos neighbour = pos.relative(face);
        BlockState there = level.getBlockState(neighbour);
        BlockState updated = Block.updateFromNeighbourShapes(there, level, neighbour);
        if (updated != there) {
            level.setBlock(neighbour, updated, Block.UPDATE_ALL);
        }
        level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
    }

    private static void feedback(Level level, BlockPos pos, Player player, Direction face, Component mode, boolean on) {
        level.playSound(null, pos, on ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, 0.5F, 1.4F);
        player.displayClientMessage(Component.translatable("message.redplanet.wrench.face",
                Component.translatable("power.redplanet.face." + face.getSerializedName()), mode), true);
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

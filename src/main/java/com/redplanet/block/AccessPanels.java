package com.redplanet.block;

import com.redplanet.power.SealedCableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The sealed access panel and what goes into it.
 *
 * <p>The panel is an airtight block with a socket through it. Use a cable, copper cable, duct, fluid
 * pipe or signal wire on it and the panel takes one and becomes the sealed form of it: a block of wall
 * that carries power, air, water or a signal through, as the old sealed blocks did (they are those
 * blocks; they are no longer made on their own). Shift-use a filled panel with an empty hand to take
 * the conduit back out, leaving the empty panel. Broken, a filled panel drops both.
 */
public final class AccessPanels {
    private AccessPanels() {}

    /** The filled panel a conduit item makes, or null if the item does not go in a panel. */
    public static @Nullable BlockState filledWith(ItemStack stack) {
        if (stack.is(RedPlanetBlocks.CABLE.asItem())) {
            return RedPlanetBlocks.SEALED_CABLE.get().defaultBlockState();
        }
        if (stack.is(RedPlanetBlocks.COPPER_CABLE.asItem())) {
            return RedPlanetBlocks.SEALED_CABLE.get().defaultBlockState().setValue(SealedCableBlock.COPPER, true);
        }
        if (stack.is(RedPlanetBlocks.DUCT.asItem())) {
            return RedPlanetBlocks.SEALED_DUCT.get().defaultBlockState();
        }
        if (stack.is(RedPlanetBlocks.FLUID_PIPE.asItem())) {
            return RedPlanetBlocks.SEALED_FLUID_PIPE.get().defaultBlockState();
        }
        if (stack.is(RedPlanetBlocks.SIGNAL_WIRE.asItem())) {
            return RedPlanetBlocks.SEALED_SIGNAL_WIRE.get().defaultBlockState();
        }
        return null;
    }

    /** What a filled panel holds, as the item to give back; empty for anything else. */
    public static ItemStack contents(BlockState state) {
        if (state.is(RedPlanetBlocks.SEALED_CABLE.get())) {
            return new ItemStack(state.getValue(SealedCableBlock.COPPER) ? RedPlanetBlocks.COPPER_CABLE : RedPlanetBlocks.CABLE);
        }
        if (state.is(RedPlanetBlocks.SEALED_DUCT.get())) {
            return new ItemStack(RedPlanetBlocks.DUCT);
        }
        if (state.is(RedPlanetBlocks.SEALED_FLUID_PIPE.get())) {
            return new ItemStack(RedPlanetBlocks.FLUID_PIPE);
        }
        if (state.is(RedPlanetBlocks.SEALED_SIGNAL_WIRE.get())) {
            return new ItemStack(RedPlanetBlocks.SIGNAL_WIRE);
        }
        return ItemStack.EMPTY;
    }

    /** An empty panel used with a conduit: takes one and becomes the sealed form of it. */
    public static ItemInteractionResult insert(ItemStack stack, Level level, BlockPos pos, Player player) {
        BlockState filled = filledWith(stack);
        if (filled == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, filled, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.1F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * A filled panel shift-used with an empty hand: the conduit comes out into the player's hands (or
     * drops, if they are full) and the empty panel is left. Anything else passes.
     */
    public static InteractionResult remove(BlockState state, Level level, BlockPos pos, Player player) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        ItemStack held = contents(state);
        if (held.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, RedPlanetBlocks.SEALED_ACCESS_PANEL.get().defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.1F);
            // The name first: adding the stack to the inventory empties it, and an empty stack is "Air".
            Component name = held.getHoverName();
            if (!player.getInventory().add(held)) {
                player.drop(held, false);
            }
            player.displayClientMessage(Component.translatable("message.redplanet.access_panel.removed", name), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Pick-block on any panel, filled or not, gives the panel. */
    public static ItemStack pick() {
        return new ItemStack(RedPlanetBlocks.SEALED_ACCESS_PANEL.get());
    }
}

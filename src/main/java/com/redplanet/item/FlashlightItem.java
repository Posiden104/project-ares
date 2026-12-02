package com.redplanet.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A handheld flashlight: a beam about five blocks wide that fades out ten blocks ahead, while it is
 * held in either hand and switched on.
 *
 * <p>Use it (or press the light key) to switch it on and off. It runs on one capacitor cell for
 * {@link com.redplanet.Tuning#FLASHLIGHT_CHARGE} ticks of light; switched on with the cell spent, it
 * takes a fresh one from the inventory. Sneak-use puts a fresh cell in at any time, spending it whole.
 */
public class FlashlightItem extends Item {
    public FlashlightItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                Flashlights.recharge(stack, player);
            } else {
                Flashlights.toggle(stack, player);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        // Only a light in a hand shines, so only one in a hand runs down.
        if (entity instanceof Player player
                && (player.getMainHandItem() == stack || player.getOffhandItem() == stack)) {
            Flashlights.drain(stack, player);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // The charge ticking down and the switch must not make the hand bob.
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Flashlights.barWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Flashlights.barColour(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Flashlights.status(stack));
        tooltip.add(Component.translatable("tooltip.redplanet.flashlight").withStyle(ChatFormatting.DARK_GRAY));
    }
}

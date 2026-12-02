package com.redplanet.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A space suit helmet with two flashlights fixed to it. It is still a suit helmet in every way (it
 * counts toward a complete suit, wears, breaks and is repaired the same), and while worn and switched
 * on it lights twice as far as a flashlight, in a wider arc, leaving both hands free.
 *
 * <p>The light key switches it. It runs on a capacitor cell like a flashlight; use a cell while
 * wearing it to put the cell in (see {@link BatteryCellItem}).
 */
public class FlashlightHelmetItem extends SpaceSuitItem {
    public FlashlightHelmetItem(Item.Properties properties) {
        super(ArmorItem.Type.HELMET, properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof Player player && player.getItemBySlot(EquipmentSlot.HEAD) == stack) {
            Flashlights.drain(stack, player);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        // The durability bar is the suit's wear, which matters more; the charge is in the tooltip.
        return super.isBarVisible(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Flashlights.status(stack));
        tooltip.add(Component.translatable("tooltip.redplanet.flashlight_helmet").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}

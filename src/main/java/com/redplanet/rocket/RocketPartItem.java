package com.redplanet.rocket;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A tier 1 rocket part: nose cone, fuel tank section, engine, fins or flight computer. Each says what it
 * is for, and that no rocket launches without a course plot from an Astrogation Mainframe.
 */
public class RocketPartItem extends Item {
    public RocketPartItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet." + net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(this).getPath()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.needs_course_plot").withStyle(ChatFormatting.DARK_AQUA));
    }
}

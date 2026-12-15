package com.redplanet.mainframe;

import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * A course plot: a data chip holding one route, printed by the Astrogation Mainframe. It goes in a
 * rocket's flight computer or a launch pad's course slot (R4) and is never used up. Without a route it
 * is just a blank chip's look-alike and does nothing.
 */
public class CoursePlotItem extends Item {
    public CoursePlotItem(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ItemStack of(Route route) {
        ItemStack stack = new ItemStack(RedPlanetItems.COURSE_PLOT.get());
        stack.set(RedPlanetDataComponents.ROUTE.get(), route);
        return stack;
    }

    public static @Nullable Route route(ItemStack stack) {
        return stack.get(RedPlanetDataComponents.ROUTE.get());
    }

    @Override
    public Component getName(ItemStack stack) {
        Route route = route(stack);
        return route == null ? super.getName(stack)
                : Component.translatable("item.redplanet.course_plot.named", route.title());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Route route = route(stack);
        if (route == null) {
            tooltip.add(Component.translatable("tooltip.redplanet.course_plot.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.redplanet.course_plot.route", route.title()).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.redplanet.course_plot").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return route(stack) != null;
    }
}

package com.redplanet.item;

import com.redplanet.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * An O2 tank. Does nothing on its own: fitted into a space suit chest piece, it keeps the wearer's
 * air topped up. It refills only in a running oxygen generator's tank slots. Its bar shows the fill.
 */
public class OxygenTankItem extends Item {
    public OxygenTankItem(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    public static int oxygen(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.TANK_OXYGEN.get(), 0);
    }

    public static ItemStack withOxygen(ItemStack stack, int oxygen) {
        stack.set(RedPlanetDataComponents.TANK_OXYGEN.get(), Mth.clamp(oxygen, 0, Tuning.SUIT_TANK_CAPACITY));
        return stack;
    }

    public static ItemStack full() {
        return withOxygen(new ItemStack(RedPlanetItems.OXYGEN_TANK.get()), Tuning.SUIT_TANK_CAPACITY);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * oxygen(stack) / Tuning.SUIT_TANK_CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FC3F7;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.oxygen_tank", SpaceSuitItem.percent(oxygen(stack)))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.redplanet.oxygen_tank.hint").withStyle(ChatFormatting.GRAY));
    }
}

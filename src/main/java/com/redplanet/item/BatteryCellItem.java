package com.redplanet.item;

import com.redplanet.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Fresh cells for a worn battery: use one on a battery to give back {@link Tuning#BATTERY_CELL_REPAIR}
 * health. Used up on use. The battery does the work ({@link com.redplanet.machine.battery.BatteryBlock}).
 */
public class BatteryCellItem extends Item {
    public BatteryCellItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.battery_cell", Tuning.BATTERY_CELL_REPAIR)
                .withStyle(ChatFormatting.GRAY));
    }
}

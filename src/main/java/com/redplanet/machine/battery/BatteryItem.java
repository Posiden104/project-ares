package com.redplanet.machine.battery;

import com.redplanet.Tuning;
import com.redplanet.item.RedPlanetDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * A battery in hand: keeps its charge and health, and shows both.
 *
 * <p>New, empty batteries stack ({@link Tuning#BATTERY_STACK}); one carrying a charge or wear is one
 * of a kind and stands alone. A battery block broken while empty and undamaged leaves both components
 * off its item ({@link BatteryBlockEntity#collectImplicitComponents}), so it stacks with fresh ones.
 */
public class BatteryItem extends BlockItem {
    public BatteryItem(Block block, Properties properties) {
        super(block, properties.stacksTo(Tuning.BATTERY_STACK));
    }

    /** Only a new, empty battery stacks. */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        return stored(stack) == 0 && health(stack) >= Tuning.BATTERY_MAX_HEALTH ? Tuning.BATTERY_STACK : 1;
    }

    private static int health(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.BATTERY_HEALTH.get(), Tuning.BATTERY_MAX_HEALTH);
    }

    private static int stored(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.STORED_ENERGY.get(), 0);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int health = health(stack);
        tooltip.add(Component.translatable("gui.redplanet.energy", stored(stack), BatteryBlockEntity.capacityFor(health))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.battery.health", health * 100 / Tuning.BATTERY_MAX_HEALTH)
                .withStyle(health * 100 / Tuning.BATTERY_MAX_HEALTH > 40 ? ChatFormatting.GRAY : ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.redplanet.battery.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** A charge bar, like a tool's durability bar. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stored(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int capacity = BatteryBlockEntity.capacityFor(health(stack));
        return capacity <= 0 ? 0 : Math.round(13.0F * stored(stack) / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xF2C230;
    }
}

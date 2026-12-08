package com.redplanet.rover;

import com.redplanet.Tuning;
import com.redplanet.item.RedPlanetDataComponents;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * What is left of a rover after a meteor, a crash or a fall has wrecked it. It keeps the rover's
 * upgrades, name and bunk; its cargo spilled where it was wrecked. A hangar repairs it: put it in the
 * rover slot with {@link Tuning#ROVER_REPAIR_PLATING} hull plating and {@link Tuning#ROVER_REPAIR_MOTORS}
 * motors among the parts, and press Build.
 */
public class WreckedRoverItem extends Item {
    private final Supplier<? extends RoverItem> rover;

    public WreckedRoverItem(Properties properties, Supplier<? extends RoverItem> rover) {
        super(properties.stacksTo(1));
        this.rover = rover;
    }

    /** The wreck of {@code rover}, carrying what survives a wreck. */
    public static ItemStack of(Item wreck, RoverEntity rover) {
        ItemStack stack = new ItemStack(wreck);
        if (rover.upgrades() != 0) {
            stack.set(RedPlanetDataComponents.ROVER_UPGRADES.get(), rover.upgrades());
        }
        if (rover.hasCustomName()) {
            stack.set(DataComponents.CUSTOM_NAME, rover.getCustomName());
        }
        ItemStack whole = rover.toItem();
        if (whole.has(DataComponents.CUSTOM_DATA)) {
            stack.set(DataComponents.CUSTOM_DATA, whole.get(DataComponents.CUSTOM_DATA));
        }
        return stack;
    }

    /** The rover this wreck repairs into: its battery flat, its tanks empty, its hull whole. */
    public ItemStack repaired(ItemStack wreck) {
        ItemStack stack = new ItemStack(rover.get());
        stack.set(RedPlanetDataComponents.STORED_ENERGY.get(), 0);
        Integer upgrades = wreck.get(RedPlanetDataComponents.ROVER_UPGRADES.get());
        if (upgrades != null) {
            stack.set(RedPlanetDataComponents.ROVER_UPGRADES.get(), upgrades);
        }
        if (wreck.has(DataComponents.CUSTOM_NAME)) {
            stack.set(DataComponents.CUSTOM_NAME, wreck.get(DataComponents.CUSTOM_NAME));
        }
        if (wreck.has(DataComponents.CUSTOM_DATA)) {
            stack.set(DataComponents.CUSTOM_DATA, wreck.get(DataComponents.CUSTOM_DATA));
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.redplanet.wrecked_rover",
                Tuning.ROVER_REPAIR_PLATING, Tuning.ROVER_REPAIR_MOTORS).withStyle(ChatFormatting.GRAY));
        RoverItem.upgradeLines(stack, lines);
    }
}

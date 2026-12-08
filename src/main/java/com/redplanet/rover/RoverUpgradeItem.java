package com.redplanet.rover;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A rover upgrade to fit: use it on an open or pressurised rover ({@link RoverEntity#interact}). It
 * stays with the rover from then on, through picking up, storing in a hangar, and being wrecked and
 * repaired.
 */
public class RoverUpgradeItem extends Item {
    private final RoverUpgrade upgrade;

    public RoverUpgradeItem(Properties properties, RoverUpgrade upgrade) {
        super(properties.stacksTo(16));
        this.upgrade = upgrade;
    }

    public RoverUpgrade upgrade() {
        return upgrade;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.redplanet.rover_upgrade.fit").withStyle(ChatFormatting.DARK_GRAY));
    }
}

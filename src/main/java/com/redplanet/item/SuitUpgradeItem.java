package com.redplanet.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A suit upgrade, loose: fitted into a suit piece at a suit workbench. See {@link SuitUpgrade}. */
public class SuitUpgradeItem extends Item {
    public SuitUpgradeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        SuitUpgrade upgrade = SuitUpgrade.of(stack);
        if (upgrade == null) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.redplanet.suit_upgrade." + upgrade.getSerializedName())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.suit_upgrade.fits." + fitsKey(upgrade))
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String fitsKey(SuitUpgrade upgrade) {
        for (var type : new net.minecraft.world.item.ArmorItem.Type[] {
                net.minecraft.world.item.ArmorItem.Type.HELMET, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS}) {
            if (!upgrade.fits(type)) {
                // Fits one piece only: name it.
                for (var only : net.minecraft.world.item.ArmorItem.Type.values()) {
                    if (only != net.minecraft.world.item.ArmorItem.Type.BODY && upgrade.fits(only)) {
                        return only.getName();
                    }
                }
            }
        }
        return "any";
    }
}

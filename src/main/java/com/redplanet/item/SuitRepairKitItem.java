package com.redplanet.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Patches a space suit. Use it while wearing the suit: it fully repairs one piece, a broken one first,
 * otherwise the most worn. It works without taking the suit off on purpose — the first use is in a
 * breached cabin, with the helmet leaking. It also repairs a piece on an anvil.
 */
public class SuitRepairKitItem extends Item {
    public SuitRepairKitItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack kit = player.getItemInHand(hand);
        ItemStack target = pickTarget(player);
        if (target == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.suit_repair_kit.nothing"), true);
            }
            return InteractionResultHolder.fail(kit);
        }
        if (!level.isClientSide) {
            target.setDamageValue(0);
            kit.consume(1, player);
            com.redplanet.advancement.Milestones.award(player, com.redplanet.advancement.Milestones.SUIT_REPAIRED);
            level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
            player.displayClientMessage(Component.translatable(
                    "message.redplanet.suit_repair_kit.repaired", target.getHoverName()), true);
        }
        return InteractionResultHolder.sidedSuccess(kit, level.isClientSide);
    }

    /** The worn suit piece most in need of repair, or null if none is damaged. Broken pieces first. */
    private static ItemStack pickTarget(Player player) {
        ItemStack best = null;
        for (EquipmentSlot slot : SpaceSuit.SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!(piece.getItem() instanceof SpaceSuitItem) || piece.getDamageValue() == 0) {
                continue;
            }
            if (best == null || piece.getDamageValue() > best.getDamageValue()) {
                best = piece;
            }
        }
        return best;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.suit_repair_kit").withStyle(ChatFormatting.GRAY));
    }
}

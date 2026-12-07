package com.redplanet.item;

import com.redplanet.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.redplanet.oxygen.OxygenSystem;

import java.util.List;

/**
 * An O2 tank. Does nothing on its own: fitted into a space suit chest piece, it keeps the wearer's
 * air topped up. It refills only in a running oxygen generator's tank slots. A small screen on it
 * shows how full it is.
 *
 * <p>Using one held in a hand swaps it with the tank fitted in the worn suit, so a fresh tank can be
 * changed in from the hotbar without opening the inventory.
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (player.isSpectator() || !SuitTankSlot.hasSlot(chest)) {
            return InteractionResultHolder.pass(held);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(held, true);
        }
        // Settle the fitted tank's running use first, so the fill that comes out is the real one.
        OxygenSystem.flushTankNow((ServerPlayer) player);
        // Into the first empty slot; with both full (twin tanks), in place of the emptier tank.
        boolean spare = false;
        if (SuitTankSlot.hasSpare(chest) && chest.has(RedPlanetDataComponents.INSTALLED_TANK.get())) {
            Integer spareFill = chest.get(RedPlanetDataComponents.SPARE_TANK.get());
            spare = spareFill == null || spareFill < chest.get(RedPlanetDataComponents.INSTALLED_TANK.get());
        }
        var component = SuitTankSlot.component(spare);
        Integer fitted = chest.get(component);
        chest.set(component, oxygen(held));
        ItemStack out = fitted == null ? ItemStack.EMPTY : withOxygen(new ItemStack(this), fitted);
        player.setItemInHand(hand, out);
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
        return InteractionResultHolder.sidedSuccess(out, false);
    }

    /** No durability bar: the inventory icon has a segmented gauge instead (TankGaugeDecorator). */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.oxygen_tank", SpaceSuitItem.percent(oxygen(stack)))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.redplanet.oxygen_tank.hint").withStyle(ChatFormatting.GRAY));
    }
}

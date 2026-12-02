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

    /**
     * Used in the air while wearing a flashlight helmet: puts this cell in the helmet, spent whole, and
     * switches its lamps on.
     */
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack cell = player.getItemInHand(hand);
        ItemStack helmet = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (!(helmet.getItem() instanceof FlashlightHelmetItem)) {
            return net.minecraft.world.InteractionResultHolder.pass(cell);
        }
        if (!level.isClientSide) {
            helmet.set(RedPlanetDataComponents.LIGHT_CHARGE.get(), Tuning.FLASHLIGHT_CHARGE);
            helmet.set(RedPlanetDataComponents.LIGHT_ON.get(), true);
            cell.consume(1, player);
            level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON.value(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.4F);
            player.displayClientMessage(Component.translatable("message.redplanet.light.recharged"), true);
        }
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(cell, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.battery_cell", Tuning.BATTERY_CELL_REPAIR)
                .withStyle(ChatFormatting.GRAY));
    }
}

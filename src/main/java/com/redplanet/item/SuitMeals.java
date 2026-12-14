package com.redplanet.item;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Eating in a space suit: a sealed helmet is in the way of any food, so the wearer has to take it off
 * first, unless the helmet has an {@link SuitUpgrade#AUTO_FEEDER auto-feeder}, which feeds them nutrient
 * paste from their inventory through the suit once they get hungry.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class SuitMeals {
    private SuitMeals() {}

    /** Whether this player has a space suit helmet on. */
    public static boolean helmetOn(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof SpaceSuitItem;
    }

    /** No eating with a helmet on. Cancelled on both sides, so the client never starts the animation. */
    @SubscribeEvent
    public static void onStartEating(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player) || !helmetOn(player)
                || event.getItem().getFoodProperties(player) == null) {
            return;
        }
        event.setCanceled(true);
        if (player instanceof ServerPlayer) {
            player.displayClientMessage(Component.translatable("message.redplanet.helmet_on_food"), true);
        }
    }

    /** The auto-feeder: once a second, a hungry wearer gets a nutrient paste from their inventory. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || player.isSpectator() || player.isCreative()) {
            return;
        }
        FoodData food = player.getFoodData();
        if (food.getFoodLevel() > Tuning.AUTO_FEEDER_BELOW
                || !SuitUpgrade.has(player.getItemBySlot(EquipmentSlot.HEAD), SuitUpgrade.AUTO_FEEDER)) {
            return;
        }
        ItemStack paste = findPaste(player);
        if (paste.isEmpty()) {
            return;
        }
        FoodProperties meal = paste.getFoodProperties(player);
        if (meal == null) {
            return;
        }
        food.eat(meal);
        paste.shrink(1);
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS,
                0.5F, 1.2F);
        player.displayClientMessage(Component.translatable("message.redplanet.auto_feeder.fed"), true);
    }

    /** The first nutrient paste in the player's inventory, offhand included, or empty. */
    private static ItemStack findPaste(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(RedPlanetItems.NUTRIENT_PASTE.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}

package com.redplanet.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** What a player's worn space suit amounts to. */
public final class SpaceSuit {
    private SpaceSuit() {}

    public static final List<EquipmentSlot> SLOTS =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** All four pieces worn. Only a complete suit draws on its tank. */
    public static boolean isComplete(Player player) {
        for (EquipmentSlot slot : SLOTS) {
            if (!(player.getItemBySlot(slot).getItem() instanceof SpaceSuitItem)) {
                return false;
            }
        }
        return true;
    }

    /** Any worn piece broken: the suit leaks, and its tank is used up faster. */
    public static boolean isBreached(Player player) {
        for (EquipmentSlot slot : SLOTS) {
            if (SpaceSuitItem.isBroken(player.getItemBySlot(slot))) {
                return true;
            }
        }
        return false;
    }

    /** The worn chest piece if it is a suit piece with a tank fitted, else empty. */
    public static ItemStack tankedChest(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof SpaceSuitItem && chest.has(RedPlanetDataComponents.INSTALLED_TANK)
                ? chest
                : ItemStack.EMPTY;
    }

    /**
     * Dresses a new arrival: the full suit, the chest piece with a full tank, and the helmet broken —
     * cracked in the crash. Anything already in those slots goes to the inventory, or the ground.
     */
    public static void equipStarter(Player player) {
        ItemStack helmet = SpaceSuitItem.broken(new ItemStack(RedPlanetItems.SPACE_SUIT_HELMET.get()));
        ItemStack chest = new ItemStack(RedPlanetItems.SPACE_SUIT_CHESTPLATE.get());
        chest.set(RedPlanetDataComponents.INSTALLED_TANK, com.redplanet.Tuning.SUIT_TANK_CAPACITY);
        ItemStack[] pieces = {helmet, chest,
                new ItemStack(RedPlanetItems.SPACE_SUIT_LEGGINGS.get()),
                new ItemStack(RedPlanetItems.SPACE_SUIT_BOOTS.get())};
        for (int i = 0; i < SLOTS.size(); i++) {
            ItemStack old = player.getItemBySlot(SLOTS.get(i));
            if (!old.isEmpty() && !player.getInventory().add(old)) {
                player.drop(old, false);
            }
            player.setItemSlot(SLOTS.get(i), pieces[i]);
        }
    }
}

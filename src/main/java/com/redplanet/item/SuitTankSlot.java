package com.redplanet.item;

import com.redplanet.oxygen.OxygenSystem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * The worn suit's O2 tank slots, as the inventory screen shows them while a suit chest piece is worn:
 * the main tank, and with {@link SuitUpgrade#TWIN_TANKS} fitted, the spare.
 *
 * <p>They are not real menu slots — the fitted tanks live on the chest piece as data components
 * ({@link RedPlanetDataComponents#INSTALLED_TANK}, {@link RedPlanetDataComponents#SPARE_TANK}) — so the
 * screen sends clicks here and the server moves the tank between the chest piece and the cursor. The
 * result reaches the client the normal way: the armor slot and the cursor are part of the inventory
 * menu, and both are synced on change.
 */
public final class SuitTankSlot {
    private SuitTankSlot() {}

    /** Whether the player is wearing a chest piece that has the slot. */
    public static boolean hasSlot(ItemStack chest) {
        return chest.getItem() instanceof SpaceSuitItem suit && suit.getType() == ArmorItem.Type.CHESTPLATE;
    }

    /** Whether the chest piece has the spare slot too. */
    public static boolean hasSpare(ItemStack chest) {
        return hasSlot(chest) && SuitUpgrade.has(chest, SuitUpgrade.TWIN_TANKS);
    }

    /** The component a slot keeps its tank in. */
    public static DataComponentType<Integer> component(boolean spare) {
        return spare ? RedPlanetDataComponents.SPARE_TANK.get() : RedPlanetDataComponents.INSTALLED_TANK.get();
    }

    /**
     * A click on a slot: an empty cursor takes the tank out, a tank on the cursor goes in (swapping
     * with any tank already fitted), and a shift-click sends the fitted tank to the inventory.
     */
    public static void click(ServerPlayer player, boolean quickMove, boolean spare) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (player.isSpectator() || !(spare ? hasSpare(chest) : hasSlot(chest))) {
            return;
        }
        // Settle the tank's running use first, so the fill that moves is the real one.
        OxygenSystem.flushTankNow(player);

        DataComponentType<Integer> component = component(spare);
        AbstractContainerMenu menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        Integer fitted = chest.get(component);

        if (quickMove) {
            if (fitted != null && player.getInventory().add(tank(fitted))) {
                chest.remove(component);
                sound(player, 1.2F);
            }
        } else if (carried.isEmpty()) {
            if (fitted != null) {
                menu.setCarried(tank(fitted));
                chest.remove(component);
                sound(player, 1.2F);
            }
        } else if (carried.is(RedPlanetItems.OXYGEN_TANK.get()) && carried.getCount() == 1) {
            int incoming = OxygenTankItem.oxygen(carried);
            menu.setCarried(fitted == null ? ItemStack.EMPTY : tank(fitted));
            chest.set(component, incoming);
            sound(player, 0.9F);
        }
        menu.broadcastChanges();
    }

    /**
     * A shift-click on a tank in the inventory: fits it into the worn chest piece's first empty slot,
     * as shift-clicking a piece of armor puts it on.
     */
    public static void fitFrom(ServerPlayer player, int slotIndex) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        AbstractContainerMenu menu = player.inventoryMenu;
        if (player.isSpectator() || slotIndex < 0 || slotIndex >= menu.slots.size()) {
            return;
        }
        Slot slot = menu.slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (slot.container != player.getInventory() || !wouldFit(chest, stack) || !slot.mayPickup(player)) {
            return;
        }
        boolean spare = chest.has(RedPlanetDataComponents.INSTALLED_TANK.get());
        chest.set(component(spare), OxygenTankItem.oxygen(stack));
        slot.set(ItemStack.EMPTY);
        sound(player, 0.9F);
        menu.broadcastChanges();
    }

    /** Whether a shift-click on this stack should fit it into the worn suit rather than move it. */
    public static boolean wouldFit(ItemStack chest, ItemStack stack) {
        if (!stack.is(RedPlanetItems.OXYGEN_TANK.get()) || stack.getCount() != 1 || !hasSlot(chest)) {
            return false;
        }
        return !chest.has(RedPlanetDataComponents.INSTALLED_TANK.get())
                || (hasSpare(chest) && !chest.has(RedPlanetDataComponents.SPARE_TANK.get()));
    }

    static ItemStack tank(int oxygen) {
        return OxygenTankItem.withOxygen(new ItemStack(RedPlanetItems.OXYGEN_TANK.get()), oxygen);
    }

    private static void sound(ServerPlayer player, float pitch) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(),
                SoundSource.PLAYERS, 0.8F, pitch);
    }
}

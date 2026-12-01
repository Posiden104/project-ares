package com.redplanet.item;

import com.redplanet.oxygen.OxygenSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The worn suit's O2 tank as a one-slot container, so a menu can show it as an ordinary slot.
 *
 * <p>The tank lives on the chest piece as a component ({@link RedPlanetDataComponents#INSTALLED_TANK}),
 * not in an inventory. This reads it as an O2 tank item and writes back whatever is put in. The running
 * tank use is settled first ({@link OxygenSystem#flushTankNow}) whenever the tank is taken or replaced,
 * so no air is lost or counted twice.
 */
public final class SuitTankContainer implements Container {
    private final Player player;

    public SuitTankContainer(Player player) {
        this.player = player;
    }

    private ItemStack chest() {
        return player.getItemBySlot(EquipmentSlot.CHEST);
    }

    /** Whether there is a chest piece with a tank slot to hold one. */
    public boolean available() {
        return SuitTankSlot.hasSlot(chest());
    }

    private void settle() {
        if (player instanceof ServerPlayer server) {
            OxygenSystem.flushTankNow(server);
        }
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return getItem(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        ItemStack chest = chest();
        Integer fitted = available() ? chest.get(RedPlanetDataComponents.INSTALLED_TANK.get()) : null;
        return fitted == null ? ItemStack.EMPTY
                : OxygenTankItem.withOxygen(new ItemStack(RedPlanetItems.OXYGEN_TANK.get()), fitted);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        settle();
        ItemStack tank = getItem(0);
        if (!tank.isEmpty()) {
            chest().remove(RedPlanetDataComponents.INSTALLED_TANK.get());
        }
        return tank;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return removeItem(slot, 1);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!available()) {
            return;
        }
        settle();
        if (stack.is(RedPlanetItems.OXYGEN_TANK.get())) {
            chest().set(RedPlanetDataComponents.INSTALLED_TANK.get(), OxygenTankItem.oxygen(stack));
        } else {
            chest().remove(RedPlanetDataComponents.INSTALLED_TANK.get());
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {}

    @Override
    public boolean stillValid(Player player) {
        return player == this.player;
    }

    @Override
    public void clearContent() {}
}

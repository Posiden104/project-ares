package com.redplanet.item;

import com.redplanet.oxygen.OxygenSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * One of the worn suit's O2 tank slots as a one-slot container, so a menu can show it as an ordinary
 * slot: the main tank, or the spare that {@link SuitUpgrade#TWIN_TANKS} adds.
 *
 * <p>The tank lives on the chest piece as a component ({@link SuitTankSlot#component}), not in an
 * inventory. This reads it as an O2 tank item and writes back whatever is put in. The running tank use
 * is settled first ({@link OxygenSystem#flushTankNow}) whenever the tank is taken or replaced, so no air
 * is lost or counted twice.
 */
public final class SuitTankContainer implements Container {
    private final Player player;
    private final boolean spare;

    public SuitTankContainer(Player player) {
        this(player, false);
    }

    public SuitTankContainer(Player player, boolean spare) {
        this.player = player;
        this.spare = spare;
    }

    private ItemStack chest() {
        return player.getItemBySlot(EquipmentSlot.CHEST);
    }

    /** Whether there is a chest piece with this slot to hold one. */
    public boolean available() {
        return spare ? SuitTankSlot.hasSpare(chest()) : SuitTankSlot.hasSlot(chest());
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
        Integer fitted = available() ? chest().get(SuitTankSlot.component(spare)) : null;
        return fitted == null ? ItemStack.EMPTY : SuitTankSlot.tank(fitted);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        settle();
        ItemStack tank = getItem(0);
        if (!tank.isEmpty()) {
            chest().remove(SuitTankSlot.component(spare));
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
            chest().set(SuitTankSlot.component(spare), OxygenTankItem.oxygen(stack));
        } else {
            chest().remove(SuitTankSlot.component(spare));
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

package com.redplanet.machine.fabricator;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The fabricator's inventory as hoppers, pipes and other mods' automation see it: items go into the
 * input slots, come out of the output slot, and never the other way round.
 *
 * <p>The menu uses the raw handler instead, because a player taking from an input slot is normal.
 */
final class FabricatorItemAccess implements IItemHandler {
    private final ItemStackHandler items;
    private final int firstOutput;

    FabricatorItemAccess(ItemStackHandler items, int firstOutput) {
        this.items = items;
        this.firstOutput = firstOutput;
    }

    @Override
    public int getSlots() {
        return items.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return items.getStackInSlot(slot);
    }

    private boolean isOutput(int slot) {
        return slot >= firstOutput;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return isOutput(slot) ? stack : items.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return isOutput(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return items.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !isOutput(slot);
    }
}

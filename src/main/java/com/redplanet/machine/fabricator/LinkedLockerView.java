package com.redplanet.machine.fabricator;

import com.redplanet.block.LockerLinks;
import com.redplanet.block.SupplyLockerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The fabricator screen's side window onto its input locker, server side.
 *
 * <p>It does not hold a locker: every call looks up the first input locker touching the machine
 * again, so a locker placed, broken or relinked while the screen is open is followed at once, and a
 * broken locker's items (already spilled) can never be taken a second time through a stale reference.
 * With no locker it is an empty container that takes nothing.
 */
final class LinkedLockerView implements Container {
    private final FabricatorBlockEntity machine;

    LinkedLockerView(FabricatorBlockEntity machine) {
        this.machine = machine;
    }

    /** The locker the window shows now, or null. */
    @Nullable SupplyLockerBlockEntity locker() {
        List<SupplyLockerBlockEntity> inputs = machine.isRemoved() ? List.of() : machine.inputLockers();
        SupplyLockerBlockEntity locker = inputs.isEmpty() ? null : inputs.get(0);
        return locker == null || locker.isRemoved() ? null : locker;
    }

    @Override
    public int getContainerSize() {
        return SupplyLockerBlockEntity.SIZE;
    }

    @Override
    public boolean isEmpty() {
        SupplyLockerBlockEntity locker = locker();
        return locker == null || locker.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        SupplyLockerBlockEntity locker = locker();
        return locker == null ? ItemStack.EMPTY : locker.getItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        SupplyLockerBlockEntity locker = locker();
        return locker == null ? ItemStack.EMPTY : locker.removeItem(slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        SupplyLockerBlockEntity locker = locker();
        return locker == null ? ItemStack.EMPTY : locker.removeItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        SupplyLockerBlockEntity locker = locker();
        if (locker != null) {
            locker.setItem(slot, stack);
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return locker() != null;
    }

    @Override
    public void setChanged() {
        SupplyLockerBlockEntity locker = locker();
        if (locker != null) {
            locker.setChanged();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        SupplyLockerBlockEntity locker = locker();
        if (locker != null) {
            locker.clearContent();
        }
    }
}

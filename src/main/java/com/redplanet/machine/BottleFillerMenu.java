package com.redplanet.machine;

import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * The bottle filler's screen: its six tank slots in two rows of three, its oxygen store, and the
 * player's inventory. Built like the oxygen generator's: the server on the real machine, the client on
 * stand-ins that vanilla's sync fills in.
 */
public class BottleFillerMenu extends AbstractContainerMenu {
    // Layout, in pixels from the top-left of the 176x166 panel. The screen draws to the same numbers.
    public static final int TANKS_X = 62, TANKS_Y = 22;
    public static final int INVENTORY_Y = 84;
    public static final int MACHINE_SLOTS = BottleFillerBlockEntity.TANK_SLOTS;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    public BottleFillerMenu(int id, Inventory inventory, BottleFillerBlockEntity filler) {
        this(id, inventory, filler.tanks(), filler.data(),
                ContainerLevelAccess.create(filler.getLevel(), filler.getBlockPos()));
    }

    public static BottleFillerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new BottleFillerMenu(id, inventory, new ItemStackHandler(MACHINE_SLOTS) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(RedPlanetItems.OXYGEN_TANK.get());
            }
        }, new SimpleContainerData(BottleFillerBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    private BottleFillerMenu(int id, Inventory inventory, IItemHandler tanks, ContainerData data,
            ContainerLevelAccess access) {
        super(RedPlanetMenus.BOTTLE_FILLER.get(), id);
        this.data = data;
        this.access = access;
        for (int i = 0; i < MACHINE_SLOTS; i++) {
            addSlot(new SlotItemHandler(tanks, i, TANKS_X + (i % 3) * 18, TANKS_Y + (i / 3) * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
    }

    /** Oxygen in the store, in tank units. */
    public int oxygen() {
        return data.get(BottleFillerBlockEntity.DATA_OXYGEN);
    }

    public int fullTanks() {
        return data.get(BottleFillerBlockEntity.DATA_FULL);
    }

    /** Shift-click: racked tanks to the inventory; tanks from the inventory into the rack. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < MACHINE_SLOTS
                ? moveItemStackTo(stack, MACHINE_SLOTS, MACHINE_SLOTS + PLAYER_SLOTS, true)
                : stack.is(RedPlanetItems.OXYGEN_TANK.get()) && moveItemStackTo(stack, 0, MACHINE_SLOTS, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, RedPlanetBlocks.BOTTLE_FILLER.get());
    }
}

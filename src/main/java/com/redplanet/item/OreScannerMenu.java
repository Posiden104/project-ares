package com.redplanet.item;

import com.redplanet.machine.RedPlanetMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The ore scanner's one slot: a raw ore put here makes it look only for ores that drop it. The slot is the
 * scanner's own ({@link OreScannerItem#target}), written back to the held scanner on every change, so it
 * goes wherever the scanner goes. The scanner itself can't be picked up while its screen is open.
 */
public class OreScannerMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 80;
    public static final int SLOT_Y = 20;
    public static final int INVENTORY_Y = 78;

    private final Player player;
    private final InteractionHand hand;
    private final SimpleContainer slot = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            ItemStack scanner = scanner();
            if (scanner.getItem() instanceof OreScannerItem) {
                OreScannerItem.setTarget(scanner, getItem(0));
            }
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };

    public OreScannerMenu(int id, Inventory inventory, InteractionHand hand) {
        super(RedPlanetMenus.ORE_SCANNER.get(), id);
        this.player = inventory.player;
        this.hand = hand;
        slot.setItem(0, OreScannerItem.target(scanner()));

        addSlot(new Slot(slot, 0, SLOT_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !(stack.getItem() instanceof OreScannerItem);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        int held = hand == InteractionHand.MAIN_HAND ? inventory.selected : -1;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            if (column == held) {
                // The scanner in hand stays put.
                addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58) {
                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }

                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            } else {
                addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58));
            }
        }
    }

    public static OreScannerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new OreScannerMenu(id, inventory, buf.readEnum(InteractionHand.class));
    }

    /** The scanner this screen is for, in the hand it was opened from. */
    public ItemStack scanner() {
        return player.getItemInHand(hand);
    }

    @Override
    public boolean stillValid(Player player) {
        return scanner().getItem() instanceof OreScannerItem;
    }

    /** Shift-click: one item into the slot, or the slot's item back to the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot from = slots.get(index);
        if (!from.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = from.getItem();
        ItemStack before = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (slots.get(0).hasItem() || !slots.get(0).mayPlace(stack)) {
            return ItemStack.EMPTY;
        } else {
            slots.get(0).setByPlayer(stack.split(1));
        }
        if (stack.isEmpty()) {
            from.setByPlayer(ItemStack.EMPTY);
        } else {
            from.setChanged();
        }
        return before;
    }
}

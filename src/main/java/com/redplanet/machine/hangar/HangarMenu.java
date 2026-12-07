package com.redplanet.machine.hangar;

import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.RedPlanetMenus;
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
import org.jetbrains.annotations.Nullable;

/**
 * The hangar's screen: twelve slots for rover parts, the rover slot, its power and the state of its
 * bay, and the Build, Store and Deploy buttons (vanilla's menu-button packet, buttons 0 to 2).
 */
public class HangarMenu extends AbstractContainerMenu {
    public static final int PARTS_X = 8, PARTS_Y = 18;
    public static final int ROVER_X = 152, ROVER_Y = 96;
    public static final int INVENTORY_Y = 156;
    public static final int WIDTH = 176, HEIGHT = INVENTORY_Y + 82;
    public static final int BUTTON_BUILD = 0, BUTTON_STORE = 1, BUTTON_DEPLOY = 2;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final @Nullable HangarBlockEntity hangar;

    public HangarMenu(int id, Inventory inventory, HangarBlockEntity hangar) {
        this(id, inventory, hangar.items(), hangar.data(),
                ContainerLevelAccess.create(hangar.getLevel(), hangar.getBlockPos()), hangar);
    }

    public static HangarMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new HangarMenu(id, inventory, new ItemStackHandler(HangarBlockEntity.SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == HangarBlockEntity.ROVER_SLOT
                        ? stack.is(com.redplanet.item.RedPlanetItems.ROVER.get()) : HangarBlockEntity.isPart(stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot == HangarBlockEntity.ROVER_SLOT ? 1 : 64;
            }
        }, new SimpleContainerData(HangarBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL, null);
    }

    private HangarMenu(int id, Inventory inventory, IItemHandler items, ContainerData data,
            ContainerLevelAccess access, @Nullable HangarBlockEntity hangar) {
        super(RedPlanetMenus.HANGAR.get(), id);
        this.data = data;
        this.access = access;
        this.hangar = hangar;
        for (int i = 0; i < HangarBlockEntity.PART_SLOTS; i++) {
            addSlot(new SlotItemHandler(items, i, PARTS_X + (i % 4) * 18, PARTS_Y + (i / 4) * 18));
        }
        addSlot(new SlotItemHandler(items, HangarBlockEntity.ROVER_SLOT, ROVER_X, ROVER_Y));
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

    public int get(int index) {
        return data.get(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (hangar == null) {
            return false;
        }
        switch (id) {
            case BUTTON_BUILD -> hangar.build(player);
            case BUTTON_STORE -> hangar.store(player);
            case BUTTON_DEPLOY -> hangar.deploy(player);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int own = HangarBlockEntity.SLOTS;
        if (index < own) {
            if (!moveItemStackTo(stack, own, own + PLAYER_SLOTS, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, own, false)) {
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
        return stillValid(access, player, RedPlanetBlocks.HANGAR_CONTROLLER.get());
    }
}

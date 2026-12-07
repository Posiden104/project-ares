package com.redplanet.machine.tier2;

import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.RedPlanetMenus;
import net.minecraft.core.registries.BuiltInRegistries;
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

/** The reclamation mill's screen, server and client side. See {@link MillBlockEntity}. */
public class MillMenu extends AbstractContainerMenu {
    // Layout, in pixels from the panel's top-left. The screen draws to the same numbers.
    public static final int INPUT_X = 8, INPUT_Y = 18;
    public static final int OUTPUT_X = 116, OUTPUT_Y = 18;
    public static final int INVENTORY_Y = 126;
    public static final int WIDTH = 176, HEIGHT = INVENTORY_Y + 82;

    private static final int MACHINE_SLOTS = MillBlockEntity.INPUTS + MillBlockEntity.OUTPUTS;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    public MillMenu(int id, Inventory inventory, MillBlockEntity mill) {
        this(id, inventory, mill.items(), mill.data(), ContainerLevelAccess.create(mill.getLevel(), mill.getBlockPos()));
    }

    public static MillMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new MillMenu(id, inventory, new ItemStackHandler(MACHINE_SLOTS),
                new SimpleContainerData(MillBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    private MillMenu(int id, Inventory inventory, IItemHandler items, ContainerData data, ContainerLevelAccess access) {
        super(RedPlanetMenus.RECLAMATION_MILL.get(), id);
        this.data = data;
        this.access = access;
        for (int i = 0; i < MillBlockEntity.INPUTS; i++) {
            addSlot(new SlotItemHandler(items, i, INPUT_X + (i % 3) * 18, INPUT_Y + (i / 3) * 18));
        }
        for (int i = 0; i < MillBlockEntity.OUTPUTS; i++) {
            addSlot(new SlotItemHandler(items, MillBlockEntity.FIRST_OUTPUT + i, OUTPUT_X, OUTPUT_Y + i * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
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

    public int get(int index) {
        return data.get(index);
    }

    /** One of the shown buffers: what it fills toward (empty for none) and how full, in thousandths. */
    public ItemStack bufferItem(int i) {
        int id = data.get(MillBlockEntity.DATA_BUFFER_ITEMS + i);
        return id < 0 ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.byId(id));
    }

    public int bufferFill(int i) {
        return data.get(MillBlockEntity.DATA_BUFFER_FILLS + i);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < MACHINE_SLOTS) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, MACHINE_SLOTS + PLAYER_SLOTS, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, MillBlockEntity.INPUTS, false)) {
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
        return stillValid(access, player, RedPlanetBlocks.RECLAMATION_MILL.get());
    }
}

package com.redplanet.machine.fabricator;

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

/**
 * The fabricator's screen, server and client side.
 *
 * <p>The server builds it on the real machine. The client builds it on empty stand-ins, which vanilla
 * then fills: slot contents through the usual slot sync, and progress and power through
 * {@link ContainerData}. That sync sends 16-bit values, which is why the fabricator's buffer stays
 * under 32767.
 */
public class FabricatorMenu extends AbstractContainerMenu {
    // Layout, in pixels from the top-left of the 176x166 panel. The screen draws to the same numbers.
    public static final int[][] INPUT_POS = {{38, 22}, {56, 22}, {38, 40}, {56, 40}};
    public static final int OUTPUT_X = 116;
    public static final int OUTPUT_Y = 31;
    public static final int INVENTORY_Y = 84;

    private static final int MACHINE_SLOTS = FabricatorBlockEntity.INPUT_SLOTS + 1;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    /** Server side: the real machine. */
    public FabricatorMenu(int id, Inventory inventory, FabricatorBlockEntity fabricator) {
        this(id, inventory, fabricator.items(), fabricator.data(),
                ContainerLevelAccess.create(fabricator.getLevel(), fabricator.getBlockPos()));
    }

    /** Client side, from the open-menu packet. */
    public static FabricatorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos(); // Sent for future use (e.g. side config); the client needs nothing from it yet.
        return new FabricatorMenu(id, inventory, new ItemStackHandler(MACHINE_SLOTS),
                new SimpleContainerData(FabricatorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    private FabricatorMenu(int id, Inventory inventory, IItemHandler items, ContainerData data, ContainerLevelAccess access) {
        super(RedPlanetMenus.FABRICATOR.get(), id);
        this.data = data;
        this.access = access;

        for (int i = 0; i < FabricatorBlockEntity.INPUT_SLOTS; i++) {
            addSlot(new SlotItemHandler(items, i, INPUT_POS[i][0], INPUT_POS[i][1]));
        }
        addSlot(new SlotItemHandler(items, FabricatorBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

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

    public int progress() {
        return data.get(FabricatorBlockEntity.DATA_PROGRESS);
    }

    public int maxProgress() {
        return data.get(FabricatorBlockEntity.DATA_MAX_PROGRESS);
    }

    public int energy() {
        return data.get(FabricatorBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return data.get(FabricatorBlockEntity.DATA_CAPACITY);
    }

    /** Shift-click: machine slots go to the player; the player's items go into the inputs. */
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
        } else if (!moveItemStackTo(stack, 0, FabricatorBlockEntity.INPUT_SLOTS, false)) {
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
        return stillValid(access, player, RedPlanetBlocks.FABRICATOR.get());
    }
}

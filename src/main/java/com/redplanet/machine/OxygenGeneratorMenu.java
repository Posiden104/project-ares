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
 * The oxygen generator's screen: four tank slots in a 2x2, its status and power. Built like the
 * recycler's: the server on the real machine, the client on stand-ins that vanilla's sync fills in.
 */
public class OxygenGeneratorMenu extends AbstractContainerMenu {
    // Layout, in pixels from the top-left of the 176x166 panel. The screen draws to the same numbers.
    public static final int TANKS_X = 62;
    public static final int TANKS_Y = 22;
    public static final int INVENTORY_Y = 84;

    private static final int MACHINE_SLOTS = OxygenGeneratorBlockEntity.TANK_SLOTS;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    /** Server side: the real machine. */
    public OxygenGeneratorMenu(int id, Inventory inventory, OxygenGeneratorBlockEntity generator) {
        this(id, inventory, generator.tanks(), generator.data(),
                ContainerLevelAccess.create(generator.getLevel(), generator.getBlockPos()));
    }

    /** Client side, from the open-menu packet. */
    public static OxygenGeneratorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new OxygenGeneratorMenu(id, inventory, new ItemStackHandler(MACHINE_SLOTS) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(RedPlanetItems.OXYGEN_TANK.get());
            }
        }, new SimpleContainerData(OxygenGeneratorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    private OxygenGeneratorMenu(int id, Inventory inventory, IItemHandler tanks, ContainerData data,
            ContainerLevelAccess access) {
        super(RedPlanetMenus.OXYGEN_GENERATOR.get(), id);
        this.data = data;
        this.access = access;

        for (int i = 0; i < MACHINE_SLOTS; i++) {
            addSlot(new SlotItemHandler(tanks, i, TANKS_X + (i % 2) * 18, TANKS_Y + (i / 2) * 18));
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

    public int energy() {
        return data.get(OxygenGeneratorBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return data.get(OxygenGeneratorBlockEntity.DATA_CAPACITY);
    }

    public int status() {
        return data.get(OxygenGeneratorBlockEntity.DATA_STATUS);
    }

    /** Shift-click: tanks go into the generator; the generator's tanks go back to the player. */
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
        } else if (!stack.is(RedPlanetItems.OXYGEN_TANK.get()) || !moveItemStackTo(stack, 0, MACHINE_SLOTS, false)) {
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
        return stillValid(access, player, RedPlanetBlocks.OXYGEN_GENERATOR.get());
    }
}

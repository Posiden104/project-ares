package com.redplanet.machine.drill;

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
 * The drill rig's screen: its nine output slots, its power, how deep it is, the switch between
 * keeping only ore and keeping everything (vanilla's menu-button packet, button 0), and the depth it
 * stops at (buttons 1 to 4: up, up 10, down, down 10).
 */
public class DrillRigMenu extends AbstractContainerMenu {
    public static final int OUTPUT_X = 96, OUTPUT_Y = 17;
    public static final int INVENTORY_Y = 84;
    public static final int BUTTON_KEEP = 0;
    public static final int BUTTON_STOP_UP = 1;
    public static final int BUTTON_STOP_UP_FAST = 2;
    public static final int BUTTON_STOP_DOWN = 3;
    public static final int BUTTON_STOP_DOWN_FAST = 4;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final @Nullable DrillRigBlockEntity drill;

    public DrillRigMenu(int id, Inventory inventory, DrillRigBlockEntity drill) {
        this(id, inventory, drill.output(), drill.data(),
                ContainerLevelAccess.create(drill.getLevel(), drill.getBlockPos()), drill);
    }

    public static DrillRigMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new DrillRigMenu(id, inventory, new ItemStackHandler(DrillRigBlockEntity.OUTPUT_SLOTS),
                new SimpleContainerData(DrillRigBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL, null);
    }

    private DrillRigMenu(int id, Inventory inventory, IItemHandler output, ContainerData data,
            ContainerLevelAccess access, @Nullable DrillRigBlockEntity drill) {
        super(RedPlanetMenus.DRILL_RIG.get(), id);
        this.data = data;
        this.access = access;
        this.drill = drill;
        for (int i = 0; i < DrillRigBlockEntity.OUTPUT_SLOTS; i++) {
            addSlot(new SlotItemHandler(output, i, OUTPUT_X + (i % 3) * 18, OUTPUT_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false; // output only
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

    public int energy() {
        return data.get(DrillRigBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return data.get(DrillRigBlockEntity.DATA_CAPACITY);
    }

    public int status() {
        return data.get(DrillRigBlockEntity.DATA_STATUS);
    }

    /** The y it is digging at. */
    public int depth() {
        return data.get(DrillRigBlockEntity.DATA_DEPTH);
    }

    public boolean keepAll() {
        return data.get(DrillRigBlockEntity.DATA_KEEP_ALL) != 0;
    }

    public int coolant() {
        return data.get(DrillRigBlockEntity.DATA_COOLANT);
    }

    public int coolantCapacity() {
        return data.get(DrillRigBlockEntity.DATA_COOLANT_CAPACITY);
    }

    public int mined() {
        return data.get(DrillRigBlockEntity.DATA_MINED);
    }

    /** The y it stops after, or {@link DrillRigBlockEntity#NO_STOP}. */
    public int stopY() {
        return data.get(DrillRigBlockEntity.DATA_STOP_Y);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (drill == null) {
            return false;
        }
        switch (id) {
            case BUTTON_KEEP -> drill.toggleKeepAll();
            case BUTTON_STOP_UP -> drill.moveStop(DrillRigBlockEntity.STOP_STEP);
            case BUTTON_STOP_UP_FAST -> drill.moveStop(DrillRigBlockEntity.STOP_STEP_FAST);
            case BUTTON_STOP_DOWN -> drill.moveStop(-DrillRigBlockEntity.STOP_STEP);
            case BUTTON_STOP_DOWN_FAST -> drill.moveStop(-DrillRigBlockEntity.STOP_STEP_FAST);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index >= DrillRigBlockEntity.OUTPUT_SLOTS || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int first = DrillRigBlockEntity.OUTPUT_SLOTS;
        if (!moveItemStackTo(stack, first, first + PLAYER_SLOTS, true)) {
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
        return stillValid(access, player, RedPlanetBlocks.DRILL_RIG.get());
    }
}

package com.redplanet.machine.recycler;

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
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * The recycler's screen, server and client side. Built like the recycler's: the server on the real
 * machine, the client on stand-ins that vanilla's slot and data sync fill in.
 */
public class RecyclerMenu extends AbstractContainerMenu {
    // Layout, in pixels from the top-left of the 176x166 panel. The screen draws to the same numbers.
    public static final int INPUT_X = 47;
    public static final int INPUT_Y = 31;
    public static final int OUTPUT_X = 116;
    public static final int OUTPUT_Y = 31;
    public static final int INVENTORY_Y = 84;

    private static final int MACHINE_SLOTS = 2;
    private static final int PLAYER_SLOTS = 36;

    /** {@link #clickMenuButton} id of the Clean button. */
    public static final int BUTTON_CLEAN = 0;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    /** The real machine; null on the client. */
    private final @Nullable RecyclerBlockEntity machine;

    /** Server side: the real machine. */
    public RecyclerMenu(int id, Inventory inventory, RecyclerBlockEntity recycler) {
        this(id, inventory, recycler.items(), recycler.data(),
                ContainerLevelAccess.create(recycler.getLevel(), recycler.getBlockPos()), recycler);
    }

    /** Client side, from the open-menu packet. */
    public static RecyclerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos(); // Sent for future use (e.g. side config); the client needs nothing from it yet.
        return new RecyclerMenu(id, inventory, new ItemStackHandler(MACHINE_SLOTS),
                new SimpleContainerData(RecyclerBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL, null);
    }

    private RecyclerMenu(int id, Inventory inventory, IItemHandler items, ContainerData data,
            ContainerLevelAccess access, @Nullable RecyclerBlockEntity machine) {
        super(RedPlanetMenus.RECYCLER.get(), id);
        this.data = data;
        this.access = access;
        this.machine = machine;

        addSlot(new SlotItemHandler(items, RecyclerBlockEntity.INPUT_SLOT, INPUT_X, INPUT_Y));
        addSlot(new SlotItemHandler(items, RecyclerBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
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
        return data.get(RecyclerBlockEntity.DATA_PROGRESS);
    }

    public int maxProgress() {
        return data.get(RecyclerBlockEntity.DATA_MAX_PROGRESS);
    }

    public int energy() {
        return data.get(RecyclerBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return data.get(RecyclerBlockEntity.DATA_CAPACITY);
    }

    /** How full the meter is toward the next result, in thousandths. */
    public int meter() {
        return data.get(RecyclerBlockEntity.DATA_METER);
    }

    /** Ticks a full meter has spent compacting; 0 when it is not full. */
    /** What drives it ({@code RecyclerBlockEntity.DRIVE_*}). */
    public int drive() {
        return data.get(RecyclerBlockEntity.DATA_DRIVE);
    }

    /** Why it is held up ({@code RecyclerBlockEntity.BLOCKED_*}). */
    public int heldUp() {
        return data.get(RecyclerBlockEntity.DATA_BLOCKED);
    }

    /** FE a grinding tick costs. */
    public int cost() {
        return data.get(RecyclerBlockEntity.DATA_COST);
    }

    public int compacting() {
        return data.get(RecyclerBlockEntity.DATA_COMPACT);
    }

    /** What the meter is filling toward; empty when the meter is empty. */
    public ItemStack pending() {
        int id = data.get(RecyclerBlockEntity.DATA_PENDING);
        return id < 0 ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.byId(id));
    }

    /** The Clean button: throw the meter away. Vanilla has already checked the player can still use the menu. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CLEAN && machine != null) {
            machine.clean();
            return true;
        }
        return false;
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
        } else if (!moveItemStackTo(stack, 0, 1, false)) {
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
        return stillValid(access, player, RedPlanetBlocks.RECYCLER.get());
    }
}

package com.redplanet.mainframe;

import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetItems;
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
 * The mainframe terminal's screen: the route, its progress, the power coming in, the power limit, a slot
 * for blank chips and one for the finished plot, and the player's inventory.
 *
 * <p>The client picks a route and a limit with vanilla's menu-button packet: buttons
 * {@code 0..5} are the routes, {@code LIMIT_BUTTON + i} the limit's steps.
 */
public class MainframeMenu extends AbstractContainerMenu {
    public static final int LIMIT_BUTTON = 100;
    // Layout in pixels from the panel's top-left. The screen draws to the same numbers.
    public static final int WIDTH = 176;
    public static final int HEIGHT = 206;
    public static final int CHIP_X = 116, PLOT_X = 152, SLOTS_Y = 96;
    public static final int INVENTORY_Y = 124;
    private static final int MACHINE_SLOTS = 2;
    private static final int PLAYER_SLOTS = 36;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final @Nullable MainframeTerminalBlockEntity terminal;
    private final int initialLimit;

    public MainframeMenu(int id, Inventory inventory, MainframeTerminalBlockEntity terminal) {
        this(id, inventory, terminal.items(), terminal.data(),
                ContainerLevelAccess.create(terminal.getLevel(), terminal.getBlockPos()), terminal, terminal.limitIndex());
    }

    public static MainframeMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        buf.readVarInt(); // route: the synced data has it
        int limit = buf.readVarInt();
        ItemStackHandler items = new ItemStackHandler(MACHINE_SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == MainframeTerminalBlockEntity.SLOT_CHIP && stack.is(RedPlanetItems.BLANK_DATA_CHIP.get());
            }
        };
        return new MainframeMenu(id, inventory, items, new SimpleContainerData(MainframeTerminalBlockEntity.DATA_COUNT),
                ContainerLevelAccess.NULL, null, limit);
    }

    private MainframeMenu(int id, Inventory inventory, IItemHandler items, ContainerData data, ContainerLevelAccess access,
            @Nullable MainframeTerminalBlockEntity terminal, int initialLimit) {
        super(RedPlanetMenus.MAINFRAME.get(), id);
        this.data = data;
        this.access = access;
        this.terminal = terminal;
        this.initialLimit = initialLimit;
        addSlot(new SlotItemHandler(items, MainframeTerminalBlockEntity.SLOT_CHIP, CHIP_X, SLOTS_Y));
        addSlot(new SlotItemHandler(items, MainframeTerminalBlockEntity.SLOT_PLOT, PLOT_X, SLOTS_Y) {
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

    public int initialLimit() {
        return initialLimit;
    }

    public Route route() {
        return Route.byOrdinal(data.get(MainframeTerminalBlockEntity.DATA_ROUTE));
    }

    public int status() {
        return data.get(MainframeTerminalBlockEntity.DATA_STATUS);
    }

    /** The picked route's progress, 0 to 1. */
    public double fraction() {
        return data.get(MainframeTerminalBlockEntity.DATA_PERMILLE) / 1000.0;
    }

    /** FE a tick coming in, averaged. */
    public int input() {
        return join(MainframeTerminalBlockEntity.DATA_INPUT_HI, MainframeTerminalBlockEntity.DATA_INPUT_LO);
    }

    /** FE still needed, in thousands. */
    public long remainingK() {
        return join(MainframeTerminalBlockEntity.DATA_REMAINING_HI, MainframeTerminalBlockEntity.DATA_REMAINING_LO) & 0xFFFFFFFFL;
    }

    public int limitIndex() {
        return data.get(MainframeTerminalBlockEntity.DATA_LIMIT);
    }

    private int join(int hi, int lo) {
        return ((data.get(hi) & 0xFFFF) << 16) | (data.get(lo) & 0xFFFF);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (terminal == null) {
            return false;
        }
        if (id >= 0 && id < Route.values().length) {
            terminal.setRoute(Route.values()[id]);
            return true;
        }
        if (id >= LIMIT_BUTTON && id <= LIMIT_BUTTON + MainframeTerminalBlockEntity.UNLIMITED) {
            terminal.setLimitIndex(id - LIMIT_BUTTON);
            return true;
        }
        return false;
    }

    /** Shift-click: chips into the chip slot, anything of the terminal's to the inventory. */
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
                : stack.is(RedPlanetItems.BLANK_DATA_CHIP.get()) && moveItemStackTo(stack, 0, 1, false);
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
        return stillValid(access, player, RedPlanetBlocks.MAINFRAME_TERMINAL.get());
    }
}

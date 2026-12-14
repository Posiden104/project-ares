package com.redplanet.machine.workbench;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.SpaceSuitItem;
import com.redplanet.item.SuitUpgrade;
import com.redplanet.machine.RedPlanetMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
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

import java.util.List;

/**
 * The suit workbench's screen: the piece on the rack, its {@link SuitUpgrade#SLOTS} upgrade slots, the
 * bench's power, and what the player is wearing (their four armor slots, as on the oxygen generator),
 * so a worn piece can be taken off onto the rack and put back on without leaving the screen.
 *
 * <p>The upgrade slots show what is fitted to the piece ({@link RedPlanetDataComponents#SUIT_UPGRADES}):
 * putting an upgrade in fits it, if the piece takes it and the bench has the power, and taking one out
 * removes it. They read and write the piece itself, so there is nothing to keep in step.
 */
public class SuitWorkbenchMenu extends AbstractContainerMenu {
    // Layout, in pixels from the top-left of the 176x166 panel. The screen draws to the same numbers.
    public static final int ARMOR_X = 8, ARMOR_Y = 17;
    public static final int PIECE_X = 26, PIECE_Y = 40;
    public static final int UPGRADES_X = 80, UPGRADES_Y = 40;
    public static final int INVENTORY_Y = 84;

    public static final int PIECE = 0;
    public static final int FIRST_UPGRADE = 1;
    public static final int FIRST_PLAYER = FIRST_UPGRADE + SuitUpgrade.SLOTS;
    private static final int PLAYER_SLOTS = 36;
    /** The player's armor, helmet first, after their inventory. */
    public static final int FIRST_ARMOR = FIRST_PLAYER + PLAYER_SLOTS;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final IItemHandler rack;
    private final @Nullable SuitWorkbenchBlockEntity bench;

    /** Server side: the real bench. */
    public SuitWorkbenchMenu(int id, Inventory inventory, SuitWorkbenchBlockEntity bench) {
        this(id, inventory, bench.rack(), bench.data(),
                ContainerLevelAccess.create(bench.getLevel(), bench.getBlockPos()), bench);
    }

    /** Client side, from the open-menu packet. */
    public static SuitWorkbenchMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new SuitWorkbenchMenu(id, inventory, new ItemStackHandler(1) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof SpaceSuitItem;
            }
        }, new SimpleContainerData(SuitWorkbenchBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL, null);
    }

    private SuitWorkbenchMenu(int id, Inventory inventory, IItemHandler rack, ContainerData data,
            ContainerLevelAccess access, @Nullable SuitWorkbenchBlockEntity bench) {
        super(RedPlanetMenus.SUIT_WORKBENCH.get(), id);
        this.data = data;
        this.access = access;
        this.rack = rack;
        this.bench = bench;

        addSlot(new SlotItemHandler(rack, 0, PIECE_X, PIECE_Y));
        Upgrades upgrades = new Upgrades(inventory.player);
        for (int i = 0; i < SuitUpgrade.SLOTS; i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADES_X + i * 18, UPGRADES_Y));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
        for (int i = 0; i < 4; i++) {
            addSlot(com.redplanet.machine.OxygenGeneratorMenu.armorSlot(inventory, inventory.player, i,
                    ARMOR_X + i * 18, ARMOR_Y));
        }
        addDataSlots(data);
    }

    public int energy() {
        return data.get(SuitWorkbenchBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return data.get(SuitWorkbenchBlockEntity.DATA_CAPACITY);
    }

    /** The piece on the rack, or empty. */
    public ItemStack piece() {
        return rack.getStackInSlot(0);
    }

    /** Whether there is the power to fit an upgrade now. */
    public boolean powered() {
        return energy() >= Tuning.SUIT_UPGRADE_FIT_COST;
    }

    /** Whether the bench stands in a pressurized room, which fitting needs. */
    public boolean pressurized() {
        return data.get(SuitWorkbenchBlockEntity.DATA_AIR) != 0;
    }

    /**
     * Shift-click: the piece, upgrades and worn armor go to the inventory; from the inventory, a suit
     * piece goes on the rack and an upgrade into the piece, if it fits.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int playerEnd = FIRST_PLAYER + PLAYER_SLOTS;

        boolean moved;
        if (index < FIRST_PLAYER || index >= FIRST_ARMOR) {
            moved = moveItemStackTo(stack, FIRST_PLAYER, playerEnd, true);
        } else if (stack.getItem() instanceof SpaceSuitItem) {
            moved = moveItemStackTo(stack, PIECE, PIECE + 1, false);
        } else if (SuitUpgrade.of(stack) != null) {
            moved = moveItemStackTo(stack, FIRST_UPGRADE, FIRST_PLAYER, false);
        } else {
            return ItemStack.EMPTY;
        }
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
        return stillValid(access, player, RedPlanetBlocks.SUIT_WORKBENCH.get());
    }

    /**
     * The upgrades fitted to the piece on the rack, as a container of {@link SuitUpgrade#SLOTS} slots.
     * Upgrades are kept packed at the front of the list, so an upgrade put in any empty slot is fitted
     * at the end.
     */
    private final class Upgrades implements Container {
        private final Player player;

        Upgrades(Player player) {
            this.player = player;
        }

        @Override
        public int getContainerSize() {
            return SuitUpgrade.SLOTS;
        }

        @Override
        public boolean isEmpty() {
            return SuitUpgrade.on(piece()).isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            List<SuitUpgrade> fitted = SuitUpgrade.on(piece());
            return slot < fitted.size() ? new ItemStack(fitted.get(slot).item()) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack piece = piece();
            if (amount <= 0 || piece.isEmpty()) {
                return ItemStack.EMPTY;
            }
            SuitUpgrade removed = SuitUpgrade.remove(piece, slot);
            if (removed == null) {
                return ItemStack.EMPTY;
            }
            if (removed == SuitUpgrade.TWIN_TANKS) {
                // The spare slot goes with the rack: its tank comes out to the player.
                Integer spare = piece.get(RedPlanetDataComponents.SPARE_TANK.get());
                piece.remove(RedPlanetDataComponents.SPARE_TANK.get());
                if (spare != null && !player.level().isClientSide) {
                    player.getInventory().placeItemBackInInventory(com.redplanet.item.OxygenTankItem.withOxygen(
                            new ItemStack(com.redplanet.item.RedPlanetItems.OXYGEN_TANK.get()), spare));
                }
            }
            changed();
            return new ItemStack(removed.item());
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return removeItem(slot, 1);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            ItemStack piece = piece();
            if (piece.isEmpty()) {
                return;
            }
            List<SuitUpgrade> fitted = SuitUpgrade.on(piece);
            SuitUpgrade incoming = SuitUpgrade.of(stack);
            if (incoming == null) {
                if (stack.isEmpty() && slot < fitted.size()) {
                    removeItem(slot, 1);
                }
                return;
            }
            if (slot < fitted.size() && fitted.get(slot) == incoming) {
                return; // already there: a sync, not a change
            }
            if (!SuitUpgrade.canFit(piece, incoming)) {
                return;
            }
            if (!player.level().isClientSide) {
                if (bench == null || !bench.payForFitting()) {
                    return;
                }
                player.level().playSound(null, bench.getBlockPos(), SoundEvents.SMITHING_TABLE_USE,
                        SoundSource.BLOCKS, 0.7F, 1.3F);
                com.redplanet.advancement.Milestones.award(player, com.redplanet.advancement.Milestones.SUIT_UPGRADED);
            }
            SuitUpgrade.fit(piece, incoming);
            changed();
        }

        private void changed() {
            if (bench != null) {
                bench.setChanged();
            }
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {}

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {}
    }

    /** An upgrade slot: takes an upgrade the piece on the rack can have, while there is power to fit it. */
    private final class UpgradeSlot extends Slot {
        UpgradeSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            SuitUpgrade upgrade = SuitUpgrade.of(stack);
            return upgrade != null && !hasItem() && powered() && pressurized() && SuitUpgrade.canFit(piece(), upgrade);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean isActive() {
            return !piece().isEmpty();
        }
    }
}

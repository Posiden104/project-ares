package com.redplanet.machine;

import com.mojang.datafixers.util.Pair;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.SuitTankContainer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The oxygen generator's screen: its four tank slots, its air and power, and the player's own armor
 * and suit tank alongside, so a spent tank can be swapped for a full one without leaving the screen.
 * Built like the recycler's: the server on the real machine, the client on stand-ins that vanilla's
 * sync fills in.
 */
public class OxygenGeneratorMenu extends AbstractContainerMenu {
    // Layout, in pixels from the top-left of the 176x184 panel. The screen draws to the same numbers.
    public static final int ARMOR_X = 8, ARMOR_Y = 18;
    public static final int SUIT_TANK_X = 30, SUIT_TANK_Y = 36;
    public static final int TANKS_X = 70, TANKS_Y = 27;
    public static final int INVENTORY_Y = 102;

    public static final int MACHINE_SLOTS = OxygenGeneratorBlockEntity.TANK_SLOTS;
    public static final int FIRST_ARMOR = MACHINE_SLOTS;
    public static final int SUIT_TANK = FIRST_ARMOR + 4;
    /** The spare tank slot, shown only while the worn chest piece has twin tanks. */
    public static final int SPARE_TANK = SUIT_TANK + 1;
    public static final int SPARE_TANK_Y = SUIT_TANK_Y + 20;
    public static final int FIRST_PLAYER = SPARE_TANK + 1;
    private static final int PLAYER_SLOTS = 36;

    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] EMPTY_ARMOR = {
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};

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
        Player player = inventory.player;

        for (int i = 0; i < MACHINE_SLOTS; i++) {
            addSlot(new SlotItemHandler(tanks, i, TANKS_X + (i % 2) * 18, TANKS_Y + (i / 2) * 18));
        }
        for (int i = 0; i < ARMOR.length; i++) {
            addSlot(new ArmorSlot(inventory, player, ARMOR[i], EMPTY_ARMOR[i], ARMOR_X, ARMOR_Y + i * 18));
        }
        addSlot(suitTankSlot(new SuitTankContainer(player), SUIT_TANK_Y));
        addSlot(suitTankSlot(new SuitTankContainer(player, true), SPARE_TANK_Y));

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

    private static Slot suitTankSlot(SuitTankContainer suitTank, int y) {
        return new Slot(suitTank, 0, SUIT_TANK_X, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return suitTank.available() && stack.is(RedPlanetItems.OXYGEN_TANK.get()) && stack.getCount() == 1;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            /** Hidden when no suit chest piece (or for the spare, no twin tanks) is worn. */
            @Override
            public boolean isActive() {
                return suitTank.available();
            }
        };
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

    public int oxygen() {
        return data.get(OxygenGeneratorBlockEntity.DATA_OXYGEN);
    }

    /**
     * Shift-click. A generator tank goes to the suit if its slot is empty, else to the inventory; the
     * suit's tank goes to the generator to refill; armor goes to the inventory. From the inventory,
     * tanks go into the generator and armor onto the player.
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
        if (index < MACHINE_SLOTS) {
            moved = moveItemStackTo(stack, SUIT_TANK, SPARE_TANK + 1, false)
                    || moveItemStackTo(stack, FIRST_PLAYER, playerEnd, true);
        } else if (index == SUIT_TANK || index == SPARE_TANK) {
            moved = moveItemStackTo(stack, 0, MACHINE_SLOTS, false)
                    || moveItemStackTo(stack, FIRST_PLAYER, playerEnd, true);
        } else if (index < SUIT_TANK) {
            moved = moveItemStackTo(stack, FIRST_PLAYER, playerEnd, false);
        } else if (stack.is(RedPlanetItems.OXYGEN_TANK.get())) {
            moved = moveItemStackTo(stack, 0, MACHINE_SLOTS, false)
                    || moveItemStackTo(stack, SUIT_TANK, SPARE_TANK + 1, false);
        } else {
            moved = moveItemStackTo(stack, FIRST_ARMOR, SUIT_TANK, false);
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
        return stillValid(access, player, RedPlanetBlocks.OXYGEN_GENERATOR.get());
    }

    /**
     * The player's armor slot {@code i} (0 helmet to 3 boots), behaving as it does in their own
     * inventory: for any machine screen that shows what is worn (the suit workbench too).
     */
    public static Slot armorSlot(Inventory inventory, Player player, int i, int x, int y) {
        return new ArmorSlot(inventory, player, ARMOR[i], EMPTY_ARMOR[i], x, y);
    }

    /** One of the player's armor slots, behaving as it does in their own inventory. */
    private static final class ArmorSlot extends Slot {
        private final Player player;
        private final EquipmentSlot equipment;
        private final ResourceLocation emptyIcon;

        ArmorSlot(Inventory inventory, Player player, EquipmentSlot equipment, ResourceLocation emptyIcon, int x, int y) {
            super(inventory, 36 + equipment.getIndex(), x, y);
            this.player = player;
            this.equipment = equipment;
            this.emptyIcon = emptyIcon;
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            player.onEquipItem(equipment, oldStack, newStack);
            super.setByPlayer(newStack, oldStack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.canEquip(equipment, player);
        }

        @Override
        public boolean mayPickup(Player player) {
            ItemStack stack = getItem();
            return (stack.isEmpty() || player.isCreative()
                    || !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE))
                    && super.mayPickup(player);
        }

        @Override
        public @Nullable Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            return Pair.of(InventoryMenu.BLOCK_ATLAS, emptyIcon);
        }
    }
}

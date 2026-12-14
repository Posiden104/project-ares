package com.redplanet.machine.fabricator;

import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.RedPlanetMenus;
import com.redplanet.machine.fabricator.FabricatorPlanner.QueueEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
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

import java.util.ArrayList;
import java.util.List;

/**
 * The fabricator's screen, server and client side.
 *
 * <p>The server builds it on the real machine. The client builds it on empty stand-ins, which vanilla
 * then fills: slot contents through the usual slot sync, and progress, power and status through
 * {@link ContainerData}. That sync sends 16-bit values, which is why the fabricator's buffer stays
 * under 32767. The queue is not menu data: the client reads it from its copy of the block entity,
 * which the server refreshes with a block update whenever the queue changes.
 */
public class FabricatorMenu extends AbstractContainerMenu {
    // Layout: the machine's own (FabricatorLayout); the screen draws to the same numbers.
    /** The side window showing the input locker, to the right of the panel: 3 columns, 9 rows. */
    public static final int LOCKER_Y = 18, LOCKER_COLS = 3;
    public static final int LOCKER_SLOTS = com.redplanet.block.SupplyLockerBlockEntity.SIZE;

    private static final int PLAYER_SLOTS = 36;

    private final FabricatorLayout layout;
    /** Index of the first locker slot: after the machine's and the player's. */
    private final int firstLocker;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final @Nullable FabricatorBlockEntity machine;
    private final Container lockerView;

    /** Server side: the real machine. */
    public FabricatorMenu(int id, Inventory inventory, FabricatorBlockEntity fabricator) {
        this(id, inventory, fabricator.items(), fabricator.data(),
                ContainerLevelAccess.create(fabricator.getLevel(), fabricator.getBlockPos()), fabricator,
                new LinkedLockerView(fabricator));
    }

    /** Client side, from the open-menu packet. The client's own copy of the machine supplies the queue. */
    public static FabricatorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        FabricatorBlockEntity machine =
                inventory.player.level().getBlockEntity(pos) instanceof FabricatorBlockEntity f ? f : null;
        FabricatorLayout layout = machine != null ? machine.layout() : FabricatorLayout.TIER1;
        return new FabricatorMenu(id, inventory, new ItemStackHandler(layout.totalSlots()),
                new SimpleContainerData(FabricatorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL, machine,
                new SimpleContainer(LOCKER_SLOTS));
    }

    private FabricatorMenu(int id, Inventory inventory, IItemHandler items, ContainerData data,
            ContainerLevelAccess access, @Nullable FabricatorBlockEntity machine, Container locker) {
        super(RedPlanetMenus.FABRICATOR.get(), id);
        this.data = data;
        this.access = access;
        this.machine = machine;
        this.lockerView = locker;
        this.layout = machine != null ? machine.layout() : FabricatorLayout.TIER1;
        this.firstLocker = layout.totalSlots() + PLAYER_SLOTS;
        int inventoryY = layout.inventoryY();

        // Inputs, row by row.
        for (int i = 0; i < layout.inputSlots(); i++) {
            addSlot(new SlotItemHandler(items, i, layout.inputX() + (i % layout.inputCols()) * 18,
                    layout.inputY() + (i / layout.inputCols()) * 18));
        }
        // Outputs, row by row.
        for (int i = 0; i < layout.outputSlots(); i++) {
            addSlot(new SlotItemHandler(items, layout.inputSlots() + i, layout.outputX() + (i % layout.outputCols()) * 18,
                    layout.outputY() + (i / layout.outputCols()) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                /** Taking a result pays out the experience smelting banked, as a furnace does. */
                @Override
                public void onTake(Player player, ItemStack stack) {
                    super.onTake(player, stack);
                    if (machine != null && !player.level().isClientSide) {
                        machine.awardExperience(player);
                    }
                }
            });
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, inventoryY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, inventoryY + 58));
        }

        // The input locker's contents, in the side window. Always added, so both sides agree on the
        // slot count; inactive (hidden, untouchable) while no input locker touches the machine.
        for (int i = 0; i < LOCKER_SLOTS; i++) {
            addSlot(new Slot(locker, i, layout.width() + 4 + 7 + (i % LOCKER_COLS) * 18, LOCKER_Y + (i / LOCKER_COLS) * 18) {
                @Override
                public boolean isActive() {
                    return hasLocker();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return hasLocker();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return hasLocker();
                }
            });
        }

        addDataSlots(data);
    }

    public FabricatorLayout layout() {
        return layout;
    }

    public int progress() {
        return data.get(FabricatorBlockEntity.DATA_PROGRESS);
    }

    /** Crafts being made at once: 1, or 2 on the precision assembler with a line of two or more. */
    public int batch() {
        return Math.max(1, data.get(FabricatorBlockEntity.DATA_BATCH));
    }

    public int coolant() {
        return data.get(FabricatorBlockEntity.DATA_COOLANT);
    }

    public int coolantCapacity() {
        return data.get(FabricatorBlockEntity.DATA_COOLANT_CAPACITY);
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

    public int status() {
        return data.get(FabricatorBlockEntity.DATA_STATUS);
    }

    /** Progress a working tick makes: 1, or more on the precision assembler. */
    public int speed() {
        return Math.max(1, data.get(FabricatorBlockEntity.DATA_SPEED));
    }

    /** The highest recipe tier this machine makes: 1 for the fabricator, 2 for the precision assembler. */
    public int tier() {
        return Math.max(1, data.get(FabricatorBlockEntity.DATA_TIER));
    }

    /** FE a working tick costs. */
    public int cost() {
        return data.get(FabricatorBlockEntity.DATA_COST);
    }

    public List<QueueEntry> queue() {
        return machine == null ? List.of() : machine.queue();
    }

    /** The input slots' stacks as this side sees them. Not to be modified. */
    public List<ItemStack> inputs() {
        List<ItemStack> stacks = new ArrayList<>(layout.inputSlots());
        for (int i = 0; i < layout.inputSlots(); i++) {
            stacks.add(slots.get(i).getItem());
        }
        return stacks;
    }

    /** What the machine's own slots can pay with: the inputs, then the outputs. Not to be modified. */
    public List<ItemStack> materials() {
        List<ItemStack> stacks = new ArrayList<>(layout.totalSlots());
        for (int i = 0; i < layout.totalSlots(); i++) {
            stacks.add(slots.get(i).getItem());
        }
        return stacks;
    }

    /** What the fabricator's input lockers hold, totalled, as this side last heard. */
    public List<ItemStack> linked() {
        return machine == null ? List.of() : machine.linkedStock();
    }

    /** How many input lockers the machine has, as this side last heard. */
    public int linkedLockers() {
        return machine == null ? 0 : machine.linkedLockers();
    }

    /**
     * Whether an input locker touches the machine, so the side window shows. The server asks the
     * world; the client goes by its copy of the machine.
     */
    public boolean hasLocker() {
        if (lockerView instanceof LinkedLockerView view) {
            return view.locker() != null;
        }
        return linkedLockers() > 0;
    }

    /** The machine, for opening one of its lockers from the screen (server side). */
    public @Nullable FabricatorBlockEntity machine() {
        return machine;
    }

    /** Server side, from {@code FabricatorQueuePayload}. */
    public void requestQueue(ResourceLocation recipe, int amount) {
        if (machine != null) {
            machine.enqueue(recipe, amount);
        }
    }

    /** Server side, from {@code FabricatorCancelPayload}. The materials go back to {@code player} if the inputs are full. */
    public void requestCancel(int index, int amount, Player player) {
        if (machine != null) {
            machine.cancel(index, amount, player);
        }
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
        int machineSlots = layout.totalSlots();

        if (index < machineSlots || index >= firstLocker) {
            // Machine or locker to the player.
            if (!moveItemStackTo(stack, machineSlots, machineSlots + PLAYER_SLOTS, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, layout.inputSlots(), false)
                && !(hasLocker() && moveItemStackTo(stack, firstLocker, firstLocker + LOCKER_SLOTS, false))) {
            // The player's items: into the inputs, then, when those are full, into the locker.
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
        return stillValid(access, player, RedPlanetBlocks.FABRICATOR.get())
                || stillValid(access, player, RedPlanetBlocks.ASSEMBLER.get());
    }
}

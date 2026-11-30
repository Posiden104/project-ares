package com.redplanet.machine.recycler;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.RedPlanetRecipes;
import com.redplanet.power.MachineEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The recycler: grinds bulk rubble one item at a time and pulls out the little metal in it.
 *
 * <p>Each item ground adds its share of a result to a meter — 1/128 of a raw iron for regolith, 1/32
 * for rust cobblestone — and a full meter drops one result into the output. The batch never has to
 * fit in a slot, so a recipe can ask for more than a stack. Inputs with the same result share the
 * meter; an input with a different result waits until the meter has been emptied.
 *
 * <p>This is the way out of a broken pickaxe with no iron found: regolith drops by hand, so a player
 * with a recycler and power can always work their way back to a pickaxe.
 */
public class RecyclerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUT_SLOT = 0;
    public static final int OUTPUT_SLOT = 1;

    /**
     * The meter's resolution: this many parts make one result. 8! — divisible by every count up to 8
     * and by 16, 32, 64 and 128, so the shares of the usual recipes are exact.
     */
    public static final int PARTS_PER_OUTPUT = 40320;

    /** Indices into {@link #data}, which the menu mirrors to the client (16-bit values). */
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_MAX_PROGRESS = 1;
    public static final int DATA_ENERGY = 2;
    public static final int DATA_CAPACITY = 3;
    /** The meter in thousandths, since the raw parts do not fit in 16 bits. */
    public static final int DATA_METER = 4;
    public static final int DATA_COUNT = 5;

    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == INPUT_SLOT) {
                recipeDirty = true;
            }
        }
    };

    private final MachineEnergy energy = new MachineEnergy(
            Tuning.RECYCLER_BUFFER, Tuning.RECYCLER_MAX_INPUT, 0, this::setChanged);

    /** Hoppers and pipes: in to the input, out of the output, nothing else. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == INPUT_SLOT ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == OUTPUT_SLOT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == INPUT_SLOT;
        }
    };

    /** Ticks spent grinding the current item. */
    private int progress;
    /** Parts collected toward the next result. */
    private int meter;
    /** What the meter is filling toward; empty when the meter is empty. */
    private ItemStack pending = ItemStack.EMPTY;

    private boolean recipeDirty = true;
    private @Nullable RecipeHolder<RecyclingRecipe> current;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> progress;
                case DATA_MAX_PROGRESS -> Tuning.RECYCLER_TICKS_PER_ITEM;
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
                case DATA_METER -> (int) ((long) meter * 1000 / PARTS_PER_OUTPUT);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Only the server writes these.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public RecyclerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.RECYCLER.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler automation() {
        return automation;
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public ContainerData data() {
        return data;
    }

    /** Parts collected toward the next result, out of {@link #PARTS_PER_OUTPUT}. */
    public int meter() {
        return meter;
    }

    /** One item's worth of a result, in parts. */
    public static int share(RecyclingRecipe recipe) {
        // Rounded up, so an awkward count is a hair generous rather than never quite filling.
        return (PARTS_PER_OUTPUT + recipe.count() - 1) / recipe.count();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RecyclerBlockEntity recycler) {
        boolean working = recycler.tickWork(level);
        if (state.getValue(RecyclerBlock.ACTIVE) != working) {
            level.setBlock(pos, state.setValue(RecyclerBlock.ACTIVE, working), Block.UPDATE_ALL);
        }
    }

    private boolean tickWork(Level level) {
        // A full meter waits for room in the output before grinding anything more.
        if (meter >= PARTS_PER_OUTPUT && !emit()) {
            return false;
        }

        if (recipeDirty) {
            recipeDirty = false;
            ItemStack input = items.getStackInSlot(INPUT_SLOT);
            RecipeHolder<RecyclingRecipe> next = input.isEmpty() ? null : level.getRecipeManager()
                    .getRecipeFor(RedPlanetRecipes.RECYCLING.get(), new SingleRecipeInput(input), level)
                    .orElse(null);
            if (next == null || current == null || !next.id().equals(current.id())) {
                progress = 0;
            }
            current = next;
        }
        if (current == null) {
            return false;
        }
        RecyclingRecipe recipe = current.value();
        if (meter > 0 && !ItemStack.isSameItemSameComponents(pending, recipe.result())) {
            // Half-way to something else: finish that first. Never mix two results in one meter.
            return false;
        }
        if (!energy.consume(Tuning.RECYCLER_COST_PER_TICK)) {
            return false;
        }

        progress++;
        setChanged();
        if (progress >= Tuning.RECYCLER_TICKS_PER_ITEM) {
            progress = 0;
            items.extractItem(INPUT_SLOT, 1, false);
            pending = recipe.result().copy();
            meter += share(recipe);
            if (meter >= PARTS_PER_OUTPUT) {
                emit();
            }
        }
        return true;
    }

    /** Moves one result from a full meter into the output. Returns false if there is no room. */
    private boolean emit() {
        ItemStack out = items.getStackInSlot(OUTPUT_SLOT);
        boolean room = out.isEmpty() || (ItemStack.isSameItemSameComponents(out, pending)
                && out.getCount() + pending.getCount() <= out.getMaxStackSize());
        if (!room) {
            return false;
        }
        items.insertItem(OUTPUT_SLOT, pending.copy(), false);
        meter -= PARTS_PER_OUTPUT;
        if (meter <= 0) {
            meter = 0;
            pending = ItemStack.EMPTY;
        }
        setChanged();
        return true;
    }

    /** Everything in the machine, for spilling when it is broken. The meter's partial result is lost. */
    public List<ItemStack> contents() {
        return List.of(items.getStackInSlot(INPUT_SLOT), items.getStackInSlot(OUTPUT_SLOT));
    }

    // --- Menu ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.recycler");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new RecyclerMenu(id, inventory, this);
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.putInt("meter", meter);
        if (!pending.isEmpty()) {
            tag.put("pending", pending.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        energy.setStored(tag.getInt("energy"));
        progress = tag.getInt("progress");
        meter = tag.getInt("meter");
        pending = ItemStack.parseOptional(registries, tag.getCompound("pending"));
        recipeDirty = true;
    }
}

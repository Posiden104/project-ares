package com.redplanet.machine.fabricator;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The fabricator: inventory, power, and the crafting loop.
 *
 * <p>Work only advances on ticks it can pay for. Out of power, a craft pauses where it is rather than
 * failing or resetting — which is what makes "switch the oxygen generator off for a moment" a fair
 * way to get the first craft done.
 */
public class FabricatorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUT_SLOTS = 4;
    public static final int OUTPUT_SLOT = INPUT_SLOTS;

    /** Indices into {@link #data}, which the menu mirrors to the client. */
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_MAX_PROGRESS = 1;
    public static final int DATA_ENERGY = 2;
    public static final int DATA_CAPACITY = 3;
    public static final int DATA_COUNT = 4;

    private final ItemStackHandler items = new ItemStackHandler(INPUT_SLOTS + 1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            recipeDirty = true;
        }
    };

    private final MachineEnergy energy = new MachineEnergy(
            Tuning.FABRICATOR_BUFFER, Tuning.FABRICATOR_MAX_INPUT, 0, this::setChanged);

    /** What automation sees: insert into the inputs, take from the output, nothing else. */
    private final IItemHandler automation = new FabricatorItemAccess(items);

    private int progress;
    private int maxProgress;
    /** Set when the inputs change, so the recipe lookup only runs when it could give a new answer. */
    private boolean recipeDirty = true;
    private @Nullable RecipeHolder<FabricatingRecipe> current;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> progress;
                case DATA_MAX_PROGRESS -> maxProgress;
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Only the server writes these; the client copy is filled by the menu's data sync.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.FABRICATOR.get(), pos, state);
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

    public static void serverTick(Level level, BlockPos pos, BlockState state, FabricatorBlockEntity fabricator) {
        boolean working = fabricator.tickCraft(level);
        if (state.getValue(FabricatorBlock.ACTIVE) != working) {
            level.setBlock(pos, state.setValue(FabricatorBlock.ACTIVE, working), Block.UPDATE_ALL);
        }
    }

    /** One tick of work. Returns whether the machine did work this tick. */
    private boolean tickCraft(Level level) {
        if (recipeDirty) {
            recipeDirty = false;
            Optional<RecipeHolder<FabricatingRecipe>> found =
                    level.getRecipeManager().getRecipeFor(RedPlanetRecipes.FABRICATING.get(), input(), level);
            RecipeHolder<FabricatingRecipe> next = found.orElse(null);
            if (next == null || current == null || !next.id().equals(current.id())) {
                // A different recipe, or none: start over rather than carrying progress across.
                progress = 0;
            }
            current = next;
            maxProgress = current == null ? 0 : current.value().time();
        }

        if (current == null || !outputHasRoom(current.value().result())) {
            return false;
        }
        if (!energy.consume(Tuning.FABRICATOR_COST_PER_TICK)) {
            // Out of power: hold progress where it is.
            return false;
        }

        progress++;
        setChanged();
        if (progress >= maxProgress) {
            finishCraft(current.value());
            progress = 0;
        }
        return true;
    }

    private void finishCraft(FabricatingRecipe recipe) {
        int[] slots = recipe.assignSlots(input());
        if (slots == null) {
            // The inputs changed under us on this very tick; the next tick will re-resolve.
            recipeDirty = true;
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            items.extractItem(slots[i], recipe.ingredients().get(i).count(), false);
        }
        items.insertItem(OUTPUT_SLOT, recipe.result().copy(), false);
    }

    private boolean outputHasRoom(ItemStack result) {
        ItemStack out = items.getStackInSlot(OUTPUT_SLOT);
        if (out.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(out, result)
                && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    private FabricatorInput input() {
        List<ItemStack> stacks = new ArrayList<>(INPUT_SLOTS);
        for (int i = 0; i < INPUT_SLOTS; i++) {
            stacks.add(items.getStackInSlot(i));
        }
        return new FabricatorInput(stacks);
    }

    /** Everything in the machine, for spilling when it is broken. */
    public List<ItemStack> contents() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < items.getSlots(); i++) {
            all.add(items.getStackInSlot(i));
        }
        return all;
    }

    // --- Menu ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.fabricator");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FabricatorMenu(id, inventory, this);
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        energy.setStored(tag.getInt("energy"));
        progress = tag.getInt("progress");
        recipeDirty = true;
    }
}

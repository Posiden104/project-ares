package com.redplanet.machine.recycler;

import net.minecraft.core.Direction;
import com.redplanet.power.MachineSides;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.RedPlanetRecipes;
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
 * meter; an input with a different result waits until the meter has been emptied, and hoppers and
 * lockers will not feed one in. The screen's Clean button throws the meter away to switch sooner.
 *
 * <p>It needs no power of its own. Each turn of the crank on its top ({@link #crank}) drives it for
 * {@link Tuning#RECYCLER_CRANK_TICKS} ticks, which run down whether it grinds or not: the crank stores
 * nothing, and has to be kept turning. A {@link MotorDriveBlock motor drive} set on
 * top in place of the crank drives it instead, from the motor's power.
 *
 * <p>This is the way out of a broken pickaxe with no iron found: regolith drops by hand, so a player
 * with a recycler and a strong arm can always work their way back to a pickaxe.
 */
public class RecyclerBlockEntity extends BlockEntity implements MenuProvider, MachineSides.Holder {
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
    /** Ticks a full meter has spent compacting so far. */
    public static final int DATA_COMPACT = 5;
    /** What the meter is filling toward, as an item registry id; -1 when the meter is empty. */
    public static final int DATA_PENDING = 6;
    /** Why it is held up ({@code BLOCKED_*}); 0 when nothing holds it. */
    public static final int DATA_BLOCKED = 7;
    /** FE a grinding tick costs, for the screen's power gauge. */
    public static final int DATA_COST = 8;
    /** What drives it: {@link #DRIVE_CRANK} or {@link #DRIVE_MOTOR}. */
    public static final int DATA_DRIVE = 9;
    public static final int DATA_COUNT = 10;

    /** Values of {@link #DATA_DRIVE}. With the crank, the gauge is turns stored; with a motor, its power. */
    public static final int DRIVE_CRANK = 0;
    public static final int DRIVE_MOTOR = 1;

    /** Values of {@link #DATA_BLOCKED}. Only the tier 2 mill is ever held up by these. */
    public static final int BLOCKED_NONE = 0;
    public static final int BLOCKED_NO_AIR = 1;
    public static final int BLOCKED_NO_COOLANT = 2;

    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == INPUT_SLOT) {
                recipeDirty = true;
            }
        }
    };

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
            return slot == INPUT_SLOT && accepts(stack) ? items.insertItem(slot, stack, simulate) : stack;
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
            return slot == INPUT_SLOT && accepts(stack);
        }
    };

    /** Ticks spent grinding the current item. */
    private int progress;
    /** Parts collected toward the next result. */
    private int meter;
    /** What the meter is filling toward; empty when the meter is empty. */
    private ItemStack pending = ItemStack.EMPTY;
    /** Ticks a full meter has spent being pressed into its result. */
    private int compacting;

    private boolean recipeDirty = true;
    /** Why it was held up on its last tick ({@code BLOCKED_*}). */
    private int blocked = BLOCKED_NONE;
    /** Grinding ticks paid for by turns of the crank and not yet used. */
    private int crank;
    private @Nullable RecipeHolder<RecyclingRecipe> current;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> progress;
                case DATA_MAX_PROGRESS -> ticksPerItem();
                case DATA_ENERGY -> motor() instanceof MotorDriveBlock.Entity motor
                        ? motor.buffer().getEnergyStored() : crank;
                case DATA_CAPACITY -> motor() instanceof MotorDriveBlock.Entity motor
                        ? motor.buffer().getMaxEnergyStored() : Tuning.RECYCLER_CRANK_MAX;
                case DATA_DRIVE -> motor() != null ? DRIVE_MOTOR : DRIVE_CRANK;
                case DATA_METER -> (int) ((long) meter * 1000 / PARTS_PER_OUTPUT);
                case DATA_COMPACT -> compacting;
                case DATA_PENDING -> meter > 0 && !pending.isEmpty()
                        ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(pending.getItem()) : -1;
                case DATA_BLOCKED -> blocked;
                case DATA_COST -> costPerTick();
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

    /** The motor drive on top of it, if there is one. */
    public @Nullable MotorDriveBlock.Entity motor() {
        return level != null && level.getBlockEntity(worldPosition.above()) instanceof MotorDriveBlock.Entity motor
                ? motor : null;
    }

    /**
     * A turn of the crank: drives it for the next {@link Tuning#RECYCLER_CRANK_TICKS} ticks. Returns
     * false if the last turn is still going (more than {@link Tuning#RECYCLER_CRANK_RETURN} ticks left).
     */
    public boolean crank() {
        if (crank > Tuning.RECYCLER_CRANK_RETURN) {
            return false;
        }
        crank = Tuning.RECYCLER_CRANK_MAX;
        setChanged();
        return true;
    }

    /** Pays for one tick of grinding: from a motor on top if there is one, else from the crank. */
    private boolean payForTick() {
        MotorDriveBlock.Entity motor = motor();
        if (motor != null) {
            return motor.drive(costPerTick());
        }
        if (crank > 0) {
            crankUsed = true;
            crank--;
            return true;
        }
        return false;
    }

    /** Whether the crank's turn paid for a tick this tick: if not, it runs down anyway. */
    private boolean crankUsed;

    /** Ticks it takes to grind one item. */
    public int ticksPerItem() {
        return Tuning.RECYCLER_TICKS_PER_ITEM;
    }

    /** FE a motor drive pays on each tick it grinds. */
    public int costPerTick() {
        return Tuning.RECYCLER_COST_PER_TICK;
    }

    /** One item's share of the meter, in parts: more than {@link #share} if the machine wastes less. */
    public int shareOf(RecyclingRecipe recipe) {
        return share(recipe);
    }

    /** A reason it cannot grind right now ({@code BLOCKED_*}). */
    protected int blockedReason() {
        return BLOCKED_NONE;
    }

    /** Called on each tick it grinds, after it has been paid for. */
    protected void worked() {
    }

    /** Why it was held up on its last tick ({@code BLOCKED_*}). */
    public int blocked() {
        return blocked;
    }

    /** Item faces only; its power comes through the crank or a motor drive on top. */
    private final MachineSides sides = new MachineSides(this, MachineSides.NONE).items(MachineSides.ALL);

    @Override
    public MachineSides sides() {
        return sides;
    }

    /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return sides.updateTag();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler automation() {
        return automation;
    }

    public ContainerData data() {
        return data;
    }

    /** Parts collected toward the next result, out of {@link #PARTS_PER_OUTPUT}. */
    public int meter() {
        return meter;
    }

    /** What the meter is filling toward; empty when the meter is empty. */
    public ItemStack pending() {
        return meter > 0 ? pending : ItemStack.EMPTY;
    }

    /**
     * Whether hoppers, pipes and lockers may put this in the input: something the recycler can grind
     * whose result matches what the meter already holds. A player's own hand is not stopped; the
     * screen says why it waits.
     */
    public boolean accepts(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        RecipeHolder<RecyclingRecipe> recipe = RecyclingRecipe.find(level, stack, false).orElse(null);
        return recipe != null && (meter <= 0 || pending.isEmpty()
                || ItemStack.isSameItemSameComponents(pending, recipe.value().result()));
    }

    /**
     * Throws away the meter and what it was filling toward, so something with a different result can be
     * ground. The input and output slots are left alone.
     */
    public void clean() {
        meter = 0;
        pending = ItemStack.EMPTY;
        compacting = 0;
        progress = 0;
        recipeDirty = true;
        setChanged();
    }

    /** One item's worth of a result, in parts. */
    public static int share(RecyclingRecipe recipe) {
        // Rounded up, so an awkward count is a hair generous rather than never quite filling.
        return (PARTS_PER_OUTPUT + recipe.count() - 1) / recipe.count();
    }

    /** Its face settings go with it when it is picked up, as a powered machine's do. */
    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        sides.apply(components.get(com.redplanet.item.RedPlanetDataComponents.MACHINE_SIDES.get()));
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        sides.collect(components);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        MachineSides.removeFrom(tag);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RecyclerBlockEntity recycler) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) {
            recycler.feedFromLockers(level);
        }
        recycler.crankUsed = false;
        boolean working = recycler.tickWork(level);
        if (!recycler.crankUsed && recycler.crank > 0 && recycler.motor() == null) {
            recycler.crank--; // a turn not ground with is lost: the crank stores nothing
            recycler.setChanged();
        }
        if (state.getValue(RecyclerBlock.ACTIVE) != working) {
            level.setBlock(pos, state.setValue(RecyclerBlock.ACTIVE, working), Block.UPDATE_ALL);
        }
    }

    private boolean tickWork(Level level) {
        // A full meter is pressed into its result for half a second, then waits for room in the
        // output. Nothing more is ground meanwhile.
        if (meter >= PARTS_PER_OUTPUT) {
            if (compacting < Tuning.RECYCLER_COMPACT_TICKS) {
                compacting++;
                setChanged();
                return true;
            }
            if (!emit()) {
                return false;
            }
            compacting = 0;
            return true;
        }

        if (recipeDirty) {
            recipeDirty = false;
            ItemStack input = items.getStackInSlot(INPUT_SLOT);
            RecipeHolder<RecyclingRecipe> next = RecyclingRecipe.find(level, input, false).orElse(null);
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
        blocked = blockedReason();
        if (blocked != BLOCKED_NONE) {
            return false;
        }
        if (!payForTick()) {
            return false;
        }

        progress++;
        worked();
        setChanged();
        if (progress >= ticksPerItem()) {
            progress = 0;
            items.extractItem(INPUT_SLOT, 1, false);
            pending = recipe.result().copy();
            meter += shareOf(recipe);
        }
        return true;
    }

    /**
     * Tops the input slot up from touching supply lockers set to input: more of what is in it, or, if it
     * is empty, the first thing in them that it can recycle.
     */
    private void feedFromLockers(Level level) {
        java.util.List<com.redplanet.block.SupplyLockerBlockEntity> lockers = com.redplanet.block.LockerLinks.lockers(
                level, worldPosition, com.redplanet.block.SupplyLockerBlock.Link.INPUT);
        if (lockers.isEmpty()) {
            return;
        }
        ItemStack input = items.getStackInSlot(INPUT_SLOT);
        int room = input.isEmpty() ? 64 : input.getMaxStackSize() - input.getCount();
        if (room <= 0) {
            return;
        }
        // When empty, the first thing it can grind into what the meter already holds (anything, if
        // the meter is empty).
        java.util.function.Predicate<ItemStack> wanted = input.isEmpty()
                ? this::accepts
                : stack -> ItemStack.isSameItemSameComponents(stack, input);
        // Take one kind at a time: find the first match, then only more of exactly that.
        ItemStack first = ItemStack.EMPTY;
        for (com.redplanet.block.SupplyLockerBlockEntity locker : lockers) {
            for (int i = 0; i < locker.getContainerSize() && first.isEmpty(); i++) {
                if (!locker.getItem(i).isEmpty() && wanted.test(locker.getItem(i))) {
                    first = locker.getItem(i).copy();
                }
            }
        }
        if (first.isEmpty()) {
            return;
        }
        ItemStack kind = first;
        for (ItemStack taken : com.redplanet.block.LockerLinks.take(lockers,
                stack -> ItemStack.isSameItemSameComponents(stack, kind), Math.min(room, kind.getMaxStackSize()))) {
            ItemStack left = items.insertItem(INPUT_SLOT, taken, false);
            if (!left.isEmpty()) {
                com.redplanet.block.LockerLinks.insert(lockers, left, false);
            }
        }
    }

    /**
     * Moves one result from a full meter into the output, or into a touching locker set to output when
     * the slot is full. Returns false if there is no room anywhere.
     */
    private boolean emit() {
        ItemStack out = items.getStackInSlot(OUTPUT_SLOT);
        boolean room = out.isEmpty() || (ItemStack.isSameItemSameComponents(out, pending)
                && out.getCount() + pending.getCount() <= out.getMaxStackSize());
        if (!room) {
            java.util.List<com.redplanet.block.SupplyLockerBlockEntity> lockers = level == null ? java.util.List.of()
                    : com.redplanet.block.LockerLinks.lockers(level, worldPosition,
                            com.redplanet.block.SupplyLockerBlock.Link.OUTPUT);
            if (lockers.isEmpty() || !com.redplanet.block.LockerLinks.insert(lockers, pending, true).isEmpty()) {
                return false;
            }
            com.redplanet.block.LockerLinks.insert(lockers, pending.copy(), false);
            meter -= PARTS_PER_OUTPUT;
            if (meter <= 0) {
                meter = 0;
                pending = ItemStack.EMPTY;
            }
            setChanged();
            return true;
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
        sides.save(tag);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("crank", crank);
        tag.putInt("progress", progress);
        tag.putInt("meter", meter);
        tag.putInt("compacting", compacting);
        if (!pending.isEmpty()) {
            tag.put("pending", pending.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        items.deserializeNBT(registries, tag.getCompound("items"));
        crank = tag.getInt("crank");
        progress = tag.getInt("progress");
        meter = tag.getInt("meter");
        compacting = tag.getInt("compacting");
        pending = ItemStack.parseOptional(registries, tag.getCompound("pending"));
        recipeDirty = true;
    }
}

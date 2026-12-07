package com.redplanet.machine.tier2;

import com.redplanet.Tuning;
import com.redplanet.block.LockerLinks;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.block.SupplyLockerBlock;
import com.redplanet.block.SupplyLockerBlockEntity;
import com.redplanet.machine.RedPlanetRecipes;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import com.redplanet.machine.recycler.RecyclingRecipe;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The reclamation mill: the recycler's big brother, for pressurized workshops.
 *
 * <ul>
 *   <li>Nine input slots, and three output slots.
 *   <li>It works in cycles of {@link Tuning#RECLAMATION_MILL_CYCLE_TICKS} ticks. At the end of each it
 *       grinds up to {@link #itemsPerCycle} items, taking one from each filled input slot in turn, so
 *       its rate is still one item per {@link Tuning#RECLAMATION_MILL_TICKS_PER_ITEM} ticks but the
 *       progress bar is slow enough to follow.
 *   <li>Each kind of result has its own buffer (raw iron, copper, and so on), so mixed rubble grinds
 *       together. A buffer that fills drops one result into the outputs, or into a touching locker
 *       set to output.
 *   <li>It gets {@link Tuning#RECLAMATION_MILL_YIELD_PERCENT}% of the recycler's metal out, and
 *       {@link Tuning#RECLAMATION_MILL_WATER_YIELD_PERCENT}% while it has water in its tank. Water is
 *       optional; the pressurized room is not ({@link Tier2Support}).
 * </ul>
 */
public class MillBlockEntity extends PoweredBlockEntity implements MenuProvider, MachineSides.Holder, Tier2Support.Holder {
    public static final int INPUTS = 9;
    public static final int OUTPUTS = 3;
    public static final int FIRST_OUTPUT = INPUTS;
    /** How many buffers the screen shows, fullest first. */
    public static final int SHOWN_BUFFERS = 4;

    /** Indices into {@link #data}, which the menu mirrors to the client (16-bit values). */
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_MAX_PROGRESS = 1;
    public static final int DATA_ENERGY = 2;
    public static final int DATA_CAPACITY = 3;
    public static final int DATA_COST = 4;
    public static final int DATA_BLOCKED = 5;
    public static final int DATA_COOLANT = 6;
    public static final int DATA_COOLANT_CAPACITY = 7;
    public static final int DATA_YIELD = 8;
    /** Then {@link #SHOWN_BUFFERS} item ids (-1 for none), then as many fills in thousandths. */
    public static final int DATA_BUFFER_ITEMS = 9;
    public static final int DATA_BUFFER_FILLS = DATA_BUFFER_ITEMS + SHOWN_BUFFERS;
    public static final int DATA_COUNT = DATA_BUFFER_FILLS + SHOWN_BUFFERS;

    /** Values of {@link #DATA_BLOCKED}. */
    public static final int BLOCKED_NONE = RecyclerBlockEntity.BLOCKED_NONE;
    public static final int BLOCKED_NO_AIR = RecyclerBlockEntity.BLOCKED_NO_AIR;
    public static final int BLOCKED_OUTPUT_FULL = 3;

    private final ItemStackHandler items = new ItemStackHandler(INPUTS + OUTPUTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= FIRST_OUTPUT || recipe(stack) != null;
        }
    };

    private final MachineEnergy energy = new MachineEnergy(Tuning.RECLAMATION_MILL_BUFFER,
            Tuning.RECLAMATION_MILL_MAX_INPUT, 0, this::setChanged);
    private final Tier2Support support = new Tier2Support(this::setChanged);
    private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER)
            .items(MachineSides.ALL).fluids(MachineSides.INPUT_ONLY);

    /** Hoppers and pipes: in to the inputs, out of the outputs. */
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
            return slot < FIRST_OUTPUT ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= FIRST_OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < FIRST_OUTPUT && items.isItemValid(slot, stack);
        }
    };

    /** Ticks into the current cycle. */
    private int progress;
    /** Parts ground toward each kind of result, out of {@link RecyclerBlockEntity#PARTS_PER_OUTPUT}. */
    private final Map<Item, Integer> buffers = new LinkedHashMap<>();
    /** Which input slot the next item is taken from, so every slot gets its turn. */
    private int nextSlot;
    private int need = Tier2Support.OK;
    private int blocked = BLOCKED_NONE;
    /** Fullest buffers first, refreshed when the menu reads them. */
    private List<Map.Entry<Item, Integer>> shown = List.of();

    // Client sync, as the assembler does it.
    private int sentCoolant = -1;
    private int sentBlocked = -1;
    private boolean sentAir;
    private int shownBlocked = BLOCKED_NONE;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index >= DATA_BUFFER_ITEMS && index < DATA_COUNT) {
                if (index == DATA_BUFFER_ITEMS) {
                    shown = shownBuffers();
                }
                int i = index < DATA_BUFFER_FILLS ? index - DATA_BUFFER_ITEMS : index - DATA_BUFFER_FILLS;
                if (i >= shown.size()) {
                    return index < DATA_BUFFER_FILLS ? -1 : 0;
                }
                Map.Entry<Item, Integer> entry = shown.get(i);
                return index < DATA_BUFFER_FILLS ? BuiltInRegistries.ITEM.getId(entry.getKey())
                        : (int) Math.min(30000, (long) entry.getValue() * 1000 / RecyclerBlockEntity.PARTS_PER_OUTPUT);
            }
            return switch (index) {
                case DATA_PROGRESS -> progress;
                case DATA_MAX_PROGRESS -> Tuning.RECLAMATION_MILL_CYCLE_TICKS;
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
                case DATA_COST -> Tuning.RECLAMATION_MILL_COST_PER_TICK;
                case DATA_BLOCKED -> blocked;
                case DATA_COOLANT -> support.coolant().getFluidAmount();
                case DATA_COOLANT_CAPACITY -> support.coolant().getCapacity();
                case DATA_YIELD -> yieldPercent();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public MillBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.RECLAMATION_MILL.get(), pos, state);
    }

    @Override
    public Tier2Support support() {
        return support;
    }

    @Override
    public MachineSides sides() {
        return sides;
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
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

    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return sides.connected(MachineSides.Resource.FLUIDS, side) ? sides.fluids(support.coolant(), side) : null;
    }

    /** Items it grinds in a cycle: the old one-per-{@code RECLAMATION_MILL_TICKS_PER_ITEM} rate. */
    public static int itemsPerCycle() {
        return Math.max(1, Tuning.RECLAMATION_MILL_CYCLE_TICKS / Tuning.RECLAMATION_MILL_TICKS_PER_ITEM);
    }

    /** The metal it gets out, as a percentage of the recycler's: more with water in the tank. */
    public int yieldPercent() {
        return support.coolant().isEmpty() ? Tuning.RECLAMATION_MILL_YIELD_PERCENT
                : Tuning.RECLAMATION_MILL_WATER_YIELD_PERCENT;
    }

    /** Why it is held up, as the look-at tooltips see it: the server's word, on the client. */
    public int shownBlocked() {
        return level != null && level.isClientSide ? shownBlocked : blocked;
    }

    private @Nullable RecyclingRecipe recipe(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return null;
        }
        return level.getRecipeManager().getRecipeFor(RedPlanetRecipes.RECYCLING.get(), new SingleRecipeInput(stack), level)
                .map(RecipeHolder::value).orElse(null);
    }

    private List<Map.Entry<Item, Integer>> shownBuffers() {
        List<Map.Entry<Item, Integer>> all = new ArrayList<>(buffers.entrySet());
        all.sort(Comparator.comparing((Map.Entry<Item, Integer> e) -> e.getValue()).reversed());
        return all.size() > SHOWN_BUFFERS ? all.subList(0, SHOWN_BUFFERS) : all;
    }

    // --- Work ---

    public static void tick(Level level, BlockPos pos, BlockState state, MillBlockEntity mill) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        mill.need = mill.support.check(server, pos, state);
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) {
            mill.feedFromLockers(level);
        }
        mill.emit();
        boolean working = mill.work();
        if (state.getValue(MillBlock.ACTIVE) != working) {
            level.setBlock(pos, state.setValue(MillBlock.ACTIVE, working), Block.UPDATE_ALL);
        }
        mill.sync(server);
    }

    private boolean hasInput() {
        for (int i = 0; i < INPUTS; i++) {
            if (!items.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** A tick of the cycle. Returns whether it worked. */
    private boolean work() {
        // Water is optional: without it the mill just gets less out (yieldPercent).
        blocked = need == Tier2Support.NO_AIR ? BLOCKED_NO_AIR : BLOCKED_NONE;
        if (blocked == BLOCKED_NONE && backedUp()) {
            blocked = BLOCKED_OUTPUT_FULL;
        }
        if (blocked != BLOCKED_NONE || !hasInput()) {
            if (progress != 0 && !hasInput()) {
                progress = 0;
                setChanged();
            }
            return false;
        }
        if (!energy.consume(Tuning.RECLAMATION_MILL_COST_PER_TICK)) {
            return false;
        }
        if (!support.coolant().isEmpty()) {
            support.worked();
        }
        progress++;
        if (progress >= Tuning.RECLAMATION_MILL_CYCLE_TICKS) {
            progress = 0;
            grind();
        }
        setChanged();
        return true;
    }

    /** The end of a cycle: one item from each filled input slot in turn, up to the cycle's count. */
    private void grind() {
        int left = itemsPerCycle();
        int empty = 0;
        while (left > 0 && empty < INPUTS) {
            int slot = nextSlot;
            nextSlot = (nextSlot + 1) % INPUTS;
            ItemStack stack = items.getStackInSlot(slot);
            RecyclingRecipe recipe = recipe(stack);
            if (recipe == null) {
                empty++;
                continue;
            }
            empty = 0;
            items.extractItem(slot, 1, false);
            int share = (int) Math.min(RecyclerBlockEntity.PARTS_PER_OUTPUT,
                    (long) RecyclerBlockEntity.share(recipe) * yieldPercent() / 100);
            buffers.merge(recipe.result().getItem(), share, Integer::sum);
            left--;
        }
    }

    /** A buffer holds more than {@link Tuning#RECLAMATION_MILL_BACKLOG} results it has nowhere to put. */
    private boolean backedUp() {
        for (int parts : buffers.values()) {
            if (parts >= RecyclerBlockEntity.PARTS_PER_OUTPUT * Tuning.RECLAMATION_MILL_BACKLOG) {
                return true;
            }
        }
        return false;
    }

    /** Drops a result from each full buffer into the outputs, or a touching output locker. */
    private void emit() {
        if (buffers.isEmpty() || level == null) {
            return;
        }
        List<SupplyLockerBlockEntity> lockers = null;
        var it = buffers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Item, Integer> entry = it.next();
            if (entry.getValue() < RecyclerBlockEntity.PARTS_PER_OUTPUT) {
                continue;
            }
            ItemStack result = new ItemStack(entry.getKey());
            ItemStack left = result;
            for (int i = FIRST_OUTPUT; i < FIRST_OUTPUT + OUTPUTS && !left.isEmpty(); i++) {
                left = items.insertItem(i, left, false);
            }
            if (!left.isEmpty()) {
                if (lockers == null) {
                    lockers = LockerLinks.lockers(level, worldPosition, SupplyLockerBlock.Link.OUTPUT);
                }
                if (lockers.isEmpty() || !LockerLinks.insert(lockers, left, true).isEmpty()) {
                    continue;
                }
                LockerLinks.insert(lockers, left, false);
            }
            int rest = entry.getValue() - RecyclerBlockEntity.PARTS_PER_OUTPUT;
            if (rest <= 0) {
                it.remove();
            } else {
                entry.setValue(rest);
            }
            setChanged();
        }
    }

    /** Tops the input slots up from touching lockers set to input, with anything it can grind. */
    private void feedFromLockers(Level level) {
        List<SupplyLockerBlockEntity> lockers = LockerLinks.lockers(level, worldPosition, SupplyLockerBlock.Link.INPUT);
        if (lockers.isEmpty()) {
            return;
        }
        for (int slot = 0; slot < INPUTS; slot++) {
            ItemStack in = items.getStackInSlot(slot);
            int room = in.isEmpty() ? 64 : in.getMaxStackSize() - in.getCount();
            if (room <= 0) {
                continue;
            }
            java.util.function.Predicate<ItemStack> wanted = in.isEmpty()
                    ? stack -> recipe(stack) != null
                    : stack -> ItemStack.isSameItemSameComponents(stack, in);
            ItemStack first = ItemStack.EMPTY;
            for (SupplyLockerBlockEntity locker : lockers) {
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
            for (ItemStack taken : LockerLinks.take(lockers, stack -> ItemStack.isSameItemSameComponents(stack, kind),
                    Math.min(room, kind.getMaxStackSize()))) {
                ItemStack left = items.insertItem(slot, taken, false);
                if (!left.isEmpty()) {
                    LockerLinks.insert(lockers, left, false);
                }
            }
        }
    }

    private void sync(ServerLevel server) {
        if (server.getGameTime() % 10 != 0) {
            return;
        }
        int coolant = support.coolant().getFluidAmount();
        if (coolant != sentCoolant || blocked != sentBlocked || support.pressurized() != sentAir) {
            sentCoolant = coolant;
            sentBlocked = blocked;
            sentAir = support.pressurized();
            BlockState state = getBlockState();
            server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Everything in the machine, for spilling when it is broken. Partly ground buffers are lost. */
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
        return Component.translatable("container.redplanet.reclamation_mill");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MillMenu(id, inventory, this);
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        support.save(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.putInt("next_slot", nextSlot);
        ListTag list = new ListTag();
        buffers.forEach((item, parts) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("item", BuiltInRegistries.ITEM.getKey(item).toString());
            entry.putInt("parts", parts);
            list.add(entry);
        });
        tag.put("buffers", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        support.load(tag, registries);
        if (tag.contains("items")) {
            CompoundTag saved = tag.getCompound("items");
            // Mills from before the rework had 2 slots: their input and output land in slots 0 and 1.
            saved.putInt("Size", INPUTS + OUTPUTS);
            items.deserializeNBT(registries, saved);
        }
        energy.setStored(tag.getInt("energy"));
        progress = tag.getInt("progress");
        nextSlot = Math.floorMod(tag.getInt("next_slot"), INPUTS);
        buffers.clear();
        for (Tag t : tag.getList("buffers", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            ResourceLocation id = ResourceLocation.tryParse(entry.getString("item"));
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                buffers.put(BuiltInRegistries.ITEM.get(id), entry.getInt("parts"));
            }
        }
        if (tag.contains("blocked")) {
            shownBlocked = tag.getInt("blocked");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = sides.updateTag();
        support.save(tag, registries);
        tag.putInt("blocked", blocked);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}

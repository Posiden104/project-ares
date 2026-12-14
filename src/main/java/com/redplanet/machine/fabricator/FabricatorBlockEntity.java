package com.redplanet.machine.fabricator;

import net.minecraft.core.Direction;
import com.redplanet.power.MachineSides;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.RedPlanetRecipes;
import com.redplanet.machine.fabricator.FabricatorPlanner.QueueEntry;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;
import com.redplanet.block.LockerLinks;
import com.redplanet.block.SupplyLockerBlock;
import com.redplanet.block.SupplyLockerBlockEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The fabricator: a 2x3 store of materials, a few output slots, power, and a queue of crafts the
 * player picked from the list of what the materials can make.
 *
 * <p>Nothing is made unless it was queued, so what comes out is never a surprise. Queueing a craft
 * takes its materials out of the inputs at once, so what is left in the slots is exactly what is still
 * free to use. Cancelling gives them back: into the inputs, then the cancelling player's inventory,
 * then onto the ground at their feet.
 *
 * <p>Smelting recipes bank experience as they finish, like a furnace, and pay it out to the next player
 * who takes something from the outputs.
 *
 * <p>Work only advances on ticks it can pay for. Out of power, a craft pauses where it is rather than
 * failing or resetting.
 *
 * <p>What sits in its output slots counts as material too, after the inputs: a part it made can go
 * straight into the next craft without being moved.
 *
 * <p>Supply lockers touching it and set to input ({@link LockerLinks}) count as more input: what is in
 * them shows in the list and pays for crafts, after the input and output slots. A finished craft that
 * will not fit in the outputs goes into a touching locker set to output. A locker counts only through a
 * face whose item setting (wrench) takes items in, for an input locker, or gives them out, for an
 * output one; on a two-block machine, either block's faces.
 */
public class FabricatorBlockEntity extends PoweredBlockEntity implements MenuProvider, MachineSides.Holder {
    /** The fabricator's slots. A bigger machine has its own ({@link #layout}). */
    public static final int INPUT_SLOTS = 6;
    public static final int OUTPUT_SLOTS = 3;

    /** Distinct lines in the queue, and the most one line can hold. */
    public static final int MAX_QUEUE = 8;
    public static final int MAX_PER_ENTRY = 64;

    /** Indices into {@link #data}, which the menu mirrors to the client. */
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_MAX_PROGRESS = 1;
    public static final int DATA_ENERGY = 2;
    public static final int DATA_CAPACITY = 3;
    public static final int DATA_STATUS = 4;
    /** Progress a working tick makes, and the FE it costs: the screen's time and power figures. */
    public static final int DATA_SPEED = 5;
    public static final int DATA_COST = 6;
    public static final int DATA_TIER = 7;
    /** How many crafts it is working on at once (the assembler does two), and its coolant tank. */
    public static final int DATA_BATCH = 8;
    public static final int DATA_COOLANT = 9;
    public static final int DATA_COOLANT_CAPACITY = 10;
    public static final int DATA_COUNT = 11;

    /** Values of {@link #DATA_STATUS}: what the head of the queue is doing. */
    public static final int STATUS_IDLE = 0;
    public static final int STATUS_WORKING = 1;
    /** No longer set: queued crafts are paid for up front, so their materials cannot go missing. */
    public static final int STATUS_MISSING = 2;
    public static final int STATUS_OUTPUT_FULL = 3;
    public static final int STATUS_NO_POWER = 4;
    /** Tier 2 only: the room around it does not hold enough air. */
    public static final int STATUS_NO_AIR = 5;
    /** Tier 2 only: its coolant tank is dry. */
    public static final int STATUS_NO_COOLANT = 6;

    private final FabricatorLayout layout;
    private final int inputSlots;
    private final int firstOutput;
    private final int totalSlots;
    private final ItemStackHandler items;

    /** The inputs changed since automatic recipes were last looked for. */
    private boolean inputsChanged = true;

    private final MachineEnergy energy;

    /** What automation sees: insert into the inputs, take from the outputs, nothing else. */
    private final IItemHandler automation;

    private final List<QueueEntry> queue = new ArrayList<>();
    /**
     * Server side: what each queued craft was paid with, line by line and craft by craft, head first.
     * Kept apart from {@link #queue} because the client never needs it.
     */
    private final List<List<List<ItemStack>>> paid = new ArrayList<>();
    /** Lines loaded from a save made before queueing took materials; paid for on the first tick. */
    private boolean legacyUnpaid;
    /** Experience banked by finished smelting crafts, paid out when a player takes from the outputs. */
    private float storedExperience;
    private int progress;
    private int maxProgress;
    private int status = STATUS_IDLE;
    /** Crafts being made at once on the head line. */
    private int batch = 1;
    /**
     * What the input lockers hold, totalled. On the server, as of the last check; on the client, as the
     * last block update carried it, for the recipe list.
     */
    private List<ItemStack> linked = List.of();
    private int linkedLockers;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> progress;
                case DATA_MAX_PROGRESS -> maxProgress;
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
                case DATA_STATUS -> status;
                case DATA_SPEED -> speed();
                case DATA_COST -> costPerTick() * Math.max(1, batch);
                case DATA_TIER -> tier();
                case DATA_BATCH -> batch;
                case DATA_COOLANT -> coolantAmount();
                case DATA_COOLANT_CAPACITY -> coolantCapacity();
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
        this(RedPlanetBlockEntities.FABRICATOR.get(), pos, state, Tuning.FABRICATOR_BUFFER, Tuning.FABRICATOR_MAX_INPUT,
                FabricatorLayout.TIER1);
    }

    /** For a bigger machine built on this one (the precision assembler). */
    protected FabricatorBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos,
            BlockState state, int buffer, int maxInput, FabricatorLayout layout) {
        super(type, pos, state);
        this.energy = new MachineEnergy(buffer, maxInput, 0, this::setChanged);
        this.layout = layout;
        this.inputSlots = layout.inputSlots();
        this.firstOutput = inputSlots;
        this.totalSlots = layout.totalSlots();
        this.items = new ItemStackHandler(totalSlots) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                if (slot < inputSlots) {
                    inputsChanged = true;
                }
            }
        };
        this.automation = new FabricatorItemAccess(items, firstOutput);
    }

    /** Its slots and where its screen puts them. */
    public FabricatorLayout layout() {
        return layout;
    }

    // --- What a bigger machine changes ---

    /** Progress made on each tick it works. */
    public int speed() {
        return 1;
    }

    /**
     * The highest recipe tier it can make ({@link FabricatingRecipe#tier()}): 1 here, 2 on the precision
     * assembler.
     */
    public int tier() {
        return 1;
    }

    /** Crafts of the same line it can work on at once, each costing {@link #costPerTick} a tick. */
    public int parallel() {
        return 1;
    }

    /** Its coolant, for the screen's gauge: none on the fabricator. */
    protected int coolantAmount() {
        return 0;
    }

    protected int coolantCapacity() {
        return 0;
    }

    /** FE taken on each tick it works. */
    public int costPerTick() {
        return Tuning.FABRICATOR_COST_PER_TICK;
    }

    /** A reason it cannot work right now ({@code STATUS_*}), or {@link #STATUS_IDLE} when nothing stops it. */
    protected int blockedStatus() {
        return STATUS_IDLE;
    }

    /** Called on each tick it works, after it has been paid for. */
    protected void worked() {
    }

    /** What it is doing, as the screen and look-at tooltips show it. */
    public int status() {
        return status;
    }

    /** Which faces take power in; a wrench can disconnect any of them. */
    private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER).items(MachineSides.ALL);

    @Override
    public MachineSides sides() {
        return sides;
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler automation() {
        return automation;
    }

    /** The power store on a face, or nothing on a disconnected one. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public ContainerData data() {
        return data;
    }

    /** The queue, head first. On the client this is the copy the last block update carried. */
    public List<QueueEntry> queue() {
        return Collections.unmodifiableList(queue);
    }

    /** What the touching input lockers hold, totalled. Not to be modified. */
    public List<ItemStack> linkedStock() {
        return linked;
    }

    /** The blocks it is made of, for finding the lockers touching it: just itself here. */
    protected List<BlockPos> parts() {
        return List.of(worldPosition);
    }

    /** The touching lockers set to input, through faces that take items in. */
    public List<SupplyLockerBlockEntity> inputLockers() {
        return level == null ? List.of() : LockerLinks.lockers(level, parts(), SupplyLockerBlock.Link.INPUT,
                side -> sides.get(MachineSides.Resource.ITEMS, side).takesIn());
    }

    private List<SupplyLockerBlockEntity> outputLockers() {
        return level == null ? List.of() : LockerLinks.lockers(level, parts(), SupplyLockerBlock.Link.OUTPUT,
                side -> sides.get(MachineSides.Resource.ITEMS, side).givesOut());
    }

    /** Re-reads the input lockers, and tells clients if what they hold changed. */
    private void refreshLinked() {
        List<SupplyLockerBlockEntity> lockers = inputLockers();
        List<ItemStack> now = LockerLinks.stock(lockers);
        if (!sameStock(now, linked) || lockers.size() != linkedLockers) {
            linked = now;
            linkedLockers = lockers.size();
            queueChanged();
        }
    }

    /** How many input lockers touch it, as of the last check (or the last update, on the client). */
    public int linkedLockers() {
        return linkedLockers;
    }

    private static boolean sameStock(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!ItemStack.matches(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** The input slots' live stacks. Callers must not modify them; the planner works on copies. */
    public List<ItemStack> inputs() {
        List<ItemStack> stacks = new ArrayList<>(inputSlots);
        for (int i = 0; i < inputSlots; i++) {
            stacks.add(items.getStackInSlot(i));
        }
        return stacks;
    }

    /** Everything its own slots can pay with: the inputs, then the outputs. Live stacks, not to be modified. */
    private List<ItemStack> materials() {
        List<ItemStack> stacks = new ArrayList<>(totalSlots);
        for (int i = 0; i < totalSlots; i++) {
            stacks.add(items.getStackInSlot(i));
        }
        return stacks;
    }

    private @Nullable FabricatingRecipe lookup(ResourceLocation id) {
        return level == null ? null : FabricatorPlanner.lookup(level.getRecipeManager(), id);
    }

    // --- Queue (server side, from the menu's packets) ---

    /**
     * Queues every {@code automatic} recipe (ore smelting) the inputs can pay for, as many as they
     * cover. Runs when the inputs change, so raw ore put in by hand or by a hopper is smelted without
     * anyone choosing it; materials for everything else stay where they are until a player queues.
     */
    private void queueAutomatic(Level level) {
        for (var holder : level.getRecipeManager().getAllRecipesFor(RedPlanetRecipes.FABRICATING.get())) {
            if (holder.value().automatic() && holder.value().tier() <= tier()
                    && FabricatorPlanner.maxCrafts(inputs(), holder.value(), MAX_PER_ENTRY) > 0) {
                enqueue(holder.id(), 0);
            }
        }
    }

    /**
     * Queues up to {@code amount} crafts of a recipe, or as many as the materials allow if
     * {@code amount} is 0 or less, taking each craft's materials out of the inputs as it is queued.
     */
    public void enqueue(ResourceLocation id, int amount) {
        FabricatingRecipe recipe = lookup(id);
        if (recipe == null || recipe.tier() > tier()) {
            return;
        }
        List<ItemStack> pool = new ArrayList<>(materials());
        pool.addAll(LockerLinks.stock(inputLockers()));
        int possible = FabricatorPlanner.maxCrafts(pool, recipe, MAX_PER_ENTRY);
        int n = amount <= 0 ? possible : Math.min(amount, possible);
        if (n <= 0) {
            return;
        }
        // Onto the end of the last line if it is the same recipe, else a new line.
        int line;
        if (!queue.isEmpty() && queue.get(queue.size() - 1).recipe().equals(id)) {
            line = queue.size() - 1;
        } else if (queue.size() < MAX_QUEUE) {
            queue.add(new QueueEntry(id, 0));
            paid.add(new ArrayList<>());
            line = queue.size() - 1;
        } else {
            return;
        }
        int wanted = Math.min(n, MAX_PER_ENTRY - queue.get(line).count());
        int added = 0;
        while (added < wanted) {
            List<ItemStack> payment = takeIngredients(recipe);
            if (payment == null) {
                break;
            }
            paid.get(line).add(payment);
            added++;
        }
        if (queue.get(line).count() + added == 0) {
            queue.remove(line);
            paid.remove(line);
            return;
        }
        queue.set(line, new QueueEntry(id, queue.get(line).count() + added));
        queueChanged();
    }

    /**
     * Takes {@code amount} crafts off a queue line, or the whole line if {@code amount} is 0 or less,
     * and gives back what they were paid with (see {@link #refund}). Crafts come off the end of the
     * line, so the one in progress is the last to go.
     */
    public void cancel(int index, int amount, @Nullable Player player) {
        if (index < 0 || index >= queue.size()) {
            return;
        }
        QueueEntry entry = queue.get(index);
        int removed = amount <= 0 ? entry.count() : Math.min(amount, entry.count());
        List<List<ItemStack>> payments = paid.get(index);
        for (int i = 0; i < removed && !payments.isEmpty(); i++) {
            for (ItemStack stack : payments.remove(payments.size() - 1)) {
                refund(stack, player);
            }
        }
        int left = entry.count() - removed;
        if (left > 0) {
            queue.set(index, new QueueEntry(entry.recipe(), left));
        } else {
            queue.remove(index);
            paid.remove(index);
            if (index == 0) {
                // The craft in progress was cancelled: its work is lost, its materials come back.
                progress = 0;
            }
        }
        // What was just refunded must not be queued straight back by the automatic recipes: a
        // cancelled smelt stays cancelled until the inputs change again.
        inputsChanged = false;
        queueChanged();
    }

    /**
     * Gives a cancelled craft's materials back: into the input slots first, then the player's
     * inventory, and whatever still does not fit onto the ground at their feet (or the machine's, with
     * no player).
     */
    private void refund(ItemStack stack, @Nullable Player player) {
        ItemStack left = stack.copy();
        // Stack onto matching inputs first, then fill empty slots.
        for (int slot = 0; slot < inputSlots && !left.isEmpty(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                left = items.insertItem(slot, left, false);
            }
        }
        for (int slot = 0; slot < inputSlots && !left.isEmpty(); slot++) {
            left = items.insertItem(slot, left, false);
        }
        if (left.isEmpty()) {
            return;
        }
        if (player != null) {
            if (!player.getInventory().add(left)) {
                player.drop(left, false);
            }
        } else if (level != null) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
                    worldPosition.getZ() + 0.5, left);
        }
    }

    private void queueChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- Crafting ---

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FabricatorBlockEntity fabricator) {
        if (fabricator.legacyUnpaid) {
            fabricator.payLegacyQueue();
        }
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) {
            fabricator.refreshLinked();
        }
        if (fabricator.inputsChanged && level.getGameTime() % 10 == 0) {
            fabricator.inputsChanged = false;
            fabricator.queueAutomatic(level);
        }
        boolean working = fabricator.tickCraft();
        if (state.getValue(FabricatorBlock.ACTIVE) != working) {
            level.setBlock(pos, state.setValue(FabricatorBlock.ACTIVE, working), Block.UPDATE_ALL);
        }
    }

    /** One tick of work on the head of the queue. Returns whether the machine did work this tick. */
    private boolean tickCraft() {
        if (queue.isEmpty()) {
            progress = 0;
            maxProgress = 0;
            batch = 1;
            status = STATUS_IDLE;
            return false;
        }
        QueueEntry head = queue.get(0);
        FabricatingRecipe recipe = lookup(head.recipe());
        if (recipe == null) {
            // The recipe is gone (a datapack reload removed it): drop the line, materials returned.
            cancel(0, 0, null);
            return false;
        }
        maxProgress = recipe.time();

        // Several crafts of the head line at once, if the machine can and the outputs take them all.
        int want = Math.max(1, Math.min(parallel(), head.count()));
        while (want > 1 && !outputHasRoom(recipe.result().copyWithCount(recipe.result().getCount() * want))) {
            want--;
        }
        if (!outputHasRoom(recipe.result())) {
            status = STATUS_OUTPUT_FULL;
            return false;
        }
        batch = want;
        int blocked = blockedStatus();
        if (blocked != STATUS_IDLE) {
            status = blocked;
            return false;
        }
        if (!energy.consume(costPerTick() * batch)) {
            // Out of power: hold progress where it is.
            status = STATUS_NO_POWER;
            return false;
        }

        status = STATUS_WORKING;
        progress = Math.min(progress + speed(), maxProgress);
        worked();
        setChanged();
        if (progress >= maxProgress) {
            progress = 0;
            List<List<ItemStack>> payments = paid.get(0);
            for (int i = 0; i < batch; i++) {
                insertOutput(recipe.result().copy(), false);
                storedExperience += recipe.experience();
                if (!payments.isEmpty()) {
                    payments.remove(0); // spent
                }
            }
            if (head.count() > batch) {
                queue.set(0, new QueueEntry(head.recipe(), head.count() - batch));
            } else {
                queue.remove(0);
                paid.remove(0);
            }
            queueChanged();
        }
        return true;
    }

    /**
     * Takes one craft's ingredients out of the input slots, then the output slots, then the input
     * lockers, counting across slots, and returns what was taken; or takes nothing and returns null if
     * they cannot pay for it.
     */
    private @Nullable List<ItemStack> takeIngredients(FabricatingRecipe recipe) {
        List<SupplyLockerBlockEntity> lockers = inputLockers();
        List<ItemStack> pool = new ArrayList<>(materials());
        pool.addAll(LockerLinks.stock(lockers));
        if (FabricatorPlanner.take(pool, recipe) == null) {
            return null;
        }
        List<ItemStack> taken = new ArrayList<>();
        for (SizedIngredient wanted : recipe.ingredients()) {
            int need = wanted.count();
            for (int slot = 0; slot < totalSlots && need > 0; slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (!stack.isEmpty() && wanted.ingredient().test(stack)) {
                    ItemStack out = items.extractItem(slot, need, false);
                    need -= out.getCount();
                    taken.add(out);
                }
            }
            if (need > 0) {
                // The rest from the input lockers.
                for (ItemStack out : LockerLinks.take(lockers, wanted.ingredient(), need)) {
                    need -= out.getCount();
                    taken.add(out);
                }
            }
        }
        if (!lockers.isEmpty()) {
            refreshLinked();
        }
        return taken;
    }

    /**
     * A queue saved before queueing took materials: pay for each line now from the inputs, as far as
     * they go. Crafts the inputs cannot cover are dropped from the queue.
     */
    private void payLegacyQueue() {
        legacyUnpaid = false;
        for (int line = 0; line < queue.size(); line++) {
            QueueEntry entry = queue.get(line);
            FabricatingRecipe recipe = lookup(entry.recipe());
            List<List<ItemStack>> payments = paid.get(line);
            while (recipe != null && payments.size() < entry.count()) {
                List<ItemStack> payment = takeIngredients(recipe);
                if (payment == null) {
                    break;
                }
                payments.add(payment);
            }
            if (payments.isEmpty()) {
                queue.remove(line);
                paid.remove(line);
                if (line == 0) {
                    progress = 0;
                }
                line--;
            } else {
                queue.set(line, new QueueEntry(entry.recipe(), payments.size()));
            }
        }
        queueChanged();
    }

    // --- Experience ---

    /** Pays the banked experience out to a player taking from the outputs, as a furnace does. */
    public void awardExperience(Player player) {
        if (storedExperience > 0.0F && level instanceof ServerLevel server) {
            releaseExperience(server, player.position());
        }
    }

    private void releaseExperience(ServerLevel server, Vec3 at) {
        int whole = Mth.floor(storedExperience);
        float fraction = Mth.frac(storedExperience);
        if (fraction > 0.0F && server.getRandom().nextFloat() < fraction) {
            whole++;
        }
        storedExperience = 0.0F;
        setChanged();
        if (whole > 0) {
            ExperienceOrb.award(server, at, whole);
        }
    }

    /** Puts a result into the output slots, stacking first. Returns what did not fit. */
    private ItemStack insertOutput(ItemStack result, boolean simulate) {
        ItemStack left = result;
        for (int slot = firstOutput; slot < totalSlots && !left.isEmpty(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                left = items.insertItem(slot, left, simulate);
            }
        }
        for (int slot = firstOutput; slot < totalSlots && !left.isEmpty(); slot++) {
            left = items.insertItem(slot, left, simulate);
        }
        if (!left.isEmpty()) {
            // Overflow into the output lockers.
            left = LockerLinks.insert(outputLockers(), left, simulate);
        }
        return left;
    }

    private boolean outputHasRoom(ItemStack result) {
        return insertOutput(result.copy(), true).isEmpty();
    }

    /**
     * Everything in the machine, for spilling when it is broken: the slots, and the materials still
     * tied up in the queue. Any banked experience is let out where it stands.
     */
    public List<ItemStack> contents() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < items.getSlots(); i++) {
            all.add(items.getStackInSlot(i));
        }
        for (List<List<ItemStack>> line : paid) {
            for (List<ItemStack> payment : line) {
                all.addAll(payment);
            }
        }
        if (storedExperience > 0.0F && level instanceof ServerLevel server) {
            releaseExperience(server, Vec3.atCenterOf(worldPosition));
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

    // --- Saving and client sync ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.putFloat("experience", storedExperience);
        tag.put("queue", saveQueue(registries, true));
    }

    /**
     * Each key is read only if present, because the client's block update carries just the queue and
     * goes through this same method.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        if (tag.contains("items")) {
            loadItems(tag.getCompound("items"), registries);
            // Raw ore already sitting in the inputs (an older save) is queued on the first check.
            inputsChanged = true;
        }
        if (tag.contains("energy")) {
            energy.setStored(tag.getInt("energy"));
        }
        if (tag.contains("progress")) {
            progress = tag.getInt("progress");
        }
        if (tag.contains("experience")) {
            storedExperience = tag.getFloat("experience");
        }
        if (tag.contains("queue")) {
            loadQueue(tag.getList("queue", Tag.TAG_COMPOUND), registries);
        }
        if (tag.contains("linked")) {
            List<ItemStack> stock = new ArrayList<>();
            for (Tag entry : tag.getList("linked", Tag.TAG_COMPOUND)) {
                CompoundTag compound = (CompoundTag) entry;
                ItemStack.parse(registries, compound.getCompound("item")).ifPresent(stack -> {
                    stack.setCount(compound.getInt("count"));
                    stock.add(stack);
                });
            }
            linked = stock;
            linkedLockers = tag.getInt("lockers");
        }
    }

    /**
     * Reads the inventory, moving a fabricator saved before the 2x3 rework (four inputs, then one
     * output) into the new layout instead of letting the handler shrink to the old size.
     */
    private void loadItems(CompoundTag itemsTag, HolderLookup.Provider registries) {
        int saved = itemsTag.contains("Size", Tag.TAG_INT) ? itemsTag.getInt("Size") : totalSlots;
        if (saved == totalSlots) {
            items.deserializeNBT(registries, itemsTag);
            return;
        }
        ItemStackHandler old = new ItemStackHandler(saved);
        old.deserializeNBT(registries, itemsTag);
        for (int i = 0; i < totalSlots; i++) {
            items.setStackInSlot(i, ItemStack.EMPTY);
        }
        // The 2x3 fabricator layout (an assembler saved before it grew), or the older four inputs and
        // one output.
        int oldInputs = saved == INPUT_SLOTS + OUTPUT_SLOTS ? INPUT_SLOTS : Math.max(0, saved - 1);
        for (int i = 0; i < Math.min(oldInputs, inputSlots); i++) {
            items.setStackInSlot(i, old.getStackInSlot(i));
        }
        for (int i = oldInputs; i < saved && firstOutput + i - oldInputs < totalSlots; i++) {
            items.setStackInSlot(firstOutput + i - oldInputs, old.getStackInSlot(i));
        }
    }

    /** The queue as NBT. With {@code withPayments}, each line also carries what its crafts were paid with. */
    private ListTag saveQueue(HolderLookup.Provider registries, boolean withPayments) {
        ListTag list = new ListTag();
        for (int i = 0; i < queue.size(); i++) {
            QueueEntry entry = queue.get(i);
            CompoundTag line = new CompoundTag();
            line.putString("recipe", entry.recipe().toString());
            line.putInt("count", entry.count());
            if (withPayments && i < paid.size()) {
                ListTag crafts = new ListTag();
                for (List<ItemStack> payment : paid.get(i)) {
                    ListTag stacks = new ListTag();
                    for (ItemStack stack : payment) {
                        if (!stack.isEmpty()) {
                            stacks.add(stack.save(registries));
                        }
                    }
                    crafts.add(stacks);
                }
                line.put("paid", crafts);
            }
            list.add(line);
        }
        return list;
    }

    private void loadQueue(ListTag list, HolderLookup.Provider registries) {
        queue.clear();
        paid.clear();
        for (int i = 0; i < list.size() && queue.size() < MAX_QUEUE; i++) {
            CompoundTag line = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(line.getString("recipe"));
            int count = Math.min(line.getInt("count"), MAX_PER_ENTRY);
            if (id == null || count <= 0) {
                continue;
            }
            queue.add(new QueueEntry(id, count));
            List<List<ItemStack>> payments = new ArrayList<>();
            if (line.contains("paid", Tag.TAG_LIST)) {
                ListTag crafts = line.getList("paid", Tag.TAG_LIST);
                for (int c = 0; c < crafts.size(); c++) {
                    ListTag stacks = (ListTag) crafts.get(c);
                    List<ItemStack> payment = new ArrayList<>();
                    for (int k = 0; k < stacks.size(); k++) {
                        ItemStack stack = ItemStack.parseOptional(registries, stacks.getCompound(k));
                        if (!stack.isEmpty()) {
                            payment.add(stack);
                        }
                    }
                    payments.add(payment);
                }
            } else if (level == null || !level.isClientSide) {
                // Saved before queueing paid up front: settle it on the first tick.
                legacyUnpaid = true;
            }
            paid.add(payments);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("queue", saveQueue(registries, false));
        ListTag stock = new ListTag();
        for (ItemStack stack : linked) {
            // Counts can exceed a stack's limit here (they are totals), so each is saved as a single
            // item plus its count.
            CompoundTag entry = new CompoundTag();
            entry.put("item", stack.copyWithCount(1).save(registries));
            entry.putInt("count", stack.getCount());
            stock.add(entry);
        }
        tag.put("linked", stock);
        tag.putInt("lockers", linkedLockers);
        sides.save(tag);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

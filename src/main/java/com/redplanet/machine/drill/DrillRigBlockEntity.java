package com.redplanet.machine.drill;

import com.redplanet.RedPlanetTags;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The drill rig: bores a 3x3 shaft straight down under itself, one block at a time, down to the
 * bottom of the world.
 *
 * <p>It works a layer at a time, middle first, then the ring around it. Each block takes time by its
 * hardness ({@link Tuning#DRILL_TICKS_PER_HARDNESS}) and {@link Tuning#DRILL_COST_PER_TICK} FE a tick of
 * work. It passes over air, liquids, anything unbreakable and anything with a block entity (someone's
 * machine, a chest), and stops at the world's floor.
 *
 * <p>What it digs comes out as a titanium pickaxe would break it, into nine output slots. By default it
 * keeps only ore ({@code c:ores}, and the blocks in {@code redplanet:drill_keeps}: ice, copper-stained
 * rock, slag) and throws the rest of the rock away; the screen switches it to keep everything. Full, it
 * stops until it is emptied. Each half second it pushes its output into any inventory beside it or on
 * top, and pipes and hoppers can pull from it.
 *
 * <p>It needs no coolant, but water in its tank (by pipe or bucket) makes it dig
 * {@link Tuning#DRILL_COOLED_SPEED} times as fast for the same power a tick, boiling off 1 mB every
 * {@link Tuning#DRILL_COOLANT_TICKS_PER_MB} ticks of work.
 */
public class DrillRigBlockEntity extends PoweredBlockEntity implements MenuProvider {
    public static final int OUTPUT_SLOTS = 9;

    public static final int STATUS_WORKING = 0;
    public static final int STATUS_NO_POWER = 1;
    public static final int STATUS_FULL = 2;
    public static final int STATUS_DONE = 3;

    public static final int DATA_ENERGY = 0;
    public static final int DATA_CAPACITY = 1;
    public static final int DATA_STATUS = 2;
    public static final int DATA_DEPTH = 3;
    public static final int DATA_KEEP_ALL = 4;
    public static final int DATA_MINED = 5;
    public static final int DATA_COOLANT = 6;
    public static final int DATA_COOLANT_CAPACITY = 7;
    public static final int DATA_COUNT = 8;

    /** The shaft's cells around the rig, in the order it digs them: the middle, then the ring. */
    private static final int[][] CELLS = {{0, 0}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    private final MachineEnergy energy = new MachineEnergy(Tuning.DRILL_BUFFER, Tuning.DRILL_MAX_INPUT, 0, this::setChanged);

    /** Optional water: it digs faster while there is some. Never boils (the tank is heated). */
    private final net.neoforged.neoforge.fluids.capability.templates.FluidTank coolant =
            new net.neoforged.neoforge.fluids.capability.templates.FluidTank(Tuning.DRILL_COOLANT_TANK,
                    stack -> stack.is(net.minecraft.world.level.material.Fluids.WATER)) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    /** Working ticks since coolant was last taken. */
    private int heat;
    /** Whether it had coolant on its last tick: for the look-at tooltips. */
    private boolean cooled;

    private final ItemStackHandler output = new ItemStackHandler(OUTPUT_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    /** What pipes and hoppers see: take out only. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return OUTPUT_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return output.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return output.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return output.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };

    /** How many blocks below the rig the layer being dug is: 1 is the layer under it. */
    private int layer = 1;
    /** Which of {@link #CELLS} in that layer is next. */
    private int cell;
    /** Ticks of work on the block being dug. */
    private int progress;
    private int status = STATUS_WORKING;
    private boolean keepAll;
    /** Blocks dug so far. */
    private int mined;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
                case DATA_STATUS -> status;
                case DATA_DEPTH -> worldPosition.getY() - layer;
                case DATA_KEEP_ALL -> keepAll ? 1 : 0;
                case DATA_MINED -> mined;
                case DATA_COOLANT -> coolant.getFluidAmount();
                case DATA_COOLANT_CAPACITY -> coolant.getCapacity();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public DrillRigBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.DRILL_RIG.get(), pos, state);
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public IEnergyStorage energy(@Nullable Direction side) {
        return energy;
    }

    /** Its coolant tank, for pipes and buckets. */
    public net.neoforged.neoforge.fluids.capability.templates.FluidTank coolant() {
        return coolant;
    }

    /** Whether it had coolant on its last tick. On the client, as last synced. */
    public boolean cooled() {
        return cooled;
    }

    public ItemStackHandler output() {
        return output;
    }

    public IItemHandler automation() {
        return automation;
    }

    public ContainerData data() {
        return data;
    }

    /** The y of the layer being dug, for the renderer's drill string. On the client, as last synced. */
    public int drillY() {
        return worldPosition.getY() - layer;
    }

    void toggleKeepAll() {
        keepAll = !keepAll;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DrillRigBlockEntity drill) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (server.getGameTime() % 10 == 0) {
            drill.eject(server, pos);
        }
        int before = drill.layer;
        int statusBefore = drill.status;
        int minedBefore = drill.mined;
        boolean cooledBefore = drill.cooled;
        boolean working = drill.work(server, pos);
        if (state.getValue(DrillRigBlock.ACTIVE) != working) {
            server.setBlock(pos, state.setValue(DrillRigBlock.ACTIVE, working), Block.UPDATE_CLIENTS);
        }
        if (drill.layer != before || drill.status != statusBefore || drill.mined != minedBefore
                || drill.cooled != cooledBefore) {
            // The renderer's drill string follows the layer; the look-at tooltips show status and count.
            server.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** A tick of digging. Returns whether it worked. */
    private boolean work(ServerLevel level, BlockPos pos) {
        // Pass over what cannot or need not be dug, a few cells a tick.
        BlockPos target = target(pos);
        for (int skipped = 0; !diggable(level, target); skipped++) {
            if (target.getY() < level.getMinBuildHeight()) {
                status = STATUS_DONE;
                return false;
            }
            if (skipped >= CELLS.length) {
                return false;
            }
            next();
            target = target(pos);
        }
        BlockState rock = level.getBlockState(target);
        List<ItemStack> drops = Block.getDrops(rock, level, target, null, null,
                new ItemStack(RedPlanetItems.TITANIUM_PICKAXE.get()));
        boolean keep = keepAll || rock.is(Tags.Blocks.ORES) || rock.is(RedPlanetTags.DRILL_KEEPS);
        if (keep && !fits(drops)) {
            status = STATUS_FULL;
            return false;
        }
        if (!energy.consume(Tuning.DRILL_COST_PER_TICK)) {
            status = STATUS_NO_POWER;
            return false;
        }
        status = STATUS_WORKING;
        cooled = !coolant.isEmpty();
        if (cooled && ++heat >= Tuning.DRILL_COOLANT_TICKS_PER_MB) {
            heat = 0;
            coolant.drain(1, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
        float hardness = rock.getDestroySpeed(level, target);
        int needed = Math.max(Tuning.DRILL_MIN_TICKS, Math.round(hardness * Tuning.DRILL_TICKS_PER_HARDNESS));
        progress += cooled ? Tuning.DRILL_COOLED_SPEED : 1;
        if (progress < needed) {
            setChanged();
            return true;
        }
        progress = 0;
        level.levelEvent(2001, target, Block.getId(rock)); // break particles and sound
        level.setBlock(target, rock.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
        if (keep) {
            for (ItemStack drop : drops) {
                ItemHandlerHelper.insertItemStacked(output, drop, false);
            }
        }
        mined++;
        next();
        setChanged();
        return true;
    }

    private BlockPos target(BlockPos pos) {
        return pos.offset(CELLS[cell][0], -layer, CELLS[cell][1]);
    }

    private void next() {
        progress = 0;
        if (++cell >= CELLS.length) {
            cell = 0;
            layer++;
        }
    }

    /** Solid, breakable, with no block entity, and not a liquid. Below the world's floor nothing is. */
    private static boolean diggable(Level level, BlockPos target) {
        if (target.getY() < level.getMinBuildHeight()) {
            return false;
        }
        BlockState state = level.getBlockState(target);
        return !state.isAir() && state.getFluidState().isEmpty() && state.getDestroySpeed(level, target) >= 0
                && !state.hasBlockEntity() && !state.is(RedPlanetTags.DRILL_CANNOT_DIG);
    }

    /** Whether every stack would fit in the output. */
    private boolean fits(List<ItemStack> drops) {
        ItemStackHandler trial = new ItemStackHandler(OUTPUT_SLOTS);
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            trial.setStackInSlot(i, output.getStackInSlot(i).copy());
        }
        for (ItemStack drop : drops) {
            if (!ItemHandlerHelper.insertItemStacked(trial, drop.copy(), false).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Pushes the first stack it can into an inventory beside it or on top. */
    private void eject(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) {
                continue; // the shaft
            }
            IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(side), side.getOpposite());
            if (target == null || target == automation) {
                continue;
            }
            for (int i = 0; i < OUTPUT_SLOTS; i++) {
                ItemStack stack = output.getStackInSlot(i);
                if (stack.isEmpty()) {
                    continue;
                }
                ItemStack left = ItemHandlerHelper.insertItemStacked(target, stack.copy(), false);
                if (left.getCount() != stack.getCount()) {
                    output.setStackInSlot(i, left);
                    return;
                }
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.drill_rig");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DrillRigMenu(id, inventory, this);
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.put("output", output.serializeNBT(registries));
        tag.putInt("layer", layer);
        tag.putInt("cell", cell);
        tag.putInt("progress", progress);
        tag.putBoolean("keep_all", keepAll);
        tag.putInt("mined", mined);
        tag.put("coolant", coolant.writeToNBT(registries, new CompoundTag()));
        tag.putInt("heat", heat);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) {
            energy.setStored(tag.getInt("energy"));
        }
        if (tag.contains("output")) {
            output.deserializeNBT(registries, tag.getCompound("output"));
        }
        if (tag.contains("layer")) {
            layer = Math.max(1, tag.getInt("layer"));
        }
        cell = Math.floorMod(tag.getInt("cell"), CELLS.length);
        progress = tag.getInt("progress");
        keepAll = tag.getBoolean("keep_all");
        mined = tag.getInt("mined");
        if (tag.contains("coolant")) {
            coolant.readFromNBT(registries, tag.getCompound("coolant"));
        }
        heat = tag.getInt("heat");
        cooled = tag.getBoolean("cooled");
        if (tag.contains("status")) {
            status = tag.getInt("status");
        }
    }

    /** Clients get the layer, for the drill string, and the status and count, for the look-at tooltips. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("layer", layer);
        tag.putInt("mined", mined);
        tag.putInt("status", status);
        tag.putBoolean("cooled", cooled);
        return tag;
    }

    /** For the look-at tooltips: on the client, as last synced. */
    public int status() {
        return status;
    }

    public int mined() {
        return mined;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

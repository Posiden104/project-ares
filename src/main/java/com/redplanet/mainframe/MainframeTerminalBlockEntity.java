package com.redplanet.mainframe;

import com.redplanet.Tuning;
import com.redplanet.advancement.Milestones;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The Astrogation Mainframe's terminal: the brain of the 6×6×6 frame (see {@link MainframeStructure}).
 *
 * <p>A wrench on it checks the frame; a complete frame comes online. Its power ports then feed every FE
 * they are given into the route picked on the screen, with no limit of their own, up to the power limit
 * set on the screen, and nothing while a redstone signal reaches the terminal. Progress is kept for every
 * route, so switching loses nothing, and rides on the terminal's item when it is broken.
 *
 * <p>When the picked route has all its power and a blank data chip waits in the input slot, the terminal
 * prints a course plot of that route into the output slot and starts that route again from nothing: the
 * mainframe doesn't remember finished routes.
 */
public class MainframeTerminalBlockEntity extends BlockEntity implements MenuProvider {
    // What it is doing, for the screen, the display panel and the look-at line.
    public static final int STATUS_UNFORMED = 0;
    public static final int STATUS_CALCULATING = 1;
    public static final int STATUS_NO_POWER = 2;
    public static final int STATUS_PAUSED = 3;
    public static final int STATUS_LIMIT_ZERO = 4;
    public static final int STATUS_NEEDS_CHIP = 5;
    public static final int STATUS_OUTPUT_FULL = 6;
    private static final String[] STATUS_KEYS = {"unformed", "calculating", "no_power", "paused", "limit_zero",
            "needs_chip", "output_full"};

    // Synced to the open screen. Vanilla sends each as a short, so the big numbers go in two halves.
    public static final int DATA_ROUTE = 0;
    public static final int DATA_STATUS = 1;
    public static final int DATA_PERMILLE = 2;
    public static final int DATA_INPUT_HI = 3;
    public static final int DATA_INPUT_LO = 4;
    public static final int DATA_LIMIT = 5;
    public static final int DATA_REMAINING_HI = 6;
    public static final int DATA_REMAINING_LO = 7;
    public static final int DATA_COUNT = 8;

    /** The power limit's steps, in FE a tick; the last, -1, is no limit. */
    public static final int[] LIMIT_STEPS = {0, 100, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000, 32_000, 64_000, -1};
    public static final int UNLIMITED = LIMIT_STEPS.length - 1;

    public static final int SLOT_CHIP = 0;
    public static final int SLOT_PLOT = 1;

    private final long[] progress = new long[Route.values().length];
    private Route route = Route.VERMILLION_VANGUARD;
    private int limitIndex = UNLIMITED;

    private boolean formed;
    private @Nullable BlockPos origin;
    private List<BlockPos> ports = List.of();

    private long takenThisTick;
    private long takenLastTick;
    /** A slow average of the power coming in, so the time left doesn't jump about. */
    private double averageInput;
    private int status = STATUS_UNFORMED;

    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == SLOT_CHIP && stack.is(RedPlanetItems.BLANK_DATA_CHIP.get());
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            long remaining = Math.max(0L, route.cost() - progress[route.ordinal()]) / 1000L;
            int input = (int) Math.min(Integer.MAX_VALUE, Math.round(averageInput));
            int remainingK = (int) Math.min(Integer.MAX_VALUE, remaining);
            return switch (index) {
                case DATA_ROUTE -> route.ordinal();
                case DATA_STATUS -> status;
                case DATA_PERMILLE -> (int) Math.min(1000L, progress[route.ordinal()] * 1000L / Math.max(1L, route.cost()));
                case DATA_INPUT_HI -> input >>> 16;
                case DATA_INPUT_LO -> input & 0xFFFF;
                case DATA_LIMIT -> limitIndex;
                case DATA_REMAINING_HI -> remainingK >>> 16;
                case DATA_REMAINING_LO -> remainingK & 0xFFFF;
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

    public MainframeTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.MAINFRAME_TERMINAL.get(), pos, state);
    }

    public ContainerData data() {
        return data;
    }

    public ItemStackHandler items() {
        return items;
    }

    public Route route() {
        return route;
    }

    public int limitIndex() {
        return limitIndex;
    }

    public boolean formed() {
        return formed;
    }

    public int status() {
        return status;
    }

    public long progress(Route of) {
        return progress[of.ordinal()];
    }

    /** The picked route's progress, 0 to 1. */
    public double fraction() {
        return Math.min(1.0, (double) progress[route.ordinal()] / Math.max(1L, route.cost()));
    }

    /** FE a tick coming in, averaged. */
    public double averageInput() {
        return averageInput;
    }

    /** Ticks until the picked route is done at the power coming in now, or -1 if none is. */
    public long ticksLeft() {
        long remaining = Math.max(0L, route.cost() - progress[route.ordinal()]);
        if (remaining == 0L) {
            return 0L;
        }
        return averageInput < 0.5 ? -1L : (long) Math.ceil(remaining / averageInput);
    }

    /** Client side: the picked route's progress in percent, as the server last sent it. */
    private double syncedPercent;

    public double syncedPercent() {
        return syncedPercent;
    }

    private double fractionOfDefault() {
        return Math.min(1.0, (double) progress[route.ordinal()] / Math.max(1L, route.defaultCost()));
    }

    public static String statusKey(int status) {
        return "status.redplanet.mainframe." + STATUS_KEYS[Mth.clamp(status, 0, STATUS_KEYS.length - 1)];
    }

    public void setRoute(Route next) {
        if (next != route) {
            route = next;
            setChanged();
            sync();
        }
    }

    public void setLimitIndex(int next) {
        next = Mth.clamp(next, 0, UNLIMITED);
        if (next != limitIndex) {
            limitIndex = next;
            setChanged();
        }
    }

    private long limit() {
        int step = LIMIT_STEPS[limitIndex];
        return step < 0 ? Long.MAX_VALUE : step;
    }

    private boolean paused() {
        return getBlockState().getValue(MainframeTerminalBlock.POWERED);
    }

    /** Whether a port at {@code port} feeds this terminal now. */
    public boolean feeds(BlockPos port) {
        return formed && ports.contains(port);
    }

    /**
     * Power from a port. Takes all of it, up to the limit left this tick and what the route still needs,
     * unless the terminal is paused, offline or waiting for a chip.
     */
    public int receive(int amount, boolean simulate) {
        if (!formed || paused() || amount <= 0) {
            return 0;
        }
        long need = route.cost() - progress[route.ordinal()];
        long room = Math.min(need, limit() - takenThisTick);
        int taken = (int) Math.max(0L, Math.min(amount, room));
        if (!simulate && taken > 0) {
            takenThisTick += taken;
            progress[route.ordinal()] += taken;
            setChanged();
        }
        return taken;
    }

    // --- Assembly ---

    /**
     * The wrench (or {@code /redplanet mainframe check}): checks the frame and brings it online, or says
     * what is missing. Returns what it told the player.
     */
    public Component assemble(ServerLevel level, @Nullable Player player) {
        MainframeStructure.Result result = MainframeStructure.check(level, worldPosition,
                getBlockState().getValue(MainframeTerminalBlock.FACING));
        if (result.complete()) {
            boolean wasFormed = formed;
            form(level, result);
            Component message = Component.translatable("message.redplanet.mainframe.online", result.ports().size())
                    .withStyle(ChatFormatting.GREEN);
            if (!wasFormed) {
                level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.4F);
            }
            if (player != null) {
                player.displayClientMessage(message, true);
                Milestones.award(player, Milestones.MAINFRAME_ONLINE);
            }
            return message;
        }
        unform(level);
        BlockPos at = result.firstProblem();
        Component where = at == null ? Component.empty()
                : Component.translatable("message.redplanet.mainframe.at", at.getX(), at.getY(), at.getZ());
        String key = result.extraTerminals() > 0 ? "message.redplanet.mainframe.two_terminals"
                : result.need() == MainframeStructure.Need.CASING ? "message.redplanet.mainframe.missing_casing"
                : "message.redplanet.mainframe.missing_face";
        Component message = Component.translatable(key, result.problems(), where).withStyle(ChatFormatting.RED);
        if (player != null) {
            player.displayClientMessage(message, false);
        }
        return message;
    }

    private void form(ServerLevel level, MainframeStructure.Result result) {
        formed = true;
        origin = result.origin();
        ports = result.ports();
        for (BlockPos port : ports) {
            if (level.getBlockEntity(port) instanceof MainframePortBlockEntity entity) {
                entity.link(worldPosition);
            }
        }
        setFormedState(level, true);
        setChanged();
    }

    private void unform(Level level) {
        if (!formed) {
            return;
        }
        setFormedState(level, false);
        formed = false;
        List<BlockPos> old = ports;
        ports = List.of();
        for (BlockPos port : old) {
            if (level.isLoaded(port)) {
                level.invalidateCapabilities(port);
            }
        }
        setChanged();
    }

    private void setFormedState(Level level, boolean on) {
        BlockState state = getBlockState();
        if (state.getValue(MainframeTerminalBlock.FORMED) != on) {
            level.setBlock(worldPosition, state.setValue(MainframeTerminalBlock.FORMED, on), Block.UPDATE_ALL);
        }
        for (BlockPos port : ports) {
            BlockState portState = level.getBlockState(port);
            if (portState.getBlock() instanceof MainframePortBlock && portState.getValue(MainframePortBlock.FORMED) != on) {
                level.setBlock(port, portState.setValue(MainframePortBlock.FORMED, on), Block.UPDATE_ALL);
            }
        }
    }

    /** The terminal is being broken: its ports go dark. Its own block is already gone, so it is left alone. */
    public void releasePorts(Level level) {
        for (BlockPos port : ports) {
            BlockState portState = level.getBlockState(port);
            if (portState.getBlock() instanceof MainframePortBlock && portState.getValue(MainframePortBlock.FORMED)) {
                level.setBlock(port, portState.setValue(MainframePortBlock.FORMED, false), Block.UPDATE_ALL);
            }
        }
        formed = false;
        ports = List.of();
    }

    // --- Ticking ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, MainframeTerminalBlockEntity terminal) {
        terminal.tick((ServerLevel) level);
    }

    private void tick(ServerLevel level) {
        takenLastTick = takenThisTick;
        takenThisTick = 0L;
        averageInput += (takenLastTick - averageInput) * Tuning.MAINFRAME_INPUT_SMOOTHING;
        if (averageInput < 0.01) {
            averageInput = 0.0;
        }

        // Someone took a block out of the frame: it goes offline until the wrench checks it again.
        if (formed && origin != null && level.getGameTime() % Tuning.MAINFRAME_RECHECK_TICKS == 0L) {
            MainframeStructure.Result check = MainframeStructure.checkAt(level, origin, worldPosition);
            if (!check.complete()) {
                unform(level);
            } else if (!check.ports().equals(ports)) {
                form(level, check); // a face block swapped for a port, or the other way round
            }
        }

        if (progress[route.ordinal()] >= route.cost()) {
            progress[route.ordinal()] = route.cost();
            printPlot(level);
        }

        int next = currentStatus();
        if (status == STATUS_CALCULATING && level.getGameTime() % 20L == 0L) {
            sync(); // the look-at line's progress
        }
        if (next != status) {
            status = next;
            sync();
            BlockState state = getBlockState();
            boolean working = status == STATUS_CALCULATING;
            if (state.getValue(MainframeTerminalBlock.WORKING) != working) {
                level.setBlock(worldPosition, state.setValue(MainframeTerminalBlock.WORKING, working), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Sends the look-at line's figures to clients. */
    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void printPlot(ServerLevel level) {
        ItemStack chip = items.getStackInSlot(SLOT_CHIP);
        if (chip.isEmpty() || !items.getStackInSlot(SLOT_PLOT).isEmpty()) {
            return;
        }
        chip.shrink(1);
        items.setStackInSlot(SLOT_CHIP, chip);
        items.setStackInSlot(SLOT_PLOT, CoursePlotItem.of(route));
        progress[route.ordinal()] = 0L;
        level.playSound(null, worldPosition, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1.0F, 1.0F);
        setChanged();
    }

    private int currentStatus() {
        if (!formed) {
            return STATUS_UNFORMED;
        }
        if (progress[route.ordinal()] >= route.cost()) {
            return items.getStackInSlot(SLOT_PLOT).isEmpty() ? STATUS_NEEDS_CHIP : STATUS_OUTPUT_FULL;
        }
        if (paused()) {
            return STATUS_PAUSED;
        }
        if (limitIndex == 0) {
            return STATUS_LIMIT_ZERO;
        }
        return takenLastTick > 0 || averageInput >= 1.0 ? STATUS_CALCULATING : STATUS_NO_POWER;
    }

    /** One line for a use without the screen, the look-at tooltip and the display panel. */
    public Component readout() {
        return Component.translatable("message.redplanet.mainframe.readout", route.title(),
                Component.translatable(statusKey(status)), String.format("%.1f", fraction() * 100.0));
    }

    public List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < items.getSlots(); i++) {
            if (!items.getStackInSlot(i).isEmpty()) {
                out.add(items.getStackInSlot(i).copy());
            }
        }
        return out;
    }

    // --- Menu ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.mainframe_terminal");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MainframeMenu(id, inventory, this);
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("progress", progressTag());
        tag.putString("route", route.getSerializedName());
        tag.putInt("limit", limitIndex);
        tag.put("items", items.serializeNBT(registries));
        tag.putBoolean("formed", formed);
        if (origin != null) {
            tag.put("origin", NbtUtils.writeBlockPos(origin));
        }
        ListTag portList = new ListTag();
        for (BlockPos port : ports) {
            portList.add(NbtUtils.writeBlockPos(port));
        }
        tag.put("ports", portList);
        tag.putDouble("averageInput", averageInput);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readProgress(tag.getCompound("progress"));
        for (Route each : Route.values()) {
            if (each.getSerializedName().equals(tag.getString("route"))) {
                route = each;
            }
        }
        if (tag.contains("limit")) {
            limitIndex = Mth.clamp(tag.getInt("limit"), 0, UNLIMITED);
        }
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
        formed = tag.getBoolean("formed");
        origin = NbtUtils.readBlockPos(tag, "origin").orElse(null);
        List<BlockPos> loaded = new ArrayList<>();
        // writeBlockPos writes an int array, so the list holds int arrays.
        ListTag portList = tag.getList("ports", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < portList.size(); i++) {
            int[] xyz = portList.getIntArray(i);
            if (xyz.length == 3) {
                loaded.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
            }
        }
        ports = List.copyOf(loaded);
        averageInput = tag.getDouble("averageInput");
        status = tag.contains("status") ? tag.getInt("status") : formed ? STATUS_NO_POWER : STATUS_UNFORMED;
        syncedPercent = tag.contains("percent") ? tag.getDouble("percent") : fractionOfDefault() * 100.0;
    }

    private CompoundTag progressTag() {
        CompoundTag tag = new CompoundTag();
        for (Route each : Route.values()) {
            if (progress[each.ordinal()] > 0L) {
                tag.putLong(each.getSerializedName(), progress[each.ordinal()]);
            }
        }
        return tag;
    }

    private void readProgress(CompoundTag tag) {
        for (Route each : Route.values()) {
            progress[each.ordinal()] = Math.max(0L, tag.getLong(each.getSerializedName()));
        }
    }

    /** The screen state and status go to clients for the look-at tooltip. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("route", route.getSerializedName());
        tag.putInt("status", status);
        tag.put("progress", progressTag());
        tag.putDouble("percent", fraction() * 100.0);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // --- Progress rides on the item ---

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        Map<Route, Long> saved = components.get(RedPlanetDataComponents.COURSE_PROGRESS.get());
        if (saved != null) {
            for (Map.Entry<Route, Long> entry : saved.entrySet()) {
                progress[entry.getKey().ordinal()] = Math.max(0L, entry.getValue());
            }
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        Map<Route, Long> saved = new EnumMap<>(Route.class);
        for (Route each : Route.values()) {
            if (progress[each.ordinal()] > 0L) {
                saved.put(each, progress[each.ordinal()]);
            }
        }
        if (!saved.isEmpty()) {
            components.set(RedPlanetDataComponents.COURSE_PROGRESS.get(), saved);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("progress");
    }
}

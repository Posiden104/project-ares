package com.redplanet.machine.tier2;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import com.redplanet.machine.recycler.RecyclingRecipe;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The reclamation mill: the recycler's big brother. Same recipes and screen, but it grinds an item in
 * {@link Tuning#RECLAMATION_MILL_TICKS_PER_ITEM} ticks instead of {@link Tuning#RECYCLER_TICKS_PER_ITEM},
 * and its finer grinding gets {@link Tuning#RECLAMATION_MILL_YIELD_PERCENT}% of the metal out. Only in
 * a pressurized room with coolant in its tank ({@link Tier2Support}).
 */
public class MillBlockEntity extends RecyclerBlockEntity implements Tier2Support.Holder {
    private final Tier2Support support = new Tier2Support(this::setChanged);
    /** {@link Tier2Support#OK} or why it cannot work, as of this tick. */
    private int need = Tier2Support.OK;
    /** What the clients were last sent, so they are only sent it again when it changes. */
    private int sentCoolant = -1;
    private int sentBlocked = -1;
    private boolean sentAir;
    /** Client side: why the server last said it was held up, for the look-at tooltips. */
    private int shownBlocked = BLOCKED_NONE;

    public MillBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.RECLAMATION_MILL.get(), pos, state,
                Tuning.RECLAMATION_MILL_BUFFER, Tuning.RECLAMATION_MILL_MAX_INPUT);
        sides().fluids(MachineSides.INPUT_ONLY);
    }

    @Override
    public Tier2Support support() {
        return support;
    }

    @Override
    public int ticksPerItem() {
        return Tuning.RECLAMATION_MILL_TICKS_PER_ITEM;
    }

    @Override
    public int costPerTick() {
        return Tuning.RECLAMATION_MILL_COST_PER_TICK;
    }

    /** Finer grinding: each item fills more of the meter. */
    @Override
    public int shareOf(RecyclingRecipe recipe) {
        return (int) Math.min(PARTS_PER_OUTPUT, (long) share(recipe) * Tuning.RECLAMATION_MILL_YIELD_PERCENT / 100);
    }

    @Override
    protected int blockedReason() {
        return switch (need) {
            case Tier2Support.NO_AIR -> BLOCKED_NO_AIR;
            case Tier2Support.NO_COOLANT -> BLOCKED_NO_COOLANT;
            default -> BLOCKED_NONE;
        };
    }

    @Override
    protected void worked() {
        support.worked();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MillBlockEntity mill) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        mill.need = mill.support.check(server, pos, state);
        RecyclerBlockEntity.serverTick(level, pos, state, mill);
        mill.sync(server);
    }

    private void sync(ServerLevel server) {
        if (server.getGameTime() % 10 != 0) {
            return;
        }
        int coolant = support.coolant().getFluidAmount();
        if (coolant != sentCoolant || blocked() != sentBlocked || support.pressurized() != sentAir) {
            sentCoolant = coolant;
            sentBlocked = blocked();
            sentAir = support.pressurized();
            BlockState state = getBlockState();
            server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Why it is held up, as the look-at tooltips see it: the server's word, on the client. */
    public int shownBlocked() {
        return level != null && level.isClientSide ? shownBlocked : blocked();
    }

    public @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return sides().connected(MachineSides.Resource.FLUIDS, side) ? sides().fluids(support.coolant(), side) : null;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.reclamation_mill");
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        support.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        support.load(tag, registries);
        if (tag.contains("blocked")) {
            shownBlocked = tag.getInt("blocked");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        support.save(tag, registries);
        tag.putInt("blocked", blocked());
        return tag;
    }
}

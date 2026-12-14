package com.redplanet.machine.tier2;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.fabricator.FabricatorBlockEntity;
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
 * The precision assembler: the fabricator's big brother. Same recipes, same queue, same screen, but
 * it works {@link Tuning#ASSEMBLER_SPEED} times as fast for less power per craft, and only in a
 * pressurized room with coolant in its tank ({@link Tier2Support}).
 */
public class AssemblerBlockEntity extends FabricatorBlockEntity implements Tier2Support.Holder {
    private final Tier2Support support = new Tier2Support(this::setChanged);
    /** {@link Tier2Support#OK} or why it cannot work, as of this tick. */
    private int need = Tier2Support.OK;
    /** What the clients were last sent, so they are only sent it again when it changes. */
    private int sentCoolant = -1;
    private int sentStatus = -1;
    private boolean sentAir;
    /** Client side: the status the server last sent, for the look-at tooltips. */
    private int shownStatus = STATUS_IDLE;

    public AssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.ASSEMBLER.get(), pos, state, Tuning.ASSEMBLER_BUFFER, Tuning.ASSEMBLER_MAX_INPUT,
                com.redplanet.machine.fabricator.FabricatorLayout.TIER2);
        sides().fluids(MachineSides.INPUT_ONLY);
    }

    /** Both its blocks: lockers can touch either. */
    @Override
    protected java.util.List<BlockPos> parts() {
        return java.util.List.of(worldPosition, LongMachineBlock.partner(worldPosition, getBlockState()));
    }

    @Override
    public Tier2Support support() {
        return support;
    }

    @Override
    public int speed() {
        return Tuning.ASSEMBLER_SPEED;
    }

    @Override
    public int tier() {
        return 2;
    }

    /** Two crafts of a line at once, at twice the power (owner's call, issues.md). */
    @Override
    public int parallel() {
        return Tuning.ASSEMBLER_PARALLEL;
    }

    @Override
    protected int coolantAmount() {
        return support.coolant().getFluidAmount();
    }

    @Override
    protected int coolantCapacity() {
        return support.coolant().getCapacity();
    }

    @Override
    public int costPerTick() {
        return Tuning.ASSEMBLER_COST_PER_TICK;
    }

    @Override
    protected int blockedStatus() {
        return switch (need) {
            case Tier2Support.NO_AIR -> STATUS_NO_AIR;
            case Tier2Support.NO_COOLANT -> STATUS_NO_COOLANT;
            default -> STATUS_IDLE;
        };
    }

    @Override
    protected void worked() {
        support.worked();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AssemblerBlockEntity assembler) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        assembler.need = assembler.support.check(server, pos, state);
        FabricatorBlockEntity.serverTick(level, pos, state, assembler);
        assembler.sync(server);
    }

    private void sync(ServerLevel server) {
        if (server.getGameTime() % 10 != 0) {
            return;
        }
        int coolant = support.coolant().getFluidAmount();
        if (coolant != sentCoolant || status() != sentStatus || support.pressurized() != sentAir) {
            sentCoolant = coolant;
            sentStatus = status();
            sentAir = support.pressurized();
            BlockState state = getBlockState();
            server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** The status as the look-at tooltips see it: the server's, on the client. */
    public int shownStatus() {
        return level != null && level.isClientSide ? shownStatus : status();
    }

    public @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return sides().connected(MachineSides.Resource.FLUIDS, side) ? sides().fluids(support.coolant(), side) : null;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.assembler");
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
        if (tag.contains("status")) {
            shownStatus = tag.getInt("status");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        support.save(tag, registries);
        tag.putInt("status", status());
        return tag;
    }
}

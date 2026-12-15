package com.redplanet.mainframe;

import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A mainframe power port. It holds no power: whatever a cable offers goes straight to its terminal, as
 * much as the terminal will take. Not part of a working frame, it takes nothing.
 */
public class MainframePortBlockEntity extends BlockEntity implements IEnergyStorage {
    private @Nullable BlockPos terminal;

    public MainframePortBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.MAINFRAME_POWER_PORT.get(), pos, state);
    }

    /** The terminal of the frame this port was assembled into. */
    public void link(BlockPos terminalPos) {
        if (!terminalPos.equals(terminal)) {
            terminal = terminalPos;
            setChanged();
        }
    }

    private @Nullable MainframeTerminalBlockEntity terminal() {
        if (terminal == null || level == null || !level.isLoaded(terminal)) {
            return null;
        }
        return level.getBlockEntity(terminal) instanceof MainframeTerminalBlockEntity entity && entity.feeds(worldPosition)
                ? entity : null;
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        MainframeTerminalBlockEntity entity = terminal();
        return entity == null ? 0 : entity.receive(amount, simulate);
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return 0;
    }

    @Override
    public int getMaxEnergyStored() {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (terminal != null) {
            tag.put("terminal", NbtUtils.writeBlockPos(terminal));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        terminal = NbtUtils.readBlockPos(tag, "terminal").orElse(null);
    }
}

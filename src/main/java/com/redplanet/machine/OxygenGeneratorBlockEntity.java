package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** The generator's power buffer and its run/stop decision. */
public class OxygenGeneratorBlockEntity extends BlockEntity {
    /** Accepts power from anything; gives none back. */
    private final MachineEnergy energy = new MachineEnergy(
            Tuning.OXYGEN_GENERATOR_BUFFER, Tuning.OXYGEN_GENERATOR_MAX_INPUT, 0, this::setChanged);

    public OxygenGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.OXYGEN_GENERATOR.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OxygenGeneratorBlockEntity generator) {
        // Switched off, it draws nothing at all, so whatever feeds it banks the power instead.
        boolean running = state.getValue(OxygenGeneratorBlock.ENABLED)
                && generator.energy.consume(Tuning.OXYGEN_GENERATOR_COST_PER_TICK);

        // Only touch the block state when it actually changes. Writing it every tick would resend the
        // block to every nearby client twenty times a second.
        if (state.getValue(OxygenGeneratorBlock.ACTIVE) != running) {
            level.setBlock(pos, state.setValue(OxygenGeneratorBlock.ACTIVE, running), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setStored(tag.getInt("energy"));
    }
}

package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.EnergyPush;
import com.redplanet.power.MachineEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The RTG's buffer and its push to neighbours.
 *
 * <p>It pushes rather than waiting to be pulled ({@link EnergyPush}), so a plain oxygen generator
 * placed against it just works.
 */
public class RtgBlockEntity extends BlockEntity {
    /** Takes nothing in; lets anything pull out, so another mod's cable can draw from it too. */
    private final MachineEnergy energy =
            new MachineEnergy(Tuning.RTG_BUFFER, 0, Tuning.RTG_PUSH_PER_TICK, this::setChanged);

    public RtgBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.RTG.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RtgBlockEntity rtg) {
        rtg.energy.generate(Tuning.RTG_OUTPUT_PER_TICK);

        EnergyPush.toNeighbours(level, pos, rtg.energy, Tuning.RTG_PUSH_PER_TICK);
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

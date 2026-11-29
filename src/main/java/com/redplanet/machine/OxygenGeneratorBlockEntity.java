package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import com.redplanet.habitat.RoomState;
import com.redplanet.habitat.SealedRoomCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** The generator's power buffer and its run/stop decision. */
public class OxygenGeneratorBlockEntity extends BlockEntity {
    /** Ticks between checks of whether the room it feeds is sealed. */
    private static final int ROOM_CHECK_INTERVAL = 40;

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

        // Whether it is feeding a sealed room is a flood fill, so it is re-asked every couple of
        // seconds (staggered by position) rather than every tick. Not running, it is never leaking.
        boolean leaking = state.getValue(OxygenGeneratorBlock.LEAKING);
        if (!running) {
            leaking = false;
        } else if (level instanceof ServerLevel server
                && (!state.getValue(OxygenGeneratorBlock.ACTIVE)
                        || Math.floorMod(level.getGameTime() + pos.asLong(), ROOM_CHECK_INTERVAL) == 0)) {
            leaking = !feedsSealedRoom(server, pos);
        }

        // Only touch the block state when it actually changes. Writing it every tick would resend the
        // block to every nearby client twenty times a second.
        if (state.getValue(OxygenGeneratorBlock.ACTIVE) != running || state.getValue(OxygenGeneratorBlock.LEAKING) != leaking) {
            level.setBlock(pos, state.setValue(OxygenGeneratorBlock.ACTIVE, running)
                    .setValue(OxygenGeneratorBlock.LEAKING, leaking), Block.UPDATE_ALL);
        }
    }

    /**
     * Whether any space this generator touches is a sealed room.
     *
     * <p>Each side is filled on its own rather than all six together: a generator set into a wall
     * touches the room on one side and the outdoors on the other, and one combined fill would always
     * escape through the outdoor side. An outdoor side gives up at its first cell (it can see the
     * sky), so the extra fills cost little.
     */
    private static boolean feedsSealedRoom(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (SealedRoomCheck.checkFrom(level, pos.relative(side)) != RoomState.OPEN) {
                return true;
            }
        }
        return false;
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

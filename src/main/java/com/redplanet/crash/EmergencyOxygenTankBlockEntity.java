package com.redplanet.crash;

import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The emergency oxygen tank's store: how many ticks of top-up it has left. Every second it finds a room
 * beside it that is short of air and tops it up to full, and each second of that costs one second of
 * the store. Starts with {@link #FULL_TICKS} (about 20 minutes).
 */
public class EmergencyOxygenTankBlockEntity extends BlockEntity {
    public static final int FULL_TICKS = 24000;
    private static final int INTERVAL = 20;

    private int ticksRemaining = FULL_TICKS;

    public EmergencyOxygenTankBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.EMERGENCY_OXYGEN_TANK.get(), pos, state);
    }

    public int ticksRemaining() {
        return ticksRemaining;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EmergencyOxygenTankBlockEntity tank) {
        if (tank.ticksRemaining <= 0 || level.getGameTime() % INTERVAL != 0) {
            return;
        }
        ServerLevel server = (ServerLevel) level;
        for (Direction side : Direction.values()) {
            AirSpace room = AirSpaces.roomAt(server, pos.relative(side));
            if (room != null && room.pressure() < 1.0) {
                AirSpaces.addAir(server, room, room.volume() * 0.05, 1.0);
                tank.ticksRemaining = Math.max(0, tank.ticksRemaining - INTERVAL);
                tank.setChanged();
                return;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("ticks", ticksRemaining);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ticksRemaining = tag.contains("ticks") ? tag.getInt("ticks") : FULL_TICKS;
    }
}

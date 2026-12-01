package com.redplanet.habitat;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A supply vent's flow: how much air it has let through this tick (each vent has a limit), and when air
 * last flowed, for its light. Nothing here is saved.
 */
public class SupplyVentBlockEntity extends BlockEntity {
    /** Ticks between updates of its light. */
    private static final int STATUS_INTERVAL = 10;

    private long budgetTick = Long.MIN_VALUE;
    private double used;
    private long lastFlow = Long.MIN_VALUE;

    public SupplyVentBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.SUPPLY_VENT.get(), pos, state);
    }

    /** The cell its grille faces. */
    public BlockPos front() {
        return worldPosition.relative(getBlockState().getValue(SupplyVentBlock.FACING));
    }

    /**
     * The room its grille faces, making one (empty) of a closed space nobody has fed yet. Null if it
     * faces a wall, the sky or a leaking room.
     */
    public @Nullable AirSpace room(ServerLevel level) {
        return AirSpaces.roomAt(level, front());
    }

    /** The room its grille faces, if one is already tracked and sealed. Cheap: for every tick. */
    public @Nullable AirSpace trackedRoom(ServerLevel level) {
        AirSpace room = AirSpaces.trackedAt(level, front());
        return room == null || room.leaking() || room.isDead() ? null : room;
    }

    /** How much more air it can let through this tick. */
    public double available(long now) {
        if (now != budgetTick) {
            budgetTick = now;
            used = 0.0;
        }
        return Math.max(0.0, Tuning.SUPPLY_VENT_MAX_PER_TICK - used);
    }

    /** Records air let through; returns how much of {@code amount} it had room for. */
    public double use(long now, double amount) {
        double taken = Math.min(amount, available(now));
        if (taken > 0.0) {
            used += taken;
            lastFlow = now;
        }
        return taken;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SupplyVentBlockEntity vent) {
        long now = level.getGameTime();
        if (Math.floorMod(now + pos.asLong(), STATUS_INTERVAL) != 0) {
            return;
        }
        SupplyVentBlock.Status status;
        if (now - vent.lastFlow < 20) {
            status = SupplyVentBlock.Status.FLOWING;
        } else if (vent.trackedRoom((ServerLevel) level) == null && blocked((ServerLevel) level, vent.front())) {
            status = SupplyVentBlock.Status.BLOCKED;
        } else {
            status = SupplyVentBlock.Status.IDLE;
        }
        if (state.getValue(SupplyVentBlock.STATUS) != status) {
            level.setBlock(pos, state.setValue(SupplyVentBlock.STATUS, status), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Whether its grille faces something it could never feed: a wall, the outdoors, or a leaking room.
     * A closed space nobody has fed yet is not blocked; a generator will make a room of it.
     */
    private static boolean blocked(ServerLevel level, BlockPos front) {
        AirSpace tracked = AirSpaces.trackedAt(level, front);
        if (tracked != null) {
            return tracked.leaking();
        }
        AirReading air = AirSpaces.read(level, front);
        return air == null || !air.enclosed();
    }
}

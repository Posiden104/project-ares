package com.redplanet.oxygen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.redplanet.Tuning;
import com.redplanet.habitat.RoomState;

/**
 * One player's oxygen supply. Lives as a data attachment on the player and is only ever written on
 * the server.
 *
 * <p>Only {@code oxygen} is persisted. The bookkeeping fields below are deliberately outside the
 * codec: they are per-session scheduling state, and resuming a save with a stale damage timer or a
 * stale "last synced" value would be wrong.
 */
public class PlayerOxygen {
    public static final Codec<PlayerOxygen> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                            Codec.INT.fieldOf("oxygen").orElse(Tuning.PLAYER_MAX_OXYGEN).forGetter(PlayerOxygen::getOxygen))
                    .apply(instance, PlayerOxygen::new));

    private int oxygen;

    /** Ticks since this player was last sent their oxygen level. Starts due. */
    private int ticksSinceSync = Tuning.OXYGEN_SYNC_INTERVAL;
    /** The oxygen value the owning client was last told about. */
    private int lastSyncedOxygen = Integer.MIN_VALUE;
    /** The room state the owning client was last told about. */
    private RoomState lastSyncedRoom = RoomState.OPEN;
    /** The suit tank reading and suit flags the owning client was last told about. */
    private int lastSyncedTank = Integer.MIN_VALUE;
    private int lastSyncedSuitFlags = -1;
    /**
     * Oxygen taken from (positive) or put into (negative) the worn suit tank but not yet written to
     * the chest piece. Changing a worn item resends the player's equipment to everyone nearby, so the
     * tank is only written once a second rather than every tick.
     */
    private int tankDebt;
    /** Ticks since the tank was last written. */
    private int ticksSinceTankFlush;
    /** Whether anything has been sent to the client yet this session. */
    private boolean everSynced;
    /** Ticks accumulated toward the next suffocation damage instance. */
    private int suffocationTimer;
    /** Ticks accumulated toward the next unit lost to a slow leak in an unsupplied sealed room. */
    private int leakTimer;
    /** Ticks since the sealed-room flood fill last ran. Starts due. */
    private int ticksSinceSealCheck = Tuning.SEAL_CHECK_INTERVAL;
    /** The last answer from the sealed-room test, reused between runs of it. */
    private RoomState roomCached = RoomState.OPEN;

    public PlayerOxygen() {
        this(Tuning.PLAYER_MAX_OXYGEN);
    }

    public PlayerOxygen(int oxygen) {
        this.oxygen = clamp(oxygen);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(Tuning.PLAYER_MAX_OXYGEN, value));
    }

    public int getOxygen() {
        return oxygen;
    }

    public void setOxygen(int value) {
        this.oxygen = clamp(value);
    }

    /** Spends oxygen. Returns true if the tank is empty afterwards. */
    public boolean drain(int amount) {
        this.oxygen = clamp(this.oxygen - amount);
        return this.oxygen == 0;
    }

    /** Puts oxygen back. Returns true if the tank is now full. */
    public boolean refill(int amount) {
        this.oxygen = clamp(this.oxygen + amount);
        return this.oxygen == Tuning.PLAYER_MAX_OXYGEN;
    }

    public boolean isEmpty() {
        return this.oxygen <= 0;
    }

    public float fraction() {
        return (float) this.oxygen / Tuning.PLAYER_MAX_OXYGEN;
    }

    /**
     * Decides whether the owning client should be sent an update this tick: when the room state
     * changes, when nothing has been sent yet, or on the regular interval if the value moved.
     * Resets the bookkeeping when it answers yes.
     */
    public boolean shouldSync(RoomState room, int tank, int suitFlags) {
        this.ticksSinceSync++;
        boolean stateChanged = room != this.lastSyncedRoom || suitFlags != this.lastSyncedSuitFlags
                || (tank < 0) != (this.lastSyncedTank < 0);
        boolean dueForUpdate = this.ticksSinceSync >= Tuning.OXYGEN_SYNC_INTERVAL
                && (this.oxygen != this.lastSyncedOxygen || tank != this.lastSyncedTank);

        if (!this.everSynced || stateChanged || dueForUpdate) {
            this.ticksSinceSync = 0;
            this.lastSyncedOxygen = this.oxygen;
            this.lastSyncedRoom = room;
            this.lastSyncedTank = tank;
            this.lastSyncedSuitFlags = suitFlags;
            this.everSynced = true;
            return true;
        }
        return false;
    }

    /**
     * Advances the slow-leak clock for a sealed room with no air supply. Returns true on the ticks
     * where a unit of oxygen is lost.
     */
    public boolean tickLeak() {
        if (++this.leakTimer >= Tuning.SEALED_LEAK_INTERVAL) {
            this.leakTimer = 0;
            return true;
        }
        return false;
    }

    // --- Suit tank bookkeeping ---

    public int tankDebt() {
        return this.tankDebt;
    }

    /** Records oxygen taken from the tank (negative: put into it), to be written on the next flush. */
    public void addTankDebt(int amount) {
        this.tankDebt += amount;
    }

    /** Whether the pending tank change is due to be written to the chest piece. Resets the clock if so. */
    public boolean tankFlushDue() {
        if (this.tankDebt != 0 && ++this.ticksSinceTankFlush >= 20) {
            this.ticksSinceTankFlush = 0;
            return true;
        }
        return false;
    }

    /** Takes the pending tank change, leaving none. */
    public int takeTankDebt() {
        int debt = this.tankDebt;
        this.tankDebt = 0;
        this.ticksSinceTankFlush = 0;
        return debt;
    }

    /** Forces the next tick to send an update, e.g. after a respawn or a dimension change. */
    public void invalidateSync() {
        this.everSynced = false;
    }

    /**
     * Advances the suffocation clock. Returns true on the ticks where damage is due.
     */
    public boolean tickSuffocation() {
        if (++this.suffocationTimer >= Tuning.SUFFOCATION_DAMAGE_INTERVAL) {
            this.suffocationTimer = 0;
            return true;
        }
        return false;
    }

    /** Called when the player is breathing again, so the next suffocation starts from a clean clock. */
    public void resetSuffocation() {
        this.suffocationTimer = 0;
    }

    /**
     * Whether the sealed-room flood fill is due to run again. The test is far too expensive to run
     * every tick, and a second of lag behind reality is unnoticeable in play.
     */
    public boolean shouldRecheckSeal() {
        if (++this.ticksSinceSealCheck >= Tuning.SEAL_CHECK_INTERVAL) {
            this.ticksSinceSealCheck = 0;
            return true;
        }
        return false;
    }

    public RoomState getRoomCached() {
        return this.roomCached;
    }

    public void setRoomCached(RoomState room) {
        this.roomCached = room;
    }

    /** Forces the seal test to run on the next tick, e.g. after arriving in a new world. */
    public void invalidateSeal() {
        this.ticksSinceSealCheck = Tuning.SEAL_CHECK_INTERVAL;
        this.roomCached = RoomState.OPEN;
    }
}

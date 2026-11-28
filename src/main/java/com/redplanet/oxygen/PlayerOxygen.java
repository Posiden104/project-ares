package com.redplanet.oxygen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.redplanet.Tuning;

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
                            Codec.INT.fieldOf("oxygen").orElse(Tuning.MAX_OXYGEN).forGetter(PlayerOxygen::getOxygen))
                    .apply(instance, PlayerOxygen::new));

    private int oxygen;

    /** Ticks since this player was last sent their oxygen level. Starts due. */
    private int ticksSinceSync = Tuning.OXYGEN_SYNC_INTERVAL;
    /** The oxygen value the owning client was last told about. */
    private int lastSyncedOxygen = Integer.MIN_VALUE;
    /** The sealed state the owning client was last told about. */
    private boolean lastSyncedSealed;
    /** Whether anything has been sent to the client yet this session. */
    private boolean everSynced;
    /** Ticks accumulated toward the next suffocation damage instance. */
    private int suffocationTimer;
    /** Ticks since the sealed-room flood fill last ran. Starts due. */
    private int ticksSinceSealCheck = Tuning.SEAL_CHECK_INTERVAL;
    /** The last answer from the sealed-room test, reused between runs of it. */
    private boolean sealedCached;

    public PlayerOxygen() {
        this(Tuning.MAX_OXYGEN);
    }

    public PlayerOxygen(int oxygen) {
        this.oxygen = clamp(oxygen);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(Tuning.MAX_OXYGEN, value));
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
        return this.oxygen == Tuning.MAX_OXYGEN;
    }

    public boolean isEmpty() {
        return this.oxygen <= 0;
    }

    public float fraction() {
        return (float) this.oxygen / Tuning.MAX_OXYGEN;
    }

    /**
     * Decides whether the owning client should be sent an update this tick: when the sealed state
     * flips, when nothing has been sent yet, or on the regular interval if the value moved.
     * Resets the bookkeeping when it answers yes.
     */
    public boolean shouldSync(boolean sealed) {
        this.ticksSinceSync++;
        boolean sealedChanged = sealed != this.lastSyncedSealed;
        boolean dueForUpdate = this.ticksSinceSync >= Tuning.OXYGEN_SYNC_INTERVAL && this.oxygen != this.lastSyncedOxygen;

        if (!this.everSynced || sealedChanged || dueForUpdate) {
            this.ticksSinceSync = 0;
            this.lastSyncedOxygen = this.oxygen;
            this.lastSyncedSealed = sealed;
            this.everSynced = true;
            return true;
        }
        return false;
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

    public boolean isSealedCached() {
        return this.sealedCached;
    }

    public void setSealedCached(boolean sealed) {
        this.sealedCached = sealed;
    }

    /** Forces the seal test to run on the next tick, e.g. after arriving in a new world. */
    public void invalidateSeal() {
        this.ticksSinceSealCheck = Tuning.SEAL_CHECK_INTERVAL;
        this.sealedCached = false;
    }
}

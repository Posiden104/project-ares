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
                            Codec.INT.fieldOf("oxygen").orElse(Tuning.PLAYER_MAX_OXYGEN).forGetter(PlayerOxygen::getOxygen))
                    .apply(instance, PlayerOxygen::new));

    private int oxygen;

    /** Ticks since this player was last sent their oxygen level. Starts due. */
    private int ticksSinceSync = Tuning.OXYGEN_SYNC_INTERVAL;
    /** The oxygen value the owning client was last told about. */
    private int lastSyncedOxygen = Integer.MIN_VALUE;
    /** The air reading the owning client was last told about. */
    private long lastSyncedAir = Long.MIN_VALUE;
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
    /** Ticks accumulated toward the next unit spent breathing thin air. */
    private int thinTimer;
    /** The suit has taken over from room air because of the CO2, until it drops below 3%. */
    private boolean co2Takeover;
    /** Ticks accumulated toward the next hurt from harmful CO2. */
    private int co2Timer;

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
     * Decides whether the owning client should be sent an update this tick: when the suit or whether
     * the player is indoors changes, when nothing has been sent yet, or on the regular interval if a
     * value moved. Resets the bookkeeping when it answers yes.
     *
     * @param air the air reading packed into one number by the caller: any change to it counts
     */
    public boolean shouldSync(boolean enclosed, long air, int tank, int suitFlags) {
        this.ticksSinceSync++;
        boolean wasEnclosed = (this.lastSyncedAir & 1L) != 0;
        boolean stateChanged = suitFlags != this.lastSyncedSuitFlags || enclosed != wasEnclosed
                || (tank < 0) != (this.lastSyncedTank < 0);
        boolean dueForUpdate = this.ticksSinceSync >= Tuning.OXYGEN_SYNC_INTERVAL
                && (this.oxygen != this.lastSyncedOxygen || tank != this.lastSyncedTank || air != this.lastSyncedAir);

        if (!this.everSynced || stateChanged || dueForUpdate) {
            this.ticksSinceSync = 0;
            this.lastSyncedOxygen = this.oxygen;
            this.lastSyncedAir = air;
            this.lastSyncedTank = tank;
            this.lastSyncedSuitFlags = suitFlags;
            this.everSynced = true;
            return true;
        }
        return false;
    }

    /** Advances the thin-air clock. Returns true on the ticks where a unit of oxygen is spent. */
    public boolean tickThin() {
        if (++this.thinTimer >= Tuning.THIN_AIR_DRAIN_INTERVAL) {
            this.thinTimer = 0;
            return true;
        }
        return false;
    }

    public boolean co2Takeover() {
        return this.co2Takeover;
    }

    public void setCo2Takeover(boolean takeover) {
        this.co2Takeover = takeover;
    }

    /** Advances the harmful-CO2 clock. Returns true on the ticks where a hurt is due. */
    public boolean tickCo2Harm() {
        if (++this.co2Timer >= Tuning.CO2_DAMAGE_INTERVAL) {
            this.co2Timer = 0;
            return true;
        }
        return false;
    }

    public void resetCo2Harm() {
        this.co2Timer = 0;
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
}

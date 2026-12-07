package com.redplanet.client;

import com.redplanet.network.OxygenSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * The local player's last known oxygen state, for drawing only.
 *
 * <p>Client-only, and never consulted for a gameplay decision — the server already made them all.
 *
 * <p>The state remembers which {@link ClientLevel} it arrived for. Leaving the Red Planet gives the
 * client a new level object and the server stops sending updates, so checking level identity is what
 * makes a stale gauge disappear on the way out rather than hanging around in another world.
 */
public final class ClientOxygenState {
    private ClientOxygenState() {}

    private static ClientLevel level;
    private static int oxygen;
    private static int max;
    private static int airFlags;
    private static int pressure;
    private static int o2;
    private static int co2;
    private static int tank = -1;
    private static int tankMax;
    private static int suitFlags;

    public static void accept(OxygenSyncPayload payload) {
        level = Minecraft.getInstance().level;
        oxygen = payload.oxygen();
        max = payload.max();
        airFlags = payload.airFlags();
        pressure = payload.pressure();
        o2 = payload.o2();
        co2 = payload.co2();
        tank = payload.tank();
        tankMax = payload.tankMax();
        suitFlags = payload.suitFlags();
    }

    /** Whether a suit chest piece with a tank is worn. */
    public static boolean hasTank() {
        return tank >= 0 && tankMax > 0;
    }

    /** The suit's air, in the tank or tanks together (twin tanks sync both as one). */
    public static int tankAmount() {
        return Math.max(tank, 0);
    }

    public static float tankFraction() {
        return hasTank() ? (float) tank / tankMax : 0.0F;
    }

    /** All four suit pieces worn — the tank only feeds a complete suit. */
    public static boolean suitComplete() {
        return (suitFlags & OxygenSyncPayload.SUIT_COMPLETE) != 0;
    }

    /** A worn piece is broken: the tank drains faster. */
    public static boolean suitBreached() {
        return (suitFlags & OxygenSyncPayload.SUIT_BREACHED) != 0;
    }

    /** The suit has taken over from room air because of the CO2. */
    public static boolean suitOnCo2() {
        return (suitFlags & OxygenSyncPayload.SUIT_CO2) != 0;
    }

    /** Whether there is a current reading worth drawing. */
    public static boolean hasState() {
        Minecraft minecraft = Minecraft.getInstance();
        return level != null && level == minecraft.level && max > 0;
    }

    public static int oxygen() {
        return oxygen;
    }

    public static int max() {
        return max;
    }

    /** In a closed space rather than outdoors: the storm is drawn softened. */
    public static boolean sheltered() {
        return (airFlags & OxygenSyncPayload.AIR_ENCLOSED) != 0;
    }

    /** Somewhere with a real atmosphere. */
    public static boolean atmosphere() {
        return (airFlags & OxygenSyncPayload.AIR_ATMOSPHERE) != 0;
    }

    /** Total pressure where the player stands, as a fraction of full. */
    public static float pressure() {
        return pressure / 1000.0F;
    }

    /** O2 pressure where the player stands, as a fraction of full. */
    public static float o2Pressure() {
        return o2 / 1000.0F;
    }

    /** How much of the air where the player stands is CO2, as a fraction. */
    public static float co2Fraction() {
        return co2 / 10000.0F;
    }

    public static float fraction() {
        return max <= 0 ? 0.0F : (float) oxygen / max;
    }

    /** Drops the reading, e.g. on disconnect. */
    public static void clear() {
        level = null;
        oxygen = 0;
        max = 0;
        airFlags = 0;
        pressure = 0;
        o2 = 0;
        co2 = 0;
        tank = -1;
        tankMax = 0;
        suitFlags = 0;
    }
}

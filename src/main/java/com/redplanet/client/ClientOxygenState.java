package com.redplanet.client;

import com.redplanet.habitat.RoomState;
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
    private static RoomState room = RoomState.OPEN;

    public static void accept(OxygenSyncPayload payload) {
        level = Minecraft.getInstance().level;
        oxygen = payload.oxygen();
        max = payload.max();
        room = payload.room();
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

    public static RoomState room() {
        return room;
    }

    public static float fraction() {
        return max <= 0 ? 0.0F : (float) oxygen / max;
    }

    /** Drops the reading, e.g. on disconnect. */
    public static void clear() {
        level = null;
        oxygen = 0;
        max = 0;
        room = RoomState.OPEN;
    }
}

package com.redplanet.client;

import com.redplanet.network.StormSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * The dust storm as this client last heard it, for drawing only.
 *
 * <p>The server sends a new intensity about once a second while a storm builds or fades; this eases
 * toward it every client tick so the fog never visibly steps. Like {@link ClientOxygenState}, it
 * remembers the level it arrived for, so leaving the planet drops it.
 */
public final class ClientStormState {
    private ClientStormState() {}

    /** How far the shown intensity moves toward the server's each tick. A 0-to-1 swing takes ~2.5 s. */
    private static final float EASE_PER_TICK = 0.02F;

    private static ClientLevel level;
    private static float target;
    private static float shown;
    private static float shownBefore;

    public static void accept(StormSyncPayload payload) {
        ClientLevel current = Minecraft.getInstance().level;
        if (level != current) {
            // Arriving fresh: start at the real value rather than easing in from clear skies.
            shown = shownBefore = payload.intensity();
        }
        level = current;
        target = payload.intensity();
    }

    /** Called once per client tick. */
    static void tick() {
        shownBefore = shown;
        if (!isCurrent()) {
            shown = shownBefore = target = 0.0F;
            return;
        }
        float delta = target - shown;
        shown += Math.copySign(Math.min(Math.abs(delta), EASE_PER_TICK), delta);
    }

    /** The intensity to draw this frame, 0 to 1. */
    public static float intensity(float partialTick) {
        return isCurrent() ? shownBefore + (shown - shownBefore) * partialTick : 0.0F;
    }

    private static boolean isCurrent() {
        return level != null && level == Minecraft.getInstance().level;
    }
}

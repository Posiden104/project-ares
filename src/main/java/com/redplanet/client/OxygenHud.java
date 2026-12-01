package com.redplanet.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The oxygen gauge: two vertical bars on the left of the screen, filling from the bottom.
 *
 * <ul>
 *   <li>The wide bar is the suit's O2 tank, shown whenever the worn chest piece has one fitted. Grey
 *       when the suit is incomplete (the tank feeds nothing), with a small cracked mark above it when
 *       a piece is broken (the tank drains twice as fast).
 *   <li>The thin bar just right of it is the player's own lungs, about 30 seconds of air, shown only
 *       while they are not full.
 * </ul>
 * Both turn amber, then red, as they run low. There are no numbers, and nothing about the room: the
 * air monitors are for that.
 *
 * <p>Drawn with filled rectangles rather than a texture, so it ships no art.
 */
public final class OxygenHud {
    private OxygenHud() {}

    private static final int LEFT = 6;
    private static final int TANK_WIDTH = 6;
    private static final int LUNG_WIDTH = 2;
    private static final int GAP = 2;
    private static final int HEIGHT = 64;

    private static final int COLOUR_FRAME = 0xFF000000;
    private static final int COLOUR_TRACK = 0x80000000;
    private static final int COLOUR_OK = 0xFF4FC3F7;
    private static final int COLOUR_TANK = 0xFFB3E5FC;
    private static final int COLOUR_LOW = 0xFFFFB300;
    private static final int COLOUR_CRITICAL = 0xFFE53935;
    /** A tank in an incomplete suit feeds nothing: drawn grey. */
    private static final int COLOUR_IDLE_TANK = 0xFF8A8F96;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        // Creative and spectator players are exempt server-side; hiding the gauge here keeps a last
        // reading from lingering after a gamemode change.
        if (minecraft.player.isCreative() || minecraft.player.isSpectator() || !ClientOxygenState.hasState()) {
            return;
        }

        int top = (graphics.guiHeight() - HEIGHT) / 2;
        int tankLeft = LEFT;
        int lungLeft = LEFT + TANK_WIDTH + GAP;

        if (ClientOxygenState.hasTank()) {
            float tank = ClientOxygenState.tankFraction();
            int colour = !ClientOxygenState.suitComplete() ? COLOUR_IDLE_TANK : colourFor(tank, COLOUR_TANK);
            bar(graphics, tankLeft, top, TANK_WIDTH, tank, colour);
            if (ClientOxygenState.suitComplete() && ClientOxygenState.suitBreached()) {
                crack(graphics, tankLeft + TANK_WIDTH / 2 - 3, top - 10);
            }
        }

        float lungs = ClientOxygenState.fraction();
        if (lungs < 0.999F) {
            bar(graphics, lungLeft, top, LUNG_WIDTH, lungs, colourFor(lungs, COLOUR_OK));
        }
    }

    /** A framed vertical bar filled from the bottom. */
    private static void bar(GuiGraphics graphics, int left, int top, int width, float fraction, int colour) {
        graphics.fill(left - 1, top - 1, left + width + 1, top + HEIGHT + 1, COLOUR_FRAME);
        graphics.fill(left, top, left + width, top + HEIGHT, COLOUR_TRACK);
        int filled = Math.round(HEIGHT * Math.max(0.0F, Math.min(1.0F, fraction)));
        if (filled > 0) {
            graphics.fill(left, top + HEIGHT - filled, left + width, top + HEIGHT, colour);
        }
    }

    /** A small red crack, drawn pixel by pixel: a broken suit piece. */
    private static void crack(GuiGraphics graphics, int left, int top) {
        int[][] pixels = {{3, 0}, {3, 1}, {2, 2}, {2, 3}, {3, 3}, {4, 4}, {4, 5}, {3, 6}, {1, 2}, {5, 4}, {0, 1}, {6, 5}};
        for (int[] p : pixels) {
            graphics.fill(left + p[0] - 1, top + p[1] - 1, left + p[0] + 2, top + p[1] + 2, COLOUR_FRAME);
        }
        for (int[] p : pixels) {
            graphics.fill(left + p[0], top + p[1], left + p[0] + 1, top + p[1] + 1, COLOUR_CRITICAL);
        }
    }

    private static int colourFor(float fraction, int ok) {
        if (fraction <= 0.15F) {
            return COLOUR_CRITICAL;
        }
        return fraction <= 0.35F ? COLOUR_LOW : ok;
    }
}

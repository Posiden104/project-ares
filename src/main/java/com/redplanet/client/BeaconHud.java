package com.redplanet.client;

import com.redplanet.network.BeaconMarkersPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Signal beacon markers: a small diamond low on the screen, above the action bar (and above the visor
 * compass, if worn), for each beacon in range, placed
 * by its bearing from where the player is looking, with the distance under it. A beacon behind the
 * player sits at the edge of the strip on the side to turn toward, as an arrow.
 *
 * <p>The list comes from the server every couple of seconds ({@link BeaconMarkersPayload}) and holds
 * only beacons whose range reaches the player.
 */
public final class BeaconHud {
    private BeaconHud() {}

    private static List<BlockPos> beacons = List.of();

    /** The markers' height: the diamond, then the distance under it. */
    private static final int HEIGHT = 18;
    /** Degrees either side of straight ahead that the strip shows. */
    private static final float SPAN = 70.0F;
    private static final int COLOUR = 0xFFFFB74D;
    private static final int COLOUR_SHADOW = 0xC0000000;

    public static void accept(BeaconMarkersPayload payload) {
        beacons = payload.beacons();
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || beacons.isEmpty()) {
            return;
        }
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        // Low on the screen, just above the action bar, or above the visor compass while it shows.
        int top = CompassHud.markerFloor(graphics.guiHeight()) - HEIGHT;
        double px = Mth.lerp(partial, minecraft.player.xo, minecraft.player.getX());
        double pz = Mth.lerp(partial, minecraft.player.zo, minecraft.player.getZ());
        float yaw = minecraft.player.getViewYRot(partial);
        int centre = graphics.guiWidth() / 2;
        int half = Math.min(graphics.guiWidth() / 2 - 24, 160);
        for (BlockPos pos : beacons) {
            double dx = pos.getX() + 0.5 - px;
            double dz = pos.getZ() + 0.5 - pz;
            // Minecraft's yaw: 0 is south (+z), 90 is west (-x).
            float bearing = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
            float off = Mth.wrapDegrees(bearing - yaw);
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            if (Math.abs(off) <= SPAN) {
                int x = centre + Math.round(off / SPAN * half);
                diamond(graphics, x, top);
                Component label = Component.translatable("hud.redplanet.beacon.distance", distance);
                int width = minecraft.font.width(label);
                graphics.drawString(minecraft.font, label, x - width / 2, top + 9, COLOUR, true);
            } else {
                arrow(graphics, off > 0 ? centre + half : centre - half, top, off > 0);
            }
        }
    }

    /** A 7-pixel diamond with a dark outline. */
    private static void diamond(GuiGraphics graphics, int x, int top) {
        for (int row = 0; row < 7; row++) {
            int reach = row <= 3 ? row : 6 - row;
            graphics.fill(x - reach - 1, top + row, x + reach + 2, top + row + 1, COLOUR_SHADOW);
        }
        for (int row = 1; row < 6; row++) {
            int reach = (row <= 3 ? row : 6 - row) - 1;
            graphics.fill(x - reach, top + row, x + reach + 1, top + row + 1, COLOUR);
        }
    }

    /** A small arrowhead pointing left or right, for a beacon off the strip. */
    private static void arrow(GuiGraphics graphics, int x, int top, boolean right) {
        for (int col = 0; col < 4; col++) {
            int reach = 3 - col;
            int at = right ? x + col : x - col;
            graphics.fill(at, top + 3 - reach, at + 1, top + 4 + reach, COLOUR);
        }
    }
}

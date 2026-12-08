package com.redplanet.client;

import com.redplanet.item.SuitUpgrade;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * The visor compass helmet upgrade: a compass strip low on the screen, just above where action-bar
 * messages appear over the health and hunger bars, the eight points placed by their bearing from where the
 * player looks, with the heading and block coordinates under it. Signal beacon markers ({@link BeaconHud})
 * sit just above it while it shows, and in its place when it doesn't.
 */
public final class CompassHud {
    private CompassHud() {}

    /**
     * Where action-bar messages start, counted up from the bottom of the screen: vanilla draws them 68
     * above the bottom, centred on a 9-high line. The strip stays above that, with a gap.
     */
    private static final int ACTION_BAR_TOP = 72 + 2;
    /** The strip's height: the points row, the centre mark, then the readout line. */
    private static final int HEIGHT = 22;
    /** Degrees either side of straight ahead the strip shows: the same as the beacon markers. */
    private static final float SPAN = 70.0F;
    private static final int COLOUR = 0xFF7FE8F0;
    private static final int MAJOR = 0xFFFFFFFF;
    private static final int TICK = 0x9067C8D0;
    private static final String[] POINTS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    /** Whether the strip is showing: a helmet with the compass worn, and the HUD on. */
    public static boolean shown() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && !minecraft.options.hideGui
                && SuitUpgrade.has(minecraft.player.getItemBySlot(EquipmentSlot.HEAD), SuitUpgrade.HUD_COMPASS);
    }

    /** The strip's top edge on a screen this high. */
    public static int top(int guiHeight) {
        return guiHeight - ACTION_BAR_TOP - HEIGHT;
    }

    /**
     * The lowest point the HUD markers above the action bar may reach: just above the compass while it
     * shows, otherwise just above the action bar.
     */
    public static int markerFloor(int guiHeight) {
        return shown() ? top(guiHeight) - 3 : guiHeight - ACTION_BAR_TOP;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!shown()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        float yaw = minecraft.player.getViewYRot(partial);
        int centre = graphics.guiWidth() / 2;
        int half = Math.min(graphics.guiWidth() / 2 - 24, 160);
        int y = top(graphics.guiHeight());
        // Ticks every 15 degrees, letters every 45. Minecraft's yaw: 0 is south, 90 west, 180 north.
        for (int bearing = 0; bearing < 360; bearing += 15) {
            float off = Mth.wrapDegrees(bearing - yaw);
            if (Math.abs(off) > SPAN) {
                continue;
            }
            int x = centre + Math.round(off / SPAN * half);
            if (bearing % 45 == 0) {
                String point = POINTS[bearing / 45];
                int width = minecraft.font.width(point);
                graphics.drawString(minecraft.font, point, x - width / 2, y, point.length() == 1 ? MAJOR : COLOUR, true);
            } else {
                graphics.fill(x, y + 2, x + 1, y + 6, TICK);
            }
        }
        // The heading under the centre mark, then where the player stands.
        graphics.fill(centre, y + 9, centre + 1, y + 11, MAJOR);
        int heading = Math.floorMod(Math.round(yaw) + 180, 360);
        Component readout = Component.translatable("hud.redplanet.compass.readout", heading,
                minecraft.player.getBlockX(), minecraft.player.getBlockY(), minecraft.player.getBlockZ());
        int width = minecraft.font.width(readout);
        graphics.drawString(minecraft.font, readout, centre - width / 2, y + 13, COLOUR, true);
    }
}

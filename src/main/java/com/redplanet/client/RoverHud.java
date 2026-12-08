package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.rover.RoverEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The rover's dashboard, on the right of the screen while riding: battery, air tank, hull, speed and
 * headlights. The way home is the signal beacon marker along the top ({@link BeaconHud}).
 */
public final class RoverHud {
    private RoverHud() {}

    private static final int WIDTH = 84;
    private static final int BAR = 46;
    private static final int COLOUR_PANEL = 0xA0101418;
    private static final int COLOUR_TRACK = 0xFF30353B;
    private static final int COLOUR_POWER = 0xFFFFD54F;
    private static final int COLOUR_AIR = 0xFF4FC3F7;
    private static final int COLOUR_HULL = 0xFF9CCC65;
    private static final int COLOUR_FUEL = 0xFFFF8A50;
    private static final int COLOUR_TEXT = 0xFFE0E0E0;
    private static final int COLOUR_DIM = 0xFF8A8F96;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui
                || !(minecraft.player.getVehicle() instanceof RoverEntity rover)) {
            return;
        }
        Font font = minecraft.font;
        int left = graphics.guiWidth() - WIDTH - 6;
        int top = graphics.guiHeight() / 2 + 8;
        boolean charging = rover.charging();
        boolean fuelCell = rover.has(com.redplanet.rover.RoverUpgrade.FUEL_CELL);
        boolean solar = rover.solarPeak() > 0;
        int height = 64 + (charging ? 10 : 0) + (fuelCell ? 12 : 0) + (solar ? 10 : 0) - (rover.airCapacity() > 0 ? 0 : 12);
        graphics.fill(left, top, left + WIDTH, top + height, COLOUR_PANEL);

        int y = top + 4;
        y = row(graphics, font, left, y, "hud.redplanet.rover.power", rover.energy() / (float) Math.max(1, rover.batteryCapacity()), COLOUR_POWER);
        if (rover.airCapacity() > 0) {
            y = row(graphics, font, left, y, "hud.redplanet.rover.air", rover.air() / (float) rover.airCapacity(), COLOUR_AIR);
        }
        y = row(graphics, font, left, y, "hud.redplanet.rover.hull", rover.getHealth() / rover.getMaxHealth(), COLOUR_HULL);
        if (fuelCell) {
            com.redplanet.gas.Gas gas = rover.fuelGas();
            y = row(graphics, font, left, y, "hud.redplanet.rover.fuel", (float) (rover.fuel() / Tuning.ROVER_FUEL_CAPACITY),
                    gas == com.redplanet.gas.Gas.H2 ? 0xFFE0F0FF : COLOUR_FUEL);
        }
        if (solar) {
            int dust = rover.dust();
            graphics.drawString(font, Component.translatable(dust == 0 ? "hud.redplanet.rover.panel_clean"
                    : "hud.redplanet.rover.panel_dusty", dust), left + 4, y, dust == 0 ? COLOUR_DIM : 0xFFE0A050, false);
            y += 10;
        }

        double speed = Math.sqrt(Mth.square(rover.getX() - rover.xo) + Mth.square(rover.getZ() - rover.zo)) * 20.0;
        graphics.drawString(font, Component.translatable("hud.redplanet.rover.speed", String.format("%.1f", speed)),
                left + 4, y + 1, COLOUR_TEXT, false);
        Component lights = Component.translatable(rover.lightsOn() ? "hud.redplanet.rover.lights_on" : "hud.redplanet.rover.lights_off");
        graphics.drawString(font, lights, left + 4, y + 11,
                rover.lightsShining() ? COLOUR_POWER : COLOUR_DIM, false);
        if (charging) {
            // Blinks gently while a pad fills it.
            boolean bright = (minecraft.level.getGameTime() / 10) % 2 == 0;
            graphics.drawString(font, Component.translatable("hud.redplanet.rover.charging"), left + 4, y + 21,
                    bright ? COLOUR_AIR : 0xFF2A8DB8, false);
        }
    }

    /** A label and a bar with its percentage; returns where the next row starts. */
    private static int row(GuiGraphics graphics, Font font, int left, int y, String label, float fraction, int colour) {
        fraction = Mth.clamp(fraction, 0.0F, 1.0F);
        graphics.drawString(font, Component.translatable(label), left + 4, y, COLOUR_TEXT, false);
        int barLeft = left + WIDTH - 4 - BAR;
        graphics.fill(barLeft, y + 1, barLeft + BAR, y + 7, COLOUR_TRACK);
        int filled = Math.round(BAR * fraction);
        int shown = fraction < 0.1F ? 0xFFE53935 : colour;
        graphics.fill(barLeft, y + 1, barLeft + filled, y + 7, shown);
        return y + 12;
    }
}

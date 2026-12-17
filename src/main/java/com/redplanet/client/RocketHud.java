package com.redplanet.client;

import com.redplanet.mainframe.Route;
import com.redplanet.rocket.RocketEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The rocket's panel, on the right of the screen while seated: both propellant tanks against what a launch
 * burns, the course plot, and what to do next. The countdown is drawn large in the middle.
 */
public final class RocketHud {
    private RocketHud() {}

    private static final int WIDTH = 120;
    private static final int BAR = 60;
    private static final int COLOUR_PANEL = 0xA0101418;
    private static final int COLOUR_TRACK = 0xFF30353B;
    private static final int COLOUR_METHANE = 0xFFFF8A50;
    private static final int COLOUR_OXYGEN = 0xFF4FC3F7;
    private static final int COLOUR_MARK = 0xFFFFFFFF;
    private static final int COLOUR_TEXT = 0xFFE0E0E0;
    private static final int COLOUR_DIM = 0xFF8A8F96;
    private static final int COLOUR_GOOD = 0xFF9CCC65;
    private static final int COLOUR_WARN = 0xFFFFB74D;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui
                || !(minecraft.player.getVehicle() instanceof RocketEntity rocket)) {
            return;
        }
        Font font = minecraft.font;
        int left = graphics.guiWidth() - WIDTH - 6;
        int top = graphics.guiHeight() / 2 - 30;
        // Two more rows than the tanks and status when they have something to say.
        String site = rocket.landingSite().getString();
        int rows = 5 + (site.isEmpty() ? 0 : 1) + (rocket.idle() ? 1 : 0);
        graphics.fill(left, top, left + WIDTH, top + 10 + rows * 12, COLOUR_PANEL);
        int y = top + 4;
        graphics.drawString(font, rocket.getName(), left + 4, y,
                COLOUR_TEXT, false);
        y += 12;
        y = bar(graphics, font, left, y, "hud.redplanet.rocket.methane", rocket.methane(), rocket.methaneCapacity(),
                rocket.methaneForLaunch(), COLOUR_METHANE);
        if (rocket.oxygenCapacity() > 0.0) {
            y = bar(graphics, font, left, y, "hud.redplanet.rocket.oxygen", rocket.oxygen(), rocket.oxygenCapacity(),
                    rocket.oxygenForLaunch(), COLOUR_OXYGEN);
        } else {
            graphics.drawString(font, Component.translatable("hud.redplanet.rocket.nuclear"), left + 4, y, COLOUR_GOOD, false);
            y += 12;
        }
        Route route = rocket.route();
        graphics.drawString(font, route == null ? Component.translatable("hud.redplanet.rocket.no_plot")
                : route.title(), left + 4, y, route == null ? COLOUR_WARN : COLOUR_TEXT, false);
        y += 12;
        if (!site.isEmpty()) {
            String line = Component.translatable("hud.redplanet.rocket.site", site).getString();
            graphics.drawString(font, font.plainSubstrByWidth(line, WIDTH - 8), left + 4, y, COLOUR_OXYGEN, false);
            y += 12;
        }
        Component status;
        int colour;
        switch (rocket.state()) {
            case RocketEntity.COUNTDOWN -> {
                status = Component.translatable("hud.redplanet.rocket.abort", Component.keybind("key.redplanet.launch"));
                colour = COLOUR_WARN;
            }
            case RocketEntity.CLIMBING -> {
                status = Component.translatable("hud.redplanet.rocket.climbing", Mth.floor(rocket.getY()));
                colour = COLOUR_GOOD;
            }
            case RocketEntity.LANDING -> {
                if (rocket.reentry() > 0.0F) {
                    status = Component.translatable("hud.redplanet.rocket.reentry", Mth.floor(rocket.getY()));
                    colour = COLOUR_WARN;
                    break;
                }
                status = Component.translatable(com.redplanet.RedPlanetDimensions.isMoon(rocket.level().dimension())
                        ? "hud.redplanet.rocket.landing_burn" : "hud.redplanet.rocket.landing", Mth.floor(rocket.getY()));
                colour = COLOUR_OXYGEN;
            }
            default -> {
                status = Component.translatable("hud.redplanet.rocket.ready", Component.keybind("key.redplanet.launch"));
                colour = COLOUR_DIM;
            }
        }
        graphics.drawString(font, status, left + 4, y, colour, false);
        if (rocket.idle()) {
            graphics.drawString(font, Component.translatable("hud.redplanet.rocket.plan",
                    Component.keybind("key.redplanet.flight_plan")), left + 4, y + 12, COLOUR_DIM, false);
        }

        if (rocket.state() == RocketEntity.COUNTDOWN) {
            int seconds = (rocket.countdownLeft() + 19) / 20;
            String text = "T-" + seconds;
            graphics.pose().pushPose();
            graphics.pose().translate(graphics.guiWidth() / 2.0F, graphics.guiHeight() / 2.0F - 50.0F, 0.0F);
            graphics.pose().scale(4.0F, 4.0F, 1.0F);
            graphics.drawString(font, text, -font.width(text) / 2, 0, seconds <= 3 ? 0xFFFF5252 : 0xFFFFD54F, true);
            graphics.pose().popPose();
        }
    }

    /** A label and a tank bar with a white tick at what one launch burns; returns where the next row starts. */
    private static int bar(GuiGraphics graphics, Font font, int left, int y, String label, double amount, double capacity,
            double launch, int colour) {
        graphics.drawString(font, Component.translatable(label), left + 4, y, COLOUR_TEXT, false);
        int barLeft = left + WIDTH - 4 - BAR;
        graphics.fill(barLeft, y + 1, barLeft + BAR, y + 7, COLOUR_TRACK);
        float fraction = capacity <= 0 ? 0.0F : (float) Mth.clamp(amount / capacity, 0.0, 1.0);
        graphics.fill(barLeft, y + 1, barLeft + Math.round(BAR * fraction), y + 7, amount + 1.0E-6 >= launch ? colour : 0xFFE53935);
        int mark = barLeft + (int) Math.round(BAR * Mth.clamp(launch / capacity, 0.0, 1.0));
        graphics.fill(mark, y, mark + 1, y + 8, COLOUR_MARK);
        return y + 12;
    }
}

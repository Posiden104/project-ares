package com.redplanet.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The oxygen gauge.
 *
 * <p>Drawn with filled rectangles rather than a texture so M1 ships no art; a proper sprite comes
 * with the rest of the HUD pass.
 */
public final class OxygenHud {
    private OxygenHud() {}

    private static final int BAR_WIDTH = 80;
    private static final int BAR_HEIGHT = 5;
    /** Distance above the bottom of the screen, clear of the hotbar and the health/food rows. */
    private static final int BOTTOM_OFFSET = 62;

    private static final int COLOUR_FRAME = 0xFF000000;
    private static final int COLOUR_TRACK = 0x80000000;
    private static final int COLOUR_OK = 0xFF4FC3F7;
    private static final int COLOUR_LOW = 0xFFFFB300;
    private static final int COLOUR_CRITICAL = 0xFFE53935;
    private static final int COLOUR_TEXT = 0xFFFFFFFF;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        // Creative and spectator players are exempt server-side, so they get no updates; hiding the
        // gauge here keeps a last reading from lingering after a gamemode change.
        if (minecraft.player.isCreative() || minecraft.player.isSpectator()) {
            return;
        }
        if (!ClientOxygenState.hasState()) {
            return;
        }

        float fraction = ClientOxygenState.fraction();
        int left = (graphics.guiWidth() - BAR_WIDTH) / 2;
        int top = graphics.guiHeight() - BOTTOM_OFFSET;

        // Frame, then track, then the fill, so the bar keeps a readable edge over any background.
        graphics.fill(left - 1, top - 1, left + BAR_WIDTH + 1, top + BAR_HEIGHT + 1, COLOUR_FRAME);
        graphics.fill(left, top, left + BAR_WIDTH, top + BAR_HEIGHT, COLOUR_TRACK);

        int filled = Math.round(BAR_WIDTH * Math.max(0.0F, Math.min(1.0F, fraction)));
        if (filled > 0) {
            graphics.fill(left, top, left + filled, top + BAR_HEIGHT, colourFor(fraction));
        }

        int percent = Math.round(fraction * 100.0F);
        Component label = switch (ClientOxygenState.room()) {
            case OPEN -> Component.translatable("hud.redplanet.oxygen", percent);
            case SEALED -> Component.translatable("hud.redplanet.oxygen.sealed", percent);
            case PRESSURISED -> Component.translatable("hud.redplanet.oxygen.pressurised", percent);
        };
        int labelWidth = minecraft.font.width(label);
        graphics.drawString(
                minecraft.font, label, (graphics.guiWidth() - labelWidth) / 2, top - 11, COLOUR_TEXT, true);
    }

    private static int colourFor(float fraction) {
        if (fraction <= 0.15F) {
            return COLOUR_CRITICAL;
        }
        return fraction <= 0.35F ? COLOUR_LOW : COLOUR_OK;
    }
}

package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;

import java.util.Locale;

/**
 * Drawing for the little LCD screens on the air monitors and O2 tanks: lit text laid onto a face,
 * and the safe/warning/danger colours the monitors share.
 */
public final class Lcd {
    private Lcd() {}

    public static final int SAFE = 0xFF5CFF7A;
    public static final int WARNING = 0xFFFFB300;
    public static final int DANGER = 0xFFFF4A3D;
    /** Labels and secondary readings. */
    public static final int DIM = 0xFF9FD8B0;

    /** The colour for a reading: the worse of what the O2 pressure and the CO2 say. */
    public static int status(boolean atmosphere, float o2, float co2) {
        if (atmosphere) {
            return SAFE;
        }
        if (o2 < 0.40F || co2 >= 0.04F) {
            return DANGER;
        }
        if (o2 < 0.70F || co2 >= 0.02F) {
            return WARNING;
        }
        return SAFE;
    }

    public static String percent(float fraction) {
        return Math.round(fraction * 100.0F) + "%";
    }

    public static String percentOneDecimal(float fraction) {
        return String.format(Locale.ROOT, "%.1f%%", fraction * 100.0F);
    }

    /**
     * Draws a line of text centred on the pose's origin, {@code height} tall (in the pose's units),
     * lit at full brightness. The pose must face the viewer along +z.
     */
    public static void centred(PoseStack pose, MultiBufferSource buffers, String text, float y, float height, int colour) {
        Font font = Minecraft.getInstance().font;
        float scale = height / font.lineHeight;
        pose.pushPose();
        pose.translate(0.0F, y, 0.0F);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2.0F, 0.0F, colour, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** The largest height for {@code text} that still fits {@code width}, capped at {@code height}. */
    public static float fit(String text, float width, float height) {
        Font font = Minecraft.getInstance().font;
        float widthAtHeight = font.width(text) * height / font.lineHeight;
        return widthAtHeight <= width ? height : height * width / widthAtHeight;
    }
}

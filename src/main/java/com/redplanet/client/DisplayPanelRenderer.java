package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.redplanet.display.DisplayPanelBlock;
import com.redplanet.display.DisplayPanelBlockEntity;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * A display screen's contents, drawn by its master panel across the whole screen: the title, then each
 * line, its label on the left and its value on the right, with a bar or a graph under them, or the
 * value big. Rows share the screen's height, a big value or a graph taking three; text shrinks to fit
 * the width. A lit alert blinks.
 */
public class DisplayPanelRenderer implements BlockEntityRenderer<DisplayPanelBlockEntity> {
    /** The frame round the screen's outside edge, in blocks. */
    private static final float MARGIN = 2.0F / 16.0F;
    /** The tallest a row gets, in blocks. */
    private static final float MAX_ROW = 0.75F;
    private static final int TITLE = 0xFFE8F4FF;
    private static final int BAR_BACK = 0xFF1C2A22;
    /** A lit alert's colour between blinks. */
    private static final int ALERT_DIM = 0xFF5A1C18;

    public DisplayPanelRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(DisplayPanelBlockEntity panel, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        if (!panel.isMaster()) {
            return;
        }
        Direction facing = panel.getBlockState().getValue(DisplayPanelBlock.FACING);
        float width = panel.width();
        float height = panel.height();
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        // Turned so the screen faces +z, +x to the viewer's right; its face is 2 pixels out from the wall.
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0.0F, 0.0F, -0.5F + 2.0F / 16.0F + 0.002F);

        float left = -0.5F + MARGIN;
        float right = width - 0.5F - MARGIN;
        float top = 0.5F - MARGIN;
        float bottom = 0.5F - height + MARGIN;
        float innerWidth = right - left;

        List<DisplayPanelBlockEntity.Shown> lines = panel.shown();
        boolean titled = !panel.title().isEmpty();
        int rows = lines.size() + (titled ? 1 : 0);
        if (rows == 0) {
            float row = Math.min(MAX_ROW, (top - bottom) / 3.0F);
            String hint = Component.translatable("display.redplanet.empty").getString();
            drawCentred(pose, buffers, hint, (left + right) / 2.0F, (top + bottom) / 2.0F + row * 0.3F,
                    fit(hint, innerWidth, row * 0.6F), Lcd.DIM);
            pose.popPose();
            return;
        }
        float weights = titled ? 1.0F : 0.0F;
        for (DisplayPanelBlockEntity.Shown line : lines) {
            weights += weight(line);
        }
        float unit = Math.min(MAX_ROW, (top - bottom) / weights);
        float y = top;
        if (titled) {
            String title = panel.title();
            drawCentred(pose, buffers, title, (left + right) / 2.0F, y - unit * 0.15F, fit(title, innerWidth, unit * 0.7F), TITLE);
            y -= unit;
        }
        // Lit alerts blink, twice a second.
        boolean blink = panel.getLevel() != null && (panel.getLevel().getGameTime() / 10) % 2 == 0;
        Font font = Minecraft.getInstance().font;
        for (DisplayPanelBlockEntity.Shown line : lines) {
            String label = line.label().isEmpty()
                    ? Component.translatable("display.redplanet.reading." + line.reading()).getString()
                    : line.label();
            int colour = line.alerting() && !blink ? ALERT_DIM : line.colour();
            float row = unit * weight(line);
            if (line.style() == DisplayPanelBlockEntity.STYLE_BIG) {
                // The label small along the top, the value as big as fits under it.
                float labelHeight = Math.min(unit * 0.55F, fit(label, innerWidth, unit * 0.55F));
                drawLeft(pose, buffers, label, left, y - unit * 0.1F, labelHeight, Lcd.DIM);
                float valueTop = y - unit * 0.75F;
                float valueHeight = fit(line.text(), innerWidth, (row - unit * 0.85F) * 0.85F);
                drawCentred(pose, buffers, line.text(), (left + right) / 2.0F, valueTop, valueHeight, colour);
                y -= row;
                continue;
            }
            boolean bar = line.style() == DisplayPanelBlockEntity.STYLE_BAR && line.fraction() >= 0.0F;
            boolean graph = line.style() == DisplayPanelBlockEntity.STYLE_GRAPH;
            float textHeight = unit * (bar ? 0.45F : graph ? 0.55F : 0.7F);
            float gap = textHeight;
            float needed = (font.width(label) + font.width(line.text())) * textHeight / font.lineHeight + gap;
            if (needed > innerWidth) {
                textHeight *= innerWidth / needed;
            }
            float textTop = y - unit * 0.12F;
            drawLeft(pose, buffers, label, left, textTop, textHeight, Lcd.DIM);
            drawRight(pose, buffers, line.text(), right, textTop, textHeight, colour);
            if (bar) {
                float barTop = y - unit * 0.62F;
                float barBottom = y - unit * 0.9F;
                quad(pose, buffers, left, barBottom, right, barTop, BAR_BACK, 0.0003F);
                float filled = left + (right - left) * Math.max(0.0F, Math.min(1.0F, line.fraction()));
                if (filled > left) {
                    // A little further out than the back, so the two don't fight.
                    quad(pose, buffers, left, barBottom, filled, barTop, colour, 0.0008F);
                }
            } else if (graph) {
                graph(pose, buffers, line, left, right, y - row + unit * 0.1F, y - unit * 0.75F, colour);
            }
            y -= row;
        }
        pose.popPose();
    }

    /** How many rows' height a line takes: big values and graphs take three. */
    private static float weight(DisplayPanelBlockEntity.Shown line) {
        return line.style() == DisplayPanelBlockEntity.STYLE_BIG || line.style() == DisplayPanelBlockEntity.STYLE_GRAPH
                ? 3.0F : 1.0F;
    }

    /**
     * A line's last few minutes as columns, newest on the right: fractions against the full height,
     * plain numbers between the lowest and highest of them.
     */
    private static void graph(PoseStack pose, MultiBufferSource buffers, DisplayPanelBlockEntity.Shown line, float left,
            float right, float bottom, float top, int colour) {
        if (top <= bottom) {
            return;
        }
        quad(pose, buffers, left, bottom, right, top, BAR_BACK, 0.0003F);
        List<Float> samples = line.history();
        if (samples.isEmpty()) {
            return;
        }
        float low = 0.0F;
        float high = 1.0F;
        if (!line.scaled()) {
            low = Float.MAX_VALUE;
            high = -Float.MAX_VALUE;
            for (float sample : samples) {
                low = Math.min(low, sample);
                high = Math.max(high, sample);
            }
            if (high - low < 1.0E-6F) {
                // Flat: draw it halfway up.
                low -= 1.0F;
                high += 1.0F;
            }
        }
        float column = (right - left) / com.redplanet.Tuning.DISPLAY_GRAPH_SAMPLES;
        float x = right - column * samples.size();
        for (float sample : samples) {
            float level = Math.max(0.0F, Math.min(1.0F, (sample - low) / (high - low)));
            float columnTop = bottom + (top - bottom) * Math.max(level, 0.02F);
            quad(pose, buffers, x + column * 0.1F, bottom, x + column * 0.9F, columnTop, colour, 0.0008F);
            x += column;
        }
    }

    private static float fit(String text, float width, float height) {
        return Lcd.fit(text, width, height);
    }

    private static void drawCentred(PoseStack pose, MultiBufferSource buffers, String text, float x, float top,
            float height, int colour) {
        Font font = Minecraft.getInstance().font;
        draw(pose, buffers, text, x - font.width(text) * height / font.lineHeight / 2.0F, top, height, colour);
    }

    private static void drawLeft(PoseStack pose, MultiBufferSource buffers, String text, float x, float top, float height,
            int colour) {
        draw(pose, buffers, text, x, top, height, colour);
    }

    private static void drawRight(PoseStack pose, MultiBufferSource buffers, String text, float x, float top, float height,
            int colour) {
        Font font = Minecraft.getInstance().font;
        draw(pose, buffers, text, x - font.width(text) * height / font.lineHeight, top, height, colour);
    }

    /** Text with its top-left at ({@code x}, {@code top}), {@code height} tall, lit at full brightness. */
    private static void draw(PoseStack pose, MultiBufferSource buffers, String text, float x, float top, float height,
            int colour) {
        Font font = Minecraft.getInstance().font;
        float scale = height / font.lineHeight;
        pose.pushPose();
        pose.translate(x, top, 0.0F);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, 0.0F, 0.0F, colour, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** A flat lit rectangle {@code z} in front of the screen face, behind the text. */
    private static void quad(PoseStack pose, MultiBufferSource buffers, float x0, float y0, float x1, float y1, int colour,
            float z) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.textBackground());
        Matrix4f matrix = pose.last().pose();
        consumer.addVertex(matrix, x0, y0, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, x1, y0, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, x1, y1, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, x0, y1, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
    }

    /** The whole screen, not just the master's block, so it is drawn while any of it is in view. */
    @Override
    public AABB getRenderBoundingBox(DisplayPanelBlockEntity panel) {
        BlockPos pos = panel.getBlockPos();
        Direction right = DisplayPanelBlock.right(panel.getBlockState().getValue(DisplayPanelBlock.FACING));
        BlockPos far = pos.relative(right, panel.width() - 1).below(panel.height() - 1);
        return new AABB(pos).minmax(new AABB(far));
    }
}

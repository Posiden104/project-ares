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
 * line, its label on the left and its value on the right, or with a bar under them. Rows share the
 * screen's height evenly, up to a block each; text shrinks to fit the width.
 */
public class DisplayPanelRenderer implements BlockEntityRenderer<DisplayPanelBlockEntity> {
    /** The frame round the screen's outside edge, in blocks. */
    private static final float MARGIN = 2.0F / 16.0F;
    /** The tallest a row gets, in blocks. */
    private static final float MAX_ROW = 0.75F;
    private static final int TITLE = 0xFFE8F4FF;
    private static final int BAR_BACK = 0xFF1C2A22;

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
        float row = Math.min(MAX_ROW, (top - bottom) / rows);
        float y = top;
        if (titled) {
            String title = panel.title();
            drawCentred(pose, buffers, title, (left + right) / 2.0F, y - row * 0.15F, fit(title, innerWidth, row * 0.7F), TITLE);
            y -= row;
        }
        for (DisplayPanelBlockEntity.Shown line : lines) {
            String label = line.label().isEmpty()
                    ? Component.translatable("display.redplanet.reading." + line.reading()).getString()
                    : line.label();
            boolean bar = line.bar() && line.fraction() >= 0.0F;
            float textHeight = row * (bar ? 0.45F : 0.7F);
            Font font = Minecraft.getInstance().font;
            float gap = textHeight;
            float needed = (font.width(label) + font.width(line.text())) * textHeight / font.lineHeight + gap;
            if (needed > innerWidth) {
                textHeight *= innerWidth / needed;
            }
            float textTop = y - row * 0.12F;
            drawLeft(pose, buffers, label, left, textTop, textHeight, Lcd.DIM);
            drawRight(pose, buffers, line.text(), right, textTop, textHeight, line.colour());
            if (bar) {
                float barTop = y - row * 0.62F;
                float barBottom = y - row * 0.9F;
                quad(pose, buffers, left, barBottom, right, barTop, BAR_BACK, 0.0003F);
                float filled = left + (right - left) * Math.max(0.0F, Math.min(1.0F, line.fraction()));
                if (filled > left) {
                    // A little further out than the back, so the two don't fight.
                    quad(pose, buffers, left, barBottom, filled, barTop, line.colour(), 0.0008F);
                }
            }
            y -= row;
        }
        pose.popPose();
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

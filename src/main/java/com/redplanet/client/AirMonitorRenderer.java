package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.habitat.AirMonitorBlock;
import com.redplanet.habitat.AirMonitorBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * The wall air monitor's screen: O2 pressure large, CO2 and total pressure small beneath it, all in
 * the colour of the worse reading. Outdoors it reads "NO SEAL"; near the room size limit it warns.
 */
public class AirMonitorRenderer implements BlockEntityRenderer<AirMonitorBlockEntity> {
    /** The screen's width, in blocks: the panel's 14 pixels less the bezel. */
    private static final float WIDTH = 10.0F / 16.0F;

    public AirMonitorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(AirMonitorBlockEntity monitor, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        Direction facing = monitor.getBlockState().getValue(AirMonitorBlock.FACING);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        // Turned so the screen faces +z; its face is then 2 pixels out from the wall behind it.
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0.0F, 0.0F, -0.5F + 2.0F / 16.0F + 0.002F);

        int colour = Lcd.status(monitor.atmosphere(), monitor.o2Pressure(), monitor.co2Fraction());
        if (monitor.atmosphere()) {
            line(pose, buffers, "ATMOS", 3.5F, 3.0F, Lcd.SAFE);
        } else if (!monitor.enclosed()) {
            line(pose, buffers, "NO SEAL", 3.5F, 2.4F, Lcd.DANGER);
            line(pose, buffers, "O₂ 0%", 0.2F, 1.6F, Lcd.DANGER);
        } else {
            line(pose, buffers, "O₂ " + Lcd.percent(monitor.o2Pressure()), 4.0F, 3.0F, colour);
            line(pose, buffers, "CO₂ " + Lcd.percentOneDecimal(monitor.co2Fraction()), 0.2F, 1.6F, Lcd.DIM);
            line(pose, buffers, "TOTAL " + Lcd.percent(monitor.pressure()), -2.0F, 1.6F, Lcd.DIM);
            boolean blink = monitor.getLevel() == null || monitor.getLevel().getGameTime() / 10 % 2 == 0;
            if (monitor.leaking() && blink) {
                line(pose, buffers, "BREACH", -4.2F, 1.5F, Lcd.DANGER);
            } else if (monitor.nearSizeLimit() && blink) {
                line(pose, buffers, "SIZE LIMIT", -4.2F, 1.5F, Lcd.WARNING);
            }
        }
        pose.popPose();
    }

    /** One line, its top {@code top} pixels above the panel's centre, at most {@code height} pixels tall. */
    private static void line(PoseStack pose, MultiBufferSource buffers, String text, float top, float height, int colour) {
        float h = Lcd.fit(text, WIDTH, height / 16.0F);
        Lcd.centred(pose, buffers, text, top / 16.0F, h, colour);
    }
}

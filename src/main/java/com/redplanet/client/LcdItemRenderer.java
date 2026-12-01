package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.Tuning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the handheld air monitor and the O2 tank: their ordinary flat item model, plus live text on
 * the little screen in their art while held, dropped or framed.
 *
 * <p>Both items' models are {@code builtin/entity} so they come here; the flat model is loaded on the
 * side as {@code item/<name>_base}. Text is drawn as glyphs, not pixels, so it stays sharp at any size.
 *
 * <ul>
 *   <li>Handheld monitor: the air where its holder stands (the server sends it for the HUD's sake), as
 *       the wall monitor shows it. Anywhere else (dropped, framed) the screen is blank.
 *   <li>O2 tank: how full it is, to the percent. In an inventory slot the segmented gauge drawn by
 *       {@link TankGaugeDecorator} shows instead, since text that small cannot be read.
 * </ul>
 */
public class LcdItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ModelResourceLocation MONITOR_BASE =
            ModelResourceLocation.standalone(RedPlanet.id("item/handheld_air_monitor_base"));
    public static final ModelResourceLocation TANK_BASE =
            ModelResourceLocation.standalone(RedPlanet.id("item/oxygen_tank_base"));

    /** Front and back faces of a flat item model, half a pixel either side of the middle. */
    private static final float FRONT = 0.5F + 1.0F / 32.0F + 0.001F;
    private static final float BACK = 0.5F - 1.0F / 32.0F - 0.001F;

    public LcdItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean monitor = stack.is(RedPlanetItems.HANDHELD_AIR_MONITOR.get());
        BakedModel base = minecraft.getModelManager().getModel(monitor ? MONITOR_BASE : TANK_BASE);
        ItemRenderer items = minecraft.getItemRenderer();
        items.renderModelLists(base, stack, light, overlay, pose,
                ItemRenderer.getFoilBufferDirect(buffers, Sheets.translucentItemSheet(), true, stack.hasFoil()));

        if (context == ItemDisplayContext.GUI) {
            return;
        }
        if (monitor) {
            if (context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                    || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
                both(pose, buffers, 8.0F, 3.3F, (p, b) -> monitorScreen(p, b));
            }
        } else {
            int percent = Math.round(100.0F * OxygenTankItem.oxygen(stack) / Tuning.SUIT_TANK_CAPACITY);
            float fraction = percent / 100.0F;
            int colour = fraction <= 0.15F ? Lcd.DANGER : fraction <= 0.35F ? Lcd.WARNING : Lcd.SAFE;
            both(pose, buffers, 8.0F, 10.2F, (p, b) -> {
                String text = percent + "%";
                Lcd.centred(p, b, text, 0.0F, Lcd.fit(text, 4.0F / 16.0F, 1.6F / 16.0F), colour);
            });
        }
    }

    /** The handheld monitor's three lines, inside its 8 by 7 pixel screen. */
    private static void monitorScreen(PoseStack pose, MultiBufferSource buffers) {
        float width = 7.0F / 16.0F;
        if (!ClientOxygenState.hasState() && !ClientOxygenState.atmosphere()) {
            return;
        }
        if (ClientOxygenState.atmosphere()) {
            line(pose, buffers, "ATMOS", 0.0F, 2.0F, width, Lcd.SAFE);
            return;
        }
        if (!ClientOxygenState.sheltered()) {
            line(pose, buffers, "NO SEAL", 0.3F, 1.8F, width, Lcd.DANGER);
            line(pose, buffers, "O₂ 0%", 2.7F, 1.4F, width, Lcd.DANGER);
            return;
        }
        float o2 = ClientOxygenState.o2Pressure();
        float co2 = ClientOxygenState.co2Fraction();
        int colour = Lcd.status(false, o2, co2);
        line(pose, buffers, "O₂ " + Lcd.percent(o2), 0.3F, 2.0F, width, colour);
        line(pose, buffers, "CO₂ " + Lcd.percentOneDecimal(co2), 2.9F, 1.3F, width, Lcd.DIM);
        line(pose, buffers, "TOT " + Lcd.percent(ClientOxygenState.pressure()), 4.8F, 1.3F, width, Lcd.DIM);
    }

    /** A line whose top is {@code down} pixels below the screen's top edge. */
    private static void line(PoseStack pose, MultiBufferSource buffers, String text, float down, float height,
            float width, int colour) {
        Lcd.centred(pose, buffers, text, -down / 16.0F, Lcd.fit(text, width, height / 16.0F), colour);
    }

    /**
     * Runs {@code draw} on both faces of the item, with the origin at the screen's top centre:
     * {@code centreX} and {@code top} are texture pixels (y counted down from the top).
     */
    private static void both(PoseStack pose, MultiBufferSource buffers, float centreX, float top,
            java.util.function.BiConsumer<PoseStack, MultiBufferSource> draw) {
        float x = centreX / 16.0F;
        float y = 1.0F - top / 16.0F;
        pose.pushPose();
        pose.translate(x, y, FRONT);
        draw.accept(pose, buffers);
        pose.popPose();
        pose.pushPose();
        pose.translate(x, y, BACK);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        draw.accept(pose, buffers);
        pose.popPose();
    }
}

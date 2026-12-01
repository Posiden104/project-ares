package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.item.OxygenTankItem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

/**
 * The O2 tank's fill in an inventory slot: five segments along the bottom of the icon, like a phone's
 * battery, in place of the usual durability bar. Amber at two segments or fewer, red at one.
 */
public final class TankGaugeDecorator implements IItemDecorator {
    private static final int SEGMENTS = 5;
    private static final int LIT = 0xFF4FC3F7;
    private static final int OFF = 0xFF243038;
    private static final int FRAME = 0xFF000000;

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        float fraction = (float) OxygenTankItem.oxygen(stack) / Tuning.SUIT_TANK_CAPACITY;
        int lit = fraction <= 0.0F ? 0 : Math.max(1, (int) Math.ceil(fraction * SEGMENTS - 1.0E-4F));
        int colour = lit <= 1 ? Lcd.DANGER : lit <= 2 ? Lcd.WARNING : LIT;
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        int left = x + 2;
        int top = y + 13;
        graphics.fill(left - 1, top - 1, left + SEGMENTS * 3, top + 2, FRAME);
        for (int i = 0; i < SEGMENTS; i++) {
            graphics.fill(left + i * 3, top, left + i * 3 + 2, top + 1, i < lit ? colour : OFF);
        }
        graphics.pose().popPose();
        return false;
    }
}

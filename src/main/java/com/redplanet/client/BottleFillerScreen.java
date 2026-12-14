package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.BottleFillerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The bottle filler's screen, in the machines' flat style: the rack of six tanks in the middle, its
 * oxygen store as a gauge on the right, and how to swap tanks under the rack.
 */
public class BottleFillerScreen extends AbstractContainerScreen<BottleFillerMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int AIR = 0xFF4FC3F7;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;

    private static final int AIR_X = 156, GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 52;

    public BottleFillerScreen(BottleFillerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = BottleFillerMenu.INVENTORY_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(AIR_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.bottle_filler.store",
                            menu.oxygen() * 100 / Tuning.BOTTLE_FILLER_CAPACITY),
                    Component.translatable("gui.redplanet.bottle_filler.store_hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        graphics.fill(x, y, x + imageWidth, y + 1, PANEL_EDGE_LIGHT);
        graphics.fill(x, y, x + 1, y + imageHeight, PANEL_EDGE_LIGHT);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);
        for (Slot slot : menu.slots) {
            int sx = x + slot.x, sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, PANEL_EDGE_DARK);
            graphics.fill(sx, sy, sx + 17, sy + 17, PANEL_EDGE_LIGHT);
            graphics.fill(sx, sy, sx + 16, sy + 16, SLOT);
        }
        int gx = x + AIR_X, gy = y + GAUGE_Y;
        graphics.fill(gx, gy, gx + GAUGE_W, gy + GAUGE_H, TRACK);
        if (menu.oxygen() > 0) {
            int filled = Math.max(1, menu.oxygen() * GAUGE_H / Tuning.BOTTLE_FILLER_CAPACITY);
            graphics.fill(gx + 1, gy + GAUGE_H - filled, gx + GAUGE_W - 1, gy + GAUGE_H, AIR);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.bottle_filler.full", menu.fullTanks()),
                BottleFillerMenu.TANKS_X, BottleFillerMenu.TANKS_Y + 40, DIM, false);
    }
}

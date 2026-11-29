package com.redplanet.client;

import com.redplanet.machine.fabricator.FabricatorBlockEntity;
import com.redplanet.machine.fabricator.FabricatorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The fabricator's screen.
 *
 * <p>Drawn from flat fills rather than a texture, in the ship's palette: a dark panel, recessed slots,
 * an amber progress bar and a power gauge. Cheap to change while the layout is still settling; a
 * painted texture can replace {@link #renderBg} later without touching anything else.
 */
public class FabricatorScreen extends AbstractContainerScreen<FabricatorMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int PROGRESS = 0xFFE8A33A;
    private static final int ENERGY = 0xFFD8453A;
    private static final int LABEL = 0xFFC8CCD2;

    public static final int ARROW_X = 80, ARROW_Y = 35, ARROW_W = 28, ARROW_H = 8;
    private static final int GAUGE_X = 154, GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 54;

    public FabricatorScreen(FabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = FabricatorMenu.INVENTORY_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                    Component.translatable("gui.redplanet.fabricator.draw", com.redplanet.Tuning.FABRICATOR_COST_PER_TICK)),
                    mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;

        // Panel with a bevelled edge.
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        graphics.fill(x, y, x + imageWidth, y + 1, PANEL_EDGE_LIGHT);
        graphics.fill(x, y, x + 1, y + imageHeight, PANEL_EDGE_LIGHT);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);

        for (Slot slot : menu.slots) {
            slotWell(graphics, x + slot.x, y + slot.y, slot.index == FabricatorBlockEntity.OUTPUT_SLOT);
        }

        // Progress arrow, filling left to right.
        graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + ARROW_W, y + ARROW_Y + ARROW_H, TRACK);
        int max = menu.maxProgress();
        if (max > 0 && menu.progress() > 0) {
            int filled = Math.min(ARROW_W, menu.progress() * ARROW_W / max);
            graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + filled, y + ARROW_Y + ARROW_H, PROGRESS);
        }

        // Power gauge, filling bottom to top.
        graphics.fill(x + GAUGE_X, y + GAUGE_Y, x + GAUGE_X + GAUGE_W, y + GAUGE_Y + GAUGE_H, TRACK);
        int capacity = menu.capacity();
        if (capacity > 0 && menu.energy() > 0) {
            int filled = Math.max(1, menu.energy() * GAUGE_H / capacity);
            graphics.fill(x + GAUGE_X + 1, y + GAUGE_Y + GAUGE_H - filled,
                    x + GAUGE_X + GAUGE_W - 1, y + GAUGE_Y + GAUGE_H, ENERGY);
        }
    }

    /** A recessed 18x18 well behind a 16x16 slot; the output gets a wider lip so it reads as the result. */
    private static void slotWell(GuiGraphics graphics, int sx, int sy, boolean output) {
        int pad = output ? 4 : 1;
        graphics.fill(sx - pad, sy - pad, sx + 16 + pad, sy + 16 + pad, PANEL_EDGE_DARK);
        graphics.fill(sx - pad + 1, sy - pad + 1, sx + 16 + pad, sy + 16 + pad, PANEL_EDGE_LIGHT);
        graphics.fill(sx - pad + 1, sy - pad + 1, sx + 16 + pad - 1, sy + 16 + pad - 1, SLOT);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
    }
}

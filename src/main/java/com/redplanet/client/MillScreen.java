package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.tier2.MillBlockEntity;
import com.redplanet.machine.tier2.MillMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The reclamation mill's screen, in the machines' flat style: nine inputs, the cycle's progress bar,
 * three outputs, the water and power gauges, and under them the fullest buffers, each with the
 * result it fills toward.
 */
public class MillScreen extends AbstractContainerScreen<MillMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int PROGRESS = 0xFFE8A33A;
    private static final int METER = 0xFFB0583C;
    private static final int ENERGY = 0xFFD8453A;
    private static final int WATER = 0xFF3F76E4;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int BAD = 0xFFE5534B;
    private static final int GOOD = 0xFF4FC3F7;

    private static final int ARROW_X = 66, ARROW_Y = 41, ARROW_W = 44, ARROW_H = 8;
    private static final int WATER_X = 140, WATER_W = 8;
    private static final int GAUGE_X = 156, GAUGE_W = 12, GAUGE_Y = 18, GAUGE_H = 54;
    private static final int BUFFER_Y = 78, BUFFER_COL = 82, BUFFER_ROW = 18, BAR_W = 58;

    public MillScreen(MillMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MillMenu.WIDTH;
        imageHeight = MillMenu.HEIGHT;
        inventoryLabelY = MillMenu.INVENTORY_Y - 11;
    }

    private int bufferX(int i) {
        return 8 + (i % 2) * BUFFER_COL;
    }

    private int bufferY(int i) {
        return BUFFER_Y + (i / 2) * BUFFER_ROW;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.energy", menu.get(MillBlockEntity.DATA_ENERGY),
                            menu.get(MillBlockEntity.DATA_CAPACITY)),
                    Component.translatable("gui.redplanet.fabricator.draw", menu.get(MillBlockEntity.DATA_COST))),
                    mouseX, mouseY);
        }
        if (isHovering(WATER_X, GAUGE_Y, WATER_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.tier2.water", menu.get(MillBlockEntity.DATA_COOLANT),
                            menu.get(MillBlockEntity.DATA_COOLANT_CAPACITY)),
                    Component.translatable("gui.redplanet.mill.yield", menu.get(MillBlockEntity.DATA_YIELD)),
                    Component.translatable("gui.redplanet.mill.water_hint", Tuning.RECLAMATION_MILL_WATER_YIELD_PERCENT)
                            .withColor(DIM)),
                    mouseX, mouseY);
        }
        for (int i = 0; i < MillBlockEntity.SHOWN_BUFFERS; i++) {
            ItemStack item = menu.bufferItem(i);
            if (!item.isEmpty() && isHovering(bufferX(i), bufferY(i), 18 + BAR_W, 16, mouseX, mouseY)) {
                graphics.renderComponentTooltip(font, List.of(
                        Component.translatable("gui.redplanet.recycler.making", item.getHoverName()),
                        Component.translatable("gui.redplanet.mill.buffer", Math.min(100, menu.bufferFill(i) / 10)),
                        Component.translatable("gui.redplanet.recycler.making_hint", item.getHoverName()).withColor(DIM)),
                        mouseX, mouseY);
            }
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

        // The cycle: a whole bar is one batch ground.
        graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + ARROW_W, y + ARROW_Y + ARROW_H, TRACK);
        int max = menu.get(MillBlockEntity.DATA_MAX_PROGRESS);
        int progress = menu.get(MillBlockEntity.DATA_PROGRESS);
        if (max > 0 && progress > 0) {
            int filled = Math.min(ARROW_W, progress * ARROW_W / max);
            graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + filled, y + ARROW_Y + ARROW_H, PROGRESS);
        }
        // Arrow head.
        for (int i = 0; i < 4; i++) {
            graphics.fill(x + ARROW_X + ARROW_W + i, y + ARROW_Y - 3 + i, x + ARROW_X + ARROW_W + i + 1,
                    y + ARROW_Y + ARROW_H + 3 - i, progress * ARROW_W / Math.max(1, max) >= ARROW_W - 1 ? PROGRESS : TRACK);
        }

        gauge(graphics, x + WATER_X, y + GAUGE_Y, WATER_W, menu.get(MillBlockEntity.DATA_COOLANT),
                menu.get(MillBlockEntity.DATA_COOLANT_CAPACITY), WATER);
        gauge(graphics, x + GAUGE_X, y + GAUGE_Y, GAUGE_W, menu.get(MillBlockEntity.DATA_ENERGY),
                menu.get(MillBlockEntity.DATA_CAPACITY), ENERGY);

        for (int i = 0; i < MillBlockEntity.SHOWN_BUFFERS; i++) {
            ItemStack item = menu.bufferItem(i);
            int bx = x + bufferX(i), by = y + bufferY(i);
            graphics.fill(bx + 18, by + 6, bx + 18 + BAR_W, by + 11, TRACK);
            if (item.isEmpty()) {
                continue;
            }
            graphics.renderItem(item, bx, by);
            int filled = Math.max(1, Math.min(BAR_W, menu.bufferFill(i) * BAR_W / 1000));
            graphics.fill(bx + 18, by + 6, bx + 18 + filled, by + 11, METER);
        }
    }

    private static void gauge(GuiGraphics graphics, int gx, int gy, int width, int amount, int capacity, int colour) {
        graphics.fill(gx, gy, gx + width, gy + GAUGE_H, TRACK);
        if (capacity > 0 && amount > 0) {
            int filled = Math.max(1, Math.min(GAUGE_H, (int) ((long) amount * GAUGE_H / capacity)));
            graphics.fill(gx + 1, gy + GAUGE_H - filled, gx + width - 1, gy + GAUGE_H, colour);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
        int blocked = menu.get(MillBlockEntity.DATA_BLOCKED);
        Component status;
        int colour;
        if (blocked == MillBlockEntity.BLOCKED_NO_AIR) {
            status = Component.translatable("gui.redplanet.mill.no_air");
            colour = BAD;
        } else if (blocked == MillBlockEntity.BLOCKED_OUTPUT_FULL) {
            status = Component.translatable("gui.redplanet.fabricator.status.output_full");
            colour = BAD;
        } else if (menu.get(MillBlockEntity.DATA_PROGRESS) > 0) {
            status = Component.translatable("gui.redplanet.mill.grinding");
            colour = GOOD;
        } else {
            status = Component.translatable("gui.redplanet.mill.idle");
            colour = DIM;
        }
        graphics.drawString(font, status, ARROW_X, ARROW_Y + 14, colour, false);
        if (menu.bufferItem(0).isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.redplanet.mill.no_buffers"), 8, BUFFER_Y + 4, DIM, false);
        }
    }
}

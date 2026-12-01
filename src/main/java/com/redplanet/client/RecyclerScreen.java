package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import com.redplanet.machine.recycler.RecyclerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The recycler's screen, in the fabricator's flat style: input, a grinding arrow, the output, and
 * under them the iron powder the machine has ground so far, as a bar that drops a raw iron into the
 * output when it fills. That bar is the part a player needs to understand — one item in does not mean
 * one item out.
 */
public class RecyclerScreen extends AbstractContainerScreen<RecyclerMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int PROGRESS = 0xFFE8A33A;
    private static final int METER = 0xFFB0583C;
    /** The powder while it is being pressed: darker, denser. */
    private static final int COMPACT = 0xFF7A3626;
    private static final int ENERGY = 0xFFD8453A;
    private static final int LABEL = 0xFFC8CCD2;

    public static final int ARROW_X = 74, ARROW_Y = 35, ARROW_W = 30, ARROW_H = 8;
    /** The iron powder bar: what has been ground so far toward the next raw iron. */
    private static final int METER_X = 47, METER_Y = 62, METER_W = 85, METER_H = 5;
    private static final int GAUGE_X = 154, GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 54;

    public RecyclerScreen(RecyclerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = RecyclerMenu.INVENTORY_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                    Component.translatable("gui.redplanet.fabricator.draw", Tuning.RECYCLER_COST_PER_TICK)),
                    mouseX, mouseY);
        }
        if (isHovering(METER_X, METER_Y - 11, METER_W, METER_H + 13, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.recycler.powder"),
                    Component.translatable("gui.redplanet.recycler.powder_hint")), mouseX, mouseY);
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
            slotWell(graphics, x + slot.x, y + slot.y, slot.index == RecyclerBlockEntity.OUTPUT_SLOT);
        }

        // Grinding the current item.
        graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + ARROW_W, y + ARROW_Y + ARROW_H, TRACK);
        int max = menu.maxProgress();
        if (max > 0 && menu.progress() > 0) {
            int filled = Math.min(ARROW_W, menu.progress() * ARROW_W / max);
            graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + filled, y + ARROW_Y + ARROW_H, PROGRESS);
        }

        // Toward the next result.
        graphics.fill(x + METER_X, y + METER_Y, x + METER_X + METER_W, y + METER_Y + METER_H, TRACK);
        int meter = menu.meter();
        int compacting = menu.compacting();
        if (compacting > 0) {
            // Being pressed into a raw iron: the powder squeezes toward the output end.
            int left = METER_W * Math.min(compacting, Tuning.RECYCLER_COMPACT_TICKS) / (Tuning.RECYCLER_COMPACT_TICKS + 2);
            graphics.fill(x + METER_X + left, y + METER_Y, x + METER_X + METER_W, y + METER_Y + METER_H, COMPACT);
        } else if (meter > 0) {
            int filled = Math.max(1, Math.min(METER_W, meter * METER_W / 1000));
            graphics.fill(x + METER_X, y + METER_Y, x + METER_X + filled, y + METER_Y + METER_H, METER);
        }

        graphics.fill(x + GAUGE_X, y + GAUGE_Y, x + GAUGE_X + GAUGE_W, y + GAUGE_Y + GAUGE_H, TRACK);
        int capacity = menu.capacity();
        if (capacity > 0 && menu.energy() > 0) {
            int filled = Math.max(1, menu.energy() * GAUGE_H / capacity);
            graphics.fill(x + GAUGE_X + 1, y + GAUGE_Y + GAUGE_H - filled,
                    x + GAUGE_X + GAUGE_W - 1, y + GAUGE_Y + GAUGE_H, ENERGY);
        }
    }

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
        Component label = Component.translatable(menu.compacting() > 0
                ? "gui.redplanet.recycler.compacting" : "gui.redplanet.recycler.powder");
        graphics.drawString(font, label, METER_X, METER_Y - 10, LABEL, false);
    }
}

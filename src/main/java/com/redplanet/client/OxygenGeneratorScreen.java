package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.OxygenGeneratorBlockEntity;
import com.redplanet.machine.OxygenGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The oxygen generator's screen, in the machines' flat style: the player's armor and suit tank on the
 * left, the generator's four tank slots in the middle, and its stored air and power on the right.
 */
public class OxygenGeneratorScreen extends AbstractContainerScreen<OxygenGeneratorMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int SUIT_SLOT = 0xFF203038;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int ENERGY = 0xFFD8453A;
    private static final int AIR = 0xFF4FC3F7;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int OFF = 0xFF8A8F96;
    private static final int BAD = 0xFFE5534B;
    private static final int GOOD = 0xFF4FC3F7;
    private static final int WARN = 0xFFF2C230;

    private static final int AIR_X = 136, ENERGY_X = 154, GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 70;
    private static final int STATUS_Y = 78;

    public OxygenGeneratorScreen(OxygenGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 184;
        inventoryLabelY = OxygenGeneratorMenu.INVENTORY_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(ENERGY_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                    Component.translatable("gui.redplanet.fabricator.draw", Tuning.OXYGEN_GENERATOR_COST_PER_TICK)),
                    mouseX, mouseY);
        }
        if (isHovering(AIR_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.oxygen_generator.air",
                            menu.oxygen() * 100 / Tuning.OXYGEN_GENERATOR_O2_BUFFER),
                    Component.translatable("gui.redplanet.oxygen_generator.air_hint")),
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
            if (slot.isActive()) {
                slotWell(graphics, x + slot.x, y + slot.y, slot.index == OxygenGeneratorMenu.SUIT_TANK || slot.index == OxygenGeneratorMenu.SPARE_TANK ? SUIT_SLOT : SLOT);
            }
        }

        gauge(graphics, x + AIR_X, y + GAUGE_Y, menu.oxygen(), Tuning.OXYGEN_GENERATOR_O2_BUFFER, AIR);
        gauge(graphics, x + ENERGY_X, y + GAUGE_Y, menu.energy(), menu.capacity(), ENERGY);
    }

    private static void gauge(GuiGraphics graphics, int gx, int gy, int value, int max, int colour) {
        graphics.fill(gx, gy, gx + GAUGE_W, gy + GAUGE_H, TRACK);
        if (max > 0 && value > 0) {
            int filled = Math.max(1, value * GAUGE_H / max);
            graphics.fill(gx + 1, gy + GAUGE_H - filled, gx + GAUGE_W - 1, gy + GAUGE_H, colour);
        }
    }

    private static void slotWell(GuiGraphics graphics, int sx, int sy, int colour) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, PANEL_EDGE_DARK);
        graphics.fill(sx, sy, sx + 17, sy + 17, PANEL_EDGE_LIGHT);
        graphics.fill(sx, sy, sx + 16, sy + 16, colour);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);

        String key;
        int colour;
        switch (menu.status()) {
            case OxygenGeneratorBlockEntity.STATUS_RUNNING -> { key = "running"; colour = GOOD; }
            case OxygenGeneratorBlockEntity.STATUS_STANDBY -> { key = "standby"; colour = GOOD; }
            case OxygenGeneratorBlockEntity.STATUS_LEAKING -> { key = "leaking"; colour = WARN; }
            case OxygenGeneratorBlockEntity.STATUS_NO_POWER -> { key = "no_power"; colour = BAD; }
            default -> { key = "off"; colour = OFF; }
        }
        Component status = Component.translatable("gui.redplanet.oxygen_generator.status." + key);
        // Centred in the space between the suit's slots and the gauges.
        int centre = (OxygenGeneratorMenu.SUIT_TANK_X + 18 + AIR_X) / 2;
        graphics.drawString(font, status, centre - font.width(status) / 2, STATUS_Y, colour, false);
    }
}

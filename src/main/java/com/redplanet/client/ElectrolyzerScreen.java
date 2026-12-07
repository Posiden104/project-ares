package com.redplanet.client;

import com.redplanet.machine.water.ElectrolyzerBlockEntity;
import com.redplanet.machine.water.ElectrolyzerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * The electrolyzer's screen, in the machines' flat style: water, oxygen and hydrogen tanks and power,
 * and a button for each gas that steps what is done with it when it cannot be piped away: keep it,
 * dump the excess, or dump it all (as Mekanism's machines do).
 */
public class ElectrolyzerScreen extends AbstractContainerScreen<ElectrolyzerMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int WATER = 0xFF3F76E4;
    private static final int O2 = 0xFF4FC3F7;
    private static final int H2 = 0xFFE0E0E0;
    private static final int ENERGY = 0xFFD8453A;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int GOOD = 0xFF7FC97F;

    private static final int GAUGE_Y = 20, GAUGE_W = 14, GAUGE_H = 54;
    private static final int WATER_X = 10, O2_X = 32, H2_X = 54, ENERGY_X = 156, ENERGY_W = 12;
    private static final int BUTTON_X = 76, BUTTON_W = 74, BUTTON_H = 20;

    private Button o2Button;
    private Button h2Button;

    public ElectrolyzerScreen(ElectrolyzerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 96;
    }

    @Override
    protected void init() {
        super.init();
        o2Button = addRenderableWidget(Button.builder(modeLabel(true), b -> press(ElectrolyzerMenu.BUTTON_O2))
                .bounds(leftPos + BUTTON_X, topPos + GAUGE_Y + 4, BUTTON_W, BUTTON_H).build());
        h2Button = addRenderableWidget(Button.builder(modeLabel(false), b -> press(ElectrolyzerMenu.BUTTON_H2))
                .bounds(leftPos + BUTTON_X, topPos + GAUGE_Y + 30, BUTTON_W, BUTTON_H).build());
    }

    private void press(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    private Component modeLabel(boolean oxygen) {
        int mode = menu.get(oxygen ? ElectrolyzerBlockEntity.DATA_O2_MODE : ElectrolyzerBlockEntity.DATA_H2_MODE);
        return Component.translatable("gui.redplanet.electrolyzer.mode." + (oxygen ? "o2" : "h2"),
                Component.translatable("gui.redplanet.electrolyzer.dump." + mode));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        o2Button.setMessage(modeLabel(true));
        h2Button.setMessage(modeLabel(false));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (isHovering(WATER_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("gui.redplanet.tier2.water",
                    menu.get(ElectrolyzerBlockEntity.DATA_WATER), menu.get(ElectrolyzerBlockEntity.DATA_WATER_CAPACITY))),
                    mouseX, mouseY);
        } else if (isHovering(O2_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            gasTooltip(graphics, "o2", ElectrolyzerBlockEntity.DATA_O2, mouseX, mouseY);
        } else if (isHovering(H2_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            gasTooltip(graphics, "h2", ElectrolyzerBlockEntity.DATA_H2, mouseX, mouseY);
        } else if (isHovering(ENERGY_X, GAUGE_Y, ENERGY_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("gui.redplanet.energy",
                    menu.get(ElectrolyzerBlockEntity.DATA_ENERGY), menu.get(ElectrolyzerBlockEntity.DATA_ENERGY_CAPACITY))),
                    mouseX, mouseY);
        } else if (o2Button.isHovered() || h2Button.isHovered()) {
            int mode = menu.get(o2Button.isHovered() ? ElectrolyzerBlockEntity.DATA_O2_MODE : ElectrolyzerBlockEntity.DATA_H2_MODE);
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.electrolyzer.dump." + mode + ".hint")), mouseX, mouseY);
        }
    }

    private void gasTooltip(GuiGraphics graphics, String gas, int index, int mouseX, int mouseY) {
        graphics.renderComponentTooltip(font, List.of(Component.translatable("gui.redplanet.electrolyzer." + gas,
                String.format(java.util.Locale.ROOT, "%.2f", menu.get(index) / 100.0),
                String.format(java.util.Locale.ROOT, "%.0f", menu.get(index + 1) / 100.0))), mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        graphics.fill(x, y, x + imageWidth, y + 1, PANEL_EDGE_LIGHT);
        graphics.fill(x, y, x + 1, y + imageHeight, PANEL_EDGE_LIGHT);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);
        gauge(graphics, x + WATER_X, y + GAUGE_Y, GAUGE_W, ElectrolyzerBlockEntity.DATA_WATER, WATER);
        gauge(graphics, x + O2_X, y + GAUGE_Y, GAUGE_W, ElectrolyzerBlockEntity.DATA_O2, O2);
        gauge(graphics, x + H2_X, y + GAUGE_Y, GAUGE_W, ElectrolyzerBlockEntity.DATA_H2, H2);
        gauge(graphics, x + ENERGY_X, y + GAUGE_Y, ENERGY_W, ElectrolyzerBlockEntity.DATA_ENERGY, ENERGY);
    }

    /** A tank filling bottom to top; {@code index} is its amount, {@code index + 1} its capacity. */
    private void gauge(GuiGraphics graphics, int gx, int gy, int width, int index, int colour) {
        graphics.fill(gx, gy, gx + width, gy + GAUGE_H, TRACK);
        int amount = menu.get(index), capacity = menu.get(index + 1);
        if (capacity > 0 && amount > 0) {
            int filled = Math.max(1, Math.min(GAUGE_H, (int) ((long) amount * GAUGE_H / capacity)));
            graphics.fill(gx + 1, gy + GAUGE_H - filled, gx + width - 1, gy + GAUGE_H, colour);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        boolean working = menu.get(ElectrolyzerBlockEntity.DATA_WORKING) != 0;
        Component status = Component.translatable(working ? "gui.redplanet.mill.grinding.electrolyzer" : "gui.redplanet.mill.idle");
        graphics.drawString(font, status, imageWidth - 8 - font.width(status), titleLabelY, working ? GOOD : DIM, false);
        // Labels under the tanks.
        graphics.drawString(font, "H₂O", WATER_X - 2, GAUGE_Y + GAUGE_H + 3, DIM, false);
        graphics.drawString(font, "O₂", O2_X + 1, GAUGE_Y + GAUGE_H + 3, DIM, false);
        graphics.drawString(font, "H₂", H2_X + 1, GAUGE_Y + GAUGE_H + 3, DIM, false);
    }
}

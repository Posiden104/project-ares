package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.drill.DrillRigBlockEntity;
import com.redplanet.machine.drill.DrillRigMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The drill rig's screen, in the machines' flat style: depth and status on the left, the nine output
 * slots in the middle, power on the right, and the button that switches what it keeps.
 */
public class DrillRigScreen extends AbstractContainerScreen<DrillRigMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int ENERGY = 0xFFD8453A;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int BAD = 0xFFE5534B;
    private static final int GOOD = 0xFF4FC3F7;
    private static final int WARN = 0xFFF2C230;

    private static final int ENERGY_X = 162, GAUGE_Y = 17, GAUGE_W = 11, GAUGE_H = 54;
    /** The coolant gauge, left of the power one. */
    private static final int COOLANT_X = 152, COOLANT_W = 8;
    private static final int WATER = 0xFF3A7BD5;

    private Button keep;
    private Button stopUp;
    private Button stopDown;

    public DrillRigScreen(DrillRigMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = DrillRigMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        keep = addRenderableWidget(Button.builder(keepLabel(), button -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DrillRigMenu.BUTTON_KEEP);
            }
        }).bounds(leftPos + 7, topPos + 57, 50, 14).build());
        // The depth it stops at, beside the keep button under its label: shallower or deeper, ten at a time with shift held.
        stopUp = addRenderableWidget(Button.builder(Component.literal("+"), button -> press(
                hasShiftDown() ? DrillRigMenu.BUTTON_STOP_UP_FAST : DrillRigMenu.BUTTON_STOP_UP))
                .bounds(leftPos + 76, topPos + 58, 12, 12).build());
        stopDown = addRenderableWidget(Button.builder(Component.literal("-"), button -> press(
                hasShiftDown() ? DrillRigMenu.BUTTON_STOP_DOWN_FAST : DrillRigMenu.BUTTON_STOP_DOWN))
                .bounds(leftPos + 62, topPos + 58, 12, 12).build());
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private Component keepLabel() {
        return Component.translatable(menu.keepAll() ? "gui.redplanet.drill_rig.keep_all" : "gui.redplanet.drill_rig.keep_ore");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        keep.setMessage(keepLabel());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(ENERGY_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                    Component.translatable("gui.redplanet.fabricator.draw", Tuning.DRILL_COST_PER_TICK)),
                    mouseX, mouseY);
        }
        if (isHovering(COOLANT_X, GAUGE_Y, COOLANT_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.drill_rig.coolant", menu.coolant(), menu.coolantCapacity()),
                    Component.translatable("gui.redplanet.drill_rig.coolant_hint", Tuning.DRILL_COOLED_SPEED)),
                    mouseX, mouseY);
        }
        if (stopUp.isHovered() || stopDown.isHovered()) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable(stopUp.isHovered() ? "gui.redplanet.drill_rig.stop.up" : "gui.redplanet.drill_rig.stop.down"),
                    Component.translatable("gui.redplanet.drill_rig.stop.hint").withStyle(net.minecraft.ChatFormatting.GRAY)),
                    mouseX, mouseY);
        }
        if (keep.isHovered()) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable(menu.keepAll()
                    ? "gui.redplanet.drill_rig.keep_all.hint" : "gui.redplanet.drill_rig.keep_ore.hint")), mouseX, mouseY);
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
        int gx = x + ENERGY_X, gy = y + GAUGE_Y;
        graphics.fill(gx, gy, gx + GAUGE_W, gy + GAUGE_H, TRACK);
        if (menu.capacity() > 0 && menu.energy() > 0) {
            int filled = Math.max(1, menu.energy() * GAUGE_H / menu.capacity());
            graphics.fill(gx + 1, gy + GAUGE_H - filled, gx + GAUGE_W - 1, gy + GAUGE_H, ENERGY);
        }
        int cx = x + COOLANT_X;
        graphics.fill(cx, gy, cx + COOLANT_W, gy + GAUGE_H, TRACK);
        if (menu.coolantCapacity() > 0 && menu.coolant() > 0) {
            int filled = Math.max(1, menu.coolant() * GAUGE_H / menu.coolantCapacity());
            graphics.fill(cx + 1, gy + GAUGE_H - filled, cx + COOLANT_W - 1, gy + GAUGE_H, WATER);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.drill_rig.depth", menu.depth()), 8, 17, LABEL, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.drill_rig.mined", menu.mined()), 8, 26, DIM, false);
        graphics.drawString(font, menu.stopY() == DrillRigBlockEntity.NO_STOP
                ? Component.translatable("gui.redplanet.drill_rig.stop.none")
                : Component.translatable("gui.redplanet.drill_rig.stop", menu.stopY()), 8, 45, LABEL, false);
        String key;
        int colour;
        switch (menu.status()) {
            case DrillRigBlockEntity.STATUS_NO_POWER -> { key = "no_power"; colour = BAD; }
            case DrillRigBlockEntity.STATUS_FULL -> { key = "full"; colour = WARN; }
            case DrillRigBlockEntity.STATUS_DONE -> { key = "done"; colour = DIM; }
            default -> { key = "working"; colour = GOOD; }
        }
        graphics.drawString(font, Component.translatable("gui.redplanet.drill_rig.status." + key), 8, 35, colour, false);
    }
}

package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.item.SpaceSuitItem;
import com.redplanet.item.SuitUpgrade;
import com.redplanet.machine.workbench.SuitWorkbenchMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The suit workbench's screen, in the machines' flat style: what the player wears along the top, the
 * rack for a suit piece on the left, its three upgrade slots in the middle, and the bench's power on
 * the right. Under them, what the piece on the rack can still take, or why nothing can be fitted.
 */
public class SuitWorkbenchScreen extends AbstractContainerScreen<SuitWorkbenchMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int RACK = 0xFF203038;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int ENERGY = 0xFFD8453A;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int BAD = 0xFFE5534B;
    private static final int GOOD = 0xFF4FC3F7;

    private static final int ENERGY_X = 156, GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 52;

    public SuitWorkbenchScreen(SuitWorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = SuitWorkbenchMenu.INVENTORY_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(ENERGY_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                    Component.translatable("gui.redplanet.suit_workbench.cost", Tuning.SUIT_UPGRADE_FIT_COST)),
                    mouseX, mouseY);
        }
        if (menu.getCarried().isEmpty() && isHovering(SuitWorkbenchMenu.PIECE_X, SuitWorkbenchMenu.PIECE_Y, 16, 16,
                mouseX, mouseY) && menu.piece().isEmpty()) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.suit_workbench.rack"),
                    Component.translatable("gui.redplanet.suit_workbench.rack_hint").withStyle(ChatFormatting.GRAY)),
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
            if (slot.index == SuitWorkbenchMenu.PIECE) {
                slotWell(graphics, x + slot.x, y + slot.y, RACK);
            } else if (slot.index < SuitWorkbenchMenu.FIRST_PLAYER) {
                // Upgrade slots: drawn dim while there is no piece to fit them to.
                slotWell(graphics, x + slot.x, y + slot.y, slot.isActive() ? SLOT : PANEL_EDGE_DARK);
            } else {
                slotWell(graphics, x + slot.x, y + slot.y, SLOT);
            }
        }
        // An arrow from the rack to the upgrades.
        int ay = y + SuitWorkbenchMenu.PIECE_Y + 7;
        graphics.fill(x + SuitWorkbenchMenu.PIECE_X + 22, ay, x + SuitWorkbenchMenu.UPGRADES_X - 8, ay + 2, DIM);
        for (int i = 0; i < 4; i++) {
            graphics.fill(x + SuitWorkbenchMenu.UPGRADES_X - 8 + i, ay - 3 + i, x + SuitWorkbenchMenu.UPGRADES_X - 7 + i,
                    ay + 5 - i, DIM);
        }

        int gx = x + ENERGY_X, gy = y + GAUGE_Y;
        graphics.fill(gx, gy, gx + GAUGE_W, gy + GAUGE_H, TRACK);
        if (menu.capacity() > 0 && menu.energy() > 0) {
            int filled = Math.max(1, menu.energy() * GAUGE_H / menu.capacity());
            graphics.fill(gx + 1, gy + GAUGE_H - filled, gx + GAUGE_W - 1, gy + GAUGE_H, ENERGY);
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

        Component status;
        int colour;
        ItemStack piece = menu.piece();
        if (piece.isEmpty()) {
            status = Component.translatable("gui.redplanet.suit_workbench.empty");
            colour = DIM;
        } else if (!menu.pressurized()) {
            status = Component.translatable("gui.redplanet.tier2.no_air");
            colour = BAD;
        } else if (!menu.powered()) {
            status = Component.translatable("gui.redplanet.suit_workbench.no_power");
            colour = BAD;
        } else if (SuitUpgrade.on(piece).size() >= SuitUpgrade.SLOTS) {
            status = Component.translatable("gui.redplanet.suit_workbench.full");
            colour = DIM;
        } else {
            status = Component.translatable("gui.redplanet.suit_workbench.ready");
            colour = GOOD;
        }
        graphics.drawString(font, status, 8, 62, colour, false);
    }

    /** Over an empty upgrade slot: which upgrades the piece on the rack can still take. */
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        Slot hovered = this.hoveredSlot;
        if (menu.getCarried().isEmpty() && hovered != null && !hovered.hasItem()
                && hovered.index >= SuitWorkbenchMenu.FIRST_UPGRADE && hovered.index < SuitWorkbenchMenu.FIRST_PLAYER
                && menu.piece().getItem() instanceof SpaceSuitItem) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.redplanet.suit_workbench.takes"));
            for (SuitUpgrade upgrade : SuitUpgrade.values()) {
                if (SuitUpgrade.canFit(menu.piece(), upgrade)) {
                    lines.add(Component.literal(" ").append(upgrade.item().getDescription()).withStyle(ChatFormatting.GRAY));
                }
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }
}

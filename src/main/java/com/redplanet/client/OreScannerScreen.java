package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.item.OreScannerItem;
import com.redplanet.item.OreScannerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The ore scanner's screen: its one slot, what it is looking for, and the scans left in its cell, over the
 * player's inventory. Drawn in the same flat panels as the machine screens.
 */
public class OreScannerScreen extends AbstractContainerScreen<OreScannerMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF2A2C30;
    private static final int TARGET_SLOT = 0xFF1E3A3E;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int GLOW = 0xFF7FE8F0;

    public OreScannerScreen(OreScannerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = OreScannerMenu.INVENTORY_Y + 82;
        inventoryLabelY = OreScannerMenu.INVENTORY_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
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
            graphics.fill(sx, sy, sx + 16, sy + 16, slot.index == 0 ? TARGET_SLOT : SLOT);
        }
        // The charge: a bar of the cell's scans under the slot.
        ItemStack scanner = menu.scanner();
        int charge = scanner.getItem() instanceof OreScannerItem ? OreScannerItem.charge(scanner) : 0;
        int barX = x + 110, barY = y + 55, barW = 58;
        graphics.fill(barX, barY, barX + barW, barY + 4, PANEL_EDGE_DARK);
        graphics.fill(barX, barY, barX + barW * charge / Tuning.ORE_SCANNER_SCANS_PER_CELL, barY + 4, GLOW);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
        ItemStack target = menu.slots.get(0).getItem();
        Component looking = target.isEmpty()
                ? Component.translatable("gui.redplanet.ore_scanner.any")
                : Component.translatable("gui.redplanet.ore_scanner.looking", target.getHoverName());
        graphics.drawString(font, looking, (imageWidth - font.width(looking)) / 2, 40, DIM, false);
        ItemStack scanner = menu.scanner();
        int charge = scanner.getItem() instanceof OreScannerItem ? OreScannerItem.charge(scanner) : 0;
        Component scans = Component.translatable("gui.redplanet.ore_scanner.charge", charge, Tuning.ORE_SCANNER_SCANS_PER_CELL);
        graphics.drawString(font, scans, 8, 53, DIM, false);
    }
}

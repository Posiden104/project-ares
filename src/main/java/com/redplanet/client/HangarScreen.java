package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.hangar.HangarBlockEntity;
import com.redplanet.machine.hangar.HangarMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The hangar's screen, in the machines' flat style: the parts slots, beside them what a rover takes
 * (how many of each are loaded), the state of the bay, the build, store and deploy buttons with the
 * rover slot, the build's progress, and its power.
 */
public class HangarScreen extends AbstractContainerScreen<HangarMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int PROGRESS = 0xFF4FC3F7;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int BAD = 0xFFE5534B;
    private static final int GOOD = 0xFF6FD08C;
    /** The cabin loaded: blue, as it changes what is built rather than completing it. */
    private static final int CABIN_READY = 0xFF7FC4F0;
    private static final int WARN = 0xFFF2C230;

    private static final int LIST_X = 88, LIST_Y = 18, LIST_COLUMN = 42;
    private static final int BUTTON_Y = 96;
    private static final int BAR_Y = 118;

    public HangarScreen(HangarMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = HangarMenu.WIDTH;
        imageHeight = HangarMenu.HEIGHT;
        inventoryLabelY = HangarMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(button("build", HangarMenu.BUTTON_BUILD, 7, 50));
        addRenderableWidget(button("store", HangarMenu.BUTTON_STORE, 59, 42));
        addRenderableWidget(button("deploy", HangarMenu.BUTTON_DEPLOY, 103, 44));
    }

    private Button button(String key, int id, int x, int width) {
        return Button.builder(Component.translatable("gui.redplanet.hangar." + key), b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            }
        }).bounds(leftPos + x, topPos + BUTTON_Y, width, 18)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.translatable("gui.redplanet.hangar." + key + ".hint")))
                .build();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        List<HangarBlockEntity.Part> parts = parts();
        for (int i = 0; i < parts.size(); i++) {
            int px = leftPos + LIST_X + (i % 2) * LIST_COLUMN;
            int py = topPos + LIST_Y + (i / 2) * 18;
            if (mouseX >= px && mouseX < px + 16 && mouseY >= py && mouseY < py + 16) {
                Item item = parts.get(i).item().get();
                if (item == com.redplanet.item.RedPlanetItems.ROVER_CHASSIS.get()) {
                    graphics.renderComponentTooltip(font, List.of(item.getDescription(),
                            Component.translatable("gui.redplanet.hangar.alloy_hint")), mouseX, mouseY);
                } else {
                    graphics.renderTooltip(font, new ItemStack(item), mouseX, mouseY);
                }
            }
        }
        int cx = leftPos + LIST_X + cabinIndex() % 2 * LIST_COLUMN;
        int cy = topPos + LIST_Y + cabinIndex() / 2 * 18;
        if (!wreck() && mouseX >= cx && mouseX < cx + 16 && mouseY >= cy && mouseY < cy + 16) {
            graphics.renderComponentTooltip(font, List.of(HangarBlockEntity.CABIN.item().get().getDescription(),
                    Component.translatable("gui.redplanet.hangar.cabin_hint")), mouseX, mouseY);
        }
        int sx = leftPos + HangarMenu.ROVER_X, sy = topPos + HangarMenu.ROVER_Y;
        if (menu.getSlot(HangarBlockEntity.ROVER_SLOT).getItem().isEmpty()
                && mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("gui.redplanet.hangar.rover_slot")),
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
        // What a rover takes (or a wreck's repair), and how many of each are loaded.
        List<HangarBlockEntity.Part> parts = parts();
        for (int i = 0; i < parts.size(); i++) {
            HangarBlockEntity.Part part = parts.get(i);
            Item item = part.item().get();
            int px = x + LIST_X + (i % 2) * LIST_COLUMN;
            int py = y + LIST_Y + (i / 2) * 18;
            boolean alloy = item == com.redplanet.item.RedPlanetItems.ROVER_CHASSIS.get()
                    && loaded(HangarBlockEntity.ALLOY_CHASSIS.item().get()) > 0;
            graphics.renderItem(new ItemStack(alloy ? HangarBlockEntity.ALLOY_CHASSIS.item().get() : item), px, py);
            int have = HangarBlockEntity.loaded(part, this::loaded);
            graphics.drawString(font, Math.min(have, 999) + "/" + part.count(), px + 18, py + 5,
                    have >= part.count() ? GOOD : DIM, false);
        }
        if (wreck()) {
            graphics.drawString(font, Component.translatable("gui.redplanet.hangar.repair"), x + LIST_X,
                    y + LIST_Y + 2 * 18 + 5, CABIN_READY, false);
            drawProgress(graphics, x, y);
            return;
        }
        // The cabin: optional, and with it the build is the pressurised rover.
        Item cabin = HangarBlockEntity.CABIN.item().get();
        int cpx = x + LIST_X + cabinIndex() % 2 * LIST_COLUMN;
        int cpy = y + LIST_Y + cabinIndex() / 2 * 18;
        graphics.renderItem(new ItemStack(cabin), cpx, cpy);
        int cabins = loaded(cabin);
        graphics.drawString(font, Math.min(cabins, 999) + "/" + HangarBlockEntity.CABIN.count(), cpx + 18, cpy + 5,
                cabins >= HangarBlockEntity.CABIN.count() ? CABIN_READY : DIM, false);
        drawProgress(graphics, x, y);
    }

    /** What the list shows: a wreck's repair, or a rover's parts. */
    private List<HangarBlockEntity.Part> parts() {
        return wreck() ? HangarBlockEntity.REPAIR : HangarBlockEntity.PARTS;
    }

    private boolean wreck() {
        return menu.getSlot(HangarBlockEntity.ROVER_SLOT).getItem().getItem() instanceof com.redplanet.rover.WreckedRoverItem;
    }

    private void drawProgress(GuiGraphics graphics, int x, int y) {
        // The build's progress.
        graphics.fill(x + 8, y + BAR_Y, x + imageWidth - 8, y + BAR_Y + 4, TRACK);
        int progress = menu.get(HangarBlockEntity.DATA_PROGRESS);
        if (progress > 0) {
            int filled = Math.max(1, (imageWidth - 16) * progress / Tuning.HANGAR_BUILD_TICKS);
            graphics.fill(x + 8, y + BAR_Y, x + 8 + filled, y + BAR_Y + 4, PROGRESS);
        }
    }

    /** Where the cabin goes in the list: after the parts. */
    private static int cabinIndex() {
        return HangarBlockEntity.PARTS.size();
    }

    /** How many of a part the screen's slots hold. */
    private int loaded(Item item) {
        int total = 0;
        for (int i = 0; i < HangarBlockEntity.PART_SLOTS; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
        int problems = menu.get(HangarBlockEntity.DATA_PROBLEMS);
        int progress = menu.get(HangarBlockEntity.DATA_PROGRESS);
        Component status;
        int colour;
        switch (menu.get(HangarBlockEntity.DATA_STATUS)) {
            case HangarBlockEntity.STATUS_NO_FLOOR -> {
                status = Component.translatable("gui.redplanet.hangar.status.no_floor", problems);
                colour = BAD;
            }
            case HangarBlockEntity.STATUS_NO_ROOF -> {
                status = Component.translatable("gui.redplanet.hangar.status.no_roof", problems);
                colour = BAD;
            }
            case HangarBlockEntity.STATUS_BLOCKED -> {
                status = Component.translatable("gui.redplanet.hangar.status.blocked", problems);
                colour = WARN;
            }
            case HangarBlockEntity.STATUS_BUILDING -> {
                status = Component.translatable("gui.redplanet.hangar.status.building",
                        progress * 100 / Tuning.HANGAR_BUILD_TICKS);
                colour = PROGRESS;
            }
            case HangarBlockEntity.STATUS_NO_POWER -> {
                status = Component.translatable("gui.redplanet.hangar.status.no_power");
                colour = BAD;
            }
            default -> {
                status = Component.translatable("gui.redplanet.hangar.status.ready_size",
                        menu.get(HangarBlockEntity.DATA_WIDTH), menu.get(HangarBlockEntity.DATA_DEPTH),
                        menu.get(HangarBlockEntity.DATA_HEIGHT));
                colour = GOOD;
            }
        }
        graphics.drawString(font, status, 8, 78, colour, false);
        int rovers = menu.get(HangarBlockEntity.DATA_ROVERS);
        if (rovers > 0) {
            graphics.drawString(font, Component.translatable("gui.redplanet.hangar.rovers", rovers), 8, 87, DIM, false);
        }
        graphics.drawString(font, Component.translatable("gui.redplanet.hangar.power",
                kilo(menu.get(HangarBlockEntity.DATA_ENERGY)), kilo(menu.get(HangarBlockEntity.DATA_CAPACITY))),
                8, 124, LABEL, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.hangar.solar",
                menu.get(HangarBlockEntity.DATA_SOLAR), menu.get(HangarBlockEntity.DATA_PANELS)), 8, 134, DIM, false);
    }

    /** Hundreds of FE as thousands, one decimal place: 1234 → "123.4". */
    private static String kilo(int hundreds) {
        return (hundreds / 10) + "." + (hundreds % 10);
    }
}

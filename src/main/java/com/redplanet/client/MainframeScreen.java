package com.redplanet.client;

import com.redplanet.display.MachineReadings;
import com.redplanet.mainframe.MainframeMenu;
import com.redplanet.mainframe.MainframeTerminalBlockEntity;
import com.redplanet.mainframe.Route;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The Astrogation Mainframe's terminal: the route with arrows to step through the six, its progress bar,
 * the power coming in and the time left at that rate, what the mainframe is doing, a power limit slider
 * in steps from paused to unlimited, the blank chip and course plot slots, and the inventory.
 */
public class MainframeScreen extends AbstractContainerScreen<MainframeMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF8B8B8B;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int SCREEN = 0xFF10161A;
    private static final int BAR = 0xFF3FB8D8;
    private static final int BAR_DONE = 0xFF5ADC78;
    private static final int GOOD = 0xFF5ADC78;
    private static final int WARN = 0xFFE8A33A;
    private static final int BAD = 0xFFE05050;

    private static final int BAR_X = 8, BAR_Y = 38, BAR_W = 160, BAR_H = 12;

    private LimitSlider slider;
    private boolean draggingSlider;

    public MainframeScreen(MainframeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MainframeMenu.WIDTH;
        imageHeight = MainframeMenu.HEIGHT;
        inventoryLabelY = MainframeMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("<"), button -> step(-1))
                .bounds(leftPos + 8, topPos + 17, 14, 16).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> step(1))
                .bounds(leftPos + 154, topPos + 17, 14, 16).build());
        slider = addRenderableWidget(new LimitSlider(leftPos + 8, topPos + 92, 100, 18, menu.initialLimit()));
    }

    private void step(int by) {
        Route next = Route.byOrdinal(menu.route().ordinal() + by);
        click(next.ordinal());
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    // The container screen keeps drags for its slots; the slider gets them while it is held.
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        draggingSlider = button == 0 && slider.isMouseOver(mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingSlider && button == 0) {
            return slider.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingSlider && button == 0) {
            draggingSlider = false;
            slider.mouseReleased(mouseX, mouseY, button);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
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
        // The route's screen, between the arrows.
        graphics.fill(x + 24, y + 17, x + 152, y + 33, SCREEN);
        // Progress bar.
        graphics.fill(x + BAR_X - 1, y + BAR_Y - 1, x + BAR_X + BAR_W + 1, y + BAR_Y + BAR_H + 1, PANEL_EDGE_DARK);
        graphics.fill(x + BAR_X, y + BAR_Y, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, SCREEN);
        double fraction = menu.fraction();
        int filled = (int) Math.round(fraction * BAR_W);
        if (filled > 0) {
            graphics.fill(x + BAR_X, y + BAR_Y, x + BAR_X + filled, y + BAR_Y + BAR_H, fraction >= 1.0 ? BAR_DONE : BAR);
        }
        for (Slot slot : menu.slots) {
            int sx = x + slot.x, sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, PANEL_EDGE_DARK);
            graphics.fill(sx, sy, sx + 17, sy + 17, PANEL_EDGE_LIGHT);
            graphics.fill(sx, sy, sx + 16, sy + 16, SLOT);
        }
        // An arrow from the chip slot to the plot slot.
        int ay = y + MainframeMenu.SLOTS_Y + 7;
        graphics.fill(x + MainframeMenu.CHIP_X + 20, ay, x + MainframeMenu.PLOT_X - 6, ay + 2, DIM);
        graphics.fill(x + MainframeMenu.PLOT_X - 6, ay - 2, x + MainframeMenu.PLOT_X - 5, ay + 4, DIM);
        graphics.fill(x + MainframeMenu.PLOT_X - 5, ay - 1, x + MainframeMenu.PLOT_X - 4, ay + 3, DIM);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DIM, false);
        Component route = menu.route().title();
        graphics.drawString(font, route, 88 - font.width(route) / 2, 21, 0xFF7FD8F0, false);

        double fraction = menu.fraction();
        String percent = String.format("%.1f%%", fraction * 100.0);
        graphics.drawString(font, percent, BAR_X + BAR_W / 2 - font.width(percent) / 2, BAR_Y + 2, 0xFFFFFFFF, true);

        int input = menu.input();
        graphics.drawString(font, Component.translatable("gui.redplanet.mainframe.input", String.format("%,d", input)),
                8, 55, input > 0 ? LABEL : DIM, false);
        long remainingK = menu.remainingK();
        Component left;
        if (remainingK == 0L) {
            left = Component.translatable("gui.redplanet.mainframe.done");
        } else if (input <= 0) {
            left = Component.translatable("gui.redplanet.mainframe.left_never", String.format("%,d", remainingK));
        } else {
            long ticks = (long) Math.ceil(remainingK * 1000.0 / input);
            left = Component.translatable("gui.redplanet.mainframe.left", MachineReadings.duration(ticks));
        }
        graphics.drawString(font, left, 8, 66, LABEL, false);

        int status = menu.status();
        int colour = switch (status) {
            case MainframeTerminalBlockEntity.STATUS_CALCULATING -> GOOD;
            case MainframeTerminalBlockEntity.STATUS_UNFORMED, MainframeTerminalBlockEntity.STATUS_NO_POWER -> BAD;
            default -> WARN;
        };
        graphics.drawString(font, Component.translatable(MainframeTerminalBlockEntity.statusKey(status)), 8, 78, colour, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.mainframe.chip"), MainframeMenu.CHIP_X - 2,
                MainframeMenu.SLOTS_Y - 10, DIM, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.mainframe.plot"), MainframeMenu.PLOT_X - 2,
                MainframeMenu.SLOTS_Y - 10, DIM, false);
    }

    /** The power limit in steps: paused, 100 FE/t ... 64,000 FE/t, unlimited. */
    private final class LimitSlider extends AbstractSliderButton {
        private static final int LAST = MainframeTerminalBlockEntity.UNLIMITED;
        private int sent;

        LimitSlider(int x, int y, int width, int height, int initial) {
            super(x, y, width, height, Component.empty(), (double) initial / LAST);
            sent = initial;
            updateMessage();
        }

        int index() {
            return Mth.clamp((int) Math.round(value * LAST), 0, LAST);
        }

        @Override
        protected void updateMessage() {
            int step = MainframeTerminalBlockEntity.LIMIT_STEPS[index()];
            setMessage(step < 0 ? Component.translatable("gui.redplanet.mainframe.limit_none")
                    : step == 0 ? Component.translatable("gui.redplanet.mainframe.limit_paused")
                    : Component.translatable("gui.redplanet.mainframe.limit", String.format("%,d", step)));
        }

        @Override
        protected void applyValue() {
            int index = index();
            if (index != sent) {
                sent = index;
                click(MainframeMenu.LIMIT_BUTTON + index);
            }
        }
    }
}

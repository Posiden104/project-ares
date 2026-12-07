package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.ResistorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

/**
 * The resistor's screen: a slider and a number box, both bound to the same setting in FE/t, and a
 * readout of what it is actually burning.
 *
 * <p>Moving either one moves the other and sends the new value to the server.
 */
public class ResistorScreen extends AbstractContainerScreen<ResistorMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int DIM = 0xFF8A8F96;
    private static final int HOT = 0xFFE8A33A;

    private ResistanceSlider slider;
    private EditBox box;
    private int value;
    /** Set while one control is updating the other, so it does not echo back. */
    private boolean syncing;

    public ResistorScreen(ResistorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 86;
        value = menu.initialResistance();
    }

    @Override
    protected void init() {
        super.init();
        slider = addRenderableWidget(new ResistanceSlider(leftPos + 8, topPos + 22, 108, 20, value));
        box = new EditBox(font, leftPos + 122, topPos + 23, 46, 18, Component.translatable("gui.redplanet.resistor.value"));
        box.setMaxLength(String.valueOf(Tuning.RESISTOR_MAX).length());
        box.setFilter(text -> text.isEmpty() || text.chars().allMatch(Character::isDigit));
        box.setValue(String.valueOf(value));
        box.setResponder(this::typed);
        addRenderableWidget(box);
    }

    private void typed(String text) {
        if (syncing || text.isEmpty()) {
            return;
        }
        int typed = Mth.clamp(Integer.parseInt(text), 0, Tuning.RESISTOR_MAX);
        syncing = true;
        slider.set(typed);
        syncing = false;
        send(typed);
    }

    private void slid(int slid) {
        if (syncing) {
            return;
        }
        syncing = true;
        box.setValue(String.valueOf(slid));
        syncing = false;
        send(slid);
    }

    private void send(int next) {
        if (next != value && minecraft != null && minecraft.gameMode != null) {
            value = next;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, next);
        }
    }

    /** Typing goes to the box while it has focus, not to the inventory key handling (E would close the screen). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (box.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            return box.keyPressed(keyCode, scanCode, modifiers) || box.canConsumeInput();
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /**
     * Click and hold on the slider drags it (issues.md). The container screen keeps drags for its slots
     * and never passes them to its widgets, so the slider is fed here while the button that pressed it
     * is held.
     */
    private boolean draggingSlider;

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
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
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
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        int draw = menu.draw();
        graphics.drawString(font, Component.translatable("gui.redplanet.resistor.draw", draw), 8, 50,
                draw > 0 ? HOT : DIM, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.resistor.hint"), 8, 64, DIM, false);
    }

    /** A slider over 0 to the maximum, in whole FE/t. */
    private final class ResistanceSlider extends AbstractSliderButton {
        ResistanceSlider(int x, int y, int width, int height, int initial) {
            super(x, y, width, height, Component.empty(), (double) initial / Tuning.RESISTOR_MAX);
            updateMessage();
        }

        int current() {
            return (int) Math.round(value * Tuning.RESISTOR_MAX);
        }

        void set(int fe) {
            value = Mth.clamp((double) fe / Tuning.RESISTOR_MAX, 0.0, 1.0);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("gui.redplanet.resistor.setting", current()));
        }

        @Override
        protected void applyValue() {
            slid(current());
        }
    }
}

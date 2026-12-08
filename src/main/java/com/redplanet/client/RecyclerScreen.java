package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import com.redplanet.machine.recycler.RecyclerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import com.redplanet.machine.RedPlanetRecipes;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The recycler's screen, in the fabricator's flat style: input, a grinding arrow, the output, and
 * under them the meter: what the machine has ground so far, labelled with what it is making, as a bar
 * that drops one into the output when it fills. That bar is the part a player needs to understand —
 * one item in does not mean one item out. The Clean button beside it throws the meter away.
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
    /** The gauge while the crank drives it: turns wound ahead. */
    private static final int CRANK = 0xFFC8CCD2;
    private static final int LABEL = 0xFFC8CCD2;

    public static final int ARROW_X = 74, ARROW_Y = 35, ARROW_W = 30, ARROW_H = 8;
    /** The iron powder bar: what has been ground so far toward the next raw iron. */
    private static final int METER_X = 47, METER_Y = 62, METER_W = 85, METER_H = 5;
    private static final int GAUGE_X = 154, GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 54;
    /** Room for the meter's label, up to the power gauge. */
    private static final int LABEL_W = GAUGE_X - METER_X - 3;
    /** Throws the meter away: left of the bar, level with it. */
    private static final int CLEAN_X = 8, CLEAN_Y = 57, CLEAN_W = 34, CLEAN_H = 14;
    /** The label when the input is waiting on a meter that holds something else. */
    private static final int WARNING = 0xFFE8A33A;

    private @Nullable Button cleanButton;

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
            graphics.renderComponentTooltip(font, menu.drive() == RecyclerBlockEntity.DRIVE_MOTOR
                    ? List.of(
                            Component.translatable("gui.redplanet.recycler.motor"),
                            Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                            Component.translatable("gui.redplanet.fabricator.draw", menu.cost()))
                    : List.of(
                            Component.translatable("gui.redplanet.recycler.crank"),
                            Component.translatable("gui.redplanet.recycler.crank_hint")),
                    mouseX, mouseY);
        }
        if (isHovering(METER_X, METER_Y - 11, METER_W, METER_H + 13, mouseX, mouseY)) {
            ItemStack pending = menu.pending();
            List<Component> lines = new ArrayList<>();
            if (menu.heldUp() != RecyclerBlockEntity.BLOCKED_NONE) {
                lines.add(heldUpText().copy().withColor(WARNING));
            }
            if (pending.isEmpty()) {
                lines.add(Component.translatable("gui.redplanet.recycler.empty"));
                lines.add(Component.translatable("gui.redplanet.recycler.empty_hint"));
            } else {
                lines.add(Component.translatable("gui.redplanet.recycler.making", pending.getHoverName()));
                lines.add(Component.translatable("gui.redplanet.recycler.making_hint", pending.getHoverName()));
                if (blocked()) {
                    lines.add(Component.translatable("gui.redplanet.recycler.blocked_hint", pending.getHoverName())
                            .withColor(WARNING));
                }
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    @Override
    protected void init() {
        super.init();
        cleanButton = addRenderableWidget(Button.builder(Component.translatable("gui.redplanet.recycler.clean"),
                        b -> {
                            if (minecraft != null && minecraft.gameMode != null) {
                                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, RecyclerMenu.BUTTON_CLEAN);
                            }
                        })
                .bounds(leftPos + CLEAN_X, topPos + CLEAN_Y, CLEAN_W, CLEAN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.redplanet.recycler.clean_hint")))
                .build());
        cleanButton.active = !menu.pending().isEmpty();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (cleanButton != null) {
            cleanButton.active = !menu.pending().isEmpty();
        }
    }

    /** Why a tier 2 mill is held up: no air or no coolant. */
    private Component heldUpText() {
        return Component.translatable(menu.heldUp() == RecyclerBlockEntity.BLOCKED_NO_AIR
                ? "gui.redplanet.tier2.no_air" : "gui.redplanet.tier2.no_coolant");
    }

    /** The input holds something that grinds into a different result from the one the meter holds. */
    private boolean blocked() {
        ItemStack pending = menu.pending();
        ItemStack input = menu.slots.get(RecyclerBlockEntity.INPUT_SLOT).getItem();
        if (pending.isEmpty() || input.isEmpty() || minecraft == null || minecraft.level == null) {
            return false;
        }
        return minecraft.level.getRecipeManager()
                .getRecipeFor(RedPlanetRecipes.RECYCLING.get(), new SingleRecipeInput(input), minecraft.level)
                .map(recipe -> !ItemStack.isSameItem(recipe.value().result(), pending))
                .orElse(false);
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
                    x + GAUGE_X + GAUGE_W - 1, y + GAUGE_Y + GAUGE_H,
                    menu.drive() == RecyclerBlockEntity.DRIVE_MOTOR ? ENERGY : CRANK);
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
        ItemStack pending = menu.pending();
        boolean heldUp = menu.heldUp() != RecyclerBlockEntity.BLOCKED_NONE;
        Component label = heldUp ? heldUpText()
                : pending.isEmpty() ? Component.translatable("gui.redplanet.recycler.empty")
                : Component.translatable(menu.compacting() > 0
                        ? "gui.redplanet.recycler.compacting" : "gui.redplanet.recycler.making", pending.getHoverName());
        graphics.drawString(font, font.plainSubstrByWidth(label.getString(), LABEL_W), METER_X, METER_Y - 10,
                heldUp || blocked() ? WARNING : LABEL, false);
    }
}

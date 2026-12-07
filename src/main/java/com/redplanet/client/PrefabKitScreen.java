package com.redplanet.client;

import com.redplanet.prefab.PrefabKitBlockEntity;
import com.redplanet.prefab.Prefabs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A placed prefab kit, sneak-used: every block its building takes, with each block the kit accepts in
 * its place drawn beside it, and how many are loaded against how many the whole building takes. Read
 * from the client's copy of the kit, so it shows the kit as it was when opened. Scrolls with the wheel.
 */
public class PrefabKitScreen extends Screen {
    private static final int WIDTH = 236;
    private static final int ROW = 20;
    private static final int ROWS = 9;

    private record Row(List<Item> accepts, int total, int loaded) {}

    private final List<Row> rows = new ArrayList<>();
    private int scroll;

    private PrefabKitScreen(Component title, PrefabKitBlockEntity kit) {
        super(title);
        Map<Item, Integer> totals = new LinkedHashMap<>();
        for (PrefabKitBlockEntity.Step step : kit.plan()) {
            Prefabs.Cost cost = Prefabs.cost(step.state());
            if (cost != null) {
                totals.merge(cost.item(), cost.count(), Integer::sum);
            }
        }
        totals.forEach((item, total) -> rows.add(new Row(Prefabs.alternatives(item), total, kit.stored(item))));
        rows.sort((a, b) -> Integer.compare(b.total(), a.total()));
    }

    /** Opens the screen for the kit at {@code pos}, from the block's sneak-use. */
    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof PrefabKitBlockEntity kit) {
            Component name = kit.blueprint() == null ? Component.translatable("block.redplanet.prefab_kit")
                    : Prefabs.name(kit.blueprint());
            minecraft.setScreen(new PrefabKitScreen(Component.translatable("gui.redplanet.prefab.title", name), kit));
        }
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - (34 + ROWS * ROW)) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        int bottom = y + 34 + ROWS * ROW;
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, bottom + 1, 0xFF5A6470);
        graphics.fill(x, y, x + WIDTH, bottom, 0xF0181C22);
        graphics.drawString(font, title, x + 8, y + 7, 0xFFFFFF, false);
        graphics.drawString(font, Component.translatable("gui.redplanet.prefab.header"), x + 8, y + 19, 0x9AA6B2, false);
        if (rows.isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.redplanet.prefab.empty"), x + 8, y + 40, 0xFF8080, false);
            return;
        }
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
            Row row = rows.get(scroll + i);
            int ry = y + 32 + i * ROW;
            if (i % 2 == 0) {
                graphics.fill(x + 4, ry - 1, x + WIDTH - 4, ry + ROW - 1, 0x20FFFFFF);
            }
            // The default item, its name, then everything else it accepts.
            ItemStack first = new ItemStack(row.accepts().get(0));
            graphics.renderItem(first, x + 8, ry + 1);
            int ix = x + 28;
            String name = font.plainSubstrByWidth(first.getHoverName().getString(), 110);
            graphics.drawString(font, name, ix, ry + 6, 0xFFFFFF, false);
            if (mouseX >= x + 8 && mouseX < x + 24 && mouseY >= ry + 1 && mouseY < ry + 17) {
                hovered = first;
            }
            int ax = ix + 114;
            for (int k = 1; k < row.accepts().size() && k < 4; k++) {
                ItemStack other = new ItemStack(row.accepts().get(k));
                graphics.renderItem(other, ax, ry + 1);
                if (mouseX >= ax && mouseX < ax + 16 && mouseY >= ry + 1 && mouseY < ry + 17) {
                    hovered = other;
                }
                ax += 18;
            }
            Component count = Component.translatable("gui.redplanet.prefab.loaded", row.loaded(), row.total());
            int colour = row.loaded() >= row.total() ? 0x80E080 : 0xE0C060;
            graphics.drawString(font, count, x + WIDTH - 8 - font.width(count), ry + 6, colour, false);
        }
        if (rows.size() > ROWS) {
            // A thin scroll bar down the right.
            int track = ROWS * ROW;
            int knob = Math.max(8, track * ROWS / rows.size());
            int knobY = y + 32 + (track - knob) * scroll / (rows.size() - ROWS);
            graphics.fill(x + WIDTH - 3, knobY, x + WIDTH - 1, knobY + knob, 0xFF9AA6B2);
        }
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, rows.size() - ROWS));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

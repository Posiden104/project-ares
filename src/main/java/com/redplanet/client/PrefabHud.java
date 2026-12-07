package com.redplanet.client;

import com.redplanet.prefab.PrefabKitBlockEntity;
import com.redplanet.prefab.Prefabs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Looking at a prefab kit: which building it makes, what it is doing, and the blocks it needs with how
 * many are loaded. Blocks still short come first.
 */
public final class PrefabHud {
    private PrefabHud() {}

    private static final int WIDTH = 168;
    private static final int ROW = 18;
    private static final int MAX_ROWS = 8;
    private static final int COLOUR_PANEL = 0xA0101418;
    private static final int COLOUR_TEXT = 0xFFE0E0E0;
    private static final int COLOUR_DIM = 0xFF8A8F96;
    private static final int COLOUR_DONE = 0xFF9CCC65;
    private static final int COLOUR_SHORT = 0xFFFFB74D;
    private static final int COLOUR_BAD = 0xFFE57373;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui
                || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof PrefabKitBlockEntity kit)) {
            return;
        }
        Font font = minecraft.font;
        List<Map.Entry<Item, Integer>> rows = new ArrayList<>(kit.needed().entrySet());
        // Shortest of what it needs first; then the most needed.
        rows.sort(Comparator.<Map.Entry<Item, Integer>>comparingInt(e -> kit.stored(e.getKey()) >= e.getValue() ? 1 : 0)
                .thenComparingInt(e -> -e.getValue()));
        int shown = Math.min(rows.size(), MAX_ROWS);
        boolean more = rows.size() > MAX_ROWS;
        List<net.minecraft.util.FormattedCharSequence> status = font.split(status(kit), WIDTH - 8);
        int height = 17 + status.size() * 10 + shown * ROW + (more ? 10 : 0);
        int left = graphics.guiWidth() / 2 + 14;
        int top = graphics.guiHeight() / 2 - height / 2;
        graphics.fill(left, top, left + WIDTH, top + height, COLOUR_PANEL);

        Component title = kit.blueprint() == null ? Component.translatable("block.redplanet.prefab_kit")
                : Prefabs.name(kit.blueprint());
        graphics.drawString(font, title, left + 4, top + 4, COLOUR_TEXT, false);
        int y = top + 15;
        for (net.minecraft.util.FormattedCharSequence line : status) {
            graphics.drawString(font, line, left + 4, y, statusColour(kit), false);
            y += 10;
        }
        y += 1;
        for (int i = 0; i < shown; i++) {
            Map.Entry<Item, Integer> row = rows.get(i);
            int have = Math.min(kit.stored(row.getKey()), row.getValue());
            graphics.renderItem(new ItemStack(row.getKey()), left + 4, y);
            String count = have + " / " + row.getValue();
            graphics.drawString(font, count, left + WIDTH - 4 - font.width(count), y + 5,
                    have >= row.getValue() ? COLOUR_DONE : COLOUR_SHORT, false);
            String name = font.plainSubstrByWidth(com.redplanet.prefab.Prefabs.label(row.getKey()).getString(),
                    WIDTH - 30 - font.width(count));
            graphics.drawString(font, name, left + 23, y + 5, COLOUR_TEXT, false);
            y += ROW;
        }
        if (more) {
            graphics.drawString(font, Component.translatable("hud.redplanet.prefab.more", rows.size() - MAX_ROWS),
                    left + 4, y, COLOUR_DIM, false);
        }
    }

    private static Component status(PrefabKitBlockEntity kit) {
        return switch (kit.phase()) {
            case NO_BLUEPRINT -> Component.translatable("hud.redplanet.prefab.no_blueprint");
            case BLOCKED -> Component.translatable(kit.blocked() == 1 ? "hud.redplanet.prefab.blocked_one"
                    : "hud.redplanet.prefab.blocked", kit.blocked());
            case BUILDING -> Component.translatable("hud.redplanet.prefab.building");
            case LOADING -> kit.needed().isEmpty() ? Component.translatable("hud.redplanet.prefab.ready")
                    : Component.translatable("hud.redplanet.prefab.loading");
        };
    }

    private static int statusColour(PrefabKitBlockEntity kit) {
        return switch (kit.phase()) {
            case NO_BLUEPRINT, BLOCKED -> COLOUR_BAD;
            case BUILDING -> COLOUR_DONE;
            case LOADING -> COLOUR_DIM;
        };
    }
}

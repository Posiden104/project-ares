package com.redplanet.client;

import com.redplanet.machine.fabricator.FabricatingRecipe;
import com.redplanet.machine.fabricator.FabricatorBlockEntity;
import com.redplanet.machine.fabricator.FabricatorMenu;
import com.redplanet.machine.fabricator.FabricatorPlanner;
import com.redplanet.machine.fabricator.FabricatorPlanner.QueueEntry;
import com.redplanet.network.FabricatorCancelPayload;
import com.redplanet.network.FabricatorQueuePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The fabricator's screen: materials on the left, a scrolling list of everything they can make in the
 * middle, outputs and power on the right, and the queue underneath.
 *
 * <p>The list only offers what the materials can still pay for once the queue has taken its share,
 * so clicking an entry always queues something real. The search box over it narrows it to results whose
 * name (or item id) holds every word typed; right-click the box to clear it. Click queues one, shift-click as many as the
 * materials allow; clicking a queue entry takes one off, shift-click the whole line.
 *
 * <p>Drawn from flat fills rather than a texture, in the ship's palette. A painted texture can replace
 * {@link #renderBg} later without touching anything else.
 */
public class FabricatorScreen extends AbstractContainerScreen<FabricatorMenu> {
    private static final int PANEL = 0xFF3A3D42;
    private static final int PANEL_EDGE_LIGHT = 0xFF5C6068;
    private static final int PANEL_EDGE_DARK = 0xFF1E2024;
    private static final int SLOT = 0xFF26282C;
    private static final int SLOT_HOVER = 0xFF44484F;
    private static final int SLOT_STALLED = 0xFF5A2A26;
    private static final int TRACK = 0xFF1A1B1E;
    private static final int THUMB = 0xFF8A8F98;
    private static final int PROGRESS = 0xFFE8A33A;
    private static final int ENERGY = 0xFFD8453A;
    private static final int LABEL = 0xFFC8CCD2;
    private static final int LABEL_DIM = 0xFF7C8088;
    private static final int GOOD = 0xFF7FC97F;
    private static final int WARN = 0xFFE8A33A;
    private static final int BAD = 0xFFE0645A;

    // The recipe list: a grid of result icons with a scrollbar. Where things sit is the machine's
    // layout (FabricatorLayout): the precision assembler's screen is wider.
    private static final int GRID_COLS = 4, GRID_ROWS = 3, CELL = 18;
    private static final int SCROLL_W = 6, SCROLL_H = GRID_ROWS * CELL, THUMB_H = 15;
    private static final int GAUGE_Y = com.redplanet.machine.fabricator.FabricatorLayout.GAUGE_Y;
    private static final int GAUGE_W = com.redplanet.machine.fabricator.FabricatorLayout.GAUGE_W;
    private static final int GAUGE_H = com.redplanet.machine.fabricator.FabricatorLayout.GAUGE_H;
    private static final int WATER_W = com.redplanet.machine.fabricator.FabricatorLayout.WATER_W;
    public static final int PROGRESS_W = FabricatorBlockEntity.MAX_QUEUE * CELL, PROGRESS_H = 3;
    private static final int WATER = 0xFF3F76E4;

    private final int GRID_X, GRID_Y, SCROLL_X, SCROLL_Y, GAUGE_X, WATER_X, QUEUE_X, QUEUE_Y, PROGRESS_X, PROGRESS_Y;
    private final int LOCKER_WINDOW_X;

    /** A recipe the materials can make, and how many times. */
    private record Option(RecipeHolder<FabricatingRecipe> holder, int craftable) {}

    private List<Option> options = List.of();
    private int scrollRow;
    private boolean draggingScrollbar;
    /** Filters the list by name. The text is kept across a resize, which rebuilds the widgets. */
    private EditBox search;
    private String query = "";

    public FabricatorScreen(FabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        var layout = menu.layout();
        imageWidth = layout.width();
        imageHeight = layout.height();
        inventoryLabelY = layout.inventoryY() - 11;
        GRID_X = layout.gridX();
        GRID_Y = layout.gridY();
        SCROLL_X = layout.scrollX();
        SCROLL_Y = layout.gridY();
        GAUGE_X = layout.gaugeX();
        WATER_X = layout.waterX();
        QUEUE_X = layout.queueX();
        QUEUE_Y = layout.queueY();
        PROGRESS_X = layout.progressX();
        PROGRESS_Y = layout.progressY();
        LOCKER_WINDOW_X = layout.width() + 4;
    }

    /** The progress bar's area, from the panel's corner: x, y, width, height. For JEI's click area. */
    public int[] progressArea() {
        return new int[] {PROGRESS_X, PROGRESS_Y - 1, PROGRESS_W, PROGRESS_H + 2};
    }

    @Override
    protected void init() {
        super.init();
        int width = SCROLL_X + SCROLL_W - GRID_X;
        search = new EditBox(font, leftPos + GRID_X + 1, topPos + com.redplanet.machine.fabricator.FabricatorLayout.SEARCH_Y,
                width - 2, com.redplanet.machine.fabricator.FabricatorLayout.SEARCH_H,
                Component.translatable("gui.redplanet.fabricator.search"));
        search.setMaxLength(50);
        search.setHint(Component.translatable("gui.redplanet.fabricator.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scrollRow = 0;
            refreshOptions();
        });
        addRenderableWidget(search);
        refreshOptions();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshOptions();
    }

    /** Recomputes the list from the materials and the queue; cheap enough to run every tick. */
    private void refreshOptions() {
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        RecipeManager recipes = minecraft.level.getRecipeManager();
        // Queued crafts have already taken their materials, so the inputs and outputs are exactly what is free.
        List<ItemStack> free = new ArrayList<>(menu.materials());
        // What touching input lockers hold counts too.
        free.addAll(FabricatorPlanner.copy(menu.linked()));
        List<Option> next = new ArrayList<>();
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        for (RecipeHolder<FabricatingRecipe> holder : FabricatorPlanner.all(recipes)) {
            if (holder.value().tier() > menu.tier()) {
                continue; // a precision assembler recipe, on a fabricator
            }
            if (!matches(holder.value().result(), words)) {
                continue;
            }
            int n = FabricatorPlanner.maxCrafts(free, holder.value(), FabricatorBlockEntity.MAX_PER_ENTRY);
            if (n > 0) {
                next.add(new Option(holder, n));
            }
        }
        next.sort(Comparator.comparing(o -> o.holder().value().result().getHoverName().getString()));
        options = next;
        scrollRow = Mth.clamp(scrollRow, 0, maxScroll());
    }

    /** Whether the result's name or item id holds every search word. */
    private static boolean matches(ItemStack result, String[] words) {
        String name = result.getHoverName().getString().toLowerCase(Locale.ROOT);
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(result.getItem()).getPath();
        for (String word : words) {
            if (!word.isEmpty() && !name.contains(word) && !id.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private int maxScroll() {
        int rows = (options.size() + GRID_COLS - 1) / GRID_COLS;
        return Math.max(0, rows - GRID_ROWS);
    }

    // --- Hit testing ---

    /** The option under the mouse, or -1. */
    private int optionAt(double mouseX, double mouseY) {
        double rx = mouseX - leftPos - GRID_X, ry = mouseY - topPos - GRID_Y;
        if (rx < 0 || ry < 0 || rx >= GRID_COLS * CELL || ry >= GRID_ROWS * CELL) {
            return -1;
        }
        int index = (scrollRow + (int) ry / CELL) * GRID_COLS + (int) rx / CELL;
        return index < options.size() ? index : -1;
    }

    /** The queue line under the mouse, or -1. */
    private int queueAt(double mouseX, double mouseY) {
        double rx = mouseX - leftPos - QUEUE_X, ry = mouseY - topPos - QUEUE_Y;
        if (rx < 0 || ry < 0 || ry >= CELL || rx >= FabricatorBlockEntity.MAX_QUEUE * CELL) {
            return -1;
        }
        int index = (int) rx / CELL;
        return index < menu.queue().size() ? index : -1;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        return isHovering(SCROLL_X, SCROLL_Y, SCROLL_W, SCROLL_H, mouseX, mouseY);
    }

    // --- Input ---

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (search.isMouseOver(mouseX, mouseY)) {
            if (button == 1) {
                search.setValue(""); // right-click clears, as in the creative search
            }
            search.setFocused(true);
            setFocused(search);
            return true;
        }
        // A click anywhere else lets go of the box, so E and the number keys work again.
        search.setFocused(false);
        if (button == 0) {
            int option = optionAt(mouseX, mouseY);
            if (option >= 0) {
                ResourceLocation id = options.get(option).holder().id();
                PacketDistributor.sendToServer(new FabricatorQueuePayload(menu.containerId, id, hasShiftDown() ? 0 : 1));
                click();
                return true;
            }
            int line = queueAt(mouseX, mouseY);
            if (line >= 0) {
                PacketDistributor.sendToServer(new FabricatorCancelPayload(menu.containerId, line, hasShiftDown() ? 0 : 1));
                click();
                return true;
            }
            if (overScrollbar(mouseX, mouseY) && maxScroll() > 0) {
                draggingScrollbar = true;
                scrollTo(mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll() > 0 && isHovering(GRID_X, GRID_Y, GRID_COLS * CELL + SCROLL_W + 2, GRID_ROWS * CELL, mouseX, mouseY)) {
            scrollRow = Mth.clamp(scrollRow - (int) Math.signum(scrollY), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search.isFocused() && keyCode != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            // Typing goes to the box: E must not close the screen, nor number keys swap hotbar items.
            search.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void scrollTo(double mouseY) {
        double t = (mouseY - topPos - SCROLL_Y - THUMB_H / 2.0) / (SCROLL_H - THUMB_H);
        scrollRow = Mth.clamp((int) Math.round(t * maxScroll()), 0, maxScroll());
    }

    private void click() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    // --- Drawing ---

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);

        int option = optionAt(mouseX, mouseY);
        int line = queueAt(mouseX, mouseY);
        if (option >= 0) {
            graphics.renderComponentTooltip(font, optionTooltip(options.get(option)), mouseX, mouseY);
        } else if (line >= 0) {
            graphics.renderComponentTooltip(font, queueTooltip(line), mouseX, mouseY);
        } else if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>(List.of(
                    Component.translatable("gui.redplanet.energy", menu.energy(), menu.capacity()),
                    Component.translatable("gui.redplanet.fabricator.draw", menu.cost())));
            if (menu.batch() > 1) {
                lines.add(Component.translatable("gui.redplanet.assembler.batch", menu.batch()).withStyle(ChatFormatting.GRAY));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (WATER_X >= 0 && isHovering(WATER_X, GAUGE_Y, WATER_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.redplanet.tier2.water", menu.coolant(), menu.coolantCapacity())),
                    mouseX, mouseY);
        }
    }

    private List<Component> optionTooltip(Option option) {
        FabricatingRecipe recipe = option.holder().value();
        List<Component> lines = new ArrayList<>();
        lines.add(resultName(recipe));
        for (SizedIngredient wanted : recipe.ingredients()) {
            ItemStack[] shown = wanted.ingredient().getItems();
            Component name = shown.length > 0 ? shown[0].getHoverName() : Component.literal("?");
            lines.add(Component.translatable("gui.redplanet.fabricator.needs", wanted.count(), name)
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(timeLine(recipe));
        lines.add(Component.translatable("gui.redplanet.fabricator.can_make", option.craftable())
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.redplanet.fabricator.queue_hint").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    private List<Component> queueTooltip(int line) {
        QueueEntry entry = menu.queue().get(line);
        List<Component> lines = new ArrayList<>();
        FabricatingRecipe recipe = recipe(entry.recipe());
        lines.add(recipe == null ? Component.literal(entry.recipe().toString()) : resultName(recipe));
        lines.add(Component.translatable("gui.redplanet.fabricator.queued", entry.count()).withStyle(ChatFormatting.GRAY));
        if (line == 0 && menu.status() != FabricatorBlockEntity.STATUS_IDLE) {
            lines.add(statusText().copy().withColor(statusColor()));
        }
        lines.add(Component.translatable("gui.redplanet.fabricator.cancel_hint").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    private static Component resultName(FabricatingRecipe recipe) {
        ItemStack result = recipe.result();
        return result.getCount() > 1
                ? Component.translatable("gui.redplanet.fabricator.result_many", result.getCount(), result.getHoverName())
                : result.getHoverName();
    }

    private Component timeLine(FabricatingRecipe recipe) {
        // The working ticks: fewer on a faster machine, each at that machine's cost.
        int time = (recipe.time() + menu.speed() - 1) / menu.speed();
        return Component.translatable("gui.redplanet.fabricator.time",
                String.format("%.1f", time / 20.0), time * menu.cost()).withStyle(ChatFormatting.GRAY);
    }

    private FabricatingRecipe recipe(ResourceLocation id) {
        return minecraft == null || minecraft.level == null
                ? null : FabricatorPlanner.lookup(minecraft.level.getRecipeManager(), id);
    }

    private Component statusText() {
        return Component.translatable(switch (menu.status()) {
            case FabricatorBlockEntity.STATUS_WORKING -> "gui.redplanet.fabricator.status.working";
            case FabricatorBlockEntity.STATUS_MISSING -> "gui.redplanet.fabricator.status.missing";
            case FabricatorBlockEntity.STATUS_OUTPUT_FULL -> "gui.redplanet.fabricator.status.output_full";
            case FabricatorBlockEntity.STATUS_NO_POWER -> "gui.redplanet.fabricator.status.no_power";
            case FabricatorBlockEntity.STATUS_NO_AIR -> "gui.redplanet.tier2.no_air";
            case FabricatorBlockEntity.STATUS_NO_COOLANT -> "gui.redplanet.tier2.no_coolant";
            default -> "gui.redplanet.fabricator.status.idle";
        });
    }

    private int statusColor() {
        return switch (menu.status()) {
            case FabricatorBlockEntity.STATUS_WORKING -> GOOD;
            case FabricatorBlockEntity.STATUS_MISSING, FabricatorBlockEntity.STATUS_NO_POWER,
                    FabricatorBlockEntity.STATUS_NO_AIR, FabricatorBlockEntity.STATUS_NO_COOLANT -> BAD;
            case FabricatorBlockEntity.STATUS_OUTPUT_FULL -> WARN;
            default -> LABEL_DIM;
        };
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;

        // Panel with a bevelled edge.
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        graphics.fill(x, y, x + imageWidth, y + 1, PANEL_EDGE_LIGHT);
        graphics.fill(x, y, x + 1, y + imageHeight, PANEL_EDGE_LIGHT);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, PANEL_EDGE_DARK);

        if (menu.hasLocker()) {
            renderLockerWindow(graphics);
        }
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                slotWell(graphics, x + slot.x - 1, y + slot.y - 1, SLOT);
            }
        }

        renderRecipeGrid(graphics, mouseX, mouseY);
        renderQueue(graphics, mouseX, mouseY);

        // Progress on the head of the queue, filling left to right.
        graphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + PROGRESS_W, y + PROGRESS_Y + PROGRESS_H, TRACK);
        int max = menu.maxProgress();
        if (max > 0 && menu.progress() > 0 && !menu.queue().isEmpty()) {
            int filled = Math.min(PROGRESS_W, menu.progress() * PROGRESS_W / max);
            graphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + filled, y + PROGRESS_Y + PROGRESS_H, PROGRESS);
        }

        if (WATER_X >= 0) {
            // Coolant gauge, filling bottom to top.
            graphics.fill(x + WATER_X, y + GAUGE_Y, x + WATER_X + WATER_W, y + GAUGE_Y + GAUGE_H, TRACK);
            if (menu.coolantCapacity() > 0 && menu.coolant() > 0) {
                int filled = Math.max(1, Math.min(GAUGE_H, menu.coolant() * GAUGE_H / menu.coolantCapacity()));
                graphics.fill(x + WATER_X + 1, y + GAUGE_Y + GAUGE_H - filled,
                        x + WATER_X + WATER_W - 1, y + GAUGE_Y + GAUGE_H, WATER);
            }
        }

        // Power gauge, filling bottom to top.
        graphics.fill(x + GAUGE_X, y + GAUGE_Y, x + GAUGE_X + GAUGE_W, y + GAUGE_Y + GAUGE_H, TRACK);
        int capacity = menu.capacity();
        if (capacity > 0 && menu.energy() > 0) {
            int filled = Math.max(1, menu.energy() * GAUGE_H / capacity);
            graphics.fill(x + GAUGE_X + 1, y + GAUGE_Y + GAUGE_H - filled,
                    x + GAUGE_X + GAUGE_W - 1, y + GAUGE_Y + GAUGE_H, ENERGY);
        }
    }

    private void renderRecipeGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + GRID_X, y = topPos + GRID_Y;
        int hovered = optionAt(mouseX, mouseY);
        if (options.isEmpty()) {
            // One recessed panel with a hint, rather than empty wells with text running across them.
            graphics.fill(x, y, x + GRID_COLS * CELL, y + GRID_ROWS * CELL, PANEL_EDGE_DARK);
            graphics.fill(x + 1, y + 1, x + GRID_COLS * CELL, y + GRID_ROWS * CELL, PANEL_EDGE_LIGHT);
            graphics.fill(x + 1, y + 1, x + GRID_COLS * CELL - 1, y + GRID_ROWS * CELL - 1, SLOT);
        }
        for (int row = 0; row < GRID_ROWS && !options.isEmpty(); row++) {
            for (int col = 0; col < GRID_COLS; col++) {
                int index = (scrollRow + row) * GRID_COLS + col;
                int cx = x + col * CELL, cy = y + row * CELL;
                slotWell(graphics, cx, cy, index == hovered ? SLOT_HOVER : SLOT);
                if (index < options.size()) {
                    ItemStack result = options.get(index).holder().value().result();
                    graphics.renderItem(result, cx + 1, cy + 1);
                    graphics.renderItemDecorations(font, result, cx + 1, cy + 1);
                }
            }
        }
        if (options.isEmpty()) {
            Component empty = Component.translatable(query.isBlank()
                    ? "gui.redplanet.fabricator.empty" : "gui.redplanet.fabricator.no_match");
            graphics.drawCenteredString(font, empty, x + GRID_COLS * CELL / 2, y + GRID_ROWS * CELL / 2 - 4, LABEL_DIM);
        }

        // Scrollbar.
        int sx = leftPos + SCROLL_X, sy = topPos + SCROLL_Y;
        graphics.fill(sx, sy, sx + SCROLL_W, sy + SCROLL_H, TRACK);
        int max = maxScroll();
        int thumbY = max == 0 ? 0 : scrollRow * (SCROLL_H - THUMB_H) / max;
        graphics.fill(sx + 1, sy + thumbY, sx + SCROLL_W - 1, sy + thumbY + THUMB_H, max == 0 ? PANEL_EDGE_LIGHT : THUMB);
    }

    private void renderQueue(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + QUEUE_X, y = topPos + QUEUE_Y;
        List<QueueEntry> queue = menu.queue();
        int hovered = queueAt(mouseX, mouseY);
        for (int i = 0; i < FabricatorBlockEntity.MAX_QUEUE; i++) {
            int cx = x + i * CELL;
            boolean stalled = i == 0 && !queue.isEmpty()
                    && statusColor() == BAD;
            slotWell(graphics, cx, y, stalled ? SLOT_STALLED : i == hovered ? SLOT_HOVER : SLOT);
            if (stalled) {
                // A red frame, so a stuck head reads at a glance even with its item drawn over it.
                graphics.renderOutline(cx, y, CELL, CELL, BAD);
            }
            if (i < queue.size()) {
                FabricatingRecipe recipe = recipe(queue.get(i).recipe());
                if (recipe != null) {
                    ItemStack shown = recipe.result();
                    int count = queue.get(i).count();
                    graphics.renderItem(shown, cx + 1, y + 1);
                    graphics.renderItemDecorations(font, shown, cx + 1, y + 1, count > 1 ? String.valueOf(count) : "");
                    if (i == 0 && menu.batch() > 1 && menu.status() == FabricatorBlockEntity.STATUS_WORKING) {
                        // Two at once: a small "x2" in the corner.
                        graphics.pose().pushPose();
                        graphics.pose().translate(0, 0, 300);
                        graphics.drawString(font, "x" + menu.batch(), cx + 1, y + 1, GOOD, true);
                        graphics.pose().popPose();
                    }
                }
            }
        }
    }

    // The side window onto the input locker, right of the panel (LOCKER_WINDOW_X).
    private static final int LOCKER_WINDOW_W = FabricatorMenu.LOCKER_COLS * CELL + 14;
    private static final int LOCKER_WINDOW_H =
            FabricatorMenu.LOCKER_Y + (FabricatorMenu.LOCKER_SLOTS / FabricatorMenu.LOCKER_COLS) * CELL + 7;

    /** The side window's frame, in screen coordinates: x, y, width, height. For JEI to keep clear of it. */
    public int[] lockerWindowArea() {
        return new int[] {leftPos + LOCKER_WINDOW_X, topPos, LOCKER_WINDOW_W, LOCKER_WINDOW_H};
    }

    private void renderLockerWindow(GuiGraphics graphics) {
        int x = leftPos + LOCKER_WINDOW_X, y = topPos;
        graphics.fill(x, y, x + LOCKER_WINDOW_W, y + LOCKER_WINDOW_H, PANEL);
        graphics.fill(x, y, x + LOCKER_WINDOW_W, y + 1, PANEL_EDGE_LIGHT);
        graphics.fill(x, y, x + 1, y + LOCKER_WINDOW_H, PANEL_EDGE_LIGHT);
        graphics.fill(x, y + LOCKER_WINDOW_H - 1, x + LOCKER_WINDOW_W, y + LOCKER_WINDOW_H, PANEL_EDGE_DARK);
        graphics.fill(x + LOCKER_WINDOW_W - 1, y, x + LOCKER_WINDOW_W, y + LOCKER_WINDOW_H, PANEL_EDGE_DARK);
    }

    /** Clicks on the side window are not clicks outside the screen (which would drop the held stack). */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        if (menu.hasLocker()) {
            int[] area = lockerWindowArea();
            if (mouseX >= area[0] && mouseX < area[0] + area[2] && mouseY >= area[1] && mouseY < area[1] + area[3]) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    /** An 18x18 recessed well, its 16x16 face filled with {@code face}. */
    private static void slotWell(GuiGraphics graphics, int wx, int wy, int face) {
        graphics.fill(wx, wy, wx + CELL, wy + CELL, PANEL_EDGE_DARK);
        graphics.fill(wx + 1, wy + 1, wx + CELL, wy + CELL, PANEL_EDGE_LIGHT);
        graphics.fill(wx + 1, wy + 1, wx + CELL - 1, wy + CELL - 1, face);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL, false);
        Component status = statusText();
        graphics.drawString(font, status, imageWidth - 8 - font.width(status), titleLabelY, statusColor(), false);
        if (menu.hasLocker()) {
            Component locker = Component.translatable(menu.linkedLockers() > 1
                    ? "gui.redplanet.fabricator.locker_first" : "gui.redplanet.fabricator.locker");
            graphics.drawString(font, locker, LOCKER_WINDOW_X + 7, titleLabelY, LABEL, false);
        }
    }
}

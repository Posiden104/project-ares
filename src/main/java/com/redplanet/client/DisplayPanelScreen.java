package com.redplanet.client;

import com.redplanet.display.DisplayPanelBlockEntity;
import com.redplanet.network.DisplayConfigPayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * A display screen's setup: its title; the blocks linked to it (linked with a config-mode wrench) and,
 * for the one picked (or all of them added up), what it can show; and the screen's lines, each with a
 * label of its own, shown as text, a bar, big or a graph, with an alert below or above a number, moved up
 * or taken off. Every change is sent at once; the server answers with the screen's new
 * state, and the lists are laid out again from it.
 */
public class DisplayPanelScreen extends Screen {
    private static final int ROW = 18;
    private static final int LINKS_SHOWN = 6;
    private static final int READINGS_SHOWN = 7;
    private static final int LINES_SHOWN = 8;
    private static final int WHITE = 0xFFFFFF;
    private static final int GREY = 0xA0A0A0;
    /** Where the three columns start, from the middle of the screen. */
    private static final int LINKS_X = 208;
    private static final int READINGS_X = 86;
    private static final int LINES_X = 22;
    /** A line's style and alert buttons, by {@code STYLE_*} and {@code ALERT_*}. */
    private static final String[] STYLE_LETTERS = {"T", "B", "A", "G"};
    private static final String[] STYLE_KEYS = {"gui.redplanet.display.as_text", "gui.redplanet.display.as_bar",
            "gui.redplanet.display.as_big", "gui.redplanet.display.as_graph"};
    private static final String[] ALERT_LETTERS = {"·", "<", ">"};
    private static final String[] ALERT_KEYS = {"gui.redplanet.display.alert.none", "gui.redplanet.display.alert.below",
            "gui.redplanet.display.alert.above"};

    private final BlockPos pos;
    private int selectedLink;
    private int linkPage;
    private int readingPage;
    private int linePage;

    /** What the lists were laid out from, to see when the server's answer changes them. */
    private List<DisplayPanelBlockEntity.Line> shownLines = List.of();
    private List<DisplayPanelBlockEntity.LinkInfo> shownLinks = List.of();
    private List<String> shownTotals = List.of();
    private @Nullable EditBox titleBox;

    private DisplayPanelScreen(BlockPos pos) {
        super(Component.translatable("gui.redplanet.display.title"));
        this.pos = pos;
    }

    /** Opens the setup for the display panel at {@code pos}, from the block's use. */
    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof DisplayPanelBlockEntity) {
            minecraft.setScreen(new DisplayPanelScreen(pos));
        }
    }

    private @Nullable DisplayPanelBlockEntity screen() {
        if (minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(pos) instanceof DisplayPanelBlockEntity panel) {
            return panel.screen();
        }
        return null;
    }

    private int top() {
        return Math.max(4, height / 2 - 112);
    }

    @Override
    protected void init() {
        DisplayPanelBlockEntity screen = screen();
        if (screen == null) {
            return;
        }
        shownLines = List.copyOf(screen.lines());
        shownLinks = List.copyOf(screen.linkInfo());
        shownTotals = List.copyOf(screen.totals());
        int centre = width / 2;
        int top = top();

        String title = titleBox == null ? screen.title() : titleBox.getValue();
        titleBox = new EditBox(font, centre - 90, top + 12, 200, 16, Component.translatable("gui.redplanet.display.screen_title"));
        titleBox.setMaxLength(com.redplanet.Tuning.DISPLAY_MAX_TEXT);
        titleBox.setValue(title);
        titleBox.setResponder(text -> send(DisplayConfigPayload.SET_TITLE, 0, text));
        addRenderableWidget(titleBox);

        int listTop = top + 48;

        // Linked blocks, under all of them together when there is anything to add up.
        List<DisplayPanelBlockEntity.LinkInfo> links = shownLinks;
        List<String> totals = shownTotals;
        if (selectedLink == DisplayPanelBlockEntity.ALL && totals.isEmpty()) {
            selectedLink = 0;
        }
        selectedLink = selectedLink == DisplayPanelBlockEntity.ALL ? selectedLink : Math.min(selectedLink, Math.max(0, links.size() - 1));
        linkPage = clampPage(linkPage, links.size(), LINKS_SHOWN);
        int linkX = centre - LINKS_X;
        int linkTop = listTop;
        if (!totals.isEmpty()) {
            boolean picked = selectedLink == DisplayPanelBlockEntity.ALL;
            addRenderableWidget(Button.builder(Component.literal(picked ? "> " : "").append(
                    Component.translatable("gui.redplanet.display.all_linked")), b -> {
                selectedLink = DisplayPanelBlockEntity.ALL;
                readingPage = 0;
                rebuild();
            }).bounds(linkX, linkTop, 118, 16)
                    .tooltip(Tooltip.create(Component.translatable("gui.redplanet.display.all_linked.tooltip"))).build());
            linkTop += ROW;
        }
        for (int i = linkPage; i < Math.min(links.size(), linkPage + LINKS_SHOWN); i++) {
            int index = i;
            DisplayPanelBlockEntity.LinkInfo link = links.get(i);
            BlockPos at = link.pos();
            Button pick = Button.builder(Component.literal((i == selectedLink ? "> " : "") + link.name()), b -> {
                selectedLink = index;
                readingPage = 0;
                rebuild();
            }).bounds(linkX, linkTop + (i - linkPage) * ROW, 100, 16).build();
            pick.setTooltip(Tooltip.create(Component.translatable("gui.redplanet.display.link_at", at.getX(), at.getY(), at.getZ())));
            addRenderableWidget(pick);
            addRenderableWidget(Button.builder(Component.literal("×"), b -> send(DisplayConfigPayload.UNLINK, index, ""))
                    .bounds(linkX + 102, linkTop + (i - linkPage) * ROW, 16, 16)
                    .tooltip(Tooltip.create(Component.translatable("gui.redplanet.display.unlink"))).build());
        }
        pager(linkX, linkTop + LINKS_SHOWN * ROW, links.size(), LINKS_SHOWN, linkPage, page -> linkPage = page);

        // What the picked block, or all of them together, can show.
        int readingX = centre - READINGS_X;
        if (!links.isEmpty()) {
            List<String> readings = selectedLink == DisplayPanelBlockEntity.ALL ? totals : links.get(selectedLink).readings();
            readingPage = clampPage(readingPage, readings.size(), READINGS_SHOWN);
            for (int i = readingPage; i < Math.min(readings.size(), readingPage + READINGS_SHOWN); i++) {
                String reading = readings.get(i);
                int link = selectedLink;
                addRenderableWidget(Button.builder(Component.literal("+ ").append(readingName(reading)),
                        b -> send(DisplayConfigPayload.ADD_LINE, link, reading))
                        .bounds(readingX, listTop + (i - readingPage) * ROW, 104, 16).build());
            }
            pager(readingX, listTop + READINGS_SHOWN * ROW, readings.size(), READINGS_SHOWN, readingPage, page -> readingPage = page);
        }

        // The lines.
        int lineX = centre + LINES_X;
        List<DisplayPanelBlockEntity.Line> lines = shownLines;
        linePage = clampPage(linePage, lines.size(), LINES_SHOWN);
        for (int i = linePage; i < Math.min(lines.size(), linePage + LINES_SHOWN); i++) {
            int index = i;
            DisplayPanelBlockEntity.Line line = lines.get(i);
            int y = listTop + (i - linePage) * ROW;
            EditBox label = new EditBox(font, lineX, y, 66, 16, Component.translatable("gui.redplanet.display.label"));
            label.setMaxLength(com.redplanet.Tuning.DISPLAY_MAX_TEXT);
            label.setValue(line.label());
            label.setHint(readingName(line.reading()).copy().withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            label.setResponder(text -> send(DisplayConfigPayload.SET_LABEL, index, text));
            label.setTooltip(Tooltip.create(Component.translatable("gui.redplanet.display.line_of",
                    readingName(line.reading()), linkName(line.link()))));
            addRenderableWidget(label);
            int x = lineX + 68;
            addRenderableWidget(Button.builder(Component.literal(STYLE_LETTERS[line.style()]),
                    b -> send(DisplayConfigPayload.CYCLE_STYLE, index, ""))
                    .bounds(x, y, 16, 16)
                    .tooltip(Tooltip.create(Component.translatable(STYLE_KEYS[line.style()]))).build());
            x += 18;
            addRenderableWidget(Button.builder(Component.literal(ALERT_LETTERS[line.alert()]),
                    b -> send(DisplayConfigPayload.CYCLE_ALERT, index, ""))
                    .bounds(x, y, 16, 16)
                    .tooltip(Tooltip.create(Component.translatable(ALERT_KEYS[line.alert()]))).build());
            x += 18;
            if (line.alert() != DisplayPanelBlockEntity.ALERT_NONE) {
                EditBox at = new EditBox(font, x, y, 32, 16, Component.translatable("gui.redplanet.display.alert_at"));
                at.setMaxLength(10);
                at.setFilter(text -> text.matches("-?[0-9]*\\.?[0-9]*"));
                at.setValue(number(line.alertAt()));
                at.setResponder(text -> send(DisplayConfigPayload.SET_ALERT_AT, index, text));
                at.setTooltip(Tooltip.create(Component.translatable("gui.redplanet.display.alert_at")));
                addRenderableWidget(at);
            }
            x += 34;
            addRenderableWidget(Button.builder(Component.literal("↑"), b -> send(DisplayConfigPayload.MOVE_UP, index, ""))
                    .bounds(x, y, 16, 16).build());
            x += 18;
            addRenderableWidget(Button.builder(Component.literal("×"), b -> send(DisplayConfigPayload.REMOVE_LINE, index, ""))
                    .bounds(x, y, 16, 16)
                    .tooltip(Tooltip.create(Component.translatable("gui.redplanet.display.remove_line"))).build());
        }
        pager(lineX, listTop + LINES_SHOWN * ROW, lines.size(), LINES_SHOWN, linePage, page -> linePage = page);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(centre - 50, listTop + LINES_SHOWN * ROW + 22, 100, 20).build());
    }

    /** ▲ ▼ under a list longer than it shows. */
    private void pager(int x, int y, int size, int shown, int page, java.util.function.IntConsumer set) {
        if (size <= shown) {
            return;
        }
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            set.accept(Math.max(0, page - shown));
            rebuild();
        }).bounds(x, y, 20, 14).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            set.accept(page + shown < size ? page + shown : page);
            rebuild();
        }).bounds(x + 22, y, 20, 14).build());
    }

    private static int clampPage(int page, int size, int shown) {
        return page >= size ? Math.max(0, (size - 1) / shown * shown) : page;
    }

    private static Component readingName(String reading) {
        return Component.translatable("display.redplanet.reading." + reading);
    }

    /** An alert's number as typed: no ".0" on whole numbers. */
    private static String number(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1.0E9 ? Long.toString((long) value) : Double.toString(value);
    }

    private String linkName(int link) {
        if (link == DisplayPanelBlockEntity.ALL) {
            return Component.translatable("gui.redplanet.display.all_linked").getString();
        }
        return link >= 0 && link < shownLinks.size() ? shownLinks.get(link).name() : "?";
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void send(int action, int index, String text) {
        PacketDistributor.sendToServer(new DisplayConfigPayload(pos, action, index, text));
    }

    /** Lays the lists out again when the server's answer changes them, unless a label is being typed. */
    @Override
    public void tick() {
        super.tick();
        DisplayPanelBlockEntity screen = screen();
        if (screen == null) {
            onClose();
            return;
        }
        boolean typing = getFocused() instanceof EditBox box && box != titleBox;
        if (!typing && (!screen.lines().equals(shownLines) || !screen.linkInfo().equals(shownLinks)
                || !screen.totals().equals(shownTotals))) {
            rebuild();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centre = width / 2;
        int top = top();
        graphics.drawCenteredString(font, title, centre, top, WHITE);
        graphics.drawString(font, Component.translatable("gui.redplanet.display.screen_title"), centre - 150, top + 16, GREY);
        int headers = top + 36;
        graphics.drawString(font, Component.translatable("gui.redplanet.display.links"), centre - LINKS_X, headers, WHITE);
        graphics.drawString(font, Component.translatable("gui.redplanet.display.readings"), centre - READINGS_X, headers, WHITE);
        graphics.drawString(font, Component.translatable("gui.redplanet.display.lines"), centre + LINES_X, headers, WHITE);
        DisplayPanelBlockEntity screen = screen();
        int listTop = top + 48;
        if (screen != null && shownLinks.isEmpty()) {
            List<net.minecraft.util.FormattedCharSequence> hint = font.split(
                    Component.translatable("gui.redplanet.display.how_to_link"), 230);
            for (int i = 0; i < hint.size(); i++) {
                graphics.drawString(font, hint.get(i), centre - LINKS_X, listTop + i * 10, GREY);
            }
        }
        if (screen != null) {
            graphics.drawString(font, Component.translatable("gui.redplanet.display.size", screen.width(), screen.height()),
                    centre + 116, top + 16, GREY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

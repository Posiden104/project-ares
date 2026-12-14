package com.redplanet.display;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.network.DisplayConfigPayload;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A display panel. Every panel knows which screen it is part of ({@link #master()}, set by
 * {@link DisplayScreens}); the screen's master, its top-left panel, holds the screen's links, lines and
 * title, reads the linked blocks every second, and sends what it read to the clients to draw.
 *
 * <p>A line is one reading ({@link DisplayReadings}) of one linked block, or of all of them added up
 * ({@link #ALL}), shown as text, a bar, big, or a graph of the last few minutes, under the reading's name
 * or a label of the player's own. A line can carry an alert: below or above a number it turns red and
 * blinks, and every panel of the screen gives a redstone signal of 15.
 */
public class DisplayPanelBlockEntity extends BlockEntity {
    /** A line's link that means every linked block, added up. */
    public static final int ALL = -1;

    public static final int STYLE_TEXT = 0;
    public static final int STYLE_BAR = 1;
    public static final int STYLE_BIG = 2;
    public static final int STYLE_GRAPH = 3;
    private static final int STYLES = 4;

    public static final int ALERT_NONE = 0;
    public static final int ALERT_BELOW = 1;
    public static final int ALERT_ABOVE = 2;

    /** One line of the screen: a reading of the {@code link}th linked block, or of all of them ({@link #ALL}). */
    public record Line(int link, String reading, int style, String label, int alert, double alertAt) {
        Line withStyle(int style) {
            return new Line(link, reading, style, label, alert, alertAt);
        }

        Line withLabel(String label) {
            return new Line(link, reading, style, label, alert, alertAt);
        }

        Line withAlert(int alert, double alertAt) {
            return new Line(link, reading, style, label, alert, alertAt);
        }

        Line withLink(int link) {
            return new Line(link, reading, style, label, alert, alertAt);
        }

        /** Where its graph's samples are kept: the same reading of the same block shares them. */
        String historyKey() {
            return link + "|" + reading;
        }
    }

    /**
     * A line as last read, for drawing. {@code label} empty: the reading's own name. {@code history}: the
     * graph's samples, oldest first, for a graph line only; {@code scaled}: they are fractions (0-1), else
     * plain numbers the graph fits between their lowest and highest.
     */
    public record Shown(String reading, String label, String text, float fraction, int colour, int style,
            boolean alerting, List<Float> history, boolean scaled) {}

    /** A linked block, for the screen: where it is, its name, and the readings it offers. */
    public record LinkInfo(BlockPos pos, String name, List<String> readings) {}

    /** Display panels the client has loaded, for the wrench's link lines. Client only. */
    public static final Set<DisplayPanelBlockEntity> CLIENT_LOADED =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private @Nullable BlockPos master;
    private int width = 1;
    private int height = 1;

    private final List<BlockPos> links = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private String title = "";

    /** Server side, on the master: each line's graph samples ({@link Line#historyKey}), not saved. */
    private final Map<String, ArrayDeque<Float>> history = new HashMap<>();
    private int sinceSample;
    /** Server side, on the master: whether any line's alert is lit, for the redstone signal. */
    private boolean alerting;

    /** Synced from the master: what to draw and what can be picked. */
    private List<Shown> shown = List.of();
    private List<LinkInfo> linkInfo = List.of();
    /** The readings a line of all the linked blocks together can show. */
    private List<String> totals = List.of();

    public DisplayPanelBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.DISPLAY_PANEL.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            CLIENT_LOADED.add(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT_LOADED.remove(this);
    }

    // --- The screen this panel is part of ---

    /** The master panel of this panel's screen: itself when it stands alone or is the top-left. */
    public BlockPos master() {
        return master == null ? worldPosition : master;
    }

    public boolean isMaster() {
        return master == null || master.equals(worldPosition);
    }

    /** The screen's size in panels, across and down. Only the master's is kept. */
    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Joins this panel to a screen. */
    void setScreen(BlockPos master, int width, int height) {
        BlockPos next = master.equals(worldPosition) ? null : master.immutable();
        if (Objects.equals(next, this.master) && this.width == width && this.height == height) {
            return;
        }
        this.master = next;
        this.width = width;
        this.height = height;
        changed();
        if (level != null && !level.isClientSide) {
            // Its signal is its screen's now.
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    /** Whether it holds a screen's setup: anything linked, shown or titled. */
    boolean hasSetup() {
        return !links.isEmpty() || !lines.isEmpty() || !title.isEmpty();
    }

    /** Takes over another panel's setup, leaving that one empty: when screens join, or a master is broken. */
    void adoptSetup(DisplayPanelBlockEntity from) {
        links.clear();
        links.addAll(from.links);
        lines.clear();
        lines.addAll(from.lines);
        title = from.title;
        history.clear();
        history.putAll(from.history);
        from.links.clear();
        from.lines.clear();
        from.title = "";
        from.history.clear();
        from.shown = List.of();
        from.linkInfo = List.of();
        from.totals = List.of();
        from.changed();
        refresh();
        changed();
    }

    /**
     * This panel is being broken. If it is the master of a bigger screen, its setup goes to the panel
     * beside it on the screen (or the one below), which shows it once the screen is worked out again,
     * and gives it to the next master if the screen re-forms.
     */
    void handOverSetup() {
        if (level == null || level.isClientSide || !isMaster() || !hasSetup() || (width == 1 && height == 1)) {
            return;
        }
        Direction right = DisplayPanelBlock.right(getBlockState().getValue(DisplayPanelBlock.FACING));
        for (BlockPos next : List.of(worldPosition.relative(right), worldPosition.below())) {
            if (level.getBlockEntity(next) instanceof DisplayPanelBlockEntity heir && heir.master().equals(worldPosition)) {
                heir.adoptSetup(this);
                return;
            }
        }
    }

    /** The master's block entity, or this one if it can't be found. */
    public DisplayPanelBlockEntity screen() {
        if (!isMaster() && level != null && level.isLoaded(master)
                && level.getBlockEntity(master) instanceof DisplayPanelBlockEntity found && found.isMaster()) {
            return found;
        }
        return this;
    }

    /** The redstone signal every panel of the screen gives: 15 while an alert is lit. Server side. */
    int signal() {
        return screen().alerting ? 15 : 0;
    }

    // --- Setup ---

    public List<BlockPos> links() {
        return links;
    }

    public List<Line> lines() {
        return lines;
    }

    public String title() {
        return title;
    }

    public List<Shown> shown() {
        return shown;
    }

    public List<LinkInfo> linkInfo() {
        return linkInfo;
    }

    public List<String> totals() {
        return totals;
    }

    /** Links {@code pos}, or unlinks it if it was. Returns whether it is now linked; null if it is full. */
    @Nullable Boolean toggleLink(BlockPos pos) {
        int index = links.indexOf(pos);
        if (index >= 0) {
            unlink(index);
            return false;
        }
        if (links.size() >= Tuning.DISPLAY_MAX_LINKS) {
            return null;
        }
        links.add(pos.immutable());
        refresh();
        changed();
        return true;
    }

    /** Forgets a link and the lines that read it (and the totals, with fewer than two links left). */
    void unlink(int index) {
        if (index < 0 || index >= links.size()) {
            return;
        }
        links.remove(index);
        List<Line> kept = new ArrayList<>();
        for (Line line : lines) {
            if (line.link() == ALL) {
                if (links.size() >= 2) {
                    kept.add(line);
                }
            } else if (line.link() != index) {
                kept.add(line.link() > index ? line.withLink(line.link() - 1) : line);
            }
        }
        lines.clear();
        lines.addAll(kept);
        refresh();
        changed();
    }

    void addLine(int link, String reading) {
        boolean valid = link == ALL
                ? links.size() >= 2 && DisplayReadings.SUMMABLE.contains(reading)
                : link >= 0 && link < links.size();
        if (!valid || lines.size() >= Tuning.DISPLAY_MAX_LINES || reading.length() > 32) {
            return;
        }
        lines.add(new Line(link, reading, STYLE_TEXT, "", ALERT_NONE, 0.0));
        refresh();
        changed();
    }

    void removeLine(int index) {
        if (index >= 0 && index < lines.size()) {
            lines.remove(index);
            refresh();
            changed();
        }
    }

    void moveLineUp(int index) {
        if (index > 0 && index < lines.size()) {
            lines.add(index - 1, lines.remove(index));
            refresh();
            changed();
        }
    }

    void cycleStyle(int index) {
        if (index >= 0 && index < lines.size()) {
            Line line = lines.get(index);
            lines.set(index, line.withStyle((line.style() + 1) % STYLES));
            refresh();
            changed();
        }
    }

    void setLabel(int index, String label) {
        if (index >= 0 && index < lines.size()) {
            lines.set(index, lines.get(index).withLabel(clip(label)));
            refresh();
            changed();
        }
    }

    void cycleAlert(int index) {
        if (index >= 0 && index < lines.size()) {
            Line line = lines.get(index);
            lines.set(index, line.withAlert((line.alert() + 1) % 3, line.alertAt()));
            refresh();
            changed();
        }
    }

    void setAlertAt(int index, String text) {
        if (index >= 0 && index < lines.size()) {
            double at;
            try {
                at = Double.parseDouble(text.trim());
            } catch (NumberFormatException e) {
                return;
            }
            if (!Double.isFinite(at)) {
                return;
            }
            Line line = lines.get(index);
            lines.set(index, line.withAlert(line.alert(), at));
            refresh();
            changed();
        }
    }

    void setTitle(String title) {
        this.title = clip(title);
        changed();
    }

    private static String clip(String text) {
        return text.length() > Tuning.DISPLAY_MAX_TEXT ? text.substring(0, Tuning.DISPLAY_MAX_TEXT) : text;
    }

    /** A change from the screen ({@code DisplayConfigPayload}), made on the screen's master. */
    public void configure(int action, int index, String text) {
        DisplayPanelBlockEntity screen = screen();
        switch (action) {
            case DisplayConfigPayload.ADD_LINE -> screen.addLine(index, text);
            case DisplayConfigPayload.REMOVE_LINE -> screen.removeLine(index);
            case DisplayConfigPayload.MOVE_UP -> screen.moveLineUp(index);
            case DisplayConfigPayload.CYCLE_STYLE -> screen.cycleStyle(index);
            case DisplayConfigPayload.SET_LABEL -> screen.setLabel(index, text);
            case DisplayConfigPayload.SET_TITLE -> screen.setTitle(text);
            case DisplayConfigPayload.UNLINK -> screen.unlink(index);
            case DisplayConfigPayload.CYCLE_ALERT -> screen.cycleAlert(index);
            case DisplayConfigPayload.SET_ALERT_AT -> screen.setAlertAt(index, text);
            default -> {
            }
        }
    }

    // --- Reading ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, DisplayPanelBlockEntity panel) {
        if (panel.isMaster() && Math.floorMod(level.getGameTime() + pos.asLong(), Tuning.DISPLAY_INTERVAL) == 0) {
            boolean sample = ++panel.sinceSample >= Tuning.DISPLAY_GRAPH_EVERY;
            if (sample) {
                panel.sinceSample = 0;
            }
            if (panel.read(sample)) {
                panel.changed();
            }
        }
    }

    /** Reads every line and every link's offers again, without a graph sample. */
    boolean refresh() {
        return read(false);
    }

    /**
     * Reads every line and every link's offers again, adding a graph sample to each line if
     * {@code sample}. Returns whether anything shown changed.
     */
    private boolean read(boolean sample) {
        if (!(level instanceof ServerLevel server) || !isMaster()) {
            return false;
        }
        List<LinkInfo> info = new ArrayList<>();
        Set<String> offered = new HashSet<>();
        for (BlockPos link : links) {
            boolean loaded = server.isLoaded(link);
            List<String> readings = loaded ? DisplayReadings.available(server, link) : List.of();
            offered.addAll(readings);
            info.add(new LinkInfo(link, loaded ? server.getBlockState(link).getBlock().getName().getString() : "?", readings));
        }
        List<String> sums = new ArrayList<>();
        if (links.size() >= 2) {
            for (String reading : DisplayReadings.SUMMABLE) {
                if (offered.contains(reading)) {
                    sums.add(reading);
                }
            }
        }

        List<Shown> read = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        boolean lit = false;
        for (Line line : lines) {
            DisplayReadings.Value value;
            if (line.link() == ALL) {
                value = DisplayReadings.total(server, links, line.reading());
            } else if (line.link() >= 0 && line.link() < links.size()) {
                value = DisplayReadings.read(server, links.get(line.link()), line.reading());
            } else {
                continue;
            }
            boolean scaled = value.fraction() >= 0.0F;
            float point = scaled ? value.fraction() : (float) value.number();
            ArrayDeque<Float> samples = history.computeIfAbsent(line.historyKey(), key -> new ArrayDeque<>());
            keys.add(line.historyKey());
            if ((sample || samples.isEmpty()) && Float.isFinite(point)) {
                samples.addLast(point);
                while (samples.size() > Tuning.DISPLAY_GRAPH_SAMPLES) {
                    samples.removeFirst();
                }
            }
            boolean alert = alerting(line, value);
            lit |= alert;
            read.add(new Shown(line.reading(), line.label(), value.text(), value.fraction(),
                    alert ? DisplayReadings.DANGER : value.colour(), line.style(), alert,
                    line.style() == STYLE_GRAPH ? List.copyOf(samples) : List.of(), scaled));
        }
        history.keySet().retainAll(keys);

        boolean changed = !read.equals(shown) || !info.equals(linkInfo) || !sums.equals(totals);
        shown = List.copyOf(read);
        linkInfo = List.copyOf(info);
        totals = List.copyOf(sums);
        if (lit != alerting) {
            alerting = lit;
            signalScreen(server);
        }
        return changed;
    }

    private static boolean alerting(Line line, DisplayReadings.Value value) {
        if (line.alert() == ALERT_NONE || Double.isNaN(value.number())) {
            return false;
        }
        return line.alert() == ALERT_BELOW ? value.number() < line.alertAt() : value.number() > line.alertAt();
    }

    /** Tells the blocks around every panel of the screen that its signal changed. */
    private void signalScreen(ServerLevel server) {
        Direction right = DisplayPanelBlock.right(getBlockState().getValue(DisplayPanelBlock.FACING));
        Block block = getBlockState().getBlock();
        for (int across = 0; across < width; across++) {
            for (int down = 0; down < height; down++) {
                BlockPos at = worldPosition.relative(right, across).below(down);
                if (server.isLoaded(at)) {
                    server.updateNeighborsAt(at, block);
                }
            }
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveSetup(tag);
    }

    private void saveSetup(CompoundTag tag) {
        if (master != null) {
            tag.putLong("master", master.asLong());
        }
        tag.putInt("width", width);
        tag.putInt("height", height);
        ListTag linkList = new ListTag();
        for (BlockPos link : links) {
            linkList.add(LongTag.valueOf(link.asLong()));
        }
        tag.put("links", linkList);
        ListTag lineList = new ListTag();
        for (Line line : lines) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("link", line.link());
            entry.putString("reading", line.reading());
            entry.putInt("style", line.style());
            entry.putString("label", line.label());
            entry.putInt("alert", line.alert());
            entry.putDouble("alert_at", line.alertAt());
            lineList.add(entry);
        }
        tag.put("lines", lineList);
        tag.putString("title", title);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        master = tag.contains("master") ? BlockPos.of(tag.getLong("master")) : null;
        width = Math.max(1, tag.getInt("width"));
        height = Math.max(1, tag.getInt("height"));
        links.clear();
        for (Tag entry : tag.getList("links", Tag.TAG_LONG)) {
            links.add(BlockPos.of(((LongTag) entry).getAsLong()));
        }
        lines.clear();
        for (Tag entry : tag.getList("lines", Tag.TAG_COMPOUND)) {
            CompoundTag line = (CompoundTag) entry;
            // Saves from before styles had "bar".
            int style = line.contains("style") ? line.getInt("style") : line.getBoolean("bar") ? STYLE_BAR : STYLE_TEXT;
            lines.add(new Line(line.getInt("link"), line.getString("reading"), Math.floorMod(style, STYLES),
                    line.getString("label"), line.getInt("alert"), line.getDouble("alert_at")));
        }
        title = tag.getString("title");
        if (tag.contains("shown")) {
            List<Shown> read = new ArrayList<>();
            for (Tag entry : tag.getList("shown", Tag.TAG_COMPOUND)) {
                CompoundTag s = (CompoundTag) entry;
                List<Float> samples = new ArrayList<>();
                for (Tag point : s.getList("history", Tag.TAG_FLOAT)) {
                    samples.add(((FloatTag) point).getAsFloat());
                }
                read.add(new Shown(s.getString("reading"), s.getString("label"), s.getString("text"),
                        s.getFloat("fraction"), s.getInt("colour"), s.getInt("style"), s.getBoolean("alerting"),
                        List.copyOf(samples), s.getBoolean("scaled")));
            }
            shown = List.copyOf(read);
            List<LinkInfo> info = new ArrayList<>();
            for (Tag entry : tag.getList("info", Tag.TAG_COMPOUND)) {
                CompoundTag i = (CompoundTag) entry;
                info.add(new LinkInfo(BlockPos.of(i.getLong("pos")), i.getString("name"), strings(i.getList("readings", Tag.TAG_STRING))));
            }
            linkInfo = List.copyOf(info);
            totals = strings(tag.getList("totals", Tag.TAG_STRING));
        }
    }

    private static List<String> strings(ListTag list) {
        List<String> out = new ArrayList<>();
        for (Tag entry : list) {
            out.add(entry.getAsString());
        }
        return List.copyOf(out);
    }

    private static ListTag strings(List<String> list) {
        ListTag out = new ListTag();
        for (String entry : list) {
            out.add(StringTag.valueOf(entry));
        }
        return out;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveSetup(tag);
        ListTag read = new ListTag();
        for (Shown s : shown) {
            CompoundTag entry = new CompoundTag();
            entry.putString("reading", s.reading());
            entry.putString("label", s.label());
            entry.putString("text", s.text());
            entry.putFloat("fraction", s.fraction());
            entry.putInt("colour", s.colour());
            entry.putInt("style", s.style());
            entry.putBoolean("alerting", s.alerting());
            entry.putBoolean("scaled", s.scaled());
            ListTag samples = new ListTag();
            for (float point : s.history()) {
                samples.add(FloatTag.valueOf(point));
            }
            entry.put("history", samples);
            read.add(entry);
        }
        tag.put("shown", read);
        ListTag info = new ListTag();
        for (LinkInfo i : linkInfo) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", i.pos().asLong());
            entry.putString("name", i.name());
            entry.put("readings", strings(i.readings()));
            info.add(entry);
        }
        tag.put("info", info);
        tag.put("totals", strings(totals));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

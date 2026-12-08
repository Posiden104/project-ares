package com.redplanet.display;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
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
 * <p>A line is one reading ({@link DisplayReadings}) of one linked block, shown as text or as a bar, under
 * the reading's name or a label of the player's own.
 */
public class DisplayPanelBlockEntity extends BlockEntity {
    /** One line of the screen: a reading of the {@code link}th linked block. */
    public record Line(int link, String reading, boolean bar, String label) {}

    /** A line as last read, for drawing. {@code label} empty: the reading's own name. */
    public record Shown(String reading, String label, String text, float fraction, int colour, boolean bar) {}

    /** A linked block, for the screen: where it is, its name, and the readings it offers. */
    public record LinkInfo(BlockPos pos, String name, List<String> readings) {}

    private @Nullable BlockPos master;
    private int width = 1;
    private int height = 1;

    private final List<BlockPos> links = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private String title = "";

    /** Synced from the master: what to draw and what can be picked. */
    private List<Shown> shown = List.of();
    private List<LinkInfo> linkInfo = List.of();

    public DisplayPanelBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.DISPLAY_PANEL.get(), pos, state);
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
    }

    /** Whether it holds a screen's setup: anything linked, shown or titled. */
    boolean hasSetup() {
        return !links.isEmpty() || !lines.isEmpty() || !title.isEmpty();
    }

    /** Takes over another panel's setup, leaving that one empty: when screens join. */
    void adoptSetup(DisplayPanelBlockEntity from) {
        links.clear();
        links.addAll(from.links);
        lines.clear();
        lines.addAll(from.lines);
        title = from.title;
        from.links.clear();
        from.lines.clear();
        from.title = "";
        from.shown = List.of();
        from.linkInfo = List.of();
        from.changed();
        refresh();
        changed();
    }

    /** The master's block entity, or this one if it can't be found. */
    public DisplayPanelBlockEntity screen() {
        if (!isMaster() && level != null && level.isLoaded(master)
                && level.getBlockEntity(master) instanceof DisplayPanelBlockEntity found && found.isMaster()) {
            return found;
        }
        return this;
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

    /** Forgets a link and the lines that read it. */
    void unlink(int index) {
        if (index < 0 || index >= links.size()) {
            return;
        }
        links.remove(index);
        List<Line> kept = new ArrayList<>();
        for (Line line : lines) {
            if (line.link() != index) {
                kept.add(line.link() > index ? new Line(line.link() - 1, line.reading(), line.bar(), line.label()) : line);
            }
        }
        lines.clear();
        lines.addAll(kept);
        refresh();
        changed();
    }

    void addLine(int link, String reading) {
        if (link < 0 || link >= links.size() || lines.size() >= Tuning.DISPLAY_MAX_LINES || reading.length() > 32) {
            return;
        }
        lines.add(new Line(link, reading, false, ""));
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

    void toggleBar(int index) {
        if (index >= 0 && index < lines.size()) {
            Line line = lines.get(index);
            lines.set(index, new Line(line.link(), line.reading(), !line.bar(), line.label()));
            refresh();
            changed();
        }
    }

    void setLabel(int index, String label) {
        if (index >= 0 && index < lines.size()) {
            Line line = lines.get(index);
            lines.set(index, new Line(line.link(), line.reading(), line.bar(), clip(label)));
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
            case com.redplanet.network.DisplayConfigPayload.ADD_LINE -> screen.addLine(index, text);
            case com.redplanet.network.DisplayConfigPayload.REMOVE_LINE -> screen.removeLine(index);
            case com.redplanet.network.DisplayConfigPayload.MOVE_UP -> screen.moveLineUp(index);
            case com.redplanet.network.DisplayConfigPayload.TOGGLE_BAR -> screen.toggleBar(index);
            case com.redplanet.network.DisplayConfigPayload.SET_LABEL -> screen.setLabel(index, text);
            case com.redplanet.network.DisplayConfigPayload.SET_TITLE -> screen.setTitle(text);
            case com.redplanet.network.DisplayConfigPayload.UNLINK -> screen.unlink(index);
            default -> {
            }
        }
    }

    // --- Reading ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, DisplayPanelBlockEntity panel) {
        if (panel.isMaster() && Math.floorMod(level.getGameTime() + pos.asLong(), Tuning.DISPLAY_INTERVAL) == 0) {
            if (panel.refresh()) {
                panel.changed();
            }
        }
    }

    /** Reads every line and every link's offers again. Returns whether anything shown changed. */
    boolean refresh() {
        if (!(level instanceof ServerLevel server) || !isMaster()) {
            return false;
        }
        List<LinkInfo> info = new ArrayList<>();
        for (BlockPos link : links) {
            boolean loaded = server.isLoaded(link);
            info.add(new LinkInfo(link,
                    loaded ? server.getBlockState(link).getBlock().getName().getString() : "?",
                    loaded ? DisplayReadings.available(server, link) : List.of()));
        }
        List<Shown> read = new ArrayList<>();
        for (Line line : lines) {
            if (line.link() < 0 || line.link() >= links.size()) {
                continue;
            }
            DisplayReadings.Value value = DisplayReadings.read(server, links.get(line.link()), line.reading());
            read.add(new Shown(line.reading(), line.label(), value.text(), value.fraction(), value.colour(), line.bar()));
        }
        boolean changed = !read.equals(shown) || !info.equals(linkInfo);
        shown = List.copyOf(read);
        linkInfo = List.copyOf(info);
        return changed;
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
            entry.putBoolean("bar", line.bar());
            entry.putString("label", line.label());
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
            lines.add(new Line(line.getInt("link"), line.getString("reading"), line.getBoolean("bar"), line.getString("label")));
        }
        title = tag.getString("title");
        if (tag.contains("shown")) {
            List<Shown> read = new ArrayList<>();
            for (Tag entry : tag.getList("shown", Tag.TAG_COMPOUND)) {
                CompoundTag s = (CompoundTag) entry;
                read.add(new Shown(s.getString("reading"), s.getString("label"), s.getString("text"),
                        s.getFloat("fraction"), s.getInt("colour"), s.getBoolean("bar")));
            }
            shown = List.copyOf(read);
            List<LinkInfo> info = new ArrayList<>();
            for (Tag entry : tag.getList("info", Tag.TAG_COMPOUND)) {
                CompoundTag i = (CompoundTag) entry;
                List<String> readings = new ArrayList<>();
                for (Tag r : i.getList("readings", Tag.TAG_STRING)) {
                    readings.add(r.getAsString());
                }
                info.add(new LinkInfo(BlockPos.of(i.getLong("pos")), i.getString("name"), List.copyOf(readings)));
            }
            linkInfo = List.copyOf(info);
        }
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
            entry.putBoolean("bar", s.bar());
            read.add(entry);
        }
        tag.put("shown", read);
        ListTag info = new ListTag();
        for (LinkInfo i : linkInfo) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", i.pos().asLong());
            entry.putString("name", i.name());
            ListTag readings = new ListTag();
            for (String r : i.readings()) {
                readings.add(StringTag.valueOf(r));
            }
            entry.put("readings", readings);
            info.add(entry);
        }
        tag.put("info", info);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

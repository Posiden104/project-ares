package com.redplanet.habitat;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * One world's rooms and the air in them, saved with the world.
 *
 * <p>Holds the rooms and an index from each cell to its room. The change queue and the cache of
 * answers for untracked spaces are working state for {@link AirSpaces}, never saved.
 */
public final class AirData extends SavedData {
    private static final String NAME = "redplanet_air";

    final List<AirSpace> spaces = new ArrayList<>();
    final Long2ObjectOpenHashMap<AirSpace> index = new Long2ObjectOpenHashMap<>();

    /** Cells whose air-carrying changed and have not been dealt with yet, in order. */
    final LongLinkedOpenHashSet queue = new LongLinkedOpenHashSet();
    /** Changes that reached unloaded ground; tried again later. Meanwhile the room is left as it was. */
    final LongOpenHashSet pending = new LongOpenHashSet();
    /** Recent answers for spaces nobody tracks: outdoors, an empty cave, a room never fed. */
    private final List<Untracked> untracked = new ArrayList<>();
    /** Which room the safety-net re-check looks at next. */
    int validateCursor;

    public static AirData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(AirData::new, AirData::load), NAME);
    }

    /** All the rooms, for commands and tests. */
    public List<AirSpace> spaces() {
        return spaces;
    }

    public AirSpace at(long cell) {
        return index.get(cell);
    }

    void add(AirSpace space) {
        spaces.add(space);
        for (long cell : space.cells) {
            index.put(cell, space);
        }
        setDirty();
    }

    void remove(AirSpace space) {
        space.dead = true;
        spaces.remove(space);
        for (long cell : space.cells) {
            if (index.get(cell) == space) {
                index.remove(cell);
            }
        }
        setDirty();
    }

    // --- Untracked spaces ---

    /** A recent fill through a space nobody tracks: every cell it saw, and what it found. */
    record Untracked(LongOpenHashSet cells, boolean bounded, long expires) {}

    Untracked untracked(long cell, long now) {
        for (Iterator<Untracked> it = untracked.iterator(); it.hasNext(); ) {
            Untracked entry = it.next();
            if (entry.expires <= now) {
                it.remove();
            } else if (entry.cells.contains(cell)) {
                return entry;
            }
        }
        return null;
    }

    void rememberUntracked(Untracked entry) {
        if (untracked.size() >= 64) {
            untracked.remove(0);
        }
        untracked.add(entry);
    }

    /** Forgets any answer that a change at this cell could make wrong: one that saw it or a neighbour. */
    void forgetUntracked(long cell) {
        if (untracked.isEmpty()) {
            return;
        }
        untracked.removeIf(entry -> touches(entry.cells, cell));
    }

    private static boolean touches(LongOpenHashSet cells, long cell) {
        if (cells.contains(cell)) {
            return true;
        }
        for (Direction direction : Direction.values()) {
            if (cells.contains(BlockPos.offset(cell, direction))) {
                return true;
            }
        }
        return false;
    }

    // --- Saving ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (AirSpace space : spaces) {
            CompoundTag entry = new CompoundTag();
            entry.put("cells", new LongArrayTag(space.cells.toLongArray()));
            entry.putDouble("air", space.air);
            entry.putDouble("co2", space.co2);
            if (space.leaking) {
                entry.putBoolean("leaking", true);
            }
            list.add(entry);
        }
        tag.put("spaces", list);
        return tag;
    }

    private static AirData load(CompoundTag tag, HolderLookup.Provider registries) {
        AirData data = new AirData();
        for (Tag element : tag.getList("spaces", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            LongOpenHashSet cells = new LongOpenHashSet(entry.getLongArray("cells"));
            if (cells.isEmpty()) {
                continue;
            }
            AirSpace space = new AirSpace(cells, entry.getDouble("air"), entry.getDouble("co2"));
            space.leaking = entry.getBoolean("leaking");
            data.spaces.add(space);
            for (long cell : cells) {
                data.index.put(cell, space);
            }
        }
        return data;
    }
}

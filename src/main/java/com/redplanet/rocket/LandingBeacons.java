package com.redplanet.rocket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Every landing beacon in a world, saved with it, so a pilot in another world can pick one while its chunk isn't
 * loaded. The block itself has the last word: {@link #check} looks at it before a rocket lands by it.
 */
public final class LandingBeacons extends SavedData {
    private static final String NAME = "redplanet_landing_beacons";
    static final int MAX_NAME = 40;

    /** One beacon. {@code name} is "" until a player gives it one. */
    public record Entry(BlockPos pos, String name, boolean on) {
        public Component title() {
            return title(pos, name);
        }

        public static Component title(BlockPos pos, String name) {
            return name.isEmpty() ? Component.translatable("message.redplanet.landing_beacon.unnamed", pos.getX(), pos.getZ())
                    : Component.literal(name);
        }
    }

    /** By packed position, so the list comes out in the same order every time. */
    private final Map<Long, Entry> beacons = new TreeMap<>();

    public static LandingBeacons get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(LandingBeacons::new, LandingBeacons::load), NAME);
    }

    /** Reads the block at {@code pos}: adds it, updates it, or forgets it if it isn't a beacon. */
    void read(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LandingBeaconBlock)) {
            remove(pos);
            return;
        }
        Entry entry = new Entry(pos.immutable(), LandingBeaconBlockEntity.rawName(level, pos),
                !state.getValue(LandingBeaconBlock.POWERED));
        if (!entry.equals(beacons.put(pos.asLong(), entry))) {
            setDirty();
        }
    }

    void remove(BlockPos pos) {
        if (beacons.remove(pos.asLong()) != null) {
            setDirty();
        }
    }

    public @Nullable Entry at(BlockPos pos) {
        return beacons.get(pos.asLong());
    }

    /** The beacon at {@code pos} if it is really there and on. Loads its chunk. */
    @Nullable Entry check(ServerLevel level, BlockPos pos) {
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        read(level, pos);
        Entry entry = at(pos);
        return entry != null && entry.on() ? entry : null;
    }

    /** The beacons that are on. */
    public List<Entry> on() {
        return beacons.values().stream().filter(Entry::on).toList();
    }

    /** The beacon nearest to (x, z) that is there and on, or null. */
    @Nullable Entry nearest(ServerLevel level, int x, int z) {
        List<Entry> all = new ArrayList<>(on());
        all.sort(Comparator.comparingDouble(e -> Math.hypot(e.pos().getX() - (double) x, e.pos().getZ() - (double) z)));
        for (Entry entry : all) {
            Entry there = check(level, entry.pos());
            if (there != null) {
                return there;
            }
        }
        return null;
    }

    private static LandingBeacons load(CompoundTag tag, HolderLookup.Provider registries) {
        LandingBeacons data = new LandingBeacons();
        ListTag list = tag.getList("beacons", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag each = list.getCompound(i);
            long pos = each.getLong("pos");
            data.beacons.put(pos, new Entry(BlockPos.of(pos), each.getString("name"), each.getBoolean("on")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        beacons.forEach((pos, entry) -> {
            CompoundTag each = new CompoundTag();
            each.putLong("pos", pos);
            each.putString("name", entry.name());
            each.putBoolean("on", entry.on());
            list.add(each);
        });
        tag.put("beacons", list);
        return tag;
    }
}

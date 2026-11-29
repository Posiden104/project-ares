package com.redplanet.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Where this world's wreck is, and how many lockers have been handed out from it.
 *
 * <p>Saved with the Red Planet dimension. There is one wreck per world — the whole crew came down in
 * the same ship — but each player gets their own supply locker on first arrival, so the first one in
 * cannot take everyone's kit.
 */
public class CrashSiteData extends SavedData {
    private static final String NAME = "redplanet_crash_site";

    private boolean built;
    private BlockPos origin = BlockPos.ZERO;
    private int lockersPlaced;

    public static CrashSiteData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CrashSiteData::new, CrashSiteData::load), NAME);
    }

    private static CrashSiteData load(CompoundTag tag, HolderLookup.Provider registries) {
        CrashSiteData data = new CrashSiteData();
        data.built = tag.getBoolean("built");
        data.origin = BlockPos.of(tag.getLong("origin"));
        data.lockersPlaced = tag.getInt("lockers");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("built", built);
        tag.putLong("origin", origin.asLong());
        tag.putInt("lockers", lockersPlaced);
        return tag;
    }

    public boolean isBuilt() {
        return built;
    }

    /** The wreck's floor-level reference point; everything in {@link CrashSite} is placed relative to it. */
    public BlockPos origin() {
        return origin;
    }

    void markBuilt(BlockPos origin) {
        this.built = true;
        this.origin = origin;
        this.lockersPlaced = 0;
        setDirty();
    }

    int lockersPlaced() {
        return lockersPlaced;
    }

    void lockerPlaced() {
        lockersPlaced++;
        setDirty();
    }
}

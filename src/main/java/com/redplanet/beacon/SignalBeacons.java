package com.redplanet.beacon;

import com.redplanet.RedPlanet;
import com.redplanet.network.BeaconMarkersPayload;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Every signal beacon in a dimension and how far it reaches, saved with the dimension so a beacon
 * whose chunk is not loaded still shows.
 *
 * <p>Every {@link #INTERVAL} ticks each loaded beacon re-reads its mast and power (a beacon out of
 * power reaches nowhere), and each player in the dimension is sent the beacons in range of them
 * ({@link BeaconMarkersPayload}) for the HUD. An unloaded beacon keeps the range it last had.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class SignalBeacons extends SavedData {
    private static final String NAME = "redplanet_signal_beacons";
    /** Two seconds: a marker on the HUD does not need to be fresher than that. */
    private static final int INTERVAL = 40;

    /** Packed position to range in blocks; 0 for a beacon without a mast. */
    private final Long2IntOpenHashMap beacons = new Long2IntOpenHashMap();

    public static SignalBeacons get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SignalBeacons::new, SignalBeacons::load), NAME);
    }

    void put(BlockPos pos, int range) {
        long key = pos.asLong();
        if (!beacons.containsKey(key) || beacons.get(key) != range) {
            beacons.put(key, range);
            setDirty();
        }
    }

    void remove(BlockPos pos) {
        if (beacons.containsKey(pos.asLong())) {
            beacons.remove(pos.asLong());
            setDirty();
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 0
                || level.players().isEmpty()) {
            return;
        }
        SignalBeacons data = get(level);
        data.refresh(level);
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, new BeaconMarkersPayload(data.inRange(player)));
        }
    }

    /** Re-reads the mast of every beacon that is loaded; forgets one that is no longer there. */
    private void refresh(ServerLevel level) {
        List<Long> gone = new ArrayList<>();
        for (Long2IntMap.Entry entry : beacons.long2IntEntrySet()) {
            BlockPos pos = BlockPos.of(entry.getLongKey());
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!(level.getBlockState(pos).getBlock() instanceof SignalBeaconBlock)) {
                gone.add(entry.getLongKey());
            } else {
                int range = SignalBeaconBlock.powered(level, pos) ? SignalBeaconBlock.range(level, pos) : 0;
                if (range != entry.getIntValue()) {
                    entry.setValue(range);
                    setDirty();
                }
            }
        }
        for (long key : gone) {
            beacons.remove(key);
            setDirty();
        }
    }

    /** The beacons whose range reaches the player, measured flat across the ground. */
    private List<BlockPos> inRange(ServerPlayer player) {
        List<BlockPos> markers = new ArrayList<>();
        for (Long2IntMap.Entry entry : beacons.long2IntEntrySet()) {
            int range = entry.getIntValue();
            if (range <= 0) {
                continue;
            }
            if (markers.size() >= BeaconMarkersPayload.MAX) {
                break;
            }
            BlockPos pos = BlockPos.of(entry.getLongKey());
            double dx = pos.getX() + 0.5 - player.getX();
            double dz = pos.getZ() + 0.5 - player.getZ();
            if (dx * dx + dz * dz <= (double) range * range) {
                markers.add(pos);
            }
        }
        return markers;
    }

    // --- Saving ---

    private static SignalBeacons load(CompoundTag tag, HolderLookup.Provider registries) {
        SignalBeacons data = new SignalBeacons();
        ListTag list = tag.getList("beacons", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag each = list.getCompound(i);
            data.beacons.put(each.getLong("pos"), each.getInt("range"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Long2IntMap.Entry entry : beacons.long2IntEntrySet()) {
            CompoundTag each = new CompoundTag();
            each.putLong("pos", entry.getLongKey());
            each.putInt("range", entry.getIntValue());
            list.add(each);
        }
        tag.put("beacons", list);
        return tag;
    }
}

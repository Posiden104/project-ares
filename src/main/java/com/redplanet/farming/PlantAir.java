package com.redplanet.farming;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.habitat.AirData;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Plants in a pressurised room turn its CO2 back into air: the bio dome as part of life support.
 *
 * <p>Every {@link Tuning#PLANT_AIR_INTERVAL} ticks each room on the planet with CO2 in it counts the
 * plants touching its air ({@link PlantDeath#isPlant}) that have light enough to grow by
 * ({@link Tuning#PLANT_AIR_MIN_LIGHT}), and each cleans {@link Tuning#PLANT_CO2_PER_TICK} for every tick
 * since the last count. That is a 32nd of a person's breath, so a dome needs a real field to keep up with
 * one person.
 *
 * <p>Only plants touching the room's own air count, so a plant only cleans the room it grows in. Rooms are taken a
 * few at a time over the interval, not all on one tick. {@link #lastCount} keeps each room's last count
 * for the tooltips and tests.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class PlantAir {
    private PlantAir() {}

    /** Each room's plant count at its last turn. Weak, so merged and vented rooms drop out. */
    private static final Map<AirSpace, Integer> COUNTS = new WeakHashMap<>();

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return;
        }
        List<AirSpace> rooms = AirData.get(level).spaces();
        if (rooms.isEmpty()) {
            return;
        }
        int interval = Tuning.PLANT_AIR_INTERVAL;
        int turn = (int) Math.floorMod(level.getGameTime(), (long) interval);
        // Each room has its turn once an interval: room i on the tick its index falls on.
        List<AirSpace> due = new ArrayList<>();
        for (int i = 0; i < rooms.size(); i++) {
            if (i % interval == turn) {
                due.add(rooms.get(i));
            }
        }
        for (AirSpace room : due) {
            if (room.isDead()) {
                continue;
            }
            int plants = countPlants(level, room);
            synchronized (COUNTS) {
                COUNTS.put(room, plants);
            }
            if (plants > 0 && room.co2() > 0.0) {
                AirSpaces.photosynthesise(level, room, plants * Tuning.PLANT_CO2_PER_TICK * interval);
            }
        }
    }

    private static final net.minecraft.core.Direction[] SIDES = net.minecraft.core.Direction.values();

    /**
     * The lit plants that touch a room's air. Every block seals, plants too, so a plant is never one of
     * the room's cells: it stands beside them, with the room's air above or around it. A plant counts
     * once however many cells it touches, if any of them has light enough to grow by.
     */
    static int countPlants(ServerLevel level, AirSpace room) {
        it.unimi.dsi.fastutil.longs.LongSet cells = room.cells();
        it.unimi.dsi.fastutil.longs.LongOpenHashSet counted = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        var each = cells.iterator();
        while (each.hasNext()) {
            cell.set(each.nextLong());
            if (!level.isLoaded(cell)) {
                continue;
            }
            boolean lit = level.getMaxLocalRawBrightness(cell) >= Tuning.PLANT_AIR_MIN_LIGHT;
            if (!lit) {
                continue;
            }
            for (net.minecraft.core.Direction side : SIDES) {
                at.setWithOffset(cell, side);
                long key = at.asLong();
                if (counted.contains(key) || cells.contains(key) || !level.isLoaded(at)) {
                    continue;
                }
                if (PlantDeath.isPlant(level.getBlockState(at))) {
                    counted.add(key);
                }
            }
        }
        return counted.size();
    }

    /** A room's plant count at its last turn, or -1 if it has not had one. */
    public static int lastCount(AirSpace room) {
        synchronized (COUNTS) {
            return COUNTS.getOrDefault(room, -1);
        }
    }
}

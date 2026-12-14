package com.redplanet.habitat;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rooms that hold air. Server-side only.
 *
 * <p>A room is a body of air-carrying cells ({@link SealedRoomCheck#carriesAir}) closed off from the
 * sky. Each one is saved with how much air it holds, and kept up to date as blocks change rather than
 * searched for again every time someone asks:
 * <ul>
 *   <li><b>Opening</b> a cell next to a room (breaking a wall, opening a door) joins the room to
 *       whatever is on the other side. Their air is pooled and evens out. If the other side reaches
 *       the sky, or makes the space too big to hold air, the room starts <b>leaking</b>: it loses its
 *       air through the hole over a few seconds (longer for a big room, shorter for a big hole), and
 *       keeps what is left if the hole is patched in time.
 *   <li><b>Closing</b> a cell (placing a block, shutting a door) takes it out of its room, and splits
 *       the room in two if it was the only link. Each part keeps its share of the air by size.
 * </ul>
 * Air is never made or lost any other way: only a generator adds it, and only the sky takes it.
 *
 * <p>A space nobody has fed is not saved. It holds no air (the Red Planet has none to trap), so it only
 * becomes a room when a generator first touches it; until then a question about it is answered with a
 * flood fill and remembered for a moment.
 *
 * <p>An open {@link VentBlock vent} protects the rooms on its sides. Before air moves, every room that
 * would lose too much has the open vents around the part of it that is leaking shut, which splits that
 * part off; then the leak takes only that part's air.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class AirSpaces {
    private AirSpaces() {}

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Direction[] DIRECTIONS = Direction.values();
    /** Most changes dealt with in one tick; any more wait for the next. */
    private static final int CHANGES_PER_TICK = 4096;

    // --- Change tracking ---

    /**
     * From the mixin: a block changed somewhere in a server world.
     *
     * <p>Only changes made on the server thread count. World generation also sets blocks through
     * this hook, from its own threads, while the server thread is working through the same queue:
     * the sets are not thread-safe, and a room cannot exist in ground that is still being generated.
     */
    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        if (SealedRoomCheck.carriesAir(oldState) == SealedRoomCheck.carriesAir(newState)
                || !RedPlanetDimensions.isAirless(level.dimension())
                || !level.getServer().isSameThread()) {
            return;
        }
        AirData data = AirData.get(level);
        data.queue.add(pos.asLong());
        data.forgetUntracked(pos.asLong());
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !RedPlanetDimensions.isAirless(level.dimension())) {
            return;
        }
        AirData data = AirData.get(level);
        long time = level.getGameTime();
        if (time % 20 == 0 && !data.pending.isEmpty()) {
            data.queue.addAll(data.pending);
            data.pending.clear();
        }
        processQueue(level, data);
        tickLeaks(level, data, time);
        if (time % Tuning.AIR_VALIDATE_INTERVAL == 0 && !data.spaces.isEmpty()) {
            validateNext(level, data);
        }
        Decompression.tick(level, data, time);
    }

    /** Deals with every change waiting, now. Also run before any answer that must be current. */
    public static void processQueue(ServerLevel level, AirData data) {
        int done = 0;
        while (!data.queue.isEmpty() && done++ < CHANGES_PER_TICK) {
            process(level, data, data.queue.removeFirstLong());
        }
    }

    private static void process(ServerLevel level, AirData data, long cell) {
        BlockPos pos = BlockPos.of(cell);
        if (!level.hasChunkAt(pos)) {
            data.pending.add(cell);
            return;
        }
        data.forgetUntracked(cell);
        BlockState state = level.getBlockState(pos);
        AirSpace own = data.index.get(cell);
        if (SealedRoomCheck.carriesAir(state)) {
            // A sealed cave of trapped gas beside it becomes a room at pressure first, so what follows
            // treats the breach as any other: a blowout to the outside, or pooling with a habitat.
            boolean breachedCave = own == null && !touchesRoom(data, cell) && CavePockets.release(level, data, pos);
            if (own == null && touchesRoom(data, cell)) {
                opening(level, data, pos, state, 0);
            }
            if (breachedCave) {
                // Opening onto the outside makes no gust by itself (only a bang): the gas shoves out.
                Decompression.equalise(level, pos, side -> {
                    long next = BlockPos.offset(cell, side);
                    AirSpace room = data.index.get(next);
                    if (room != null) {
                        return room.pressure();
                    }
                    return SealedRoomCheck.carriesAir(level.getBlockState(BlockPos.of(next))) ? 0.0 : Double.NaN;
                }, 0.0);
            }
        } else if (own != null) {
            closing(data, own, cell);
        }
    }

    private static boolean touchesRoom(AirData data, long cell) {
        for (Direction direction : DIRECTIONS) {
            if (data.index.containsKey(BlockPos.offset(cell, direction))) {
                return true;
            }
        }
        return false;
    }

    /** A cell next to one or more rooms now lets air through. */
    private static void opening(ServerLevel level, AirData data, BlockPos pos, BlockState state, int depth) {
        Fill fill = fill(level, data, null, pos.asLong());
        if (fill.result == Fill.Result.UNLOADED) {
            data.pending.add(pos.asLong());
            return;
        }
        // A vent opened on purpose ignores the drop its own opening causes, but never opens onto the sky.
        boolean ventOpening = VentBlock.isOpen(state);
        // Joining a room that is already leaking is as good as opening to the sky.
        boolean intoLeak = false;
        for (AirSpace space : fill.touched.keySet()) {
            intoLeak |= space.leaking;
        }
        if (fill.result == Fill.Result.OPEN || intoLeak) {
            if (ventOpening) {
                VentBlock.trip(level, pos, state);
                return;
            }
            if (depth < 8 && closeVents(level, data, fill.touched.keySet(), fill)) {
                opening(level, data, pos, level.getBlockState(pos), depth + 1);
                return;
            }
            LongOpenHashSet joined = new LongOpenHashSet();
            if (fill.result == Fill.Result.BOUNDED) {
                joined.addAll(fill.fresh);
            } else {
                joined.add(pos.asLong());
            }
            startLeak(level, data, List.copyOf(fill.touched.keySet()), joined, pos);
            return;
        }

        double air = 0.0;
        double co2 = 0.0;
        for (AirSpace space : fill.touched.keySet()) {
            air += space.air;
            co2 += space.co2;
        }
        double after = air / fill.volume;
        if (!ventOpening && depth < 8) {
            List<AirSpace> endangered = new ArrayList<>();
            for (AirSpace space : fill.touched.keySet()) {
                double lost = space.air - after * space.volume();
                if (lost > 1.0E-6 && (space.pressure() - after > Tuning.VENT_TRIP_DROP
                        || lost >= Tuning.VENT_TRIP_SHARE * space.air)) {
                    endangered.add(space);
                }
            }
            if (!endangered.isEmpty() && closeVents(level, data, endangered, fill)) {
                opening(level, data, pos, level.getBlockState(pos), depth + 1);
                return;
            }
        }
        Decompression.equalise(level, pos, side -> {
            long next = BlockPos.offset(pos.asLong(), side);
            AirSpace room = data.index.get(next);
            if (room != null) {
                return room.pressure();
            }
            if (!fill.fresh.contains(next)) {
                return Double.NaN;
            }
            // The rest of the same opening (a door's other half, the next leaf of a double door) is
            // part of the doorway, not an empty room beyond it: it must not count as a side at 0.
            return level.getBlockState(BlockPos.of(next)).getBlock() == state.getBlock() ? Double.NaN : 0.0;
        }, after);
        merge(data, fill, air, co2);
    }

    /** Pools the air of every room the fill touched, with the new cells, into one room. */
    private static void merge(AirData data, Fill fill, double air, double co2) {
        AirSpace keep = null;
        for (AirSpace space : fill.touched.keySet()) {
            if (keep == null || space.volume() > keep.volume()) {
                keep = space;
            }
        }
        if (keep == null) {
            return;
        }
        for (AirSpace space : List.copyOf(fill.touched.keySet())) {
            if (space != keep) {
                absorb(data, keep, space);
            }
        }
        for (long cell : fill.fresh) {
            keep.cells.add(cell);
            data.index.put(cell, keep);
        }
        keep.air = air;
        keep.co2 = Math.min(air, co2);
        keep.boilDue |= keep.o2Pressure() < Tuning.BREATHABLE_O2_PRESSURE;
        data.setDirty();
    }

    /** Moves another room's cells into {@code keep}, which takes on its leak. Air is the caller's job. */
    private static void absorb(AirData data, AirSpace keep, AirSpace other) {
        data.remove(other);
        keep.cells.addAll(other.cells);
        for (long cell : other.cells) {
            data.index.put(cell, keep);
        }
        if (other.leaking && !keep.leaking) {
            keep.leaking = true;
            keep.recheckAt = 0L;
        }
    }

    // --- Leaks ---

    /**
     * Rooms have opened to the outside (or into a room already leaking): they become one leaking room,
     * with {@code joined} (the cells that opened) part of it. Its air goes over the next seconds.
     */
    private static void startLeak(ServerLevel level, AirData data, List<AirSpace> rooms, LongOpenHashSet joined,
            @Nullable BlockPos at) {
        AirSpace keep = null;
        for (AirSpace space : rooms) {
            if (!space.dead && (keep == null || space.volume() > keep.volume())) {
                keep = space;
            }
        }
        if (keep == null) {
            return;
        }
        boolean already = false;
        double air = 0.0;
        double co2 = 0.0;
        for (AirSpace space : rooms) {
            if (space.dead) {
                continue;
            }
            already |= space.leaking;
            air += space.air;
            co2 += space.co2;
            if (space != keep) {
                absorb(data, keep, space);
            }
        }
        for (long cell : joined) {
            if (!data.index.containsKey(cell)) {
                keep.cells.add(cell);
                data.index.put(cell, keep);
            }
        }
        keep.air = air;
        keep.co2 = Math.min(air, co2);
        keep.leaking = true;
        findHoles(level, keep);
        if (keep.holeFaces == 0) {
            keep.holeFaces = 1;
        }
        keep.recheckAt = level.getGameTime() + Tuning.LEAK_RECHECK_INTERVAL;
        data.setDirty();
        if (!already && at != null && keep.pressure() > 0.05) {
            Decompression.burst(level, at, keep.pressure());
            if (keep.pressure() > 0.5) {
                com.redplanet.advancement.Milestones.awardNear(level, at, 24,
                        com.redplanet.advancement.Milestones.ROOM_DEPRESSURISED);
            }
        }
    }

    /** One tick of every leak: each leaking room loses a share of its air, and is gone once empty. */
    private static void tickLeaks(ServerLevel level, AirData data, long time) {
        boolean any = false;
        for (AirSpace space : data.spaces) {
            any |= space.leaking;
        }
        if (!any) {
            return;
        }
        for (AirSpace room : List.copyOf(data.spaces)) {
            if (room.dead || !room.leaking) {
                continue;
            }
            if (time >= room.recheckAt) {
                room.recheckAt = time + Tuning.LEAK_RECHECK_INTERVAL;
                recheckLeak(level, data, room);
                if (room.dead || !room.leaking) {
                    continue;
                }
            }
            if (room.holeFaces <= 0) {
                continue;
            }
            double share = leakShare(room);
            room.co2 -= room.co2 * share;
            room.air -= room.air * share;
            if (room.pressure() < Tuning.LEAK_EMPTY_PRESSURE) {
                data.remove(room);
                continue;
            }
            room.boilDue |= room.o2Pressure() < Tuning.BREATHABLE_O2_PRESSURE;
            data.setDirty();
        }
    }

    /**
     * The share of its air a leaking room loses in a tick: more through a bigger hole, less from a
     * bigger room, so a small room empties in a few seconds and a big one takes twenty or more.
     */
    static double leakShare(AirSpace room) {
        return Math.min(Tuning.LEAK_MAX_SHARE,
                Tuning.LEAK_RATE * room.holeFaces / Math.sqrt(Math.max(1, room.volume())));
    }

    /**
     * Looks again at a leaking room: if its hole has been patched it is a sealed room again, keeping
     * the air it has left; otherwise its holes are counted afresh.
     */
    private static void recheckLeak(ServerLevel level, AirData data, AirSpace room) {
        long start = Long.MIN_VALUE;
        for (long cell : room.cells) {
            BlockPos pos = BlockPos.of(cell);
            if (level.hasChunkAt(pos) && SealedRoomCheck.carriesAir(level.getBlockState(pos))) {
                start = cell;
                break;
            }
        }
        if (start == Long.MIN_VALUE) {
            return;
        }
        Fill fill = fill(level, data, room, start);
        switch (fill.result) {
            case UNLOADED -> { }
            case OPEN -> {
                findHoles(level, room);
                if (room.holeFaces == 0) {
                    // Open, but through nothing beside it that can be seen (a column whose heightmap
                    // moved): still a hole.
                    room.holeFaces = 1;
                }
            }
            case BOUNDED -> {
                // Patched. Any pocket between the room and the patch becomes part of it, empty, and
                // anything else it now reaches pools in.
                room.leaking = false;
                room.holes.clear();
                room.holeFaces = 0;
                for (long cell : fill.fresh) {
                    if (!data.index.containsKey(cell)) {
                        room.cells.add(cell);
                        data.index.put(cell, room);
                    }
                }
                for (AirSpace other : List.copyOf(fill.touched.keySet())) {
                    room.air += other.air;
                    room.co2 += other.co2;
                    absorb(data, room, other);
                }
                room.co2 = Math.min(room.air, room.co2);
                data.setDirty();
            }
        }
    }

    /** Counts the faces of a room's cells that open onto air outside it, and samples where they lead. */
    private static void findHoles(ServerLevel level, AirSpace room) {
        room.holes.clear();
        int faces = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (long cell : room.cells) {
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(cell, direction);
                if (room.cells.contains(next)) {
                    continue;
                }
                cursor.set(next);
                if (!level.hasChunkAt(cursor) || !SealedRoomCheck.carriesAir(level.getBlockState(cursor))) {
                    continue;
                }
                faces++;
                if (room.holes.size() < 64) {
                    room.holes.add(next);
                }
            }
        }
        room.holeFaces = faces;
    }

    /**
     * Shuts every open vent around the leaking part of each room: the cells reachable from where the
     * leak touches it without passing through an open vent. Returns whether any vent shut.
     */
    private static boolean closeVents(ServerLevel level, AirData data, Iterable<AirSpace> rooms, Fill fill) {
        LongOpenHashSet vents = new LongOpenHashSet();
        for (AirSpace room : rooms) {
            LongArrayList entries = fill.touched.get(room);
            if (entries == null) {
                continue;
            }
            LongOpenHashSet seen = new LongOpenHashSet();
            LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
            for (long entry : entries) {
                if (seen.add(entry)) {
                    queue.enqueue(entry);
                }
            }
            while (!queue.isEmpty()) {
                long cell = queue.dequeueLong();
                if (VentBlock.isOpen(level.getBlockState(BlockPos.of(cell)))) {
                    vents.add(cell);
                    continue;
                }
                for (Direction direction : DIRECTIONS) {
                    long next = BlockPos.offset(cell, direction);
                    if (room.cells.contains(next) && seen.add(next)) {
                        queue.enqueue(next);
                    }
                }
            }
        }
        for (long cell : vents) {
            BlockPos pos = BlockPos.of(cell);
            VentBlock.trip(level, pos, level.getBlockState(pos));
            // Deal with the vent now rather than in turn, so the room is split before the leak is.
            data.queue.remove(cell);
            process(level, data, cell);
        }
        return !vents.isEmpty();
    }

    /** A cell of a room no longer lets air through. */
    private static void closing(AirData data, AirSpace space, long cell) {
        double before = space.pressure();
        space.cells.remove(cell);
        data.index.remove(cell);
        if (space.leaking) {
            // Perhaps the hole was just patched.
            space.recheckAt = 0L;
        }
        int volume = space.volume();
        if (volume == 0) {
            data.remove(space);
            return;
        }
        // The cell's air is squeezed into the rest, up to a limit.
        double cap = Math.max(before, Tuning.MAX_COMPRESSION) * volume;
        if (space.air > cap) {
            space.co2 *= cap / space.air;
            space.air = cap;
        }
        data.setDirty();

        LongArrayList neighbours = new LongArrayList(6);
        for (Direction direction : DIRECTIONS) {
            long next = BlockPos.offset(cell, direction);
            if (space.cells.contains(next)) {
                neighbours.add(next);
            }
        }
        if (neighbours.size() < 2) {
            return;
        }
        // Was it the only link between parts of the room? Search out from one side until every other
        // side is found (no split) or the search runs dry (split).
        LongOpenHashSet first = reach(space.cells, neighbours.getLong(0), neighbours);
        if (first == null) {
            return;
        }
        double airPerCell = space.air / volume;
        double co2PerCell = space.co2 / volume;
        List<LongOpenHashSet> parts = new ArrayList<>();
        LongOpenHashSet claimed = new LongOpenHashSet(first);
        for (int i = 1; i < neighbours.size(); i++) {
            long start = neighbours.getLong(i);
            if (!claimed.contains(start)) {
                LongOpenHashSet part = reach(space.cells, start, null);
                claimed.addAll(part);
                parts.add(part);
            }
        }
        for (LongOpenHashSet part : parts) {
            space.cells.removeAll(part);
            AirSpace split = new AirSpace(part, airPerCell * part.size(), co2PerCell * part.size());
            split.leaking = space.leaking;
            data.add(split);
        }
        space.air = airPerCell * space.volume();
        space.co2 = co2PerCell * space.volume();
    }

    /**
     * The cells of {@code cells} reachable from {@code start}. With {@code targets}, returns null as soon
     * as every target has been reached, since the caller then only needs to know that.
     */
    private static @Nullable LongOpenHashSet reach(LongOpenHashSet cells, long start, @Nullable LongArrayList targets) {
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(start);
        queue.enqueue(start);
        int found = 0;
        if (targets != null) {
            for (long target : targets) {
                if (target == start) {
                    found++;
                }
            }
        }
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(cell, direction);
                if (cells.contains(next) && seen.add(next)) {
                    queue.enqueue(next);
                    if (targets != null && targets.contains(next) && ++found == targets.size()) {
                        return null;
                    }
                }
            }
        }
        return seen;
    }

    // --- Safety net ---

    /**
     * Searches one room afresh and corrects it if the world disagrees: something changed without
     * passing through {@code setBlock}, or the sky moved without a block changing.
     */
    private static void validateNext(ServerLevel level, AirData data) {
        processQueue(level, data);
        if (data.spaces.isEmpty()) {
            return;
        }
        // The next room due a re-check. A big room costs more to search, so it waits longer: a room
        // near the size limit about half a minute, anything under 5000 blocks the base interval.
        long now = level.getGameTime();
        AirSpace space = null;
        for (int tries = 0; tries < data.spaces.size() && space == null; tries++) {
            data.validateCursor = Math.floorMod(data.validateCursor + 1, data.spaces.size());
            AirSpace candidate = data.spaces.get(data.validateCursor);
            long wait = Math.max(Tuning.AIR_VALIDATE_INTERVAL, candidate.volume() / 50L);
            if (!candidate.leaking && now - candidate.checkedAt >= wait) {
                space = candidate;
            }
        }
        if (space == null) {
            return;
        }
        space.checkedAt = now;
        LongIterator any = space.cells.iterator();
        if (!any.hasNext()) {
            data.remove(space);
            return;
        }
        long start = any.nextLong();
        if (!level.hasChunkAt(BlockPos.of(start))) {
            // Not loaded: left as it is until it is.
            return;
        }
        if (!SealedRoomCheck.carriesAir(level.getBlockState(BlockPos.of(start)))) {
            // A change that never came through setBlock: deal with that cell in the usual way first.
            data.queue.add(start);
            return;
        }
        Fill fill = fill(level, data, space, start);
        switch (fill.result) {
            case UNLOADED -> { }
            case OPEN -> {
                LOGGER.debug("Room of {} at {} found open to the sky on re-check", space.volume(),
                        BlockPos.of(space.cells.iterator().nextLong()));
                List<AirSpace> rooms = new ArrayList<>(fill.touched.keySet());
                rooms.add(space);
                startLeak(level, data, rooms, new LongOpenHashSet(), null);
            }
            case BOUNDED -> {
                if (fill.touched.isEmpty() && fill.fresh.size() == space.volume() && fill.fresh.containsAll(space.cells)) {
                    return;
                }
                LOGGER.debug("Room of {} re-found as {} cells touching {} other rooms", space.volume(),
                        fill.fresh.size(), fill.touched.size());
                // Keep the air of the cells still found, at the room's own pressure; anything else it
                // reached is pooled in as usual.
                int kept = 0;
                for (long cell : fill.fresh) {
                    if (space.cells.contains(cell)) {
                        kept++;
                    }
                }
                double air = space.air * kept / space.volume();
                double co2 = space.co2 * kept / space.volume();
                data.remove(space);
                for (AirSpace other : fill.touched.keySet()) {
                    air += other.air;
                    co2 += other.co2;
                }
                if (fill.touched.isEmpty()) {
                    data.add(new AirSpace(fill.fresh, air, co2));
                } else {
                    merge(data, fill, air, co2);
                }
            }
        }
    }

    // --- Reading the air ---

    /**
     * The air in the cell at {@code pos}, or null if the cell is solid. Anywhere off an airless world,
     * the atmosphere.
     */
    public static @Nullable AirReading read(ServerLevel level, BlockPos pos) {
        if (!RedPlanetDimensions.isAirless(level.dimension())) {
            return AirReading.ATMOSPHERE;
        }
        AirData data = AirData.get(level);
        long cell = pos.asLong();
        AirSpace space = data.index.get(cell);
        if (space != null) {
            return space.reading();
        }
        if (!level.hasChunkAt(pos)) {
            return AirReading.OPEN;
        }
        if (!SealedRoomCheck.carriesAir(level.getBlockState(pos))) {
            return null;
        }
        long now = level.getGameTime();
        AirData.Untracked known = data.untracked(cell, now);
        if (known != null) {
            return known.bounded() ? AirReading.vacuum(known.cells().size()) : AirReading.OPEN;
        }
        Fill fill = fill(level, data, null, cell);
        if (!fill.touched.isEmpty()) {
            // Joined to a room by a change not dealt with yet.
            return fill.touched.keySet().iterator().next().reading();
        }
        if (fill.result == Fill.Result.UNLOADED) {
            return AirReading.OPEN;
        }
        boolean bounded = fill.result == Fill.Result.BOUNDED;
        data.rememberUntracked(new AirData.Untracked(fill.fresh, bounded, now + Tuning.AIR_UNTRACKED_CACHE_TICKS));
        return bounded ? AirReading.vacuum(fill.fresh.size()) : AirReading.OPEN;
    }

    /** The air around a block: the worst of the spaces it touches. For a crop, say. */
    public static AirReading readAround(ServerLevel level, BlockPos pos) {
        AirReading worst = null;
        for (Direction direction : DIRECTIONS) {
            AirReading reading = read(level, pos.relative(direction));
            if (reading != null) {
                worst = AirReading.worse(worst, reading);
            }
        }
        return worst == null ? AirReading.OPEN : worst;
    }

    /**
     * The room whose air fills the cell at {@code pos}, making one (empty) if the cell is in a closed
     * space nobody has fed before. Null if the cell is solid, open to the sky, or not loaded. For
     * whatever puts air into a room.
     */
    public static @Nullable AirSpace roomAt(ServerLevel level, BlockPos pos) {
        if (!RedPlanetDimensions.isAirless(level.dimension())) {
            return null;
        }
        AirData data = AirData.get(level);
        long cell = pos.asLong();
        AirSpace space = data.index.get(cell);
        if (space != null) {
            return space.leaking ? null : space;
        }
        if (!level.hasChunkAt(pos) || !SealedRoomCheck.carriesAir(level.getBlockState(pos))) {
            return null;
        }
        AirData.Untracked known = data.untracked(cell, level.getGameTime());
        if (known != null && !known.bounded()) {
            return null;
        }
        Fill fill = fill(level, data, null, cell);
        if (fill.result != Fill.Result.BOUNDED) {
            return null;
        }
        if (!fill.touched.isEmpty()) {
            AirSpace touched = fill.touched.keySet().iterator().next();
            return touched.leaking ? null : touched;
        }
        AirSpace room = new AirSpace(fill.fresh, 0.0, 0.0);
        data.add(room);
        for (long seen : fill.fresh) {
            data.forgetUntracked(seen);
        }
        return room;
    }

    /** The room tracking this cell right now, without searching for one. */
    public static @Nullable AirSpace trackedAt(ServerLevel level, BlockPos pos) {
        return RedPlanetDimensions.isAirless(level.dimension()) ? AirData.get(level).index.get(pos.asLong()) : null;
    }

    /**
     * Puts air into a room, up to {@code toPressure}. Returns how much went in.
     */
    public static double addAir(ServerLevel level, AirSpace room, double amount, double toPressure) {
        return addAir(level, room, amount, toPressure, 0.0);
    }

    /**
     * Puts air into a room, up to {@code toPressure}, {@code co2Share} of it CO2 (air let out of a
     * storage tank keeps the CO2 it went in with). Returns how much went in.
     */
    public static double addAir(ServerLevel level, AirSpace room, double amount, double toPressure, double co2Share) {
        if (room.dead || room.leaking || amount <= 0.0) {
            return 0.0;
        }
        double room_ = Math.max(0.0, toPressure * room.volume() - room.air);
        double added = Math.min(amount, room_);
        if (added > 0.0) {
            room.air += added;
            room.co2 = Math.min(room.air, room.co2 + added * Math.max(0.0, Math.min(1.0, co2Share)));
            AirData.get(level).setDirty();
        }
        return added;
    }

    /**
     * Takes up to {@code amount} of air out of a room, its CO2 going with it in proportion: a storage
     * tank pumping the room out. Returns how much came out. Taking air never trips a vent; only a
     * breach does.
     */
    public static double takeAir(ServerLevel level, AirSpace room, double amount) {
        if (room.dead || amount <= 0.0 || room.air <= 0.0) {
            return 0.0;
        }
        double share = room.co2Fraction();
        double taken = Math.min(amount, room.air);
        room.air -= taken;
        room.co2 = Math.max(0.0, Math.min(room.air, room.co2 - taken * share));
        if (room.air < 1.0E-9) {
            room.air = 0.0;
            room.co2 = 0.0;
        }
        room.boilDue |= room.o2Pressure() < Tuning.BREATHABLE_O2_PRESSURE;
        AirData.get(level).setDirty();
        return taken;
    }

    /**
     * Someone breathed: turns {@code amount} of the room's usable air into CO2. Total pressure stays
     * the same.
     */
    public static void breathe(ServerLevel level, AirSpace room, double amount) {
        if (room.dead || amount <= 0.0) {
            return;
        }
        double turned = Math.min(amount, room.air - room.co2);
        if (turned > 0.0) {
            room.co2 += turned;
            AirData.get(level).setDirty();
        }
    }

    /**
     * A scrubber removes up to {@code amount} of the room's CO2, and with it that much air: pressure
     * drops. Returns how much it removed.
     */
    public static double scrub(ServerLevel level, AirSpace room, double amount) {
        if (room.dead || amount <= 0.0 || room.co2 <= 0.0) {
            return 0.0;
        }
        double removed = Math.min(amount, room.co2);
        room.co2 -= removed;
        room.air = Math.max(room.co2, room.air - removed);
        AirData.get(level).setDirty();
        return removed;
    }

    /**
     * Plants or algae turn up to {@code amount} of the room's CO2 back into usable air. Total pressure
     * stays the same: the reverse of {@link #breathe}. Returns how much it turned.
     */
    public static double photosynthesise(ServerLevel level, AirSpace room, double amount) {
        if (room.dead || amount <= 0.0 || room.co2 <= 0.0) {
            return 0.0;
        }
        double turned = Math.min(amount, room.co2);
        room.co2 -= turned;
        AirData.get(level).setDirty();
        return turned;
    }

    /** Sets a room's CO2 share outright, keeping its total air. For commands and tests. */
    public static void setCo2(ServerLevel level, AirSpace room, double share) {
        room.co2 = room.air * Math.max(0.0, Math.min(1.0, share));
        AirData.get(level).setDirty();
    }

    /** Sets a room's pressure outright, keeping its CO2 share. For commands and tests. */
    public static void setPressure(ServerLevel level, AirSpace room, double pressure) {
        double share = room.co2Fraction();
        room.air = Math.max(0.0, pressure) * room.volume();
        room.co2 = room.air * share;
        room.boilDue |= room.o2Pressure() < Tuning.BREATHABLE_O2_PRESSURE;
        AirData.get(level).setDirty();
    }

    // --- The flood fill ---

    /** One flood fill's findings. */
    static final class Fill {
        enum Result { BOUNDED, OPEN, UNLOADED }

        Result result = Result.BOUNDED;
        /** Air-carrying cells the fill walked through that no other room owns. */
        final LongOpenHashSet fresh = new LongOpenHashSet();
        /** Rooms it ran into, each with the cells of it the fill touched. */
        final Map<AirSpace, LongArrayList> touched = new IdentityHashMap<>();
        int volume;
    }

    /**
     * Fills out from {@code start} through air-carrying cells. Other rooms are not walked through,
     * only noted: their edges are walls everywhere except where something just opened, so the fill
     * counts each one whole. {@code self}, being re-checked, is walked through like untracked air.
     */
    private static Fill fill(ServerLevel level, AirData data, @Nullable AirSpace self, long start) {
        long began = System.nanoTime();
        Fill fill = fillUntimed(level, data, self, start);
        long micros = (System.nanoTime() - began) / 1000L;
        if (micros > 2000L) {
            LOGGER.debug("Air fill from {} took {} ms: {} cells, {} rooms touched, {}", BlockPos.of(start),
                    micros / 1000.0, fill.fresh.size(), fill.touched.size(), fill.result);
        }
        return fill;
    }

    private static Fill fillUntimed(ServerLevel level, AirData data, @Nullable AirSpace self, long start) {
        Fill fill = new Fill();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        AirSpace startRoom = data.index.get(start);
        if (startRoom != null && startRoom != self) {
            fill.touched.computeIfAbsent(startRoom, s -> new LongArrayList()).add(start);
            fill.volume = startRoom.volume();
            return fill;
        }
        fill.fresh.add(start);
        queue.enqueue(start);
        int touchedVolume = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        while (!queue.isEmpty()) {
            if (fill.fresh.size() + touchedVolume > Tuning.SEAL_MAX_VOLUME) {
                fill.result = Fill.Result.OPEN;
                return fill;
            }
            long cell = queue.dequeueLong();
            // Neighbours first, sky after: a hole punched straight to the sky must still note the
            // room beside it, or nothing would know which room is leaking.
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(cell, direction);
                if (fill.fresh.contains(next)) {
                    continue;
                }
                AirSpace other = data.index.get(next);
                if (other != null && other != self) {
                    LongArrayList entries = fill.touched.get(other);
                    if (entries == null) {
                        entries = new LongArrayList();
                        fill.touched.put(other, entries);
                        touchedVolume += other.volume();
                    }
                    entries.add(next);
                    continue;
                }
                cursor.set(next);
                if (!level.hasChunkAt(cursor)) {
                    fill.result = Fill.Result.UNLOADED;
                    return fill;
                }
                if (!SealedRoomCheck.carriesAir(level.getBlockState(cursor))) {
                    continue;
                }
                fill.fresh.add(next);
                queue.enqueue(next);
            }
            cursor.set(cell);
            if (SealedRoomCheck.isOpenToSky(level, cursor)) {
                fill.result = Fill.Result.OPEN;
                return fill;
            }
        }
        fill.volume = fill.fresh.size() + touchedVolume;
        return fill;
    }
}

package com.redplanet.habitat;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Finding a leak: using an air monitor, or a handheld one in the air, sends a little light flying from
 * it through the air to where that air gets out, if it does. The way is the shortest one through
 * air-carrying cells to the first that is open to the sky ({@link SealedRoomCheck#isOpenToSky}), the
 * same test that decides a room is not sealed.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class LeakTracer {
    /** Cells the light crosses each tick. */
    private static final double SPEED = 0.5;

    private static final class Flight {
        final ServerLevel level;
        final List<Vec3> path;
        double at;

        Flight(ServerLevel level, List<Vec3> path) {
            this.level = level;
            this.path = path;
        }
    }

    private static final List<Flight> FLIGHTS = new ArrayList<>();

    private LeakTracer() {}

    /** Looks for the leak from {@code start}, tells {@code player} what it found, and sends the light. */
    public static void trace(ServerLevel level, BlockPos start, Vec3 from, @Nullable Player player) {
        List<BlockPos> path = find(level, start);
        if (path == null) {
            tell(player, "message.redplanet.leak.none", ChatFormatting.GREEN);
            level.playSound(null, start, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.4F, 1.6F);
            return;
        }
        if (path.isEmpty()) {
            tell(player, "message.redplanet.leak.too_big", ChatFormatting.GOLD);
            return;
        }
        List<Vec3> points = new ArrayList<>();
        points.add(from);
        for (BlockPos cell : path) {
            points.add(Vec3.atCenterOf(cell));
        }
        // Up and out through the hole.
        points.add(Vec3.atCenterOf(path.get(path.size() - 1)).add(0, 1.5, 0));
        FLIGHTS.add(new Flight(level, points));
        tell(player, "message.redplanet.leak.found", ChatFormatting.RED);
        level.playSound(null, start, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.4F);
    }

    private static void tell(@Nullable Player player, String key, ChatFormatting colour) {
        if (player != null) {
            player.displayClientMessage(Component.translatable(key).withStyle(colour), true);
        }
    }

    /**
     * The way from {@code start} to the first cell open to the sky, start excluded; null if the air there
     * is sealed in, empty if it spreads too far to say (more than a room may hold).
     */
    static @Nullable List<BlockPos> find(ServerLevel level, BlockPos start) {
        Long2LongOpenHashMap came = new Long2LongOpenHashMap();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        long first = start.asLong();
        came.put(first, first);
        queue.enqueue(first);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int limit = Tuning.SEAL_MAX_VOLUME * 2;
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            cursor.set(cell);
            if (SealedRoomCheck.isOpenToSky(level, cursor)) {
                List<BlockPos> path = new ArrayList<>();
                for (long at = cell; at != first; at = came.get(at)) {
                    path.add(0, BlockPos.of(at));
                }
                if (path.isEmpty()) {
                    path.add(start);
                }
                return path;
            }
            if (came.size() > limit) {
                return List.of();
            }
            for (Direction direction : Direction.values()) {
                long next = BlockPos.offset(cell, direction);
                if (came.containsKey(next)) {
                    continue;
                }
                cursor.set(next);
                if (!level.hasChunkAt(cursor) || !SealedRoomCheck.carriesAir(level.getBlockState(cursor))) {
                    continue;
                }
                came.put(next, cell);
                queue.enqueue(next);
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (FLIGHTS.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); ) {
            Flight flight = it.next();
            if (flight.level != level) {
                continue;
            }
            for (int step = 0; step < 2; step++) {
                flight.at += SPEED / 2;
                int i = (int) flight.at;
                if (i >= flight.path.size() - 1) {
                    Vec3 end = flight.path.get(flight.path.size() - 2);
                    level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 16, 0.2, 0.2, 0.2, 0.05);
                    level.playSound(null, BlockPos.containing(end), SoundEvents.AMETHYST_CLUSTER_BREAK,
                            SoundSource.BLOCKS, 0.7F, 1.6F);
                    it.remove();
                    break;
                }
                Vec3 a = flight.path.get(i);
                Vec3 b = flight.path.get(i + 1);
                Vec3 p = a.lerp(b, flight.at - i);
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
    }
}

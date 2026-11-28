package com.redplanet.habitat;

import com.redplanet.Tuning;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Answers "is this player inside a sealed habitat?".
 *
 * <p>This is the single seam between the oxygen system and habitats. A flood fill runs out from the
 * player through air; if it finds its way to open sky the room leaks, and if it closes without
 * escaping, the room holds air.
 *
 * <p><b>Rules, chosen to be predictable rather than physical:</b>
 * <ul>
 *   <li>Only <i>air</i> carries the leak. Any block at all stops it — glass, slabs, a fence. This is
 *       deliberately generous: a player should be able to tell at a glance whether their shelter is
 *       closed, and "is there a hole in it" is a rule anyone can reason about.
 *   <li>"Open sky" is tested against the motion-blocking heightmap, not sky <i>light</i>. A glass
 *       roof therefore seals, which it has to — the bio dome in M3 is a glass roof.
 *   <li>A room larger than {@link Tuning#SEAL_MAX_VOLUME} is treated as unsealed. That also bounds
 *       what this costs.
 * </ul>
 *
 * <p>For now, sealed means breathable: the room holds the air you brought. The oxygen generator in
 * M2 becomes what <i>sustains</i> a habitat rather than what makes it breathable at all, and proper
 * airtightness (closed doors sealing, open ones not, airlocks) belongs with it.
 *
 * <p>Server-side only: the client is never asked this, it is told the answer.
 */
public final class SealedRoomCheck {
    private SealedRoomCheck() {}

    private static final Direction[] DIRECTIONS = Direction.values();

    /** Whether the player is somewhere with breathable, contained air. */
    public static boolean isSealed(ServerPlayer player) {
        ServerLevel level = player.serverLevel();

        BlockPos eye = BlockPos.containing(player.getEyePosition());
        BlockPos feet = player.blockPosition();

        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet visited = new LongOpenHashSet();

        if (!seed(level, eye, queue, visited) && !seed(level, feet, queue, visited)) {
            // Standing inside solid blocks is not a room. Suffocating in a wall is vanilla's job.
            return false;
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        while (!queue.isEmpty()) {
            if (visited.size() > Tuning.SEAL_MAX_VOLUME) {
                return false;
            }

            long packed = queue.dequeueLong();
            cursor.set(packed);

            if (isOpenToSky(level, cursor)) {
                return false;
            }

            for (Direction direction : DIRECTIONS) {
                cursor.set(packed);
                cursor.move(direction);

                long neighbour = cursor.asLong();
                if (visited.contains(neighbour)) {
                    continue;
                }
                // An unloaded neighbour cannot be checked, so it cannot be vouched for.
                if (!level.hasChunkAt(cursor)) {
                    return false;
                }
                if (!level.getBlockState(cursor).isAir()) {
                    continue;
                }
                visited.add(neighbour);
                queue.enqueue(neighbour);
            }
        }

        return true;
    }

    /** Adds a starting cell to the fill if it is air. Returns whether it was usable. */
    private static boolean seed(ServerLevel level, BlockPos pos, LongArrayFIFOQueue queue, LongOpenHashSet visited) {
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()) {
            return false;
        }
        long packed = pos.asLong();
        if (visited.add(packed)) {
            queue.enqueue(packed);
        }
        return true;
    }

    /**
     * Whether this spot is above everything solid in its column, i.e. outdoors.
     *
     * <p>Read off the chunk's heightmap rather than from sky light: sky light passes through glass,
     * so a light-based test would call every glass-roofed habitat leaky.
     */
    private static boolean isOpenToSky(ServerLevel level, BlockPos pos) {
        int surface = level.getChunk(pos).getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() & 15, pos.getZ() & 15);
        return pos.getY() >= surface;
    }
}

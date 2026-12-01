package com.redplanet.habitat;

import com.redplanet.RedPlanetTags;
import com.redplanet.Tuning;
import com.redplanet.block.HeldLightBlock;
import com.redplanet.machine.OxygenGeneratorBlock;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * Answers "is this player inside a sealed habitat?".
 *
 * <p>This is the single seam between the oxygen system and habitats. A flood fill runs out from the
 * player through air; if it finds its way to open sky the room leaks, and if it closes without
 * escaping, the room holds air.
 *
 * <p><b>Rules, chosen to be predictable rather than physical:</b>
 * <ul>
 *   <li>Air carries the leak, and so does anything in {@link RedPlanetTags#LEAKS_AIR} — damaged
 *       ship parts, regolith and cobblestone: solid to stand on, full of gaps. Every other block stops
 *       it, glass and slabs and fences included. Deliberately generous: a player should be able to
 *       tell at a glance whether their shelter is closed, and "is there a hole in it" is a rule
 *       anyone can reason about. See that tag for why it is a blocklist and not an allowlist.
 *   <li>"Open sky" is tested against the motion-blocking heightmap, not sky <i>light</i>. A glass
 *       roof therefore seals, which it has to — the bio dome in M3 is a glass roof.
 *   <li>A room larger than {@link Tuning#SEAL_MAX_VOLUME} is treated as unsealed. That also bounds
 *       what this costs.
 * </ul>
 *
 * <p>Three outcomes, see {@link RoomState}: open, sealed, or pressurised. Sealing alone only slows
 * the loss of air; a running oxygen generator in one of the room's walls is what refills it.
 *
 * <p>Server-side only: the client is never asked this, it is told the answer.
 */
public final class SealedRoomCheck {
    private SealedRoomCheck() {}

    private static final Direction[] DIRECTIONS = Direction.values();

    /** Whether the player is somewhere with contained air, pressurised or not. */
    public static boolean isSealed(ServerPlayer player) {
        return check(player) != RoomState.OPEN;
    }

    /**
     * What kind of space the player is standing in.
     *
     * <p>The fill already reads every block that bounds the room, so noticing a running oxygen
     * generator in a wall costs one extra check per wall block, not a second search.
     */
    public static RoomState check(ServerPlayer player) {
        // Asleep, the player lies inside the bed block, which is not air: filling from there would
        // find nothing and call the room open, so a sleeper's suit would breathe from its tank in a
        // pressurised cabin. Use the space around the bed instead, as for a crop.
        if (player.isSleeping()) {
            return checkAround(player.serverLevel(), player.getSleepingPos().orElse(player.blockPosition()));
        }
        // Eye first, then feet: standing inside solid blocks is not a room (suffocating in a wall is
        // vanilla's job), but a player with their head in a low doorway still counts.
        return fill(player.serverLevel(), BlockPos.containing(player.getEyePosition()), player.blockPosition());
    }

    /**
     * What kind of space surrounds a block: the air it touches on any side, filled as one space. For
     * things that are not players — a crop in the bio dome, say — which sit in a block of their own
     * and touch the room's air around them.
     *
     * <p>Every neighbour seeds the same fill, so a block that touches two spaces (a plant in a gap in
     * the wall) counts as open if either is.
     */
    public static RoomState checkAround(ServerLevel level, BlockPos pos) {
        BlockPos[] starts = new BlockPos[DIRECTIONS.length];
        for (int i = 0; i < DIRECTIONS.length; i++) {
            starts[i] = pos.relative(DIRECTIONS[i]);
        }
        return fill(level, starts);
    }

    /** What kind of space this one cell of air belongs to. OPEN if there is no air there. */
    public static RoomState checkFrom(ServerLevel level, BlockPos start) {
        return fillWithWall(level, null, start);
    }

    /**
     * Like {@link #checkFrom}, with one position counted as a wall whatever is there: what one side of
     * an open vent would be if the vent were shut.
     */
    public static RoomState checkFromWithout(ServerLevel level, BlockPos start, BlockPos wall) {
        return fillWithWall(level, wall, start);
    }

    /**
     * What kind of space a block of water is in, counting water itself as room the air can fill: a
     * pool is part of the room it sits in, however deep.
     */
    public static RoomState checkWater(ServerLevel level, BlockPos pos) {
        return fillWithWall(level, null, true, pos);
    }

    private static RoomState fill(ServerLevel level, BlockPos... starts) {
        return fillWithWall(level, null, starts);
    }

    private static RoomState fillWithWall(ServerLevel level, @Nullable BlockPos wall, BlockPos... starts) {
        return fillWithWall(level, wall, false, starts);
    }

    private static RoomState fillWithWall(ServerLevel level, @Nullable BlockPos wall, boolean throughWater,
            BlockPos... starts) {
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet visited = new LongOpenHashSet();
        if (wall != null) {
            // Marked as seen, so the fill never steps into it.
            visited.add(wall.asLong());
        }

        boolean any = false;
        for (BlockPos start : starts) {
            any |= seed(level, start, queue, visited, throughWater);
        }
        if (!any) {
            return RoomState.OPEN;
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        boolean supplied = false;

        while (!queue.isEmpty()) {
            if (visited.size() > Tuning.SEAL_MAX_VOLUME) {
                return RoomState.OPEN;
            }

            long packed = queue.dequeueLong();
            cursor.set(packed);

            if (isOpenToSky(level, cursor)) {
                return RoomState.OPEN;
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
                    return RoomState.OPEN;
                }
                BlockState state = level.getBlockState(cursor);
                if (!carriesAir(state) && !(throughWater && isWater(state))) {
                    // A solid block. If it is a working generator, this room has an air supply.
                    supplied |= OxygenGeneratorBlock.isRunning(state);
                    continue;
                }
                visited.add(neighbour);
                queue.enqueue(neighbour);
            }
        }

        return supplied ? RoomState.PRESSURISED : RoomState.SEALED;
    }

    /**
     * Whether air moves through this position: either nothing is there, or what is there is too
     * damaged to hold it.
     */
    static boolean carriesAir(BlockState state) {
        return state.isAir() || state.is(RedPlanetTags.LEAKS_AIR) || isOpenPassage(state) || VentBlock.isOpen(state)
                || state.getBlock() instanceof HeldLightBlock;
    }

    /**
     * A door, trapdoor or fence gate standing open.
     *
     * <p>Without this, an open door counts as a wall — it is a block, and every block seals — so a
     * habitat with its door left wide open would still hold air. Closed, these still seal, which is
     * what makes a pair of doors an airlock: close the outer one before opening the inner.
     *
     * <p>Matched by type rather than by the bare {@code open} property, because barrels have that
     * property too and an open barrel lid is not a hole in a wall.
     */
    private static boolean isOpenPassage(BlockState state) {
        Block block = state.getBlock();
        boolean passage = block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock;
        return passage
                && state.hasProperty(BlockStateProperties.OPEN)
                && state.getValue(BlockStateProperties.OPEN);
    }

    /** Adds a starting cell to the fill if air can be there. Returns whether it was usable. */
    private static boolean isWater(BlockState state) {
        return state.getFluidState().is(FluidTags.WATER);
    }

    private static boolean seed(ServerLevel level, BlockPos pos, LongArrayFIFOQueue queue, LongOpenHashSet visited,
            boolean throughWater) {
        BlockState state = level.hasChunkAt(pos) ? level.getBlockState(pos) : null;
        if (state == null || !carriesAir(state) && !(throughWater && isWater(state))) {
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

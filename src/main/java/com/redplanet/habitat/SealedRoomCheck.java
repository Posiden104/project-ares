package com.redplanet.habitat;

import com.redplanet.RedPlanetTags;
import com.redplanet.Tuning;
import com.redplanet.block.HeldLightBlock;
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

/**
 * The rules for what holds air, and where a player, a plant or a pool takes its air from.
 *
 * <p>{@link AirSpaces} keeps the rooms; this decides which cells are part of one.
 *
 * <p><b>Rules, chosen to be predictable rather than physical:</b>
 * <ul>
 *   <li>Air carries through empty cells, and through anything in {@link RedPlanetTags#LEAKS_AIR} — the
 *       damaged ship parts and loose ground. Open doors, trapdoors, fence gates and vents let it
 *       through; so do held lights and the wall-mounted air monitor. Every other block stops it,
 *       glass and slabs and fences included. A player should be able to tell at a glance whether
 *       their shelter is closed, and "is there a hole in it" is a rule anyone can reason about.
 *   <li>"Open sky" is tested against the motion-blocking heightmap, not sky <i>light</i>. A glass
 *       roof therefore seals, which it has to: the bio dome is a glass roof.
 *   <li>A space larger than {@link Tuning#SEAL_MAX_VOLUME} counts as outside.
 * </ul>
 *
 * <p>Server-side only: the client is never asked this, it is told the answer.
 */
public final class SealedRoomCheck {
    private SealedRoomCheck() {}

    private static final Direction[] DIRECTIONS = Direction.values();
    /** The most water a pool is searched through for the air above it. */
    private static final int MAX_POOL = 4096;

    /**
     * The air a player is breathing. Eye first, then feet: standing inside solid blocks is not a room
     * (suffocating in a wall is vanilla's job), but a player with their head in a low doorway still
     * counts. Asleep, the player lies inside the bed block, so the space around the bed is used.
     */
    public static AirReading player(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (player.isSleeping()) {
            return AirSpaces.readAround(level, player.getSleepingPos().orElse(player.blockPosition()));
        }
        AirReading eye = AirSpaces.read(level, BlockPos.containing(player.getEyePosition()));
        if (eye != null) {
            return eye;
        }
        AirReading feet = AirSpaces.read(level, player.blockPosition());
        return feet != null ? feet : AirReading.OPEN;
    }

    /**
     * The room whose air a player is breathing, found the same way as {@link #player}; null outdoors
     * or in a closed space nobody has put air into. For adding the CO2 they breathe out.
     */
    public static @org.jetbrains.annotations.Nullable AirSpace playerRoom(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (player.isSleeping()) {
            BlockPos bed = player.getSleepingPos().orElse(player.blockPosition());
            for (Direction direction : DIRECTIONS) {
                AirSpace room = AirSpaces.trackedAt(level, bed.relative(direction));
                if (room != null) {
                    return room;
                }
            }
            return null;
        }
        AirSpace eye = AirSpaces.trackedAt(level, BlockPos.containing(player.getEyePosition()));
        return eye != null ? eye : AirSpaces.trackedAt(level, player.blockPosition());
    }

    /**
     * The air over a body of water: the worst of the air touching any of the water connected to this
     * block. A pool is part of the room it sits in, however deep.
     */
    public static AirReading water(ServerLevel level, BlockPos pos) {
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet seen = new LongOpenHashSet();
        queue.enqueue(pos.asLong());
        seen.add(pos.asLong());
        AirReading worst = null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            for (Direction direction : DIRECTIONS) {
                cursor.set(cell).move(direction);
                long next = cursor.asLong();
                if (!seen.add(next) || !level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState state = level.getBlockState(cursor);
                if (isWater(state)) {
                    if (seen.size() > MAX_POOL) {
                        return AirReading.OPEN;
                    }
                    queue.enqueue(next);
                } else if (carriesAir(state)) {
                    worst = AirReading.worse(worst, AirSpaces.read(level, cursor.immutable()));
                }
            }
        }
        return worst == null ? AirReading.OPEN : worst;
    }

    /**
     * Whether air moves through this position: either nothing is there, or what is there is too
     * damaged to hold it.
     */
    public static boolean carriesAir(BlockState state) {
        return state.isAir() || state.is(RedPlanetTags.LEAKS_AIR) || isOpenPassage(state) || VentBlock.isOpen(state)
                || state.getBlock() instanceof HeldLightBlock || state.getBlock() instanceof AirMonitorBlock;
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

    /**
     * Whether this spot is above everything solid in its column, i.e. outdoors.
     *
     * <p>Read off the chunk's heightmap rather than from sky light: sky light passes through glass,
     * so a light-based test would call every glass-roofed habitat leaky.
     */
    public static boolean isOpenToSky(ServerLevel level, BlockPos pos) {
        int surface = level.getChunk(pos).getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() & 15, pos.getZ() & 15);
        return pos.getY() >= surface;
    }

    private static boolean isWater(BlockState state) {
        return state.getFluidState().is(FluidTags.WATER);
    }
}

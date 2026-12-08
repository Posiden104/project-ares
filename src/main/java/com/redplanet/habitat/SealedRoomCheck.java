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
        if (feet != null) {
            return feet;
        }
        BlockPos beside = besideDoorway(player);
        AirReading side = beside == null ? null : AirSpaces.read(level, beside);
        return side != null ? side : AirReading.OPEN;
    }

    /**
     * A player standing in the block of a shut door (or anything else thin they can share a block with)
     * has no air cell at eye or feet: the door's block holds air back. They are on one side of the panel
     * or the other, and breathe that side's air: the cell next to theirs in the direction they stand off
     * the block's middle. Null if neither eye nor feet is in such a block.
     */
    private static @org.jetbrains.annotations.Nullable BlockPos besideDoorway(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos[] cells = {BlockPos.containing(player.getEyePosition()), player.blockPosition()};
        for (BlockPos cell : cells) {
            BlockState state = level.getBlockState(cell);
            if (state.isCollisionShapeFullBlock(level, cell)) {
                continue;
            }
            double dx = player.getX() - (cell.getX() + 0.5);
            double dz = player.getZ() - (cell.getZ() + 0.5);
            Direction toward = Math.abs(dx) >= Math.abs(dz)
                    ? (dx >= 0 ? Direction.EAST : Direction.WEST)
                    : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
            if (carriesAir(level.getBlockState(cell.relative(toward)))) {
                return cell.relative(toward);
            }
        }
        return null;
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
        if (eye != null) {
            return eye;
        }
        AirSpace feet = AirSpaces.trackedAt(level, player.blockPosition());
        if (feet != null) {
            return feet;
        }
        BlockPos beside = besideDoorway(player);
        return beside == null ? null : AirSpaces.trackedAt(level, beside);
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
        if (block instanceof com.redplanet.machine.hangar.HangarDoorBlock) {
            return state.getValue(com.redplanet.machine.hangar.HangarDoorBlock.OPEN);
        }
        if (block instanceof com.redplanet.block.PneumaticDoorBlock) {
            return com.redplanet.block.PneumaticDoorBlock.ajar(state); // until it has slid fully shut
        }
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

package com.redplanet.habitat;

import com.redplanet.RedPlanetSounds;
import com.redplanet.Tuning;
import com.redplanet.network.DecompressionPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What a leaking room does to the people and water in it. Server-side; {@link AirSpaces} runs the leak
 * itself.
 *
 * <ul>
 *   <li>Everyone inside a leaking room is told where the nearest hole is and how hard the air is
 *       rushing, a few times a second. Their own client pulls them toward it, with wind, sound and
 *       fog: movement is the client's, so a pull worked out there stays smooth for each player.
 *   <li>The start of a leak bangs and roars at the hole, for everyone nearby to hear.
 *   <li>Standing water touching a room low on air boils off, a layer at a time.
 * </ul>
 *
 * <p>Decompression does no direct damage. The danger is losing the air, and being dragged outside.
 */
public final class Decompression {
    private Decompression() {}

    /** Ticks between pull updates to each player in a leaking room. */
    private static final int SYNC_INTERVAL = 2;
    /** Most water blocks boiled off around one room in one round. */
    private static final int BOIL_PER_ROUND = 48;

    /** Players last told they are being pulled, so each is told once when it stops. */
    private static final Set<UUID> PULLED = new HashSet<>();

    static void tick(ServerLevel level, AirData data, long time) {
        if (time % SYNC_INTERVAL == 0) {
            syncPull(level);
        }
        if (time % Tuning.BOIL_INTERVAL == 0) {
            for (AirSpace room : List.copyOf(data.spaces)) {
                if (room.boilDue && !room.dead) {
                    boil(level, room);
                }
            }
        }
    }

    /** The bang and roar of a breach, at the hole. Louder the more air there was to lose. */
    static void burst(ServerLevel level, BlockPos at, double pressure) {
        float volume = (float) (0.6 + 1.4 * Math.min(1.0, pressure));
        level.playSound(null, at, RedPlanetSounds.DECOMPRESSION.get(), SoundSource.BLOCKS, volume,
                0.9F + level.random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
                (int) (10 + 20 * Math.min(1.0, pressure)), 0.4, 0.4, 0.4, 0.15);
    }

    /**
     * A door or vent just opened between closed rooms at different pressures: the air rushes through
     * as they even out. A hiss and a gust of air at the opening, and anyone standing right beside it
     * is shoved a little toward the emptier side. The rooms' air itself is evened out by the caller.
     *
     * @param pressureOn the pressure of the cell on each side of the opening before it opened (0 for
     *                   an empty space nobody fed), or NaN for a side that holds no air at all
     * @param after      the pressure everything will settle at
     */
    static void equalise(ServerLevel level, BlockPos at, java.util.function.ToDoubleFunction<Direction> pressureOn,
            double after) {
        double high = 0.0;
        double low = Double.MAX_VALUE;
        double fx = 0.0;
        double fy = 0.0;
        double fz = 0.0;
        for (Direction side : Direction.values()) {
            double pressure = pressureOn.applyAsDouble(side);
            if (Double.isNaN(pressure)) {
                continue;
            }
            high = Math.max(high, pressure);
            low = Math.min(low, pressure);
            // Air flows out of the sides above the settled pressure and into those below it.
            double inflow = after - pressure;
            fx += side.getStepX() * inflow;
            fy += side.getStepY() * inflow;
            fz += side.getStepZ() * inflow;
        }
        double difference = high - low;
        if (low == Double.MAX_VALUE || difference < Tuning.EQUALISE_MIN_DIFFERENCE) {
            return;
        }
        Vec3 centre = at.getCenter();
        Vec3 flow = new Vec3(fx, fy * 0.3, fz);
        if (flow.lengthSqr() < 1.0E-6) {
            flow = Vec3.ZERO;
        } else {
            flow = flow.normalize();
        }
        float strength = (float) Math.min(1.0, difference);
        level.playSound(null, at, RedPlanetSounds.PRESSURE_EQUALISE.get(), SoundSource.BLOCKS,
                0.5F + strength, 0.9F + level.random.nextFloat() * 0.2F);
        for (int i = 0; i < 8 + (int) (24 * strength); i++) {
            double speed = 0.2 + level.random.nextDouble() * 0.4 * strength;
            // A count of 0 makes the offsets the particle's direction of travel.
            level.sendParticles(ParticleTypes.CLOUD,
                    centre.x - flow.x * 0.6 + (level.random.nextDouble() - 0.5) * 0.6,
                    centre.y + (level.random.nextDouble() - 0.5) * 0.8,
                    centre.z - flow.z * 0.6 + (level.random.nextDouble() - 0.5) * 0.6,
                    0, flow.x + (level.random.nextDouble() - 0.5) * 0.3, flow.y + 0.05,
                    flow.z + (level.random.nextDouble() - 0.5) * 0.3, speed);
        }
        if (flow == Vec3.ZERO) {
            return;
        }
        Vec3 push = flow.scale(Tuning.EQUALISE_PUSH * strength);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
                new net.minecraft.world.phys.AABB(at).inflate(1.5, 1.0, 1.5))) {
            if (player.isSpectator() || player.getAbilities().flying) {
                continue;
            }
            player.push(push.x, Math.max(0.1, push.y + 0.15) * strength, push.z);
            player.hurtMarked = true;
        }
    }

    /** Tells each player in a leaking room where the nearest hole is, and the rest that it stopped. */
    private static void syncPull(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            AirSpace room = player.isSpectator() ? null : SealedRoomCheck.playerRoom(player);
            if (room != null && room.leaking && !room.holes.isEmpty() && room.holeFaces > 0) {
                Vec3 eye = player.getEyePosition();
                long nearest = room.holes.getLong(0);
                double best = Double.MAX_VALUE;
                for (int i = 0; i < room.holes.size(); i++) {
                    long hole = room.holes.getLong(i);
                    double d = BlockPos.of(hole).getCenter().distanceToSqr(eye);
                    if (d < best) {
                        best = d;
                        nearest = hole;
                    }
                }
                Vec3 target = BlockPos.of(nearest).getCenter();
                // Full pressure through a one-block hole is 1; a bigger hole pulls harder. Air rushes
                // out at a speed that goes with the square root of the pressure, so the pull lasts
                // well into the leak.
                float strength = (float) (Math.sqrt(Math.min(1.0, room.pressure()))
                        * Math.min(1.5, 0.5 + 0.5 * Math.sqrt(room.holeFaces)));
                PacketDistributor.sendToPlayer(player, new DecompressionPayload(target.x, target.y, target.z, strength));
                PULLED.add(player.getUUID());
            } else if (PULLED.remove(player.getUUID())) {
                PacketDistributor.sendToPlayer(player, DecompressionPayload.NONE);
            }
        }
    }

    /** A block holding water in it, like a waterlogged slab or fence: boiled too, but the block stays. */
    public static boolean isWaterlogged(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED);
    }

    /**
     * Boils off the water touching a room that is low on air. Removing a layer opens its cells to the
     * room, so the next round finds the layer under it; a round that finds none ends it.
     */
    private static void boil(ServerLevel level, AirSpace room) {
        if (room.o2Pressure() >= Tuning.BREATHABLE_O2_PRESSURE) {
            room.boilDue = false;
            return;
        }
        // Below thin air, the plants touching the room die too (see PlantDeath).
        boolean plantsDie = room.o2Pressure() < Tuning.THIN_O2_PRESSURE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        java.util.ArrayList<BlockPos> water = new java.util.ArrayList<>();
        java.util.ArrayList<BlockPos> plants = new java.util.ArrayList<>();
        scan:
        for (long cell : room.cells) {
            for (Direction direction : Direction.values()) {
                cursor.set(cell).move(direction);
                if (room.cells.contains(cursor.asLong()) || !level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState state = level.getBlockState(cursor);
                if (state.is(Blocks.WATER) || isWaterlogged(state)) {
                    BlockPos found = cursor.immutable();
                    if (!water.contains(found)) {
                        water.add(found);
                        if (water.size() >= BOIL_PER_ROUND) {
                            break scan;
                        }
                    }
                } else if (plantsDie && com.redplanet.farming.PlantDeath.isPlant(state)) {
                    BlockPos found = cursor.immutable();
                    if (!plants.contains(found) && plants.size() < BOIL_PER_ROUND) {
                        plants.add(found);
                    }
                }
            }
        }
        for (BlockPos pos : plants) {
            BlockState state = level.getBlockState(pos);
            if (com.redplanet.farming.PlantDeath.isPlant(state)) {
                com.redplanet.farming.PlantDeath.kill(level, pos, state);
            }
        }
        if (!plants.isEmpty()) {
            com.redplanet.farming.PlantDeath.witherSound(level, plants.get(0));
            com.redplanet.advancement.Milestones.awardNear(level, plants.get(0), 32,
                    com.redplanet.advancement.Milestones.CROPS_LOST);
        }
        if (water.isEmpty()) {
            // Plants killed this round may have uncovered more behind them: look again next round.
            room.boilDue = !plants.isEmpty();
            return;
        }
        for (int i = 0; i < water.size(); i++) {
            BlockPos pos = water.get(i);
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, isWaterlogged(state)
                    ? state.setValue(BlockStateProperties.WATERLOGGED, false)
                    : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (i % 4 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                        4, 0.3, 0.2, 0.3, 0.02);
            }
        }
        BlockPos first = water.get(0);
        level.playSound(null, first, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F,
                2.2F + level.random.nextFloat() * 0.4F);
    }
}

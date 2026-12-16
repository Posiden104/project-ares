package com.redplanet.rocket;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.environment.StartingWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Where a rocket arriving from another world comes down.
 *
 * <ol>
 *   <li>The pad it last launched from in that world, if the pad is still finished and nothing stands on it:
 *       so a rocket flown out from home and back lands where it left.
 *   <li>On a moon, the world's last landing site, so a second trip comes down by the first rocket's
 *       footprints. The first landing on a moon picks a flat spot near the world's centre.
 *   <li>On Vermillion, a flat spot beside the crash site.
 * </ol>
 *
 * <p>A spot with a rocket already on it moves along to the next flat one. Landing beacons, which would let
 * a player choose, are left for later (ideas.md).
 */
public final class RocketLandings {
    private RocketLandings() {}

    /** How far from its start a flat-spot search looks, in blocks. */
    private static final int SEARCH_RADIUS = 64;
    private static final int SEARCH_STEP = 4;

    /** A landing: the block the rocket stands on top of, and the pad centre if it is one. */
    public record Target(BlockPos ground, @Nullable BlockPos pad) {}

    public static Target pick(ServerLevel level, @Nullable BlockPos lastPad, int tier) {
        if (lastPad != null) {
            level.getChunk(lastPad.getX() >> 4, lastPad.getZ() >> 4);
            LaunchPads.Found found = LaunchPads.isPad(level, lastPad) ? LaunchPads.find(level, lastPad, LaunchPads.sizeFor(tier))
                    : null;
            if (found != null && found.finished() && found.centre().equals(lastPad) && free(level, lastPad)) {
                return new Target(lastPad, lastPad);
            }
        }
        BlockPos start;
        if (RedPlanetDimensions.isMoon(level.dimension())) {
            Sites sites = Sites.get(level);
            start = sites.last != null ? sites.last : new BlockPos(0, 0, 0);
        } else if (RedPlanetDimensions.RED_PLANET.equals(level.dimension())) {
            // Beside the wreck, not on it.
            start = StartingWorld.home(level).offset(24, 0, 0);
        } else {
            start = level.getSharedSpawnPos();
        }
        return new Target(flatSpot(level, start.getX(), start.getZ()), null);
    }

    /** Remembers where a rocket set down on a moon, for the next arrival. */
    public static void landed(ServerLevel level, BlockPos ground) {
        if (RedPlanetDimensions.isMoon(level.dimension())) {
            Sites sites = Sites.get(level);
            sites.last = ground.immutable();
            sites.setDirty();
        }
    }

    /**
     * The first spot along a square spiral out from (x, z) where the ground under a rocket and the space to
     * step off it are level (a 5×5 within one block), with no rocket on it already. The ground block, not the
     * air above. Falls back to the start column if nothing in range is flat.
     */
    static BlockPos flatSpot(ServerLevel level, int x, int z) {
        BlockPos fallback = null;
        int rings = SEARCH_RADIUS / SEARCH_STEP;
        for (int ring = 0; ring <= rings; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int j = -ring; j <= ring; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) {
                        continue;
                    }
                    int cx = x + i * SEARCH_STEP;
                    int cz = z + j * SEARCH_STEP;
                    BlockPos ground = groundAt(level, cx, cz);
                    if (fallback == null) {
                        fallback = ground;
                    }
                    if (flat(level, ground) && free(level, ground)) {
                        return ground;
                    }
                }
            }
        }
        return fallback;
    }

    private static boolean flat(ServerLevel level, BlockPos ground) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ground.getX() + dx, ground.getZ() + dz) - 1;
                if (Math.abs(top - ground.getY()) > (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? 0 : 1)) {
                    return false;
                }
            }
        }
        return !level.getBlockState(ground).liquid() && !level.getBlockState(ground).isAir();
    }

    private static boolean free(ServerLevel level, BlockPos ground) {
        return level.getEntitiesOfClass(RocketEntity.class, new AABB(ground).inflate(3.0, 0.0, 3.0).expandTowards(0, 8, 0))
                .isEmpty();
    }

    private static BlockPos groundAt(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        return new BlockPos(x, Math.max(top, level.getMinBuildHeight()), z);
    }

    /** A moon's last landing site. */
    static final class Sites extends SavedData {
        private static final String NAME = "redplanet_rocket_landings";
        @Nullable BlockPos last;

        static Sites get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Sites::new, Sites::load), NAME);
        }

        private static Sites load(CompoundTag tag, HolderLookup.Provider registries) {
            Sites sites = new Sites();
            sites.last = NbtUtils.readBlockPos(tag, "Last").orElse(null);
            return sites;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (last != null) {
                tag.put("Last", NbtUtils.writeBlockPos(last));
            }
            return tag;
        }
    }
}

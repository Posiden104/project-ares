package com.redplanet.rocket;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.environment.StartingWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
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
 *   <li>In the Overworld, near the pilot's bed if they have one there, else the last landing site, else world
 *       spawn. Only on natural, dry, open ground, never a roof or a treetop, looking further out if the start
 *       is at sea or in a forest. With no land in reach it comes down on the water and floats.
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

    /** Over the Overworld, with no landing spot near the start: how far out land is looked for, and how coarsely. */
    private static final int LAND_RADIUS = 1280;
    private static final int LAND_STEP = 64;
    /** How many places that look like land may be generated and searched, so one landing can't stall the server. */
    private static final int LAND_TRIES = 10;

    /** A landing: the block the rocket stands on top of, and the pad centre if it is one. */
    public record Target(BlockPos ground, @Nullable BlockPos pad) {}

    public static Target pick(ServerLevel level, @Nullable BlockPos lastPad, int tier, @Nullable BlockPos bed) {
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
            Sites sites = Sites.get(level);
            start = bed != null ? bed : sites.last != null ? sites.last : level.getSharedSpawnPos();
            return new Target(openLand(level, start.getX(), start.getZ()), null);
        }
        return new Target(flatSpot(level, start.getX(), start.getZ()), null);
    }

    /** Remembers where a rocket set down on a moon or in the Overworld, for the next arrival. */
    public static void landed(ServerLevel level, BlockPos ground) {
        if (RedPlanetDimensions.isMoon(level.dimension()) || overworld(level)) {
            Sites sites = Sites.get(level);
            sites.last = ground.immutable();
            sites.setDirty();
        }
    }

    /**
     * The first spot along a square spiral out from (x, z) where the ground under a rocket and the space to
     * step off it are level (a 5×5 within one block), with no rocket on it already. The ground block, not the
     * air above. In the Overworld the ground must be natural too. Falls back to the start column if nothing in range is flat.
     */
    static BlockPos flatSpot(ServerLevel level, int x, int z) {
        BlockPos found = search(level, x, z, SEARCH_RADIUS);
        return found != null ? found : groundAt(level, x, z);
    }

    /**
     * A landing spot in the Overworld. The chunks round the start first; then outward, asking the terrain
     * generator for heights, which makes no chunks, until it names flat dry land worth looking at. A spot that
     * isn't level will do in the end, and after that the start itself, even on water.
     */
    static BlockPos openLand(ServerLevel level, int x, int z) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        // Out at sea, only a close look (an island somebody built, say): generating more water takes seconds.
        boolean sea = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random) < level.getSeaLevel() - 4;
        BlockPos found = search(level, x, z, sea ? 16 : SEARCH_RADIUS);
        if (found != null) {
            return found;
        }
        BlockPos rough = null;
        int tries = 0;
        for (int ring = 1; ring <= LAND_RADIUS / LAND_STEP && tries < LAND_TRIES; ring++) {
            for (int i = -ring; i <= ring && tries < LAND_TRIES; i++) {
                for (int j = -ring; j <= ring && tries < LAND_TRIES; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) {
                        continue;
                    }
                    int cx = x + i * LAND_STEP;
                    int cz = z + j * LAND_STEP;
                    int surface = generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                    int floor = generator.getBaseHeight(cx, cz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    int beside = generator.getBaseHeight(cx + 8, cz + 8, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    if (surface != floor || surface < level.getSeaLevel() || Math.abs(beside - floor) > 2) {
                        continue;
                    }
                    tries++;
                    found = search(level, cx, cz, 12);
                    if (found != null) {
                        return found;
                    }
                    BlockPos ground = groundAt(level, cx, cz);
                    if (rough == null && natural(level.getBlockState(ground)) && free(level, ground)) {
                        rough = ground;
                    }
                }
            }
        }
        return rough != null ? rough : groundAt(level, x, z);
    }

    private static @Nullable BlockPos search(ServerLevel level, int x, int z, int radius) {
        int rings = radius / SEARCH_STEP;
        for (int ring = 0; ring <= rings; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int j = -ring; j <= ring; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) {
                        continue;
                    }
                    int cx = x + i * SEARCH_STEP;
                    int cz = z + j * SEARCH_STEP;
                    BlockPos ground = groundAt(level, cx, cz);
                    if (flat(level, ground) && free(level, ground)) {
                        return ground;
                    }
                }
            }
        }
        return null;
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
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(ground);
        return !state.liquid() && !state.isAir() && (!overworld(level) || natural(state));
    }

    private static boolean overworld(ServerLevel level) {
        return net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension());
    }

    /** Ground rather than somebody's roof, a treetop or water. */
    private static boolean natural(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.SNOW) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE);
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

    /** The last landing site on a moon or in the Overworld. */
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

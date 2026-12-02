package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import com.redplanet.RedPlanet;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A hollow mound on the plains: a dome of rust stone 10 to 40 blocks long and wide, up to 10 high at
 * the middle and a little different in every column, with a skin of regolith over it and one opening
 * in a side, 1 to 3 wide and 2 to 6 high. Inside is a chamber to shelter in or seal up: its walls,
 * roof and floor are rust stone, which holds air, so only the opening needs closing. The regolith
 * skin outside leaks, but nothing of the chamber touches it.
 *
 * <p>Built around the middle of the chunk it is placed in, so the whole of it lies inside the area
 * world generation lets a feature write to. Placed only on fairly level, undisturbed ground and never
 * near the crash site. Placed by {@code placed_feature/mound_cave.json}.
 */
public class MoundCaveFeature extends Feature<NoneFeatureConfiguration> {
    private static final int MIN_HALF = 5;
    private static final int MAX_HALF = 20;
    private static final int MIN_PEAK = 4;
    private static final int MAX_PEAK = 10;
    /** The highest a column of the dome can be, doorway lintels included. */
    private static final int MAX_HEIGHT = 10;
    /** How far the ground may rise and fall across the footprint. */
    private static final int MAX_SLOPE = 5;
    private static final int FLOOR_DEPTH = 6;
    /** Nothing is placed this close to the world origin, where the ship comes down. */
    private static final int SPAWN_CLEARANCE = 90;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    private static final byte NOTHING = 0;
    private static final byte ROCK = 1;
    private static final byte HOLLOW = 2;
    private static final byte SKIN = 3;

    public MoundCaveFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        int centreX = (context.origin().getX() & ~15) + 8;
        int centreZ = (context.origin().getZ() & ~15) + 8;
        if (Math.abs(centreX) < SPAWN_CLEARANCE && Math.abs(centreZ) < SPAWN_CLEARANCE) {
            return false;
        }
        int halfX = MIN_HALF + rng.nextInt(MAX_HALF - MIN_HALF + 1);
        int halfZ = MIN_HALF + rng.nextInt(MAX_HALF - MIN_HALF + 1);
        int sizeX = 2 * halfX + 1;
        int sizeZ = 2 * halfZ + 1;

        // The ground under the footprint: level enough, and nothing of anyone's standing on it.
        int[][] ground = new int[sizeX][sizeZ];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        long sum = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                int x = centreX - halfX + i;
                int z = centreZ - halfZ + k;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                if (!Meteor.isNatural(level.getBlockState(cursor.set(x, top, z)))
                        || !level.getBlockState(cursor.set(x, top + 1, z)).isAir()) {
                    return false;
                }
                ground[i][k] = top;
                lowest = Math.min(lowest, top);
                highest = Math.max(highest, top);
                sum += top;
            }
        }
        if (highest - lowest > MAX_SLOPE) {
            return false;
        }
        int floor = (int) Math.round((double) sum / (sizeX * sizeZ)) + 1;

        // Column heights: a dome with a little noise, and a doorway cut through one side.
        int peak = MIN_PEAK + rng.nextInt(MAX_PEAK - MIN_PEAK + 1);
        int[][] height = new int[sizeX][sizeZ];
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                double dx = (i - halfX) / (halfX + 0.5);
                double dz = (k - halfZ) / (halfZ + 0.5);
                double f = 1.0 - dx * dx - dz * dz;
                if (f > 0) {
                    // Mostly smooth, with the odd column a block off, so no two stretches look alike.
                    int jitter = rng.nextInt(4) == 0 ? (rng.nextBoolean() ? 1 : -1) : 0;
                    int h = (int) Math.round(peak * Math.sqrt(f)) + jitter;
                    height[i][k] = Math.max(1, Math.min(MAX_HEIGHT, h));
                }
            }
        }
        Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(rng);
        int doorWidth = 1 + rng.nextInt(3);
        int doorHeight = 2 + rng.nextInt(5);
        int[][] carved = new int[sizeX][sizeZ];
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                if (height[i][k] >= 5) {
                    carved[i][k] = height[i][k] - 2;
                }
            }
        }
        // A chamber never reaches higher than the walls around it, or it would have a hole in its side.
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ni = i + d.getStepX();
                    int nk = k + d.getStepZ();
                    int neighbour = ni < 0 || nk < 0 || ni >= sizeX || nk >= sizeZ ? 0 : height[ni][nk];
                    carved[i][k] = Math.min(carved[i][k], neighbour);
                }
            }
        }
        cutDoorway(height, carved, halfX, halfZ, side, doorWidth, doorHeight);
        // The doorway's inner end can stand taller than the dome beside it: build that up, so the
        // chamber has a wall on every side but the doorway.
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                if (carved[i][k] == 0) {
                    continue;
                }
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ni = i + d.getStepX();
                    int nk = k + d.getStepZ();
                    if (ni >= 0 && nk >= 0 && ni < sizeX && nk < sizeZ) {
                        height[ni][nk] = Math.max(height[ni][nk], carved[i][k]);
                    }
                }
            }
        }

        // Cells, indexed by x, z and the height above the floor.
        int cellsY = MAX_HEIGHT + FLOOR_DEPTH;
        byte[][][] cells = new byte[sizeX][sizeZ][cellsY];
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                // Fill the gap where the ground sits below the floor.
                for (int y = ground[i][k] + 1; y < floor; y++) {
                    cells[i][k][y - floor + FLOOR_DEPTH] = ROCK;
                }
                for (int rel = 0; rel < height[i][k]; rel++) {
                    cells[i][k][rel + FLOOR_DEPTH] = rel < carved[i][k] ? HOLLOW : ROCK;
                }
                // The chamber floor is rust stone, not the regolith the plains are made of, which leaks.
                if (carved[i][k] > 0) {
                    cells[i][k][FLOOR_DEPTH - 1] = ROCK;
                }
            }
        }
        // The regolith skin: the top of every column, and every face the air can reach from outside.
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                for (int rel = 0; rel < height[i][k]; rel++) {
                    if (cells[i][k][rel + FLOOR_DEPTH] != ROCK) {
                        continue;
                    }
                    boolean exposed = rel == height[i][k] - 1;
                    boolean nextToChamber = false;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        int ni = i + d.getStepX();
                        int nk = k + d.getStepZ();
                        int neighbour = ni < 0 || nk < 0 || ni >= sizeX || nk >= sizeZ ? 0 : height[ni][nk];
                        exposed |= neighbour <= rel;
                        nextToChamber |= neighbour > rel && cells[ni][nk][rel + FLOOR_DEPTH] == HOLLOW;
                    }
                    // Wall that touches the chamber stays bare rust stone: the skin leaks.
                    nextToChamber |= cells[i][k][rel + FLOOR_DEPTH - 1] == HOLLOW;
                    if (exposed && !nextToChamber) {
                        cells[i][k][rel + FLOOR_DEPTH] = SKIN;
                    }
                }
            }
        }

        RedPlanet.LOGGER.debug("Mound cave at {}, {}: {}x{}, peak {}, doorway {} wide {} high on the {} side",
                centreX, centreZ, sizeX, sizeZ, peak, doorWidth, doorHeight, side);
        BlockState rock = RedPlanetBlocks.RUST_STONE.get().defaultBlockState();
        BlockState skin = RedPlanetBlocks.REGOLITH.get().defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                for (int y = 0; y < cellsY; y++) {
                    byte cell = cells[i][k][y];
                    if (cell == NOTHING) {
                        continue;
                    }
                    cursor.set(centreX - halfX + i, floor + y - FLOOR_DEPTH, centreZ - halfZ + k);
                    BlockState existing = level.getBlockState(cursor);
                    if (!existing.isAir() && !Meteor.isNatural(existing)) {
                        continue;
                    }
                    level.setBlock(cursor, cell == HOLLOW ? air : cell == SKIN ? skin : rock, FLAGS);
                }
            }
        }
        return true;
    }

    /**
     * Opens the mound on one side: along a line from the middle to the edge, a strip of columns is
     * hollowed out to the doorway's height, and that strip and the columns beside it are raised so
     * the doorway has walls and a lintel (thicker than the doorway is high by two).
     */
    private static void cutDoorway(int[][] height, int[][] carved, int halfX, int halfZ, Direction side, int width,
            int doorHeight) {
        int reach = side.getAxis() == Direction.Axis.X ? halfX : halfZ;
        int lintel = Math.min(MAX_HEIGHT, doorHeight + 2);
        for (int along = 0; along <= reach; along++) {
            for (int across = -(width / 2) - 1; across <= (width - 1) / 2 + 1; across++) {
                int i = halfX + side.getStepX() * along + (side.getAxis() == Direction.Axis.X ? 0 : across);
                int k = halfZ + side.getStepZ() * along + (side.getAxis() == Direction.Axis.X ? across : 0);
                if (i < 0 || k < 0 || i >= height.length || k >= height[0].length || height[i][k] == 0) {
                    continue;
                }
                boolean doorway = across >= -(width / 2) && across <= (width - 1) / 2;
                height[i][k] = Math.max(height[i][k], doorway ? lintel : doorHeight + 1);
                if (doorway) {
                    carved[i][k] = Math.max(carved[i][k], doorHeight);
                }
            }
        }
    }
}

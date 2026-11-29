package com.redplanet.worldgen;

import com.redplanet.RedPlanet;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.block.SupplyLockerBlock;
import com.redplanet.block.SupplyLockerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;

/**
 * The wreck you wake up in.
 *
 * <p>Built in code rather than loaded from a structure file: the layout is readable and tunable here,
 * there is no binary asset to keep in step, and the wreck can fit itself to the terrain it lands on.
 *
 * <p>What the opening is meant to teach, in order:
 * <ol>
 *   <li>You wake in the cabin. It is breached — a torn-out patch aft and one cracked viewport pane —
 *       so it is open to the outside and your air is draining.
 *   <li>Your supply locker has hull plating and a pickaxe. Replace the torn plates and the cracked
 *       pane, and the cabin seals: the drain slows to a leak.
 *   <li>The locker also has an oxygen generator and an RTG. Put the generator in a wall with the RTG
 *       behind it, and the cabin pressurises: you breathe again.
 * </ol>
 *
 * <p>Layout, relative to the origin (floor level, centre of the hull), long axis along X:
 * shell {@code x -6..6, y 0..5, z -3..3}; cabin {@code x -5..5, y 1..4, z -2..2}, about 220 blocks of
 * air. Fore is +X, aft is -X. The door is in the +Z wall.
 */
public final class CrashSite {
    private CrashSite() {}

    private static final ResourceKey<LootTable> LOCKER_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, RedPlanet.id("chests/crash_locker"));

    /**
     * Where each crew member's locker goes, in the order they arrive: a row along the +Z wall, then a
     * second row stacked on top. Eight lockers is a crew; a ninth arrival gets none (logged).
     */
    private static final List<BlockPos> LOCKER_SLOTS = List.of(
            new BlockPos(-1, 1, 2), new BlockPos(0, 1, 2), new BlockPos(1, 1, 2), new BlockPos(2, 1, 2),
            new BlockPos(-1, 2, 2), new BlockPos(0, 2, 2), new BlockPos(1, 2, 2), new BlockPos(2, 2, 2));

    /** Where a player wakes up and respawns: the cabin floor, clear of the bunks and lockers. */
    private static final BlockPos LANDING = new BlockPos(-1, 1, 0);

    /** Placement flag: tell clients, but do not ripple block updates through the half-built hull. */
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    /** The spot inside the wreck where players land and respawn. */
    public static BlockPos landing(CrashSiteData data) {
        return data.origin().offset(LANDING);
    }

    /**
     * Builds the wreck on the surface at the given column and records it.
     *
     * <p>Generates the chunks it touches synchronously, which is a one-off hitch on the first arrival
     * in a world.
     */
    public static BlockPos build(ServerLevel level, int x, int z, CrashSiteData data) {
        BlockPos origin = new BlockPos(x, topSolid(level, x, z), z);
        // Seeded from the world, so the same world always gets the same wreck.
        RandomSource rng = RandomSource.create(level.getSeed() ^ origin.asLong() ^ 0x5EEDL);

        dressGround(level, origin, rng);
        foundation(level, origin);

        // Make sure each breach actually opens onto the sky. On a slope the hull could otherwise be
        // half buried, and a breach facing into a hillside would leak into rock and seal itself.
        clearToSky(level, origin, -7, -1);
        clearToSky(level, origin, -7, 0);
        clearToSky(level, origin, -8, -1);
        clearToSky(level, origin, -8, 0);
        clearToSky(level, origin, 7, 0);
        clearToSky(level, origin, 8, 0);

        hull(level, origin, rng);
        breaches(level, origin);
        door(level, origin);
        cabin(level, origin);

        data.markBuilt(origin);

        // Save now rather than waiting for the five-minute autosave. A player's own data is written
        // the moment they log out, but the world is not: if the server dies before the next autosave,
        // the player is remembered as having arrived while the wreck and this record never reached
        // disk. Seen in a real session (MODLOG gotcha 22). A single level save is cheap next to that.
        level.save(null, false, false);

        RedPlanet.LOGGER.info("Crash site built at {}", origin);
        return origin;
    }

    /** Gives an arriving player their own locker of kit. Returns false if every slot is taken. */
    public static boolean placeLocker(ServerLevel level, CrashSiteData data) {
        int index = data.lockersPlaced();
        if (index >= LOCKER_SLOTS.size()) {
            RedPlanet.LOGGER.warn("Crash site has no free locker slot for another crew member.");
            return false;
        }
        BlockPos pos = data.origin().offset(LOCKER_SLOTS.get(index));
        level.setBlock(pos, RedPlanetBlocks.SUPPLY_LOCKER.get().defaultBlockState()
                .setValue(SupplyLockerBlock.FACING, Direction.NORTH), FLAGS);
        if (level.getBlockEntity(pos) instanceof SupplyLockerBlockEntity locker) {
            // Rolled when first opened, so the kit is the opener's, fresh.
            locker.setLootTable(LOCKER_LOOT, level.getRandom().nextLong());
        }
        data.lockerPlaced();
        return true;
    }

    // --- Pieces ---

    /** Scorch the ground into a crater around the hull, and leave a skid trail aft with debris. */
    private static void dressGround(ServerLevel level, BlockPos origin, RandomSource rng) {
        BlockState scorched = RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState();
        BlockState slag = RedPlanetBlocks.IMPACT_SLAG.get().defaultBlockState();

        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double r = (dx * dx) / 144.0 + (dz * dz) / 81.0;
                if (r > 1.0 || rng.nextFloat() > 0.8F - r * 0.4F) {
                    continue;
                }
                replaceTop(level, origin.getX() + dx, origin.getZ() + dz, rng.nextFloat() < 0.06F ? slag : scorched);
            }
        }

        // The skid: where it hit first and ploughed in, running out aft.
        for (int dx = -26; dx <= -7; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                replaceTop(level, x, z, rng.nextFloat() < 0.07F ? slag : scorched);
                // Debris starts well clear of the hull, so none of it lands on the aft breach.
                if (dx <= -10 && rng.nextFloat() < 0.06F) {
                    BlockState debris = rng.nextBoolean()
                            ? RedPlanetBlocks.TORN_HULL_PLATING.get().defaultBlockState()
                            : RedPlanetBlocks.HULL_FRAME.get().defaultBlockState();
                    level.setBlock(new BlockPos(x, topSolid(level, x, z) + 1, z), debris, FLAGS);
                }
            }
        }
    }

    /** Fill under the hull's footprint, so on uneven ground it rests on something rather than floating. */
    private static void foundation(ServerLevel level, BlockPos origin) {
        BlockState fill = RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -1; dy >= -8; dy--) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (!level.getBlockState(pos).canBeReplaced()) {
                        break;
                    }
                    level.setBlock(pos, fill, FLAGS);
                }
            }
        }
    }

    /** Shell and cabin: every boundary cell is plating, everything inside is air. */
    private static void hull(ServerLevel level, BlockPos origin, RandomSource rng) {
        BlockState plating = RedPlanetBlocks.HULL_PLATING.get().defaultBlockState();
        BlockState scorched = RedPlanetBlocks.SCORCHED_HULL_PLATING.get().defaultBlockState();
        BlockState bulkhead = RedPlanetBlocks.REINFORCED_BULKHEAD.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = 0; dy <= 5; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    boolean shell = Math.abs(dx) == 6 || dy == 0 || dy == 5 || Math.abs(dz) == 3;
                    BlockState state;
                    if (!shell) {
                        state = air;
                    } else if (dx == 0) {
                        // A structural ring amidships.
                        state = bulkhead;
                    } else if (dy == 0) {
                        state = plating;
                    } else {
                        // Burned worst aft, where it hit; patches of scorch everywhere else.
                        float burn = dx < -2 ? 0.7F : 0.25F;
                        state = rng.nextFloat() < burn ? scorched : plating;
                    }
                    level.setBlock(origin.offset(dx, dy, dz), state, FLAGS);
                }
            }
        }
    }

    /** The two holes the player has to find and patch. */
    private static void breaches(ServerLevel level, BlockPos origin) {
        BlockState torn = RedPlanetBlocks.TORN_HULL_PLATING.get().defaultBlockState();
        for (int dy = 1; dy <= 2; dy++) {
            for (int dz = -1; dz <= 0; dz++) {
                level.setBlock(origin.offset(-6, dy, dz), torn, FLAGS);
            }
        }

        // The forward viewport: intact glass around one cracked pane.
        BlockState glass = Blocks.GLASS.defaultBlockState();
        for (int dy = 2; dy <= 3; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(origin.offset(6, dy, dz), glass, FLAGS);
            }
        }
        level.setBlock(origin.offset(6, 2, 0), RedPlanetBlocks.CRACKED_VIEWPORT.get().defaultBlockState(), FLAGS);
    }

    /** An iron door in the +Z wall with a button either side: in and out without breaking the seal. */
    private static void door(ServerLevel level, BlockPos origin) {
        // Clear a step outside so the door opens onto something walkable.
        for (int dx = 2; dx <= 4; dx++) {
            for (int dz = 4; dz <= 5; dz++) {
                for (int dy = 1; dy <= 3; dy++) {
                    level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
        }

        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        // Upper half first: placing the lower half makes the upper re-check its partner, and it must
        // find the matching half already there or it removes itself.
        level.setBlock(origin.offset(3, 2, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), FLAGS);
        level.setBlock(origin.offset(3, 1, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), FLAGS);

        // Both buttons hang off the same wall block beside the door, which powers the door when pressed.
        BlockState button = Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL);
        level.setBlock(origin.offset(4, 2, 2), button.setValue(ButtonBlock.FACING, Direction.NORTH), FLAGS);
        level.setBlock(origin.offset(4, 2, 4), button.setValue(ButtonBlock.FACING, Direction.SOUTH), FLAGS);
    }

    /** Crew quarters: two cryo bunks aft, heads toward the stern. */
    private static void cabin(ServerLevel level, BlockPos origin) {
        BlockState bunk = RedPlanetBlocks.CRYO_BUNK.get().defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
        for (int dz : new int[] {-2, 2}) {
            level.setBlock(origin.offset(-4, 1, dz), bunk.setValue(BedBlock.PART, BedPart.HEAD), FLAGS);
            level.setBlock(origin.offset(-3, 1, dz), bunk.setValue(BedBlock.PART, BedPart.FOOT), FLAGS);
        }
    }

    // --- Terrain helpers ---

    /** The y of the topmost solid block in a column, generating the chunk if needed. */
    private static int topSolid(ServerLevel level, int x, int z) {
        return level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))
                .getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
    }

    /** Swap the top block of a column for another, if it is natural ground. */
    private static void replaceTop(ServerLevel level, int x, int z, BlockState state) {
        BlockPos top = new BlockPos(x, topSolid(level, x, z), z);
        BlockState current = level.getBlockState(top);
        if (current.is(RedPlanetBlocks.REGOLITH.get()) || current.is(RedPlanetBlocks.RUST_STONE.get())) {
            level.setBlock(top, state, FLAGS);
        }
    }

    /** Empty a column from just above floor level all the way up, so it opens onto the sky. */
    private static void clearToSky(ServerLevel level, BlockPos origin, int dx, int dz) {
        int x = origin.getX() + dx;
        int z = origin.getZ() + dz;
        int top = topSolid(level, x, z);
        for (int y = origin.getY() + 1; y <= top; y++) {
            level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }
}

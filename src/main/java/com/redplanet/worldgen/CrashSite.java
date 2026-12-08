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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import com.redplanet.machine.OxygenGeneratorBlock;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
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
 *   <li>You wake in the cabin. It is breached — the stern is torn open and a viewport pane cracked —
 *       so it is open to the outside and your air is draining.
 *   <li>Your supply locker has hull plating and a pickaxe. Replace the torn plates and the cracked
 *       pane, and the cabin seals: the drain slows to a leak.
 *   <li>The ship's oxygen generator is in the wall of the utility room, but the RTG that powers it
 *       was knocked dead. The locker has a wrench: fix the RTG, patch the stern, and the generator
 *       starts; through the vent over the utility room's door the whole cabin pressurises.
 * </ol>
 *
 * <p>Layout, relative to the origin (floor level, centre of the hull), long axis along X:
 * shell {@code x -10..6, y 0..5, z -3..3}. The cabin is {@code x -5..5, y 1..4, z -2..2}, about 220 blocks of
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

    /** The hull's fore and aft ends (shell walls). The utility room fills the stern, aft of {@link #AFT_BULKHEAD}. */
    private static final int BOW = 6;
    private static final int STERN = -10;
    /** The wall between the cabin and the utility room. */
    private static final int AFT_BULKHEAD = -6;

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
        clearToSky(level, origin, STERN - 1, -1);
        clearToSky(level, origin, STERN - 1, 0);
        clearToSky(level, origin, STERN - 2, -1);
        clearToSky(level, origin, STERN - 2, 0);
        clearToSky(level, origin, 7, 0);
        clearToSky(level, origin, 8, 0);

        hull(level, origin, rng);
        exterior(level, origin, rng);
        breaches(level, origin);
        door(level, origin);
        cabin(level, origin);
        utilityRoom(level, origin);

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

    /** Scorch the ground into a crater around the hull, and leave a skid trench aft with debris. */
    private static void dressGround(ServerLevel level, BlockPos origin, RandomSource rng) {
        BlockState scorched = RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState();
        BlockState slag = RedPlanetBlocks.IMPACT_SLAG.get().defaultBlockState();

        // A crater around the hull, centred on its middle (the hull runs further aft than fore).
        for (int dx = -16; dx <= 12; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double r = ((dx + 2) * (dx + 2)) / 196.0 + (dz * dz) / 81.0;
                if (r > 1.0 || rng.nextFloat() > 0.8F - r * 0.4F) {
                    continue;
                }
                // The heat of the impact fused some of the dust into glass.
                float roll = rng.nextFloat();
                replaceTop(level, origin.getX() + dx, origin.getZ() + dz,
                        roll < 0.10F ? slag : roll < 0.15F ? Blocks.GLASS.defaultBlockState() : scorched);
            }
        }

        skidTrench(level, origin, rng, scorched, slag);
    }

    /** Where the skid trench starts, aft of the hull: the first touchdown. */
    private static final int SKID_START = STERN - 26;
    /** Where it ends: just aft of the hull, behind the engines. */
    private static final int SKID_END = STERN - 1;

    /**
     * The trench the ship ploughed as it came in: gouged out of the regolith and the rock under it,
     * narrow where it first touched down and widening toward the hull, deepest along the middle, with
     * the spoil heaped in ridges either side and slag still glowing in it. It shallows out over the
     * last few blocks to meet the hull's belly, so the ship sits at the end of its own furrow.
     */
    private static void skidTrench(ServerLevel level, BlockPos origin, RandomSource rng, BlockState scorched, BlockState slag) {
        int length = SKID_END - SKID_START;
        for (int dx = SKID_START; dx <= SKID_END; dx++) {
            double t = (double) (dx - SKID_START) / length; // 0 at touchdown, 1 at the hull
            double halfWidth = 1.2 + 2.3 * t;
            // Deepest two thirds of the way along, where it was ploughing hardest.
            double centreDepth = 1.0 + 2.2 * Math.sin(Math.PI * Math.min(1.0, t * 1.15));
            // Over the last five blocks the floor eases up to the hull's underside.
            double toBelly = Math.max(0.0, (dx - (SKID_END - 5)) / 5.0);

            for (int dz = -6; dz <= 6; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int surface = topSolid(level, x, z);
                double across = Math.abs(dz) + (rng.nextDouble() - 0.5) * 0.6;

                if (across <= halfWidth) {
                    double edge = across / (halfWidth + 0.5);
                    double depth = Math.max(1.0, centreDepth * (1.0 - edge * edge));
                    int floor = (int) Math.round(Mth.lerp(toBelly, surface - depth, origin.getY() - 1));
                    floor = Math.max(floor, surface - 4);
                    if (floor > surface) {
                        continue;
                    }
                    for (int y = floor + 1; y <= surface; y++) {
                        level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                    float roll = rng.nextFloat();
                    level.setBlock(new BlockPos(x, floor, z),
                            roll < 0.16F ? slag : roll < 0.20F ? Blocks.GLASS.defaultBlockState() : scorched, FLAGS);
                    // Wreckage strewn along the floor, well clear of the hull and the aft breach.
                    if (dx <= SKID_END - 5 && rng.nextFloat() < 0.05F) {
                        BlockState debris = rng.nextBoolean()
                                ? RedPlanetBlocks.TORN_HULL_PLATING.get().defaultBlockState()
                                : RedPlanetBlocks.HULL_FRAME.get().defaultBlockState();
                        level.setBlock(new BlockPos(x, floor + 1, z), debris, FLAGS);
                    }
                } else if (across <= halfWidth + 2.0 && dx <= SKID_END - 2) {
                    // The spoil, shoved aside: a ridge one or two high, tallest where the trench is deepest.
                    double ridge = 1.0 - (across - halfWidth) / 2.0;
                    int height = rng.nextDouble() < ridge * (0.5 + 0.5 * centreDepth / 3.2) ? (ridge > 0.6 && centreDepth > 2.4 ? 2 : 1) : 0;
                    for (int h = 1; h <= height; h++) {
                        level.setBlock(new BlockPos(x, surface + h, z), rng.nextFloat() < 0.06F ? slag : scorched, FLAGS);
                    }
                    if (height == 0) {
                        replaceTop(level, x, z, scorched);
                    }
                }
            }
        }
    }

    /** Fill under the hull's footprint, so on uneven ground it rests on something rather than floating. */
    private static void foundation(ServerLevel level, BlockPos origin) {
        BlockState fill = RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState();
        for (int dx = STERN; dx <= BOW; dx++) {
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

        for (int dx = STERN; dx <= BOW; dx++) {
            for (int dy = 0; dy <= 5; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    boolean shell = dx == STERN || dx == BOW || dy == 0 || dy == 5 || Math.abs(dz) == 3;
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

    /**
     * What makes the box read as a ship: a chamfered hull, a nose under the windscreen, engines, wings,
     * a tail fin, portholes and a bent antenna.
     *
     * <p>None of it can change the opening. Everything here is outside the shell or in a shell cell that
     * does not touch the cabin's air: the flood fill moves through faces only, so the hull's edge and
     * corner cells — chamfered here — never border the cabin. The columns outside both breaches are
     * left clear, so each breach still opens onto the sky.
     */
    private static void exterior(ServerLevel level, BlockPos origin, RandomSource rng) {
        List<BlockPos> placed = new java.util.ArrayList<>();

        // Chamfer the four long edges and the four short ones with stairs, so the cross-section is an
        // octagon rather than a box. The eight corners go entirely.
        for (int dx = STERN; dx <= BOW; dx++) {
            boolean aft = dx < -2;
            for (int side : new int[] {-3, 3}) {
                Direction inward = side < 0 ? Direction.SOUTH : Direction.NORTH;
                if (dx == STERN || dx == BOW) {
                    set(level, origin.offset(dx, 5, side), Blocks.AIR.defaultBlockState(), placed);
                    set(level, origin.offset(dx, 0, side), Blocks.AIR.defaultBlockState(), placed);
                    continue;
                }
                set(level, origin.offset(dx, 5, side), stair(rng, aft, inward, Half.BOTTOM), placed);
                set(level, origin.offset(dx, 0, side), stair(rng, aft, inward, Half.TOP), placed);
            }
        }
        for (int dz = -2; dz <= 2; dz++) {
            set(level, origin.offset(6, 5, dz), stair(rng, false, Direction.WEST, Half.BOTTOM), placed);
            set(level, origin.offset(STERN, 5, dz), stair(rng, true, Direction.EAST, Half.BOTTOM), placed);
        }

        // Nose: a chin sloping forward under the windscreen, cheeks either side of it. Nothing above
        // y=1 in front of the viewport, which is the fore breach and has to see the sky.
        BlockState plating = RedPlanetBlocks.HULL_PLATING.get().defaultBlockState();
        for (int dz = -2; dz <= 2; dz++) {
            set(level, origin.offset(7, 0, dz), plating, placed);
            set(level, origin.offset(7, 1, dz), stairPlain(Direction.WEST, Half.BOTTOM), placed);
        }
        for (int dz = -1; dz <= 1; dz++) {
            set(level, origin.offset(8, 0, dz), stairPlain(Direction.WEST, Half.BOTTOM), placed);
        }
        for (int side : new int[] {-2, 2}) {
            for (int dy = 2; dy <= 3; dy++) {
                set(level, origin.offset(7, dy, side), RedPlanetBlocks.HULL_PLATING_WALL.get().defaultBlockState(), placed);
            }
        }

        // Engines: two nacelles aft, either side of the aft breach (which needs z -1..0 left open),
        // each ending in a still-glowing nozzle.
        BlockState scorched = RedPlanetBlocks.SCORCHED_HULL_PLATING.get().defaultBlockState();
        BlockState bulkhead = RedPlanetBlocks.REINFORCED_BULKHEAD.get().defaultBlockState();
        BlockState slag = RedPlanetBlocks.IMPACT_SLAG.get().defaultBlockState();
        for (int[] span : new int[][] {{-3, -2}, {2, 3}}) {
            for (int dz = span[0]; dz <= span[1]; dz++) {
                for (int dy = 1; dy <= 3; dy++) {
                    set(level, origin.offset(STERN - 1, dy, dz), scorched, placed);
                    set(level, origin.offset(STERN - 2, dy, dz), dy == 2 ? bulkhead : scorched, placed);
                    set(level, origin.offset(STERN - 3, dy, dz), dy == 2 ? slag : bulkhead, placed);
                }
                fill(level, origin.offset(STERN - 1, 0, dz), 6);
                fill(level, origin.offset(STERN - 2, 0, dz), 6);
                fill(level, origin.offset(STERN - 3, 0, dz), 6);
                set(level, origin.offset(STERN - 1, 0, dz), scorched, placed);
                set(level, origin.offset(STERN - 2, 0, dz), scorched, placed);
                set(level, origin.offset(STERN - 3, 0, dz), bulkhead, placed);
            }
        }

        // Wings: low, swept slabs. The port wing is whole; the starboard one was torn off short in the
        // crash, with a buckled plate lying where the rest of it was.
        BlockState slab = RedPlanetBlocks.HULL_PLATING_SLAB.get().defaultBlockState();
        BlockState scorchedSlab = RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB.get().defaultBlockState();
        int[][] wing = {{4, -3, 2}, {5, -3, 0}, {6, -2, -1}};
        for (int[] row : wing) {
            for (int dx = row[1]; dx <= row[2]; dx++) {
                set(level, origin.offset(dx, 1, -row[0]), rng.nextFloat() < 0.3F ? scorchedSlab : slab, placed);
                if (row[0] == 4) {
                    set(level, origin.offset(dx, 1, row[0]), scorchedSlab, placed);
                }
            }
        }
        set(level, origin.offset(-1, 1, 5), RedPlanetBlocks.TORN_HULL_PLATING.get().defaultBlockState(), placed);

        // Tail fin: a raked wall on the roof aft.
        BlockState fin = RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL.get().defaultBlockState();
        int[][] finRows = {{6, STERN, STERN + 4}, {7, STERN, STERN + 2}, {8, STERN, STERN + 1}};
        for (int[] row : finRows) {
            for (int dx = row[1]; dx <= row[2]; dx++) {
                set(level, origin.offset(dx, row[0], 0), fin, placed);
            }
        }

        // Portholes along both sides, high up: light in the cabin, and a view out.
        for (int dx : new int[] {-3, 1}) {
            set(level, origin.offset(dx, 3, -3), Blocks.GLASS.defaultBlockState(), placed);
            set(level, origin.offset(dx, 3, 3), Blocks.GLASS.defaultBlockState(), placed);
        }
        // One for the utility room, starboard: its port wall has the generator in it.
        set(level, origin.offset(-8, 3, 3), Blocks.GLASS.defaultBlockState(), placed);

        // A bent antenna mast amidships, of hull frames, standing on the ship's signal beacon: it marks
        // the wreck on the HUD of anyone within range. The mast goes up first so the beacon finds it
        // when it is placed.
        BlockState frame = RedPlanetBlocks.HULL_FRAME.get().defaultBlockState();
        for (int dy = 7; dy <= 9; dy++) {
            set(level, origin.offset(2, dy, -1), frame, placed);
        }
        set(level, origin.offset(2, 9, -2), frame, placed);
        set(level, origin.offset(2, 6, -1), RedPlanetBlocks.SIGNAL_BEACON.get().defaultBlockState(), placed);

        // Settle stairs, walls and frames into the shapes their neighbours call for. Placed in one
        // pass, each only updated the blocks already there, never itself.
        for (BlockPos pos : placed) {
            BlockState state = level.getBlockState(pos);
            BlockState settled = Block.updateFromNeighbourShapes(state, level, pos);
            if (settled != state) {
                level.setBlock(pos, settled, FLAGS);
            }
        }
    }

    private static BlockState stair(RandomSource rng, boolean aft, Direction facing, Half half) {
        boolean burnt = rng.nextFloat() < (aft ? 0.7F : 0.25F);
        StairBlock block = burnt ? RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS.get() : RedPlanetBlocks.HULL_PLATING_STAIRS.get();
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    private static BlockState stairPlain(Direction facing, Half half) {
        return RedPlanetBlocks.HULL_PLATING_STAIRS.get().defaultBlockState()
                .setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state, List<BlockPos> placed) {
        level.setBlock(pos, state, FLAGS);
        placed.add(pos);
    }

    /** Fills empty space under a block with scorched regolith, so it rests on the ground rather than floating. */
    private static void fill(ServerLevel level, BlockPos top, int depth) {
        BlockState fill = RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState();
        for (int dy = -1; dy >= -depth; dy--) {
            BlockPos pos = top.offset(0, dy, 0);
            if (!level.getBlockState(pos).canBeReplaced()) {
                break;
            }
            level.setBlock(pos, fill, FLAGS);
        }
    }

    /** The two holes the player has to find and patch. */
    private static void breaches(ServerLevel level, BlockPos origin) {
        BlockState torn = RedPlanetBlocks.TORN_HULL_PLATING.get().defaultBlockState();
        for (int dy = 1; dy <= 2; dy++) {
            for (int dz = -1; dz <= 0; dz++) {
                level.setBlock(origin.offset(STERN, dy, dz), torn, FLAGS);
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

    /** A ship door in the +Z wall: in and out without breaking the seal. */
    private static void door(ServerLevel level, BlockPos origin) {
        // Clear a step outside so the door opens onto something walkable.
        for (int dx = 2; dx <= 4; dx++) {
            for (int dz = 4; dz <= 5; dz++) {
                for (int dy = 1; dy <= 3; dy++) {
                    level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
        }

        BlockState door = RedPlanetBlocks.SHIP_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        // Upper half first: placing the lower half makes the upper re-check its partner, and it must
        // find the matching half already there or it removes itself.
        level.setBlock(origin.offset(3, 2, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), FLAGS);
        level.setBlock(origin.offset(3, 1, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), FLAGS);
    }

    /**
     * The utility room: the stern section of the hull, {@code x -9..-7}, behind a bulkhead from the
     * cabin. It has its own ship door, an air vent above the door, and the
     * stern breach — the stern took the impact, and tore open here.
     *
     * <p>The ship's oxygen generator is set into the port wall, with the ship's RTG beneath it — knocked
     * dead in the crash. A wrench brings the RTG back; once the breach is patched, the generator
     * pressurises the room, and through the open vent the cabin too, door shut or not. A lever above the
     * generator switches it off, to bank the RTG's power for the fabricator's first craft. A CO2 scrubber
     * with a filter faces the generator from the starboard wall.
     */
    private static void utilityRoom(ServerLevel level, BlockPos origin) {
        BlockState wall = RedPlanetBlocks.REINFORCED_BULKHEAD.get().defaultBlockState();
        for (int dy = 1; dy <= 4; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(origin.offset(AFT_BULKHEAD, dy, dz), wall, FLAGS);
            }
        }

        // The door, in the middle of the bulkhead. Upper half first, as for the main door.
        BlockState door = RedPlanetBlocks.BULKHEAD_VIEWPORT.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST);
        level.setBlock(origin.offset(AFT_BULKHEAD, 2, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), FLAGS);
        level.setBlock(origin.offset(AFT_BULKHEAD, 1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), FLAGS);

        // The vent over the door: air reaches the cabin with the door shut.
        level.setBlock(origin.offset(AFT_BULKHEAD, 3, 0), RedPlanetBlocks.VENT.get().defaultBlockState(), FLAGS);

        // The generator in the port wall, facing into the room, the dead RTG under it.
        level.setBlock(origin.offset(-8, 2, -3), RedPlanetBlocks.OXYGEN_GENERATOR.get().defaultBlockState()
                .setValue(OxygenGeneratorBlock.FACING, Direction.SOUTH), FLAGS);
        level.setBlock(origin.offset(-8, 1, -3), RedPlanetBlocks.BROKEN_RTG.get().defaultBlockState(), FLAGS);

        // The generator's switch: a lever on the wall above it. Thrown, it powers that wall block, and
        // the generator beside it switches off.
        level.setBlock(origin.offset(-8, 3, -2), Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.SOUTH)
                .setValue(LeverBlock.POWERED, false), FLAGS);

        // The CO2 scrubber opposite, low in the starboard wall, with a filter fitted and its store
        // charged. Spares are in the lockers. A cable across the floor joins it to the RTG, so once the
        // RTG is mended it runs the scrubber as well as the generator.
        BlockPos scrubberPos = origin.offset(-8, 1, 3);
        level.setBlock(scrubberPos, RedPlanetBlocks.CO2_SCRUBBER.get().defaultBlockState()
                .setValue(com.redplanet.habitat.Co2ScrubberBlock.FACING, Direction.NORTH)
                .setValue(com.redplanet.habitat.Co2ScrubberBlock.FILTER, true), FLAGS);
        if (level.getBlockEntity(scrubberPos) instanceof com.redplanet.habitat.Co2ScrubberBlockEntity scrubber) {
            scrubber.fitFilter(new net.minecraft.world.item.ItemStack(com.redplanet.item.RedPlanetItems.CO2_FILTER.get()));
            scrubber.charge();
        }
        for (int dz = -2; dz <= 2; dz++) {
            level.setBlock(origin.offset(-8, 1, dz), RedPlanetBlocks.CABLE.get().defaultBlockState(), FLAGS);
        }
        for (int dz = -2; dz <= 2; dz++) {
            BlockPos cable = origin.offset(-8, 1, dz);
            level.setBlock(cable, RedPlanetBlocks.CABLE.get().getStateForPlacement(
                    new net.minecraft.world.item.context.DirectionalPlaceContext(level, cable, Direction.DOWN,
                            net.minecraft.world.item.ItemStack.EMPTY, Direction.UP)), FLAGS);
        }
    }

    /** Crew quarters: two cryo bunks aft, heads toward the stern. */
    private static void cabin(ServerLevel level, BlockPos origin) {
        BlockState bunk = RedPlanetBlocks.CRYO_BUNK.get().defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
        for (int dz : new int[] {-2, 2}) {
            level.setBlock(origin.offset(-4, 1, dz), bunk.setValue(BedBlock.PART, BedPart.HEAD), FLAGS);
            level.setBlock(origin.offset(-3, 1, dz), bunk.setValue(BedBlock.PART, BedPart.FOOT), FLAGS);
        }
        // An air monitor on the aft bulkhead beside the utility room's door, so a new arrival can watch
        // the cabin fill once the generator is running.
        level.setBlock(origin.offset(AFT_BULKHEAD + 1, 2, 1), RedPlanetBlocks.AIR_MONITOR.get().defaultBlockState()
                .setValue(com.redplanet.habitat.AirMonitorBlock.FACING, Direction.EAST), FLAGS);

        // The cockpit, under the cracked windscreen: two wrecked crash seats facing the bow, each at a
        // console, one dead and one still flickering. The middle is left clear to reach the pane.
        RandomSource rng = RandomSource.create(origin.asLong() ^ 0xC0C4L);
        for (int dz : new int[] {-1, 1}) {
            level.setBlock(origin.offset(4, 1, dz), RedPlanetBlocks.WRECKED_SEAT.get().defaultBlockState()
                    .setValue(com.redplanet.crash.CrashDecorBlock.FACING, Direction.EAST)
                    .setValue(com.redplanet.crash.WreckedSeatBlock.DAMAGE,
                            rng.nextInt(com.redplanet.crash.WreckedSeatBlock.VARIANTS)), FLAGS);
            level.setBlock(origin.offset(5, 1, dz), (dz < 0 ? RedPlanetBlocks.DEAD_CONSOLE : RedPlanetBlocks.FLICKERING_CONSOLE)
                    .get().defaultBlockState().setValue(com.redplanet.crash.CrashDecorBlock.FACING, Direction.WEST), FLAGS);
        }
        // Emergency lights pulsing red on the ceiling, cabin and utility room.
        BlockState light = RedPlanetBlocks.EMERGENCY_LIGHT.get().defaultBlockState()
                .setValue(com.redplanet.crash.EmergencyLightBlock.FACING, Direction.DOWN)
                .setValue(com.redplanet.crash.EmergencyLightBlock.MODE, com.redplanet.crash.EmergencyLightBlock.Mode.PULSE_RED);
        level.setBlock(origin.offset(0, 4, 0), light, FLAGS);
        level.setBlock(origin.offset(-8, 4, 0), light, FLAGS);
        // Things shaken loose on the floor: they carry air, so they do not change the seal.
        BlockState floor = RedPlanetBlocks.CABLE_BUNDLE.get().defaultBlockState()
                .setValue(com.redplanet.crash.FloorDebrisBlock.FACING, Direction.UP);
        level.setBlock(origin.offset(1, 1, -2), floor, FLAGS);
        level.setBlock(origin.offset(-2, 1, -1), RedPlanetBlocks.SHIP_DEBRIS.get().defaultBlockState()
                .setValue(com.redplanet.crash.FloorDebrisBlock.FACING, Direction.UP), FLAGS);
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

package com.redplanet.rover;

import com.redplanet.Tuning;
import com.redplanet.block.CryoBunkBlock;
import com.redplanet.habitat.SealedRoomCheck;
import com.redplanet.habitat.StorageTankBlock;
import com.redplanet.machine.LampBlock;
import com.redplanet.machine.battery.BatteryBlock;
import com.redplanet.machine.battery.BatteryBlockEntity;
import com.redplanet.machine.recycler.MotorDriveBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The blocks of a rover built by hand, as they were built, and what they make it: battery, air tank,
 * speed, step height, seats and lights.
 *
 * <p>Positions are local: {@code x} across, {@code y} up, {@code z} along, every one from 0, with the
 * rover driving toward +z (south, as a rover facing south would). The states are turned to match, so a
 * seat facing the way the rover drives faces south here. {@link BuiltRoverEntity} stands at the middle
 * of the footprint, at the bottom.
 *
 * <p>Two forms on the wire and on disk: the server keeps each block entity's data (a battery's charge,
 * a chest's contents), and works the numbers out from it; clients are sent the blocks without it, and
 * the numbers already worked out.
 */
public final class RoverFrame {
    /** One block of the rover. {@code slots} is the size of its inventory, if it has one, else 0. */
    public record Piece(BlockPos pos, BlockState state, @Nullable CompoundTag blockEntity, int slots) {}

    /** A seat: where its rider sits, local, and whether it is inside a sealed cabin. */
    public record Seat(BlockPos pos, Vec3 ride, boolean sealed) {}

    /** How high above the seat block's bottom a rider is attached. */
    private static final double SEAT_RIDE = 0.55;

    public final List<Piece> pieces;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    /** The driving console, local. The seat behind it is the driver's. */
    public final BlockPos console;

    // --- What the blocks make it (worked out on the server, sent to clients) ---

    public int batteryCapacity;
    /** Energy held by its batteries when it was assembled (server, at assembly only). */
    public int storedEnergy;
    /** Air tank capacity, in suit-tank units. */
    public int airCapacity;
    /** Air its tanks held when it was assembled, in suit-tank units (server, at assembly only). */
    public int storedAir;
    public double speed;
    public double stepHeight;
    public double costPerBlock;
    /** Its solar panels' clear-midday output per tick, all together. */
    public int solarPeak;
    public float maxHealth;
    public int wheels;
    public int motors;
    public int batteries;
    /** The driver's first, then front to back. */
    public List<Seat> seats = List.of();
    /** The front lamp, local, or null with no lamp: no headlights. */
    public @Nullable Vec3 headlight;
    public boolean bunk;

    public RoverFrame(List<Piece> pieces, int sizeX, int sizeY, int sizeZ, BlockPos console) {
        this.pieces = List.copyOf(pieces);
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.console = console;
    }

    /** The middle of a block's bottom face, local to the rover's own position. */
    public Vec3 offset(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5 - sizeX / 2.0, pos.getY(), pos.getZ() + 0.5 - sizeZ / 2.0);
    }

    /** A local block's box, relative to the rover's own position (before it is turned). */
    public AABB box(BlockPos pos) {
        double x = pos.getX() - sizeX / 2.0;
        double z = pos.getZ() - sizeZ / 2.0;
        return new AABB(x, pos.getY(), z, x + 1, pos.getY() + 1, z + 1);
    }

    // --- Working it out (server) ---

    /** Works out what the blocks make it. Needs the block entities' data: server side. */
    public RoverFrame analyse() {
        Map<BlockPos, BlockState> at = new HashMap<>();
        for (Piece piece : pieces) {
            at.put(piece.pos(), piece.state());
        }
        int blocks = pieces.size();
        // What it weighs, in blocks: alloy plating is lighter than the rest.
        double weight = 0.0;
        solarPeak = 0;
        boolean allLarge = true;
        wheels = motors = batteries = 0;
        batteryCapacity = storedEnergy = airCapacity = storedAir = 0;
        bunk = false;
        headlight = null;
        List<BlockPos> seatPositions = new ArrayList<>();
        for (Piece piece : pieces) {
            BlockState state = piece.state();
            CompoundTag data = piece.blockEntity();
            weight += state.is(com.redplanet.block.RedPlanetBlocks.ALLOY_PLATING.get()) ? Tuning.BUILT_ROVER_ALLOY_WEIGHT : 1.0;
            if (state.getBlock() instanceof com.redplanet.machine.SolarPanelBlock panel) {
                solarPeak += panel.peak();
            }
            if (state.getBlock() instanceof RoverWheelBlock wheel && piece.pos().getY() == 0) {
                wheels++;
                allLarge &= wheel.large();
            } else if (state.getBlock() instanceof MotorDriveBlock) {
                motors++;
            } else if (state.getBlock() instanceof BatteryBlock && data != null) {
                batteries++;
                int capacity = BatteryBlockEntity.capacityFor(data.contains("health") ? data.getInt("health") : Tuning.BATTERY_MAX_HEALTH);
                batteryCapacity += capacity;
                storedEnergy += Mth.clamp(data.getInt("energy"), 0, capacity);
            } else if (state.getBlock() instanceof StorageTankBlock && data != null && data.contains("air")) {
                airCapacity += Tuning.BUILT_ROVER_AIR_PER_TANK;
                double clean = Math.max(0.0, data.getDouble("air") - data.getDouble("co2"));
                storedAir += (int) (clean * Tuning.TANK_UNITS_PER_AIR);
            } else if (state.getBlock() instanceof RoverSeatBlock) {
                seatPositions.add(piece.pos());
            } else if (state.getBlock() instanceof CryoBunkBlock) {
                bunk = true;
            } else if (isLamp(state)) {
                Vec3 lamp = offset(piece.pos()).add(0.0, 0.5, 0.5);
                if (headlight == null || lamp.z > headlight.z) {
                    headlight = lamp;
                }
            }
        }
        storedAir = Math.min(storedAir, airCapacity);
        stepHeight = wheels > 0 && allLarge ? 2.0 : 1.0;
        double pull = motors * Tuning.BUILT_ROVER_BLOCKS_PER_MOTOR / Math.max(1.0, weight);
        speed = Math.max(Tuning.BUILT_ROVER_MIN_SPEED, Tuning.BUILT_ROVER_TOP_SPEED * Math.min(1.0, pull));
        costPerBlock = Tuning.BUILT_ROVER_BASE_COST_PER_BLOCK + weight * Tuning.BUILT_ROVER_COST_PER_BLOCK_EACH;
        maxHealth = Mth.clamp(blocks, Tuning.BUILT_ROVER_MIN_HEALTH, Tuning.BUILT_ROVER_MAX_HEALTH);

        // The driver's seat first, then the rest front to back, left to right.
        BlockPos driver = console.relative(Direction.NORTH);
        seatPositions.sort(Comparator.<BlockPos>comparingInt(p -> p.equals(driver) ? 0 : 1)
                .thenComparingInt(p -> -p.getZ()).thenComparingInt(BlockPos::getX));
        List<Seat> list = new ArrayList<>();
        for (BlockPos pos : seatPositions) {
            list.add(new Seat(pos, offset(pos).add(0.0, SEAT_RIDE, 0.0), sealedAbove(pos, at)));
        }
        seats = List.copyOf(list);
        return this;
    }

    public static boolean isLamp(BlockState state) {
        return state.getBlock() instanceof LampBlock || state.is(Blocks.REDSTONE_LAMP);
    }

    /** The same lamp, lit or not. */
    public static BlockState lit(BlockState state, boolean on) {
        if (state.hasProperty(LampBlock.LIT) && state.getBlock() instanceof LampBlock) {
            return state.setValue(LampBlock.LIT, on);
        }
        if (state.hasProperty(RedstoneLampBlock.LIT)) {
            return state.setValue(RedstoneLampBlock.LIT, on);
        }
        return state;
    }

    /** Whether the driver's seat is behind the console. */
    public boolean hasDriverSeat() {
        return !seats.isEmpty() && seats.get(0).pos().equals(console.relative(Direction.NORTH));
    }

    /**
     * Whether the space above a seat is shut in by the rover's own blocks: air spreading from it, by
     * the same rules as rooms ({@link SealedRoomCheck#carriesAir}), never gets outside the rover's
     * bounds. The ground and anything else not part of the rover count as open.
     */
    private boolean sealedAbove(BlockPos seat, Map<BlockPos, BlockState> at) {
        BlockPos start = seat.above();
        if (!inside(start) || blocksAir(at.get(start))) {
            return false;
        }
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        open.add(start);
        seen.add(start);
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!inside(next)) {
                    return false;
                }
                if (!blocksAir(at.get(next)) && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        return true;
    }

    private static boolean blocksAir(@Nullable BlockState state) {
        return state != null && !SealedRoomCheck.carriesAir(state);
    }

    private boolean inside(BlockPos pos) {
        return pos.getX() >= 0 && pos.getY() >= 0 && pos.getZ() >= 0
                && pos.getX() < sizeX && pos.getY() < sizeY && pos.getZ() < sizeZ;
    }

    // --- Saving and sending ---

    private CompoundTag blocks(boolean withData, @Nullable Map<Integer, CompoundTag> dataOverride) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("sx", sizeX);
        tag.putInt("sy", sizeY);
        tag.putInt("sz", sizeZ);
        tag.putInt("cx", console.getX());
        tag.putInt("cy", console.getY());
        tag.putInt("cz", console.getZ());
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> index = new HashMap<>();
        ListTag list = new ListTag();
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            Integer id = index.get(piece.state());
            if (id == null) {
                id = palette.size();
                palette.add(piece.state());
                index.put(piece.state(), id);
            }
            CompoundTag entry = new CompoundTag();
            entry.putByte("x", (byte) piece.pos().getX());
            entry.putByte("y", (byte) piece.pos().getY());
            entry.putByte("z", (byte) piece.pos().getZ());
            entry.putInt("s", id);
            if (withData) {
                CompoundTag data = dataOverride != null && dataOverride.containsKey(i) ? dataOverride.get(i) : piece.blockEntity();
                if (data != null) {
                    entry.put("be", data);
                }
                if (piece.slots() > 0) {
                    entry.putInt("slots", piece.slots());
                }
            }
            list.add(entry);
        }
        ListTag states = new ListTag();
        for (BlockState state : palette) {
            states.add(NbtUtils.writeBlockState(state));
        }
        tag.put("palette", states);
        tag.put("pieces", list);
        return tag;
    }

    private static RoverFrame readBlocks(CompoundTag tag) {
        ListTag states = tag.getList("palette", Tag.TAG_COMPOUND);
        List<BlockState> palette = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) {
            palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), states.getCompound(i)));
        }
        ListTag list = tag.getList("pieces", Tag.TAG_COMPOUND);
        List<Piece> pieces = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int id = entry.getInt("s");
            BlockState state = id >= 0 && id < palette.size() ? palette.get(id) : Blocks.AIR.defaultBlockState();
            pieces.add(new Piece(new BlockPos(entry.getByte("x"), entry.getByte("y"), entry.getByte("z")), state,
                    entry.contains("be") ? entry.getCompound("be") : null, entry.getInt("slots")));
        }
        return new RoverFrame(pieces, tag.getInt("sx"), tag.getInt("sy"), tag.getInt("sz"),
                new BlockPos(tag.getInt("cx"), tag.getInt("cy"), tag.getInt("cz")));
    }

    /** Everything, for the save: the blocks' own data included, with any replaced as given. */
    public CompoundTag save(@Nullable Map<Integer, CompoundTag> dataOverride) {
        return blocks(true, dataOverride);
    }

    public static RoverFrame load(CompoundTag tag) {
        return readBlocks(tag).analyse();
    }

    /** What clients need: the blocks to draw, and the numbers. */
    public CompoundTag sync() {
        CompoundTag tag = blocks(false, null);
        tag.putInt("battery", batteryCapacity);
        tag.putInt("air", airCapacity);
        tag.putDouble("speed", speed);
        tag.putDouble("step", stepHeight);
        tag.putDouble("cost", costPerBlock);
        tag.putInt("solar", solarPeak);
        tag.putFloat("health", maxHealth);
        tag.putBoolean("bunk", bunk);
        if (headlight != null) {
            tag.putDouble("lx", headlight.x);
            tag.putDouble("ly", headlight.y);
            tag.putDouble("lz", headlight.z);
        }
        ListTag seatList = new ListTag();
        for (Seat seat : seats) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("x", seat.pos().getX());
            entry.putInt("y", seat.pos().getY());
            entry.putInt("z", seat.pos().getZ());
            entry.putBoolean("sealed", seat.sealed());
            seatList.add(entry);
        }
        tag.put("seats", seatList);
        return tag;
    }

    public static RoverFrame fromSync(CompoundTag tag) {
        RoverFrame frame = readBlocks(tag);
        frame.batteryCapacity = tag.getInt("battery");
        frame.airCapacity = tag.getInt("air");
        frame.speed = tag.getDouble("speed");
        frame.stepHeight = tag.getDouble("step");
        frame.costPerBlock = tag.getDouble("cost");
        frame.solarPeak = tag.getInt("solar");
        frame.maxHealth = tag.getFloat("health");
        frame.bunk = tag.getBoolean("bunk");
        frame.headlight = tag.contains("lx") ? new Vec3(tag.getDouble("lx"), tag.getDouble("ly"), tag.getDouble("lz")) : null;
        ListTag seatList = tag.getList("seats", Tag.TAG_COMPOUND);
        List<Seat> seats = new ArrayList<>();
        for (int i = 0; i < seatList.size(); i++) {
            CompoundTag entry = seatList.getCompound(i);
            BlockPos pos = new BlockPos(entry.getInt("x"), entry.getInt("y"), entry.getInt("z"));
            seats.add(new Seat(pos, frame.offset(pos).add(0.0, SEAT_RIDE, 0.0), entry.getBoolean("sealed")));
        }
        frame.seats = List.copyOf(seats);
        return frame;
    }
}

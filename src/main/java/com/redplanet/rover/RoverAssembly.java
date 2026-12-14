package com.redplanet.rover;

import com.redplanet.RedPlanetTags;
import com.redplanet.Tuning;
import com.redplanet.habitat.StorageTankBlock;
import com.redplanet.machine.battery.BatteryBlock;
import com.redplanet.machine.battery.BatteryBlockEntity;
import com.redplanet.weather.RedPlanetEntities;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Turning blocks into a rover and back (ideas.md, "Build-your-own rover").
 *
 * <p>A wrench on a {@link RoverConsoleBlock} walks every block touching it, and touching those, up to
 * {@link Tuning#BUILT_ROVER_MAX_BLOCKS}. Ground is left out (the planet's rock and regolith, dirt,
 * sand, stone, ores) and so are liquids, so a rover built on bare ground stands free of it. The blocks
 * must make a rover: a seat right behind the console, four wheels on the bottom layer, a motor drive
 * and a battery. If they do, they are lifted out of the world into a {@link BuiltRoverEntity} that
 * draws them as they were; if not, the player is told what is missing, and nothing changes.
 *
 * <p>A wrench on the parked rover, sneaking, puts the blocks back where it stands, turned to the
 * nearest quarter, with whatever charge and air are left in its batteries and tanks.
 */
public final class RoverAssembly {
    private RoverAssembly() {}

    private static final int UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Whether a block is ground, which a rover is built on but never part of. */
    private static boolean ground(BlockState state) {
        return state.is(RedPlanetTags.CARVER_REPLACEABLES) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.GRAVELS) || state.is(BlockTags.ICE)
                || state.is(BlockTags.SNOW);
    }

    /** Whether a block can be carried: not ground, not loose (grass, liquids), not unbreakable. */
    private static boolean carried(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && !(state.getBlock() instanceof LiquidBlock)
                && !ground(state) && state.getDestroySpeed(level, pos) >= 0.0F
                && !(state.getBlock() instanceof com.redplanet.machine.hangar.HangarBlock);
    }

    /** The turn that brings {@code forward} round to south, the way the frame's rovers face. */
    private static Rotation toSouth(Direction forward) {
        return switch (forward) {
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.CLOCKWISE_90;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** The turn that takes south round to {@code facing}: the frame back into the world. */
    private static Rotation fromSouth(Direction facing) {
        return switch (facing) {
            case NORTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.CLOCKWISE_90;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.redplanet.built_rover." + key, args), true);
    }

    // --- Assembling ---

    public static void assemble(ServerLevel level, BlockPos consolePos, Player player) {
        BlockState consoleState = level.getBlockState(consolePos);
        if (!(consoleState.getBlock() instanceof RoverConsoleBlock)) {
            return;
        }
        Direction forward = consoleState.getValue(RoverConsoleBlock.FACING);

        // Every carried block joined to the console.
        Set<BlockPos> found = new HashSet<>();
        List<BlockPos> order = new ArrayList<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        found.add(consolePos);
        order.add(consolePos);
        open.add(consolePos);
        int minX = consolePos.getX(), maxX = minX, minY = consolePos.getY(), maxY = minY, minZ = consolePos.getZ(), maxZ = minZ;
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (found.contains(next) || !carried(level, next, level.getBlockState(next))) {
                    continue;
                }
                found.add(next);
                order.add(next);
                open.add(next);
                minX = Math.min(minX, next.getX());
                maxX = Math.max(maxX, next.getX());
                minY = Math.min(minY, next.getY());
                maxY = Math.max(maxY, next.getY());
                minZ = Math.min(minZ, next.getZ());
                maxZ = Math.max(maxZ, next.getZ());
                boolean across = forward.getAxis() == Direction.Axis.X;
                int width = across ? maxZ - minZ + 1 : maxX - minX + 1;
                int length = across ? maxX - minX + 1 : maxZ - minZ + 1;
                if (found.size() > Tuning.BUILT_ROVER_MAX_BLOCKS || width > Tuning.BUILT_ROVER_MAX_WIDTH
                        || length > Tuning.BUILT_ROVER_MAX_LENGTH || maxY - minY + 1 > Tuning.BUILT_ROVER_MAX_HEIGHT) {
                    tell(player, "too_big", Tuning.BUILT_ROVER_MAX_WIDTH, Tuning.BUILT_ROVER_MAX_LENGTH,
                            Tuning.BUILT_ROVER_MAX_HEIGHT);
                    return;
                }
            }
        }

        // Into the frame's own terms: turned to face south, measured from its lowest corner.
        Rotation turn = toSouth(forward);
        List<BlockPos> turned = new ArrayList<>();
        int lx = Integer.MAX_VALUE, ly = Integer.MAX_VALUE, lz = Integer.MAX_VALUE;
        int hx = Integer.MIN_VALUE, hy = Integer.MIN_VALUE, hz = Integer.MIN_VALUE;
        for (BlockPos pos : order) {
            BlockPos rel = pos.subtract(consolePos).rotate(turn);
            turned.add(rel);
            lx = Math.min(lx, rel.getX());
            ly = Math.min(ly, rel.getY());
            lz = Math.min(lz, rel.getZ());
            hx = Math.max(hx, rel.getX());
            hy = Math.max(hy, rel.getY());
            hz = Math.max(hz, rel.getZ());
        }
        BlockPos corner = new BlockPos(lx, ly, lz);
        List<RoverFrame.Piece> pieces = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            BlockPos pos = order.get(i);
            BlockState state = level.getBlockState(pos).rotate(level, pos, turn);
            if (state.getBlock() instanceof RoverWheelBlock) {
                state = state.setValue(RoverWheelBlock.AXIS, Direction.Axis.X);
            }
            BlockEntity blockEntity = level.getBlockEntity(pos);
            CompoundTag data = blockEntity == null ? null : blockEntity.saveWithoutMetadata(level.registryAccess());
            int slots = blockEntity instanceof Container container && data != null && data.contains("Items")
                    ? container.getContainerSize() : 0;
            pieces.add(new RoverFrame.Piece(turned.get(i).subtract(corner), state, data, slots));
        }
        RoverFrame frame = new RoverFrame(pieces, hx - lx + 1, hy - ly + 1, hz - lz + 1,
                BlockPos.ZERO.subtract(corner)).analyse();

        // Does it make a rover?
        if (!frame.hasDriverSeat()) {
            tell(player, "no_seat");
            return;
        }
        if (frame.wheels < 4) {
            tell(player, "wheels", frame.wheels);
            return;
        }
        if (frame.motors == 0) {
            tell(player, "no_motor");
            return;
        }
        if (frame.batteries == 0) {
            tell(player, "no_battery");
            return;
        }

        BuiltRoverEntity rover = RedPlanetEntities.BUILT_ROVER.get().create(level);
        if (rover == null) {
            return;
        }
        // Where the frame's middle is in the world: a block's middle, less that block's offset in the frame.
        float yaw = forward.toYRot();
        Vec3 some = Vec3.atBottomCenterOf(order.get(0));
        Vec3 offset = frame.offset(pieces.get(0).pos()).yRot(-yaw * Mth.DEG_TO_RAD);
        Vec3 at = some.subtract(offset.x, 0.0, offset.z);
        rover.moveTo(at.x, minY, at.z, yaw, 0.0F);
        rover.setYHeadRot(yaw);
        rover.yBodyRot = yaw;
        rover.setFrame(frame);
        rover.setEnergy(frame.storedEnergy);
        rover.setAir(frame.storedAir);
        rover.setHealth(rover.getMaxHealth());

        // Lift the blocks out: inventories emptied first, so nothing spills, and no neighbour updates
        // between, so a door's halves or a lamp on a wall don't drop as items.
        for (BlockPos pos : order) {
            Clearable.tryClear(level.getBlockEntity(pos));
        }
        for (BlockPos pos : order) {
            level.removeBlockEntity(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE);
        }
        for (BlockPos pos : order) {
            level.updateNeighborsAt(pos, Blocks.AIR);
        }
        level.addFreshEntity(rover);
        com.redplanet.advancement.Milestones.award(player, com.redplanet.advancement.Milestones.ROVER_ASSEMBLED);
        level.playSound(null, rover.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.7F);
        tell(player, frame.seats.stream().anyMatch(RoverFrame.Seat::sealed) && frame.airCapacity > 0
                        ? "assembled_sealed" : "assembled",
                pieces.size(), String.format("%.1f", frame.speed / 0.1), (int) frame.stepHeight);
    }

    // --- Taking it apart ---

    /** Puts the rover's blocks back where it stands. Returns false, saying why, if there is no room. */
    public static boolean disassemble(BuiltRoverEntity rover, Player player) {
        RoverFrame frame = rover.frame();
        if (frame == null || !(rover.level() instanceof ServerLevel level)) {
            return false;
        }
        Direction facing = Direction.fromYRot(rover.getYRot());
        float yaw = facing.toYRot();
        Rotation turn = fromSouth(facing);
        int baseY = Mth.floor(rover.getY() + 0.5);

        Map<RoverFrame.Piece, BlockPos> targets = new LinkedHashMap<>();
        for (RoverFrame.Piece piece : frame.pieces) {
            Vec3 offset = frame.offset(piece.pos()).yRot(-yaw * Mth.DEG_TO_RAD);
            BlockPos target = BlockPos.containing(rover.getX() + offset.x, baseY + piece.pos().getY(), rover.getZ() + offset.z);
            BlockState there = level.getBlockState(target);
            if (!there.canBeReplaced()) {
                tell(player, "no_room");
                return false;
            }
            targets.put(piece, target);
        }

        rover.ejectPassengers();
        Map<Integer, CompoundTag> data = rover.blockData();
        int energy = rover.energy();
        int air = rover.air();
        List<RoverFrame.Piece> pieces = frame.pieces;
        for (int i = 0; i < pieces.size(); i++) {
            RoverFrame.Piece piece = pieces.get(i);
            CompoundTag tag = data.get(i);
            if (tag != null) {
                // What is left in the rover goes back into its batteries and tanks, first ones first.
                tag = tag.copy();
                if (piece.state().getBlock() instanceof BatteryBlock) {
                    int capacity = BatteryBlockEntity.capacityFor(tag.contains("health") ? tag.getInt("health") : Tuning.BATTERY_MAX_HEALTH);
                    int put = Math.min(capacity, energy);
                    tag.putInt("energy", put);
                    energy -= put;
                } else if (piece.state().getBlock() instanceof StorageTankBlock && tag.contains("air")) {
                    double put = Math.min(Tuning.STORAGE_TANK_CAPACITY, air / (double) Tuning.TANK_UNITS_PER_AIR);
                    tag.putDouble("air", put);
                    tag.putDouble("co2", 0.0);
                    air -= (int) (put * Tuning.TANK_UNITS_PER_AIR);
                }
                data.put(i, tag);
            }
        }
        for (int i = 0; i < pieces.size(); i++) {
            RoverFrame.Piece piece = pieces.get(i);
            BlockPos target = targets.get(piece);
            BlockState state = piece.state().rotate(level, target, turn);
            if (RoverFrame.isLamp(state)) {
                state = RoverFrame.lit(state, false);
            }
            level.setBlock(target, state, UPDATE);
            CompoundTag tag = data.get(i);
            BlockEntity blockEntity = tag == null ? null : level.getBlockEntity(target);
            if (blockEntity != null) {
                blockEntity.loadWithComponents(tag, level.registryAccess());
                blockEntity.setChanged();
            }
        }
        for (BlockPos target : targets.values()) {
            level.updateNeighborsAt(target, level.getBlockState(target).getBlock());
            level.sendBlockUpdated(target, level.getBlockState(target), level.getBlockState(target), Block.UPDATE_CLIENTS);
        }
        level.playSound(null, rover.blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.7F);
        rover.discardFrame();
        tell(player, "taken_apart");
        return true;
    }
}

package com.redplanet.habitat;

import com.redplanet.RedPlanetSounds;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * An airlock controller's cycle: pumping its airlock down, or filling it back up, over
 * {@link Tuning#AIRLOCK_CYCLE_TICKS}.
 *
 * <p>Air is not made or destroyed here any more than anywhere else; it moves.
 * <ul>
 *   <li><b>Pumping down</b>, the airlock's air goes into any storage tanks touching the airlock, then
 *       into the room the panel itself is in (the habitat, for the inner panel) up to full, and whatever
 *       is left is vented outside.</li>
 *   <li><b>Filling</b>, air comes out of those storage tanks, then from the room the panel is in, as
 *       long as that room stays breathable. With neither, it says so and stops.</li>
 * </ul>
 */
public class AirlockControllerBlockEntity extends BlockEntity {
    private static final int STATUS_INTERVAL = 20;
    /** While it cycles the gauge moves, so it is read more often. */
    private static final int CYCLING_STATUS_INTERVAL = 4;
    /** How close, in full pressures, the two sides must be to count as matched. */
    private static final double MATCHED = 0.05;

    /** 0 idle; 1 pumping down; 2 filling. */
    private int cycle;
    /** A cell of the airlock, found when the cycle started. */
    private long airlockCell;
    /** Doors linked with the wrench ({@link AirlockLinks}): their lower halves. */
    private final List<BlockPos> doors = new ArrayList<>();

    /** Controllers loaded on the client, for drawing their links while a config wrench is held. */
    public static final java.util.Set<AirlockControllerBlockEntity> CLIENT_LOADED =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public AirlockControllerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.AIRLOCK_CONTROLLER.get(), pos, state);
    }

    /** The doors linked to it. */
    public List<BlockPos> doors() {
        return doors;
    }

    /** Links the door, or unlinks it if it was; returns whether it is now linked. */
    public boolean toggleDoor(BlockPos door) {
        boolean linked;
        if (doors.remove(door)) {
            linked = false;
        } else {
            doors.add(door.immutable());
            linked = true;
        }
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return linked;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            CLIENT_LOADED.add(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT_LOADED.remove(this);
    }

    /**
     * After a full cycle: opens each linked door whose two sides are at the same pressure. Doors that
     * were removed are forgotten.
     */
    private void openDoors(ServerLevel level) {
        boolean changed = false;
        for (java.util.Iterator<BlockPos> it = doors.iterator(); it.hasNext(); ) {
            BlockPos door = it.next();
            if (!level.isLoaded(door)) {
                continue;
            }
            BlockState state = level.getBlockState(door);
            if (!(state.getBlock() instanceof DoorBlock block)) {
                it.remove();
                changed = true;
                continue;
            }
            Direction facing = state.getValue(DoorBlock.FACING);
            if (Math.abs(pressureAt(level, door.relative(facing)) - pressureAt(level, door.relative(facing.getOpposite())))
                    <= MATCHED && !state.getValue(DoorBlock.OPEN)) {
                block.setOpen(null, level, state, door, true);
            }
        }
        if (changed) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static double pressureAt(ServerLevel level, BlockPos pos) {
        AirReading air = AirSpaces.read(level, pos);
        return air == null ? 0.0 : air.pressure();
    }

    private Direction facing() {
        return getBlockState().getValue(AirlockControllerBlock.FACING);
    }

    /**
     * The airlock: the room beyond the wall the panel is on, else the room the panel is in; and only a
     * room small enough to be an airlock.
     */
    private @Nullable AirSpace findAirlock(ServerLevel level) {
        BlockPos beyond = worldPosition.relative(facing().getOpposite(), 2);
        AirSpace room = small(AirSpaces.roomAt(level, beyond));
        if (room == null) {
            room = small(AirSpaces.roomAt(level, worldPosition));
        }
        return room;
    }

    private static @Nullable AirSpace small(@Nullable AirSpace room) {
        return room != null && room.volume() <= Tuning.AIRLOCK_MAX_VOLUME ? room : null;
    }

    /** The room the panel sits in, if it is a different room from the airlock and holds air. */
    private @Nullable AirSpace ownRoom(ServerLevel level, AirSpace airlock) {
        AirSpace own = AirSpaces.trackedAt(level, worldPosition);
        return own != null && own != airlock && !own.leaking() ? own : null;
    }

    /** Pressed by a player, or by a redstone signal (null player). */
    public void press(@Nullable Player player) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (cycle != 0) {
            tell(player, "message.redplanet.airlock.busy", ChatFormatting.GOLD);
            return;
        }
        AirSpace airlock = findAirlock(server);
        if (airlock == null) {
            tell(player, "message.redplanet.airlock.none", ChatFormatting.RED);
            return;
        }
        airlockCell = airlock.anyCell();
        cycle = airlock.pressure() >= 0.5 ? 1 : 2;
        tell(player, cycle == 1 ? "message.redplanet.airlock.depressurising" : "message.redplanet.airlock.pressurising",
                ChatFormatting.AQUA);
        server.playSound(null, worldPosition, RedPlanetSounds.AIRLOCK_CYCLE.get(), SoundSource.BLOCKS, 1.0F,
                cycle == 1 ? 0.9F : 1.1F);
        setChanged();
    }

    private static void tell(@Nullable Player player, String key, ChatFormatting colour) {
        if (player != null) {
            player.displayClientMessage(Component.translatable(key).withStyle(colour), true);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirlockControllerBlockEntity controller) {
        ServerLevel server = (ServerLevel) level;
        if (controller.cycle != 0) {
            controller.tickCycle(server);
        }
        int interval = controller.cycle != 0 ? CYCLING_STATUS_INTERVAL : STATUS_INTERVAL;
        if (Math.floorMod(level.getGameTime() + pos.asLong(), interval) == 0) {
            controller.refreshStatus(server);
        }
    }

    private void tickCycle(ServerLevel level) {
        AirSpace airlock = AirSpaces.trackedAt(level, BlockPos.of(airlockCell));
        if (airlock == null) {
            airlock = AirSpaces.roomAt(level, BlockPos.of(airlockCell));
        }
        if (airlock == null || airlock.leaking() || airlock.volume() > Tuning.AIRLOCK_MAX_VOLUME) {
            // The airlock was opened up mid-cycle; nothing more to do.
            finish();
            return;
        }
        double rate = Math.max(0.05, (double) airlock.volume() / Tuning.AIRLOCK_CYCLE_TICKS);
        List<StorageTankBlockEntity> tanks = tanks(level, airlock);
        AirSpace own = ownRoom(level, airlock);
        if (cycle == 1) {
            double share = airlock.co2Fraction();
            double out = AirSpaces.takeAir(level, airlock, Math.min(rate, airlock.air()));
            for (StorageTankBlockEntity tank : tanks) {
                out -= tank.store(out, share);
            }
            if (own != null && out > 0.0) {
                out -= AirSpaces.addAir(level, own, out, 1.0, share);
            }
            // Anything still left is vented outside.
            if (airlock.pressure() < 0.01) {
                AirSpaces.setPressure(level, airlock, 0.0);
                finish();
                openDoors(level);
            }
        } else {
            double want = Math.min(rate, Math.max(0.0, airlock.volume() - airlock.air()));
            double got = 0.0;
            for (StorageTankBlockEntity tank : tanks) {
                if (got >= want) {
                    break;
                }
                double share = tank.co2Share();
                double drawn = tank.draw(want - got);
                AirSpaces.addAir(level, airlock, drawn, 1.0, share);
                got += drawn;
            }
            if (got < want && own != null && own.o2Pressure() > Tuning.BREATHABLE_O2_PRESSURE + 0.05) {
                double share = own.co2Fraction();
                double drawn = AirSpaces.takeAir(level, own, want - got);
                AirSpaces.addAir(level, airlock, drawn, 1.0, share);
                got += drawn;
            }
            if (airlock.pressure() >= 0.999) {
                finish();
                openDoors(level);
            } else if (got <= 1.0E-6) {
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(),
                        SoundSource.BLOCKS, 0.6F, 0.6F);
                finish();
            }
        }
    }

    private void finish() {
        cycle = 0;
        if (level instanceof ServerLevel server) {
            // Show the result at once rather than on the next status check.
            refreshStatus(server);
        }
        setChanged();
    }

    /**
     * The gauge: how full the airlock is, and whether that matches the air on the panel's side of the
     * wall. A panel inside the airlock itself compares with the far side of the wall it is on.
     */
    private void refreshStatus(ServerLevel level) {
        AirSpace airlock = findAirlock(level);
        if (airlock == null) {
            setStatus(AirlockControllerBlock.Status.NONE, 0);
            return;
        }
        BlockPos beyond = worldPosition.relative(facing().getOpposite(), 2);
        BlockPos otherSide = airlock == AirSpaces.roomAt(level, beyond) ? worldPosition : beyond;
        AirReading other = AirSpaces.read(level, otherSide);
        double otherPressure = other == null ? 0.0 : other.pressure();
        double pressure = airlock.pressure();
        int gauge = (int) Math.round(Math.max(0.0, Math.min(1.0, pressure)) * AirlockControllerBlock.GAUGE_STEPS);
        setStatus(Math.abs(pressure - otherPressure) <= MATCHED
                ? AirlockControllerBlock.Status.MATCHED : AirlockControllerBlock.Status.UNMATCHED, gauge);
    }

    /**
     * Storage tanks with a face against the airlock, and those on a duct run feeding a supply vent that
     * faces into it.
     */
    private static List<StorageTankBlockEntity> tanks(ServerLevel level, AirSpace airlock) {
        List<StorageTankBlockEntity> found = new ArrayList<>();
        List<BlockPos> seen = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (long cell : airlock.cells) {
            for (Direction side : Direction.values()) {
                cursor.set(cell).move(side);
                if (level.isLoaded(cursor) && StorageTankBlock.tankAt(level, cursor) instanceof StorageTankBlockEntity tank
                        && !seen.contains(tank.getBlockPos())) {
                    seen.add(tank.getBlockPos());
                    found.add(tank);
                }
                {
                    BlockState there = level.isLoaded(cursor) ? level.getBlockState(cursor) : null;
                    if (there != null && there.getBlock() instanceof SupplyVentBlock
                            && cursor.relative(there.getValue(SupplyVentBlock.FACING)).asLong() == cell) {
                        BlockPos duct = cursor.relative(there.getValue(SupplyVentBlock.FACING).getOpposite());
                        if (level.isLoaded(duct) && DuctNetworks.isDuct(level.getBlockState(duct))) {
                            for (BlockPos tankPos : DuctNetworks.get(level, duct).tanks()) {
                                if (StorageTankBlock.tankAt(level, tankPos) instanceof StorageTankBlockEntity tank
                                        && !seen.contains(tank.getBlockPos())) {
                                    seen.add(tank.getBlockPos());
                                    found.add(tank);
                                }
                            }
                        }
                    }
                }
            }
        }
        return found;
    }

    private void setStatus(AirlockControllerBlock.Status status, int gauge) {
        if (level == null) {
            return;
        }
        BlockState state = getBlockState();
        BlockState next = state.setValue(AirlockControllerBlock.STATUS, status).setValue(AirlockControllerBlock.GAUGE, gauge);
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("cycle", cycle);
        tag.putLong("airlock", airlockCell);
        ListTag list = new ListTag();
        for (BlockPos door : doors) {
            list.add(LongTag.valueOf(door.asLong()));
        }
        tag.put("doors", list);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cycle = tag.getInt("cycle");
        airlockCell = tag.getLong("airlock");
        doors.clear();
        for (Tag entry : tag.getList("doors", Tag.TAG_LONG)) {
            doors.add(BlockPos.of(((LongTag) entry).getAsLong()));
        }
    }
}

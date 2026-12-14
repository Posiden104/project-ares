package com.redplanet.habitat;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.gas.GasStack;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A storage tank's air, its settings and what it does with them each tick.
 *
 * <p>It holds up to {@link Tuning#STORAGE_TANK_CAPACITY} blocks of air, and the CO2 that went in with it:
 * air pumped out of a stale room comes back out just as stale. What it does is set on its screen:
 * <ul>
 *   <li><b>Hold</b>: keeps its air. Oxygen generators still fill it.</li>
 *   <li><b>Release</b>: lets air out, free, into every room it can reach that is below full, until
 *       they are full or it is empty. It never pushes a room above full.</li>
 *   <li><b>Pump</b>: pumps the room in front of its gauge out into itself, using power, until the room is
 *       empty or the tank is full. Its supply vents work both ways: through any duct on a face whose gas
 *       setting takes in, the tank pumps every room that duct run's supply vents face, as fast as the
 *       vents allow. Pumping is deliberate and makes no opening, so it never trips a vent, however
 *       fast.</li>
 * </ul>
 * A redstone signal can switch it to release or pump while the signal lasts. With <b>emergency
 * release</b> on, a holding tank lets its air out by itself as soon as a room it reaches drops below
 * {@link Tuning#STORAGE_TANK_EMERGENCY_PRESSURE} O2, and keeps going until those rooms are full.
 *
 * <p>Air is never made or lost here: everything it takes from a room it keeps, and everything it lets
 * out it had.
 */
public class StorageTankBlockEntity extends PoweredBlockEntity implements MachineSides.Holder, com.redplanet.gas.GasHandler {
    /** Ticks between checks of which rooms it reaches. */
    private static final int ROOM_CHECK_INTERVAL = 40;
    /** Ticks between updates of its looks and what clients are sent. */
    private static final int SYNC_INTERVAL = 10;

    /** What it does when nothing else says otherwise. */
    public static final int MODE_HOLD = 0;
    public static final int MODE_RELEASE = 1;
    public static final int MODE_PUMP = 2;
    public static final int MODE_COUNT = 3;

    /** What a redstone signal makes it do: nothing, release or pump. Uses the {@code MODE_} values. */
    public static final int REDSTONE_IGNORE = MODE_HOLD;

    private final MachineEnergy energy = new MachineEnergy(
            Tuning.STORAGE_TANK_BUFFER, Tuning.STORAGE_TANK_MAX_INPUT, 0, this::setChanged);
    private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER).gas(MachineSides.ALL);

    /** Air held, in blocks of air at full pressure, CO2 included. */
    private double air;
    /** The CO2 in that air, in blocks of air. */
    private double co2;

    private int mode = MODE_HOLD;
    private int redstone = REDSTONE_IGNORE;
    private boolean emergency;
    /** Emergency release under way: a room dropped low, and not every room is full again yet. */
    private boolean emergencyActive;
    /** Wanted to pump last tick but had no power. Not saved. */
    private boolean noPower;

    /** The air cells beside it that belong to rooms, found every couple of seconds. Not saved. */
    private @Nullable LongArrayList fedCells;
    /** The supply vents its ducts reach, found with {@link #fedCells}. Not saved. */
    private final List<BlockPos> vents = new ArrayList<>();
    /** The supply vents reached by a duct on a face set to take gas in, which it can pump through. Not saved. */
    private final List<BlockPos> inputVents = new ArrayList<>();
    /** Which way its gauge faced when those were found; turned, it looks again at once. Not saved. */
    private @Nullable Direction foundFacing;

    /** What clients were last sent, so they are sent again only when it changes. */
    private int sentFill = -1;
    private int sentCo2 = -1;
    private int sentEnergy = -1;
    private int sentSignal = -1;
    private boolean sentNoPower;

    public StorageTankBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.STORAGE_TANK.get(), pos, state);
    }

    @Override
    public MachineSides sides() {
        return sides;
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    /** The power store on a face, or nothing on a disconnected one. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StorageTankBlockEntity tank) {
        ServerLevel server = (ServerLevel) level;
        long now = level.getGameTime();
        // A tank from before tanks were two blocks tall grows its upper half once there is room.
        if (Math.floorMod(now + pos.asLong(), ROOM_CHECK_INTERVAL) == 0) {
            BlockPos above = pos.above();
            BlockState there = level.getBlockState(above);
            if (!(there.getBlock() instanceof StorageTankBlock) && there.canBeReplaced()
                    && above.getY() < level.getMaxBuildHeight()) {
                level.setBlock(above, StorageTankBlock.upper(state), Block.UPDATE_ALL);
                tank.fedCells = null;
            }
        }
        if (tank.fedCells == null || tank.foundFacing != state.getValue(StorageTankBlock.FACING)
                || Math.floorMod(now + pos.asLong(), ROOM_CHECK_INTERVAL) == 0) {
            tank.findRooms(server, pos);
        }

        int action = tank.mode;
        if (tank.redstone != REDSTONE_IGNORE && level.hasNeighborSignal(pos)) {
            action = tank.redstone;
        }

        StorageTankBlock.Action doing = StorageTankBlock.Action.IDLE;
        tank.noPower = false;
        if (action == MODE_PUMP) {
            tank.emergencyActive = false;
            if (tank.pump(server, pos)) {
                doing = StorageTankBlock.Action.PUMPING;
            }
        } else {
            List<AirRoute> rooms = tank.air > 1.0E-9 ? tank.rooms(server) : List.of();
            if (action == MODE_HOLD && tank.emergency) {
                tank.updateEmergency(rooms);
            } else {
                tank.emergencyActive = false;
            }
            if ((action == MODE_RELEASE || tank.emergencyActive) && tank.release(server, rooms)) {
                doing = StorageTankBlock.Action.RELEASING;
            }
        }

        if (Math.floorMod(now + pos.asLong(), SYNC_INTERVAL) == 0 || state.getValue(StorageTankBlock.ACTION) != doing) {
            tank.updateLooks(state, doing);
        }
    }

    /** Starts emergency release when a room it reaches runs low; ends it once they are all full. */
    private void updateEmergency(List<AirRoute> rooms) {
        boolean low = false;
        boolean notFull = false;
        for (AirRoute route : rooms) {
            low |= route.room.o2Pressure() < Tuning.STORAGE_TANK_EMERGENCY_PRESSURE;
            notFull |= route.room.pressure() < 1.0 - 1.0E-6;
        }
        if (low) {
            emergencyActive = true;
        }
        if (!notFull || air <= 1.0E-9) {
            emergencyActive = false;
        }
    }

    /** One tick's release into the rooms it reaches. Returns whether any air went out. */
    private boolean release(ServerLevel level, List<AirRoute> rooms) {
        if (rooms.isEmpty() || air <= 1.0E-9) {
            return false;
        }
        double share = co2Share();
        double out = AirRoute.feed(level, rooms, Math.min(Tuning.STORAGE_TANK_RELEASE_PER_TICK, air), 1.0, 1.0, share);
        if (out <= 0.0) {
            return false;
        }
        air -= out;
        co2 = Math.max(0.0, co2 - out * share);
        if (air < 1.0E-9) {
            air = 0.0;
            co2 = 0.0;
        }
        setChanged();
        return true;
    }

    /**
     * One tick's pumping: the room in front of the gauge, and every room the supply vents of its intake
     * ducts face (each vent letting only so much through a tick).
     * Returns whether any air came in.
     */
    private boolean pump(ServerLevel level, BlockPos pos) {
        double space = space();
        if (space <= 1.0E-9) {
            return false;
        }
        long now = level.getGameTime();
        List<AirRoute> sources = new ArrayList<>(2);
        AirSpace front = AirSpaces.trackedAt(level, pos.relative(getBlockState().getValue(StorageTankBlock.FACING)));
        if (front != null && !front.isDead() && front.air() > 1.0E-9) {
            AirRoute.to(sources, front).direct = true;
        }
        for (BlockPos ventPos : inputVents) {
            if (level.isLoaded(ventPos) && level.getBlockEntity(ventPos) instanceof SupplyVentBlockEntity vent) {
                AirSpace room = AirSpaces.trackedAt(level, vent.front());
                if (room != null && !room.isDead() && room.air() > 1.0E-9) {
                    AirRoute.to(sources, room).vents.add(vent);
                }
            }
        }
        sources.removeIf(route -> route.way(now) <= 0.0);
        if (sources.isEmpty()) {
            return false;
        }
        if (!energy.consume(Tuning.STORAGE_TANK_PUMP_COST_PER_TICK)) {
            noPower = true;
            return false;
        }
        double left = Math.min(Tuning.STORAGE_TANK_PUMP_PER_TICK, space);
        double total = 0.0;
        for (int i = 0; i < sources.size() && left > 1.0E-9; i++) {
            AirRoute route = sources.get(i);
            double share = route.room.co2Fraction();
            double offer = Math.min(left / (sources.size() - i), route.way(now));
            double taken = AirSpaces.takeAir(level, route.room, offer);
            route.through(now, taken);
            air += taken;
            co2 = Math.min(air, co2 + taken * share);
            left -= taken;
            total += taken;
        }
        setChanged();
        return total > 0.0;
    }

    /** Takes in air from a generator, {@code co2Share} of it CO2. Returns how much it had room for. */
    public double store(double amount, double co2Share) {
        double taken = Math.min(amount, space());
        if (taken <= 0.0) {
            return 0.0;
        }
        air += taken;
        co2 = Math.min(air, co2 + taken * co2Share);
        setChanged();
        return taken;
    }

    /**
     * Lets up to {@code amount} of its air out to whoever asked (an airlock controller filling its
     * room). Returns how much came out; its CO2 share is {@link #co2Share()} as it was before.
     */
    public double draw(double amount) {
        double out = Math.min(amount, air);
        if (out <= 0.0) {
            return 0.0;
        }
        double share = co2Share();
        air -= out;
        co2 = Math.max(0.0, Math.min(air, co2 - out * share));
        if (air < 1.0E-9) {
            air = 0.0;
            co2 = 0.0;
        }
        setChanged();
        return out;
    }

    // --- As a gas handler: an air tank, so oxygen and CO2 only ---

    @Override
    public com.redplanet.gas.Gas kind() {
        return com.redplanet.gas.Gas.O2;
    }

    @Override
    public GasStack contents() {
        return GasStack.ofAir(air, co2);
    }

    @Override
    public double capacity() {
        return Tuning.STORAGE_TANK_CAPACITY;
    }

    @Override
    public double insert(GasStack stack, boolean simulate) {
        double total = stack.total();
        if (total <= 0.0 || !com.redplanet.gas.GasHandler.allOf(stack, com.redplanet.gas.Gas.O2)) {
            return 0.0;
        }
        return simulate ? Math.min(total, space()) : store(total, stack.co2() / total);
    }

    @Override
    public GasStack extract(double amount, boolean simulate) {
        double share = co2Share();
        double out = simulate ? Math.min(amount, air) : draw(amount);
        return out <= 0.0 ? GasStack.EMPTY : GasStack.ofAir(out, out * share);
    }

    /** What a face shows of it as a gas handler, as that face's gas setting says. */
    public @Nullable com.redplanet.gas.GasHandler gas(@Nullable Direction side) {
        return com.redplanet.gas.GasHandler.onFace(this, sides, side);
    }

    /** How much more air it can hold. */
    public double space() {
        return Math.max(0.0, Tuning.STORAGE_TANK_CAPACITY - air);
    }

    // --- The rooms it reaches ---

    /**
     * Finds the rooms touching its faces (both halves'), making a room of any closed space nobody has
     * fed, and its vents. A face of the upper half has the same setting as that face of the lower.
     */
    private void findRooms(ServerLevel level, BlockPos pos) {
        LongArrayList cells = new LongArrayList(10);
        vents.clear();
        inputVents.clear();
        Direction gauge = getBlockState().getValue(StorageTankBlock.FACING);
        foundFacing = gauge;
        BlockState aboveState = level.getBlockState(pos.above());
        boolean tall = aboveState.getBlock() instanceof StorageTankBlock && StorageTankBlock.isUpper(aboveState);
        for (int half = 0; half < (tall ? 2 : 1); half++) {
        BlockPos part = half == 0 ? pos : pos.above();
        for (Direction side : Direction.values()) {
            if (tall && ((half == 0 && side == Direction.UP) || (half == 1 && side == Direction.DOWN))) {
                continue; // its own other half
            }
            BlockPos cell = part.relative(side);
            if (!level.hasChunkAt(cell)) {
                continue;
            }
            BlockState neighbour = level.getBlockState(cell);
            if (DuctNetworks.isDuct(neighbour)) {
                // Its gas setting on that face: output lets air out down the duct, input pumps back
                // through its supply vents, both does both, disconnected (or a cut duct) neither.
                if (!DuctNetworks.joined(level, part, side)) {
                    continue;
                }
                MachineSides.Mode gas = sides.get(MachineSides.Resource.GAS, side);
                for (BlockPos vent : DuctNetworks.get(level, cell).vents()) {
                    if (gas.givesOut() && !vents.contains(vent)) {
                        vents.add(vent);
                    }
                    if (gas.takesIn() && !inputVents.contains(vent)) {
                        inputVents.add(vent);
                    }
                }
            } else if (SealedRoomCheck.carriesAir(neighbour) && AirSpaces.roomAt(level, cell) != null) {
                cells.add(cell.asLong());
            }
        }
        }
        for (BlockPos vent : vents) {
            if (level.isLoaded(vent) && level.getBlockEntity(vent) instanceof SupplyVentBlockEntity supply) {
                supply.room(level);
            }
        }
        fedCells = cells;
    }

    /** The sealed rooms it can let air into, each once, with how the air gets there. */
    private List<AirRoute> rooms(ServerLevel level) {
        List<AirRoute> rooms = new ArrayList<>(2);
        if (fedCells == null) {
            return rooms;
        }
        for (long cell : fedCells) {
            AirSpace room = AirSpaces.trackedAt(level, BlockPos.of(cell));
            if (room != null && !room.leaking() && !room.isDead()) {
                AirRoute.to(rooms, room).direct = true;
            }
        }
        for (BlockPos pos : vents) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SupplyVentBlockEntity vent) {
                AirSpace room = vent.trackedRoom(level);
                if (room != null) {
                    AirRoute.to(rooms, room).vents.add(vent);
                }
            }
        }
        return rooms;
    }

    // --- Looks and clients ---

    /** Sets the gauge and light, and sends clients and comparators what changed. */
    private void updateLooks(BlockState state, StorageTankBlock.Action doing) {
        if (level == null || isRemoved() || !(level.getBlockState(worldPosition).getBlock() instanceof StorageTankBlock)) {
            return;
        }
        int quarters = air <= 1.0E-6 ? 0 : Mth.clamp((int) Math.ceil(fraction() * 4.0 - 1.0E-6), 1, 4);
        if (state.getValue(StorageTankBlock.FILL) != quarters || state.getValue(StorageTankBlock.ACTION) != doing) {
            level.setBlock(worldPosition, state.setValue(StorageTankBlock.FILL, quarters)
                    .setValue(StorageTankBlock.ACTION, doing), Block.UPDATE_CLIENTS);
        }
        // The light is on the upper half's top.
        BlockState upper = level.getBlockState(worldPosition.above());
        if (upper.getBlock() instanceof StorageTankBlock && StorageTankBlock.isUpper(upper)
                && (upper.getValue(StorageTankBlock.ACTION) != doing || upper.getValue(StorageTankBlock.FILL) != quarters)) {
            level.setBlock(worldPosition.above(), upper.setValue(StorageTankBlock.FILL, quarters)
                    .setValue(StorageTankBlock.ACTION, doing), Block.UPDATE_CLIENTS);
        }
        int signal = comparatorSignal();
        if (signal != sentSignal) {
            sentSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        int fill = (int) Math.round(fraction() * 1000.0);
        int co2Now = (int) Math.round(co2Share() * 10000.0);
        int power = energy.getEnergyStored() / 20;
        if (fill != sentFill || co2Now != sentCo2 || power != sentEnergy || noPower != sentNoPower) {
            sentNoPower = noPower;
            sentFill = fill;
            sentCo2 = co2Now;
            sentEnergy = power;
            sync();
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** From the settings screen, checked by the packet handler. */
    public void configure(int mode, int redstone, boolean emergency) {
        this.mode = Mth.clamp(mode, 0, MODE_COUNT - 1);
        this.redstone = Mth.clamp(redstone, 0, MODE_COUNT - 1);
        this.emergency = emergency;
        if (!emergency) {
            emergencyActive = false;
        }
        setChanged();
        sync();
    }

    // --- Read by the screen, tooltips and comparators ---

    public double air() {
        return air;
    }

    /** How full it is, from 0 to 1. */
    public double fraction() {
        return Mth.clamp(air / Tuning.STORAGE_TANK_CAPACITY, 0.0, 1.0);
    }

    /** How much of its air is CO2, as a fraction. */
    public double co2Share() {
        return air <= 1.0E-9 ? 0.0 : Mth.clamp(co2 / air, 0.0, 1.0);
    }

    public int mode() {
        return mode;
    }

    public int redstone() {
        return redstone;
    }

    public boolean emergency() {
        return emergency;
    }

    public boolean emergencyActive() {
        return emergencyActive;
    }

    public boolean noPower() {
        return noPower;
    }

    public int energyStored() {
        return energy.getEnergyStored();
    }

    public int comparatorSignal() {
        return air <= 1.0E-6 ? 0 : Math.max(1, (int) Math.floor(fraction() * 15.0));
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putDouble("air", air);
        tag.putDouble("co2", co2);
        tag.putInt("mode", mode);
        tag.putInt("redstone", redstone);
        tag.putBoolean("emergency", emergency);
        tag.putBoolean("emergency_active", emergencyActive);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        energy.setStored(tag.getInt("energy"));
        air = Mth.clamp(tag.getDouble("air"), 0.0, Tuning.STORAGE_TANK_CAPACITY);
        co2 = Mth.clamp(tag.getDouble("co2"), 0.0, air);
        mode = Mth.clamp(tag.getInt("mode"), 0, MODE_COUNT - 1);
        redstone = Mth.clamp(tag.getInt("redstone"), 0, MODE_COUNT - 1);
        emergency = tag.getBoolean("emergency");
        emergencyActive = emergency && tag.getBoolean("emergency_active");
        noPower = tag.getBoolean("no_power");
    }

    /** What a client is sent: the settings, the air and the power. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putBoolean("no_power", noPower);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // --- The item keeps its air, like it keeps its power ---

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        GasStack stored = components.get(RedPlanetDataComponents.STORED_AIR.get());
        // One gas per tank: this is an air tank, so it keeps the air and nothing else.
        if (stored != null) {
            air = Mth.clamp(stored.air(), 0.0, Tuning.STORAGE_TANK_CAPACITY);
            co2 = Mth.clamp(stored.co2(), 0.0, air);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (air > 1.0E-6) {
            components.set(RedPlanetDataComponents.STORED_AIR.get(), GasStack.ofAir(air, co2));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("air");
        tag.remove("co2");
    }
}

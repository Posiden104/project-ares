package com.redplanet.beacon;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.SolarPanelBlockEntity;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A signal beacon's power: the transmitter draws {@link Tuning#SIGNAL_BEACON_DRAW} FE a tick while it
 * has a mast to broadcast from, out of a small battery.
 *
 * <p>Solar cells at the top of the mast charge the battery: up to {@link Tuning#SIGNAL_BEACON_SOLAR_PEAK}
 * FE a tick in a clear midday sun, falling with the sun like a solar panel's. In full sun that runs
 * the transmitter with plenty over; in low sun it is not enough, and the battery makes up the rest. A
 * battery filled during the day runs it to about midnight ({@link Tuning#SIGNAL_BEACON_BUFFER}). A
 * cable can feed it too, for a beacon that never goes dark.
 *
 * <p>Out of power, it stops broadcasting: {@link SignalBeacons} shows it to nobody.
 */
public class SignalBeaconBlockEntity extends PoweredBlockEntity {
    /** How often it re-reads its mast and the sun. */
    private static final int CHECK_INTERVAL = 20;

    private final MachineEnergy energy = new MachineEnergy(Tuning.SIGNAL_BEACON_BUFFER,
            Tuning.SIGNAL_BEACON_MAX_INPUT, 0, this::setChanged);
    /** The range its mast gives, as of the last check: 0 without a mast. */
    private int range = -1;
    /** What its cells make each tick, as of the last check. */
    private int solar;
    /** Whether it broadcast on its last tick. */
    private boolean powered;

    public SignalBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.SIGNAL_BEACON.get(), pos, state);
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public IEnergyStorage energy() {
        return energy;
    }

    /** Whether it is broadcasting: a mast, and the power to run the transmitter. */
    public boolean powered() {
        return powered;
    }

    /** What its solar cells make each tick now. */
    public int solar() {
        return solar;
    }

    /** Fills the battery, for a beacon placed by world generation (the crashed ship's). */
    public void charge() {
        energy.setStored(energy.getMaxEnergyStored());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SignalBeaconBlockEntity beacon) {
        if (beacon.range < 0 || Math.floorMod(level.getGameTime() + pos.asLong(), CHECK_INTERVAL) == 0) {
            beacon.range = SignalBeaconBlock.range(level, pos);
            BlockPos top = SignalBeaconBlock.mastTop(level, pos);
            beacon.solar = (int) Math.floor(SolarPanelBlockEntity.outputAt(level, top)
                    * Tuning.SIGNAL_BEACON_SOLAR_PEAK / Tuning.SOLAR_PEAK_PER_TICK);
        }
        if (beacon.solar > 0) {
            beacon.energy.generate(beacon.solar);
        }
        boolean powered = beacon.range > 0 && beacon.energy.consume(Tuning.SIGNAL_BEACON_DRAW);
        if (powered != beacon.powered) {
            beacon.powered = powered;
            beacon.setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("powered", powered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setStored(tag.getInt("energy"));
        powered = tag.getBoolean("powered");
    }
}

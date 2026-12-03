package com.redplanet.habitat;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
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
import org.jetbrains.annotations.Nullable;

/**
 * What a wall air monitor last read, and its redstone setting.
 *
 * <p>Reads its own cell twice a second; the reading goes to clients only when it changes.
 */
public class AirMonitorBlockEntity extends BlockEntity {
    private static final int READ_INTERVAL = 10;

    /** The readings the redstone signal can follow. */
    public static final int SIGNAL_O2 = 0;
    public static final int SIGNAL_TOTAL = 1;
    /** The CO2 share; the threshold is then whole percent of CO2. */
    public static final int SIGNAL_CO2 = 2;
    /** No signal at all, whatever it reads: a monitor that only shows the air. */
    public static final int SIGNAL_OFF = 3;
    public static final int SIGNAL_COUNT = 4;

    /** The reading, in the units {@link com.redplanet.network.OxygenSyncPayload} uses. */
    private int pressure;
    private int o2;
    private int co2;
    private boolean enclosed;
    private boolean atmosphere;
    private int volume;
    /** Its room is losing air through a hole. */
    private boolean leaking;

    /** Which reading the signal follows. */
    private int signal = SIGNAL_O2;
    /** The threshold, in whole percent. */
    private int threshold = 70;
    /** On when the reading is above the threshold, rather than below. */
    private boolean above;

    public AirMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.AIR_MONITOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirMonitorBlockEntity monitor) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), READ_INTERVAL) != 0) {
            return;
        }
        AirReading air = AirSpaces.read((ServerLevel) level, pos);
        if (air == null) {
            air = AirReading.OPEN;
        }
        int pressure = permille(air.pressure());
        int o2 = permille(air.o2Pressure());
        int co2 = (int) Math.round(air.co2Fraction() * 10000.0);
        boolean atmosphere = air == AirReading.ATMOSPHERE;
        if (pressure != monitor.pressure || o2 != monitor.o2 || co2 != monitor.co2 || air.enclosed() != monitor.enclosed
                || atmosphere != monitor.atmosphere || air.volume() != monitor.volume || air.leaking() != monitor.leaking) {
            monitor.leaking = air.leaking();
            monitor.pressure = pressure;
            monitor.o2 = o2;
            monitor.co2 = co2;
            monitor.enclosed = air.enclosed();
            monitor.atmosphere = atmosphere;
            monitor.volume = air.volume();
            monitor.changed();
        }
        monitor.updateSignal(state);
    }

    private static int permille(double fraction) {
        return (int) Math.round(Math.max(0.0, fraction) * 1000.0);
    }

    private void updateSignal(BlockState state) {
        boolean on = signalOn();
        if (state.getValue(AirMonitorBlock.POWERED) != on && level != null) {
            level.setBlock(worldPosition, state.setValue(AirMonitorBlock.POWERED, on), Block.UPDATE_ALL);
        }
    }

    private boolean signalOn() {
        if (signal == SIGNAL_OFF) {
            return false;
        }
        if (signal == SIGNAL_CO2) {
            // CO2 is kept in hundredths of a percent.
            return above ? co2 > threshold * 100 : co2 < threshold * 100;
        }
        int reading = signal == SIGNAL_TOTAL ? pressure : o2;
        int limit = threshold * 10;
        return above ? reading > limit : reading < limit;
    }

    /** From the settings screen, checked by the packet handler. */
    public void configure(int signal, int threshold, boolean above) {
        this.signal = Mth.clamp(signal, 0, SIGNAL_COUNT - 1);
        this.threshold = Mth.clamp(threshold, 0, 110);
        this.above = above;
        changed();
        updateSignal(getBlockState());
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- Read by the renderer and the screen ---

    public float pressure() {
        return pressure / 1000.0F;
    }

    public float o2Pressure() {
        return o2 / 1000.0F;
    }

    public float co2Fraction() {
        return co2 / 10000.0F;
    }

    public boolean enclosed() {
        return enclosed;
    }

    public boolean atmosphere() {
        return atmosphere;
    }

    public boolean leaking() {
        return leaking;
    }

    /** Close enough to the size limit that growing the room further could vent it. */
    public boolean nearSizeLimit() {
        return volume >= Tuning.SEAL_MAX_VOLUME * 0.9;
    }

    public int signal() {
        return signal;
    }

    public int threshold() {
        return threshold;
    }

    public boolean above() {
        return above;
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("signal", signal);
        tag.putInt("threshold", threshold);
        tag.putBoolean("above", above);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        signal = Mth.clamp(tag.getInt("signal"), 0, SIGNAL_COUNT - 1);
        threshold = tag.contains("threshold") ? Mth.clamp(tag.getInt("threshold"), 0, 110) : 70;
        above = tag.getBoolean("above");
        if (tag.contains("pressure")) {
            pressure = tag.getInt("pressure");
            o2 = tag.getInt("o2");
            co2 = tag.getInt("co2");
            enclosed = tag.getBoolean("enclosed");
            atmosphere = tag.getBoolean("atmosphere");
            volume = tag.getInt("volume");
            leaking = tag.getBoolean("leaking");
        }
    }

    /** What a client is sent: the settings and the latest reading. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putInt("pressure", pressure);
        tag.putInt("o2", o2);
        tag.putInt("co2", co2);
        tag.putBoolean("enclosed", enclosed);
        tag.putBoolean("atmosphere", atmosphere);
        tag.putInt("volume", volume);
        tag.putBoolean("leaking", leaking);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

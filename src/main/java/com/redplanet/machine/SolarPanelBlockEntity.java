package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.EnergyPush;
import com.redplanet.power.MachineEnergy;
import com.redplanet.weather.DustStorm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** A solar panel's buffer, its read of the sun, and its push to neighbours. */
public class SolarPanelBlockEntity extends BlockEntity {
    /** How often the panel re-reads the sky. The sun moves slowly; once a second is plenty. */
    private static final int SKY_CHECK_INTERVAL = 20;

    /** Takes nothing in; lets anything pull out, like the RTG. */
    private final MachineEnergy energy =
            new MachineEnergy(Tuning.SOLAR_BUFFER, 0, Tuning.SOLAR_PUSH_PER_TICK, this::setChanged);

    /** Output per tick as of the last sky check; -1 until the first one. */
    private int output = -1;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.SOLAR_PANEL.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity panel) {
        // Offset by position so a field of panels does not all check on the same tick.
        if (panel.output < 0 || Math.floorMod(level.getGameTime() + pos.asLong(), SKY_CHECK_INTERVAL) == 0) {
            panel.output = outputAt(level, pos);
            boolean generating = panel.output > 0;
            if (state.getValue(SolarPanelBlock.GENERATING) != generating) {
                level.setBlock(pos, state.setValue(SolarPanelBlock.GENERATING, generating), Block.UPDATE_ALL);
            }
        }
        if (panel.output > 0) {
            panel.energy.generate(panel.output);
        }
        EnergyPush.toNeighbours(level, pos, panel.energy, Tuning.SOLAR_PUSH_PER_TICK);
    }

    /**
     * What a panel here makes per tick right now: full output at midday, tapering through dawn and
     * dusk, nothing at night or with anything above it.
     *
     * <p>Read from the level's sky darkness, which vanilla recomputes on the server every tick from the
     * time of day and weather — 0 at noon, 11 at midnight. Reading that rather than the clock means
     * anything that darkens the sky darkens the panels too. Dust storms then take their own share
     * ({@link Tuning#STORM_SOLAR_PENALTY}) on top.
     */
    public static int outputAt(Level level, BlockPos pos) {
        if (!level.dimensionType().hasSkyLight() || !level.canSeeSky(pos.above())) {
            return 0;
        }
        int darkness = level.getSkyDarken();
        float sun = Tuning.SOLAR_PEAK_PER_TICK * (11 - darkness) / 11.0F;
        float dust = 1.0F - Tuning.STORM_SOLAR_PENALTY * DustStorm.intensity(level);
        return Math.max(0, Math.round(sun * dust));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setStored(tag.getInt("energy"));
    }
}

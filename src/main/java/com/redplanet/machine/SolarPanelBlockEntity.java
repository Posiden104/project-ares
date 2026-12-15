package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import com.redplanet.power.PowerNetworks;
import com.redplanet.weather.DustStorm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A solar panel's buffer, its read of the sun, the dust settling on it, and its share of the power
 * network it belongs to.
 *
 * <p>Panels are conduits ({@link PowerNetworks}): a field of touching panels is one network, and so is a
 * panel joined to cables. Its power goes to every machine, battery or cable the network touches, pooled
 * once a tick by the network's first panel.
 *
 * <p>Under a glass roof (sky light still reaching it, but no open sky) a panel makes a little less
 * ({@link Tuning#SOLAR_GLASS_FACTOR}). Inside a pressurised room no dust reaches it at all; let the room's
 * air out and the dust that comes in with the outside covers it at once. Standing straight on regolith, a
 * panel out in the open gathers dust {@link Tuning#SOLAR_DUST_GROUND_MULTIPLIER}x as fast; a solar
 * scaffold keeps it off the ground.
 */
public class SolarPanelBlockEntity extends PoweredBlockEntity {
    /** How often the panel re-reads the sky. The sun moves slowly; once a second is plenty. */
    private static final int SKY_CHECK_INTERVAL = 20;

    /** Takes nothing in; lets anything pull out, like the RTG. */
    private final MachineEnergy energy =
            new MachineEnergy(Tuning.SOLAR_BUFFER, 0, Tuning.SOLAR_PUSH_PER_TICK, this::setChanged);

    /** Output per tick as of the last sky check; -1 until the first one. */
    private int output = -1;

    /** Whether the panel had open sky above it at the last check. Dust only settles under open sky. */
    private boolean exposed;

    /** Whether it was under glass in a pressurised room at the last check: dust cannot reach it there. */
    private boolean sheltered;

    /** Ticks of dust settled toward the next level. */
    private int dustProgress;

    /** The sun on the panel as a percentage of clear midday, before dust. Synced for the tooltips. */
    private int sunPercent;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.SOLAR_PANEL.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    /** The buffer itself, for the network's pooled push. */
    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    /** Sets the buffer outright, for the network sharing its stored power evenly across a field. */
    public void setBuffered(int amount) {
        if (energy.getEnergyStored() != amount) {
            energy.setStored(amount);
            setChanged();
        }
    }

    /** What the panel makes per tick right now, dust and all. On the client, as last synced. */
    public int output() {
        return Math.max(0, output);
    }

    /**
     * How strong the sun on it is, as a percentage of a clear midday: open sky, time of day and storm,
     * but not dust. On the client, as last synced.
     */
    public int sunPercent() {
        return sunPercent;
    }

    /** Wiped clean by a player. */
    public void clean() {
        dustProgress = 0;
        output = -1; // re-read at once, so the output jumps back on the next tick
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity panel) {
        int dust = state.getValue(SolarPanelBlock.DUST);

        // Offset by position so a field of panels does not all check on the same tick.
        if (panel.output < 0 || Math.floorMod(level.getGameTime() + pos.asLong(), SKY_CHECK_INTERVAL) == 0) {
            boolean open = level.dimensionType().hasSkyLight() && level.canSeeSky(pos.above());
            boolean sheltered = !open && underGlass(level, pos) && pressurised(level, pos.above());
            if (panel.sheltered && !sheltered && !open && dust < Tuning.SOLAR_DUST_MAX) {
                // The room it was safe in lost its air: the dust blows straight in over it.
                dust = Tuning.SOLAR_DUST_MAX;
                state = state.setValue(SolarPanelBlock.DUST, dust);
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                panel.dustProgress = 0;
            }
            panel.sheltered = sheltered;
            panel.exposed = open || underGlass(level, pos) && !sheltered;
            boolean tracked = SolarTrackerBlock.under(level, pos);
            if (tracked) {
                state = track(level, pos, state);
            }
            float clean = outputAt(level, pos) * peak(state) / Tuning.SOLAR_PEAK_PER_TICK;
            int output = Math.round(clean * (1.0F - Tuning.SOLAR_DUST_PENALTY * dust));
            if (tracked && output > 0) {
                output += SolarTrackerBlock.BONUS;
            }
            int sun = Math.round(clean * 100.0F / peak(state));
            boolean changed = output != panel.output || sun != panel.sunPercent;
            panel.output = output;
            panel.sunPercent = sun;
            if (changed) {
                // Tooltips read these; they only change as the sun moves, so this is rare.
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
            boolean generating = panel.output > 0;
            if (state.getValue(SolarPanelBlock.GENERATING) != generating) {
                state = state.setValue(SolarPanelBlock.GENERATING, generating);
                // Clients only: nothing around a panel cares about this property.
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }
        }

        if (panel.exposed && dust < Tuning.SOLAR_DUST_MAX) {
            int settling = 1 + (int) (DustStorm.intensity(level) * Tuning.SOLAR_DUST_STORM_MULTIPLIER);
            if (onGround(level, pos)) {
                settling *= Tuning.SOLAR_DUST_GROUND_MULTIPLIER;
            }
            // A panel with a dust shield turns most of it away; the share left settles in whole ticks.
            float rate = state.getBlock() instanceof SolarPanelBlock block ? block.dustRate() : 1.0F;
            if (rate < 1.0F) {
                settling = Math.round(settling * rate) + (level.random.nextFloat() < (settling * rate) % 1.0F ? 1 : 0);
            }
            panel.dustProgress += settling;
            if (panel.dustProgress >= Tuning.SOLAR_DUST_TICKS_PER_LEVEL) {
                panel.dustProgress = 0;
                level.setBlock(pos, state.setValue(SolarPanelBlock.DUST, dust + 1), Block.UPDATE_CLIENTS);
                panel.output = -1;
            }
            panel.setChanged();
        }

        if (panel.output > 0) {
            panel.energy.generate(panel.output);
        }
        PowerNetworks.pushSolar(level, pos, PowerNetworks.get(level, pos));
    }

    /** The panel's clear-midday output, from its block: a basic panel's or a multi-junction panel's. */
    private static int peak(BlockState state) {
        return state.getBlock() instanceof SolarPanelBlock block ? block.peak() : Tuning.SOLAR_PEAK_PER_TICK;
    }

    /**
     * Turns a panel on a tracker to the sun: tilted east or west, or lying flat at midday. Returns the
     * state as it now is.
     */
    private static BlockState track(Level level, BlockPos pos, BlockState state) {
        net.minecraft.core.Direction aim = SolarTrackerBlock.aim(level);
        BlockState turned = aim == null
                ? state.setValue(SolarPanelBlock.FRAMED, false)
                : state.setValue(SolarPanelBlock.FRAMED, true).setValue(SolarPanelBlock.FACING, aim);
        if (turned != state) {
            // Neighbours too: a cable beside it meets a flat panel differently from a tilted one.
            level.setBlock(pos, turned, Block.UPDATE_ALL);
        }
        return turned;
    }

    /**
     * What a clean panel here makes per tick right now: full output at midday, tapering through dawn
     * and dusk, nothing at night or with anything above it.
     *
     * <p>Read from the level's sky darkness, which vanilla recomputes on the server every tick from the
     * time of day and weather — 0 at noon, 11 at midnight. Reading that rather than the clock means
     * anything that darkens the sky darkens the panels too. Dust storms then take their own share
     * ({@link Tuning#STORM_SOLAR_PENALTY}) on top.
     */
    public static float outputAt(Level level, BlockPos pos) {
        if (!level.dimensionType().hasSkyLight()) {
            return 0;
        }
        float roof;
        if (level.canSeeSky(pos.above())) {
            roof = 1.0F;
        } else if (underGlass(level, pos)) {
            roof = Tuning.SOLAR_GLASS_FACTOR;
        } else {
            return 0;
        }
        int darkness = level.getSkyDarken();
        float sun = Tuning.SOLAR_PEAK_PER_TICK * (11 - darkness) / 11.0F;
        float storm = 1.0F - Tuning.STORM_SOLAR_PENALTY * DustStorm.intensity(level);
        // On Vanguard, Vermillion hides the sun once a day.
        float eclipse = 1.0F - com.redplanet.environment.Eclipse.shade(level, 1.0F);
        return Math.max(0.0F, sun * storm * roof * eclipse);
    }

    /**
     * Whatever is over it lets the whole sky's light through, without being open sky: glass. Sky light
     * passes glass undimmed, while anything solid would cut it.
     */
    private static boolean underGlass(Level level, BlockPos pos) {
        return !level.canSeeSky(pos.above())
                && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos.above()) >= 15;
    }

    /** Whether the air over it is a room with air in it (thin or better). */
    private static boolean pressurised(Level level, BlockPos above) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return false;
        }
        com.redplanet.habitat.AirReading air = com.redplanet.habitat.AirSpaces.read(server, above);
        return air != null && air.enclosed() && (air.breathable() || air.thin());
    }

    /** Standing straight on the planet's loose ground, which the wind keeps throwing up over it. */
    private static boolean onGround(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(com.redplanet.block.RedPlanetBlocks.REGOLITH.get())
                || below.is(com.redplanet.block.RedPlanetBlocks.LOOSE_REGOLITH.get())
                || below.is(com.redplanet.block.RedPlanetBlocks.SCORCHED_REGOLITH.get());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("dust_progress", dustProgress);
        tag.putBoolean("sheltered", sheltered);
    }

    /**
     * Reads each key only if present: the client's update carries just the output and sun, and
     * comes through this same method.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) {
            energy.setStored(tag.getInt("energy"));
        }
        if (tag.contains("dust_progress")) {
            dustProgress = tag.getInt("dust_progress");
            sheltered = tag.getBoolean("sheltered");
        }
        if (tag.contains("output")) {
            output = tag.getInt("output");
            sunPercent = tag.getInt("sun");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("output", Math.max(0, output));
        tag.putInt("sun", sunPercent);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

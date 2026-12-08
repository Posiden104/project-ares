package com.redplanet.machine.tier2;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.habitat.AirReading;
import com.redplanet.habitat.AirSpaces;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.ArrayList;
import java.util.List;

/**
 * What the tier 2 machines need on top of power: a pressurized room and coolant.
 *
 * <p><b>Air.</b> Every open space touching either block must be a sealed room at
 * {@link Tuning#TIER2_MIN_PRESSURE} or better, and at least one must touch it. Faces against walls or
 * other blocks do not count, so a machine can stand against the habitat's outer wall. Off an airless
 * world there is always air. Checked once a second, since reading a room it has not seen can mean a
 * flood fill.
 *
 * <p><b>Coolant.</b> A water tank filled by pipe or bucket. Each working tick boils off a little:
 * {@code 1} mB every {@link Tuning#TIER2_COOLANT_TICKS_PER_MB} ticks of work.
 */
public final class Tier2Support {
    /** The machine's state, for the screens and tooltips. */
    public static final int OK = 0;
    public static final int NO_AIR = 1;
    public static final int NO_COOLANT = 2;

    /** A tier 2 machine's block entity. */
    public interface Holder {
        Tier2Support support();
    }

    private final FluidTank coolant;
    private boolean pressurized;
    private long nextAirCheck;
    /** Working ticks since coolant was last taken. */
    private int heat;

    public Tier2Support(Runnable changed) {
        this.coolant = new FluidTank(Tuning.TIER2_COOLANT_TANK, stack -> stack.is(Fluids.WATER)) {
            @Override
            protected void onContentsChanged() {
                changed.run();
            }
        };
    }

    public FluidTank coolant() {
        return coolant;
    }

    /** Whether the room was pressurized at the last check. Synced to clients. */
    public boolean pressurized() {
        return pressurized;
    }

    /** {@link #OK}, or why it cannot work now. Call once a tick, on the server. */
    public int check(ServerLevel level, BlockPos head, BlockState state) {
        if (level.getGameTime() >= nextAirCheck) {
            nextAirCheck = level.getGameTime() + 20;
            pressurized = pressurized(level, head, state);
        }
        if (!pressurized) {
            return NO_AIR;
        }
        return coolant.isEmpty() ? NO_COOLANT : OK;
    }

    /** A tick of work: boils off coolant. */
    public void worked() {
        if (++heat >= Tuning.TIER2_COOLANT_TICKS_PER_MB) {
            heat = 0;
            coolant.drain(1, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** Whether the spaces around both blocks are sealed rooms with enough air in them. */
    /**
     * Whether every open space touching the machine's two blocks is a sealed room at
     * {@link Tuning#TIER2_MIN_PRESSURE} or better, with at least one touching it. Reads the rooms afresh.
     */
    public static boolean pressurized(ServerLevel level, BlockPos head, BlockState state) {
        if (!RedPlanetDimensions.isAirless(level.dimension())) {
            return true;
        }
        BlockPos tail = head.relative(LongMachineBlock.tailDirection(state.getValue(LongMachineBlock.FACING)));
        boolean touchesRoom = false;
        for (BlockPos part : new BlockPos[] {head, tail}) {
            for (Direction side : Direction.values()) {
                AirReading reading = AirSpaces.read(level, part.relative(side));
                if (reading == null) {
                    continue; // solid: a wall, the floor, the machine's own other half
                }
                if (!reading.enclosed() || reading.leaking() || reading.pressure() < Tuning.TIER2_MIN_PRESSURE - 1.0E-9) {
                    return false;
                }
                touchesRoom = true;
            }
        }
        return touchesRoom;
    }

    /** The look-at lines: air and coolant. */
    public List<Component> lookLines() {
        List<Component> lines = new ArrayList<>(2);
        lines.add(Component.translatable(pressurized ? "tooltip.redplanet.tier2.pressurized" : "tooltip.redplanet.tier2.no_air")
                .withStyle(pressurized ? ChatFormatting.GRAY : ChatFormatting.RED));
        lines.add(Component.translatable("tooltip.redplanet.tier2.coolant", coolant.getFluidAmount(), coolant.getCapacity())
                .withStyle(coolant.isEmpty() ? ChatFormatting.RED : ChatFormatting.AQUA));
        return lines;
    }

    // --- Saving and syncing ---

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("coolant", coolant.writeToNBT(registries, new CompoundTag()));
        tag.putBoolean("pressurized", pressurized);
        tag.putInt("heat", heat);
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("coolant")) {
            coolant.readFromNBT(registries, tag.getCompound("coolant"));
        }
        pressurized = tag.getBoolean("pressurized");
        heat = tag.getInt("heat");
    }
}

package com.redplanet.machine.water;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasPorts;
import com.redplanet.gas.GasStack;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The electrolyzer: splits water into oxygen and hydrogen with power. One bucket makes
 * {@link Tuning#ELECTROLYZER_O2_PER_BUCKET} blocks of oxygen and twice that of hydrogen.
 *
 * <p>Water comes in through its fluid faces (from a pipe) or from a bucket. Hydrogen goes out of its
 * back, oxygen out of every other face, into ducts, tanks, or Mekanism's tubes; a duct on the back
 * carries hydrogen, a duct anywhere else carries air. It stops when it has nowhere to put either gas.
 */
public class ElectrolyzerBlockEntity extends WaterMachineBlockEntity {
    /** How often it pushes its gases out, in ticks. */
    private static final int PUSH_INTERVAL = 10;

    private double oxygen;
    private double hydrogen;

    public ElectrolyzerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.ELECTROLYZER.get(), pos, state,
                Tuning.ELECTROLYZER_COST_PER_TICK * 200, Tuning.ELECTROLYZER_COST_PER_TICK * 4, Tuning.ELECTROLYZER_TANK, 0);
        sides.fluids(MachineSides.INPUT_ONLY).gas(MachineSides.GENERATOR);
    }

    @Override
    protected String name() {
        return "electrolyzer";
    }

    private double perTickO2() {
        return Tuning.ELECTROLYZER_RATE * Tuning.ELECTROLYZER_O2_PER_BUCKET / 1000.0;
    }

    @Override
    protected String work(ServerLevel level) {
        if (level.getGameTime() % PUSH_INTERVAL == 0) {
            push(level);
        }
        double o2 = perTickO2();
        if (water.getFluidAmount() < Tuning.ELECTROLYZER_RATE) {
            return "no_water";
        }
        if (oxygen + o2 > Tuning.ELECTROLYZER_O2_BUFFER || hydrogen + 2 * o2 > 2 * Tuning.ELECTROLYZER_O2_BUFFER) {
            return "full";
        }
        if (!energy.consume(Tuning.ELECTROLYZER_COST_PER_TICK)) {
            return "no_power";
        }
        useWater(Tuning.ELECTROLYZER_RATE);
        oxygen += o2;
        hydrogen += 2 * o2;
        setChanged();
        return "working";
    }

    /** Offers each gas out of every face that gives it out. */
    private void push(ServerLevel level) {
        BlockState state = getBlockState();
        for (Direction side : Direction.values()) {
            if (!sides.get(MachineSides.Resource.GAS, side).givesOut()) {
                continue;
            }
            Gas kind = ElectrolyzerBlock.gasOut(state, side);
            double held = kind == Gas.H2 ? hydrogen : oxygen;
            if (held <= 1.0E-9) {
                continue;
            }
            double taken = GasPorts.offer(level, worldPosition, side, new GasStack(Map.of(kind, held)));
            if (taken > 0.0) {
                take(kind, taken);
            }
        }
    }

    private void take(Gas kind, double amount) {
        if (kind == Gas.H2) {
            hydrogen = Math.max(0.0, hydrogen - amount);
        } else {
            oxygen = Math.max(0.0, oxygen - amount);
        }
        setChanged();
    }

    /** What a face gives to anything that draws gas from it: its oxygen or its hydrogen, out only. */
    public @Nullable GasHandler gas(@Nullable Direction side) {
        if (side != null && !sides.get(MachineSides.Resource.GAS, side).givesOut()) {
            return null;
        }
        Gas kind = side == null ? Gas.O2 : ElectrolyzerBlock.gasOut(getBlockState(), side);
        return new GasHandler() {
            @Override
            public Gas kind() {
                return kind;
            }

            @Override
            public GasStack contents() {
                return new GasStack(Map.of(kind, kind == Gas.H2 ? hydrogen : oxygen));
            }

            @Override
            public double capacity() {
                return kind == Gas.H2 ? 2 * Tuning.ELECTROLYZER_O2_BUFFER : Tuning.ELECTROLYZER_O2_BUFFER;
            }

            @Override
            public double insert(GasStack stack, boolean simulate) {
                return 0.0;
            }

            @Override
            public GasStack extract(double amount, boolean simulate) {
                double out = Math.min(amount, kind == Gas.H2 ? hydrogen : oxygen);
                if (out <= 0.0) {
                    return GasStack.EMPTY;
                }
                if (!simulate) {
                    take(kind, out);
                }
                return new GasStack(Map.of(kind, out));
            }
        };
    }

    public double oxygen() {
        return oxygen;
    }

    public double hydrogen() {
        return hydrogen;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("oxygen", oxygen);
        tag.putDouble("hydrogen", hydrogen);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        oxygen = tag.getDouble("oxygen");
        hydrogen = tag.getDouble("hydrogen");
    }
}

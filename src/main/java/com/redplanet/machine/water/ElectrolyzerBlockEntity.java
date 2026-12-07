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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The electrolyzer: splits water into oxygen and hydrogen with power. One bucket makes
 * {@link Tuning#ELECTROLYZER_O2_PER_BUCKET} blocks of oxygen and twice that of hydrogen.
 *
 * <ul>
 *   <li>It holds water, oxygen and hydrogen in its own tanks, shown on its screen.
 *   <li>Each face gives out oxygen, hydrogen or nothing. By default hydrogen leaves by the back and
 *       oxygen by every other face; a wrench in config mode steps a face through the three.
 *   <li>Each gas has a dump mode, set on the screen: <b>keep</b> it (the electrolyzer stops when that
 *       tank is full), <b>dump the excess</b> (vent what goes over {@link Tuning#ELECTROLYZER_DUMP_EXCESS_AT}
 *       of the tank, so it never stops), or <b>dump it all</b> (vent whatever is not piped away).
 * </ul>
 */
public class ElectrolyzerBlockEntity extends WaterMachineBlockEntity implements MenuProvider {
    /** How often it pushes its gases out, in ticks. */
    private static final int PUSH_INTERVAL = 10;

    /** Dump modes, as saved and synced. */
    public static final int KEEP = 0;
    public static final int DUMP_EXCESS = 1;
    public static final int DUMP_ALL = 2;

    /** What a face gives out, as saved: the default for its place, oxygen, hydrogen, or nothing. */
    public static final byte FACE_DEFAULT = -1;
    public static final byte FACE_O2 = 0;
    public static final byte FACE_H2 = 1;
    public static final byte FACE_NONE = 2;

    /** Indices into {@link #data}. Gases are in hundredths of a block. */
    public static final int DATA_WATER = 0;
    public static final int DATA_WATER_CAPACITY = 1;
    public static final int DATA_O2 = 2;
    public static final int DATA_O2_CAPACITY = 3;
    public static final int DATA_H2 = 4;
    public static final int DATA_H2_CAPACITY = 5;
    public static final int DATA_ENERGY = 6;
    public static final int DATA_ENERGY_CAPACITY = 7;
    public static final int DATA_O2_MODE = 8;
    public static final int DATA_H2_MODE = 9;
    public static final int DATA_WORKING = 10;
    public static final int DATA_COUNT = 11;

    private double oxygen;
    private double hydrogen;
    private int o2Mode = KEEP;
    private int h2Mode = KEEP;
    private final byte[] faces = {FACE_DEFAULT, FACE_DEFAULT, FACE_DEFAULT, FACE_DEFAULT, FACE_DEFAULT, FACE_DEFAULT};
    private boolean lastWorking;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_WATER -> water.getFluidAmount();
                case DATA_WATER_CAPACITY -> water.getCapacity();
                case DATA_O2 -> (int) Math.round(oxygen * 100);
                case DATA_O2_CAPACITY -> (int) Math.round(o2Capacity() * 100);
                case DATA_H2 -> (int) Math.round(hydrogen * 100);
                case DATA_H2_CAPACITY -> (int) Math.round(h2Capacity() * 100);
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_ENERGY_CAPACITY -> energy.getMaxEnergyStored();
                case DATA_O2_MODE -> o2Mode;
                case DATA_H2_MODE -> h2Mode;
                case DATA_WORKING -> lastWorking ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public ElectrolyzerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.ELECTROLYZER.get(), pos, state,
                Tuning.ELECTROLYZER_COST_PER_TICK * 200, Tuning.ELECTROLYZER_COST_PER_TICK * 4, Tuning.ELECTROLYZER_TANK, 0);
        sides.fluids(MachineSides.INPUT_ONLY).gas(MachineSides.GENERATOR);
    }

    @Override
    protected String name() {
        return "electrolyzer";
    }

    private static double o2Capacity() {
        return Tuning.ELECTROLYZER_O2_BUFFER;
    }

    private static double h2Capacity() {
        return 2 * Tuning.ELECTROLYZER_O2_BUFFER;
    }

    private double perTickO2() {
        return Tuning.ELECTROLYZER_RATE * Tuning.ELECTROLYZER_O2_PER_BUCKET / 1000.0;
    }

    public ContainerData data() {
        return data;
    }

    // --- Faces ---

    /** What this face gives out: oxygen, hydrogen, or nothing (null). */
    public @Nullable Gas gasOut(Direction face) {
        return switch (faces[face.get3DDataValue()]) {
            case FACE_O2 -> Gas.O2;
            case FACE_H2 -> Gas.H2;
            case FACE_NONE -> null;
            default -> ElectrolyzerBlock.gasOut(getBlockState(), face);
        };
    }

    /** The wrench in config mode: oxygen, hydrogen, nothing, and round again. Returns the new setting. */
    public @Nullable Gas cycleFace(Direction face) {
        Gas now = gasOut(face);
        byte next = now == Gas.O2 ? FACE_H2 : now == Gas.H2 ? FACE_NONE : FACE_O2;
        faces[face.get3DDataValue()] = next;
        setChanged();
        if (level != null) {
            level.invalidateCapabilities(worldPosition);
            com.redplanet.habitat.DuctNetworks.invalidate(level, worldPosition);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
        return gasOut(face);
    }

    // --- Dump modes ---

    /** The screen's buttons: 0 steps oxygen's mode, 1 hydrogen's. */
    public void cycleMode(int which) {
        if (which == 0) {
            o2Mode = (o2Mode + 1) % 3;
        } else {
            h2Mode = (h2Mode + 1) % 3;
        }
        setChanged();
    }

    // --- Work ---

    @Override
    protected String work(ServerLevel level) {
        if (level.getGameTime() % PUSH_INTERVAL == 0) {
            push(level);
            vent();
        }
        String status = split();
        lastWorking = "working".equals(status);
        return status;
    }

    private String split() {
        double o2 = perTickO2();
        if (water.getFluidAmount() < Tuning.ELECTROLYZER_RATE) {
            return "no_water";
        }
        // A kept gas stops it when its tank is full; a dumped one is vented to make room.
        if ((o2Mode == KEEP && oxygen + o2 > o2Capacity()) || (h2Mode == KEEP && hydrogen + 2 * o2 > h2Capacity())) {
            return "full";
        }
        if (!energy.consume(Tuning.ELECTROLYZER_COST_PER_TICK)) {
            return "no_power";
        }
        useWater(Tuning.ELECTROLYZER_RATE);
        oxygen = Math.min(o2Capacity(), oxygen + o2);
        hydrogen = Math.min(h2Capacity(), hydrogen + 2 * o2);
        setChanged();
        return "working";
    }

    /** Lets out what the dump modes say, after the pipes and ducts have taken their share. */
    private void vent() {
        double o2Before = oxygen, h2Before = hydrogen;
        oxygen = vented(oxygen, o2Capacity(), o2Mode);
        hydrogen = vented(hydrogen, h2Capacity(), h2Mode);
        if (oxygen != o2Before || hydrogen != h2Before) {
            setChanged();
            if (level instanceof ServerLevel server && server.random.nextInt(3) == 0) {
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5,
                        2, 0.2, 0.0, 0.2, 0.01);
            }
        }
    }

    private static double vented(double held, double capacity, int mode) {
        return switch (mode) {
            case DUMP_ALL -> 0.0;
            case DUMP_EXCESS -> Math.min(held, capacity * Tuning.ELECTROLYZER_DUMP_EXCESS_AT);
            default -> held;
        };
    }

    /** Offers each gas out of every face that gives it out. */
    private void push(ServerLevel level) {
        for (Direction side : Direction.values()) {
            if (!sides.get(MachineSides.Resource.GAS, side).givesOut()) {
                continue;
            }
            Gas kind = gasOut(side);
            if (kind == null) {
                continue;
            }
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
        Gas kind = side == null ? Gas.O2 : gasOut(side);
        if (kind == null) {
            return null;
        }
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
                return kind == Gas.H2 ? h2Capacity() : o2Capacity();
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

    // --- Menu ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.redplanet.electrolyzer");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ElectrolyzerMenu(id, this);
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("oxygen", oxygen);
        tag.putDouble("hydrogen", hydrogen);
        tag.putInt("o2_mode", o2Mode);
        tag.putInt("h2_mode", h2Mode);
        tag.putByteArray("gas_faces", faces.clone());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("oxygen")) {
            oxygen = tag.getDouble("oxygen");
            hydrogen = tag.getDouble("hydrogen");
            o2Mode = Math.floorMod(tag.getInt("o2_mode"), 3);
            h2Mode = Math.floorMod(tag.getInt("h2_mode"), 3);
        }
        byte[] saved = tag.getByteArray("gas_faces");
        if (saved.length == 6) {
            System.arraycopy(saved, 0, faces, 0, 6);
        }
    }

    /** Clients are sent the face gases too, for the wrench's readout and the ducts' look. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putByteArray("gas_faces", faces.clone());
        return tag;
    }
}

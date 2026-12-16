package com.redplanet.machine.water;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasPorts;
import com.redplanet.gas.GasStack;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.habitat.SealedRoomCheck;
import com.redplanet.power.MachineSides;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Sabatier reactor: hydrogen and CO2 in, methane and water out, on power (CO2 + 4 H2 → CH4 + 2 H2O).
 *
 * <ul>
 *   <li><b>Hydrogen</b> comes in by its back: from an electrolyzer or hydrogen tank against it, or from
 *       the hydrogen tanks on a duct run joined there.
 *   <li><b>CO2</b> comes from the rooms touching its other faces, as a scrubber takes it, and, on the
 *       Red Planet, from the planet's own air when its front faces the open sky.
 *   <li><b>Methane</b> leaves by its top: into a methane tank or a methane generator against it, or the
 *       methane tanks on a duct run joined there.
 *   <li><b>Water</b>, half of what the electrolyzer split to make its hydrogen, goes into its own tank,
 *       which fluid pipes and buckets can take from.
 * </ul>
 */
public class SabatierReactorBlockEntity extends WaterMachineBlockEntity {
    /** How often it reacts and moves gas, in ticks; each time is this many ticks' worth. */
    private static final int INTERVAL = 10;

    private double hydrogen;
    private double methane;
    /** Water made but not yet a whole mB. */
    private double waterLeft;

    public SabatierReactorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.SABATIER_REACTOR.get(), pos, state,
                Tuning.SABATIER_COST_PER_TICK * 200, Tuning.SABATIER_COST_PER_TICK * 4, Tuning.SABATIER_TANK, 0);
        sides.fluids(MachineSides.GENERATOR);
    }

    @Override
    protected String name() {
        return "sabatier_reactor";
    }

    private Direction back() {
        return getBlockState().getValue(WaterMachineBlock.FACING).getOpposite();
    }

    private Direction front() {
        return getBlockState().getValue(WaterMachineBlock.FACING);
    }

    @Override
    protected String work(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), INTERVAL) != 0) {
            return currentStatus();
        }
        drawHydrogen(level);
        pushMethane(level);
        return react(level);
    }

    /** Between reactions the status stays as it was. */
    private String lastStatus = "idle";

    private String currentStatus() {
        return lastStatus;
    }

    private String react(ServerLevel level) {
        lastStatus = reactOnce(level);
        return lastStatus;
    }

    private String reactOnce(ServerLevel level) {
        double want = Tuning.SABATIER_CO2_PER_TICK * INTERVAL;
        want = Math.min(want, hydrogen / 4.0);
        if (want <= 1.0E-9) {
            return "no_hydrogen";
        }
        want = Math.min(want, Tuning.SABATIER_METHANE_BUFFER - methane);
        if (want <= 1.0E-9) {
            return "full";
        }
        if (water.getCapacity() - water.getFluidAmount() < 1) {
            return "full";
        }
        int cost = Tuning.SABATIER_COST_PER_TICK * INTERVAL;
        if (energy.getEnergyStored() < cost) {
            return "no_power";
        }
        double co2 = takeCo2(level, want);
        if (co2 <= 1.0E-9) {
            return "no_co2";
        }
        energy.consume(cost);
        hydrogen -= 4.0 * co2;
        methane += co2;
        waterLeft += co2 * Tuning.SABATIER_WATER_PER_CO2;
        int whole = (int) waterLeft;
        if (whole > 0) {
            waterLeft -= addWater(whole);
            waterLeft = Math.min(waterLeft, 1.0); // a full tank wastes the rest
        }
        setChanged();
        return "working";
    }

    /** Up to {@code want} blocks of CO2: from the rooms it touches first, then the planet's air. */
    private double takeCo2(ServerLevel level, double want) {
        double got = 0.0;
        for (AirSpace room : rooms(level)) {
            if (got >= want) {
                break;
            }
            got += AirSpaces.scrub(level, room, Math.min(want - got, room.co2()));
        }
        if (got < want && breathesOutside(level)) {
            got += Math.min(want - got, Tuning.SABATIER_INTAKE_CO2_PER_TICK * INTERVAL);
        }
        return got;
    }

    /** On Vermillion or in the Overworld with its front open to the sky: it draws the CO2 out of the air. */
    private boolean breathesOutside(ServerLevel level) {
        BlockPos intake = worldPosition.relative(front());
        boolean air = RedPlanetDimensions.RED_PLANET.equals(level.dimension())
                || net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension());
        return air && level.isLoaded(intake)
                && level.getBlockState(intake).isAir() && SealedRoomCheck.isOpenToSky(level, intake);
    }

    /** The rooms touching its faces, other than the hydrogen and methane faces, each once. */
    private List<AirSpace> rooms(ServerLevel level) {
        List<AirSpace> rooms = new ArrayList<>(2);
        for (Direction side : Direction.values()) {
            if (side == back() || side == Direction.UP) {
                continue;
            }
            AirSpace room = AirSpaces.trackedAt(level, worldPosition.relative(side));
            if (room != null && !room.isDead() && !rooms.contains(room)) {
                rooms.add(room);
            }
        }
        return rooms;
    }

    /** Fills its hydrogen store from whatever is on its back. */
    private void drawHydrogen(ServerLevel level) {
        double room = Tuning.SABATIER_HYDROGEN_BUFFER - hydrogen;
        if (room <= 1.0E-9) {
            return;
        }
        Direction back = back();
        BlockPos there = worldPosition.relative(back);
        if (!level.isLoaded(there)) {
            return;
        }
        List<GasHandler> sources = new ArrayList<>();
        if (DuctNetworks.isDuct(level.getBlockState(there))) {
            if (DuctNetworks.joined(level, worldPosition, back)) {
                for (BlockPos tankPos : DuctNetworks.get(level, there).gasTanks()) {
                    if (level.isLoaded(tankPos) && level.getCapability(GasHandler.BLOCK, tankPos, null) instanceof GasHandler tank
                            && tank.kind() == Gas.H2) {
                        sources.add(tank);
                    }
                }
            }
        } else {
            GasHandler next = GasPorts.neighbour(level, there, back.getOpposite(), Gas.H2);
            if (next != null) {
                sources.add(next);
            }
        }
        for (GasHandler source : sources) {
            if (room <= 1.0E-9) {
                break;
            }
            double got = source.extract(room, false).total();
            hydrogen += got;
            room -= got;
        }
        setChanged();
    }

    /** Offers its methane out of its top. */
    private void pushMethane(ServerLevel level) {
        if (methane <= 1.0E-9) {
            return;
        }
        double taken = GasPorts.offer(level, worldPosition, Direction.UP, new GasStack(Map.of(Gas.CH4, methane)));
        if (taken > 0.0) {
            methane = Math.max(0.0, methane - taken);
            setChanged();
        }
    }

    /** Hydrogen in at the back, methane out of the top; nothing elsewhere. */
    public @Nullable GasHandler gas(@Nullable Direction side) {
        if (side == back()) {
            return new Store(Gas.H2);
        }
        if (side == Direction.UP) {
            return new Store(Gas.CH4);
        }
        return null;
    }

    /** One of its two stores, as seen from its face: hydrogen takes in only, methane gives out only. */
    private final class Store implements GasHandler {
        private final Gas kind;

        Store(Gas kind) {
            this.kind = kind;
        }

        @Override
        public Gas kind() {
            return kind;
        }

        @Override
        public GasStack contents() {
            return new GasStack(Map.of(kind, kind == Gas.H2 ? hydrogen : methane));
        }

        @Override
        public double capacity() {
            return kind == Gas.H2 ? Tuning.SABATIER_HYDROGEN_BUFFER : Tuning.SABATIER_METHANE_BUFFER;
        }

        @Override
        public double insert(GasStack stack, boolean simulate) {
            if (kind != Gas.H2) {
                return 0.0;
            }
            double in = Math.min(stack.get(Gas.H2), Tuning.SABATIER_HYDROGEN_BUFFER - hydrogen);
            if (in <= 0.0) {
                return 0.0;
            }
            if (!simulate) {
                hydrogen += in;
                setChanged();
            }
            return in;
        }

        @Override
        public GasStack extract(double amount, boolean simulate) {
            if (kind != Gas.CH4) {
                return GasStack.EMPTY;
            }
            double out = Math.min(amount, methane);
            if (out <= 0.0) {
                return GasStack.EMPTY;
            }
            if (!simulate) {
                methane -= out;
                setChanged();
            }
            return new GasStack(Map.of(Gas.CH4, out));
        }
    }

    @Override
    public List<Component> lookLines() {
        List<Component> lines = new ArrayList<>(super.lookLines());
        lines.add(Component.translatable("tooltip.redplanet.sabatier_reactor.gases",
                String.format(java.util.Locale.ROOT, "%.1f", hydrogen), String.format(java.util.Locale.ROOT, "%.1f", methane))
                .withStyle(ChatFormatting.GOLD));
        return lines;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("hydrogen", hydrogen);
        tag.putDouble("methane", methane);
        tag.putDouble("water_left", waterLeft);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("hydrogen")) {
            hydrogen = tag.getDouble("hydrogen");
            methane = tag.getDouble("methane");
        }
        waterLeft = tag.getDouble("water_left");
        if (tag.contains("status")) {
            lastStatus = tag.getString("status");
        }
    }

    /** Clients get the gases too, for the look-at tooltips. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putDouble("hydrogen", hydrogen);
        tag.putDouble("methane", methane);
        return tag;
    }
}

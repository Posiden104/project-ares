package com.redplanet.display;

import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasStack;
import com.redplanet.habitat.AirReading;
import com.redplanet.habitat.AirSpaces;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * What a display panel can read from a block it is linked to, and reading it. Each reading has an id
 * (also its lang key, {@code display.redplanet.reading.<id>}); which ones a block offers depends on what
 * it is: anything that stores energy, items, fluid or gas, the air around it, and its redstone.
 *
 * <p>Read on the server, every second, for the panels' lines ({@link DisplayPanelBlockEntity}).
 */
public final class DisplayReadings {
    private DisplayReadings() {}

    public static final String NAME = "name";
    public static final String ENERGY = "energy";
    public static final String ENERGY_PERCENT = "energy_percent";
    public static final String ITEMS = "items";
    public static final String ITEM_SLOTS = "item_slots";
    public static final String TOP_ITEM = "top_item";
    public static final String FLUID = "fluid";
    public static final String FLUID_PERCENT = "fluid_percent";
    public static final String GAS = "gas";
    public static final String GAS_PERCENT = "gas_percent";
    public static final String AIR_O2 = "air_o2";
    public static final String AIR_CO2 = "air_co2";
    public static final String AIR_TOTAL = "air_total";
    public static final String REDSTONE = "redstone";

    /**
     * A reading's result: the value as text, how full (0-1) for a bar or -1 for none, its colour, and the
     * value as a number for alerts and graphs (percent for the percent readings), or NaN for none.
     */
    public record Value(String text, float fraction, int colour, double number) {
        Value(String text, float fraction, int colour) {
            this(text, fraction, colour, Double.NaN);
        }

        static Value of(String text) {
            return new Value(text, -1.0F, NORMAL);
        }
    }

    /** Readings that add up across blocks, for a line showing all the linked blocks together. */
    public static final List<String> SUMMABLE =
            List.of(ENERGY, ENERGY_PERCENT, ITEMS, FLUID, FLUID_PERCENT, GAS, GAS_PERCENT);

    public static final int NORMAL = 0xFF5CFF7A;
    public static final int WARNING = 0xFFFFB300;
    public static final int DANGER = 0xFFFF4A3D;
    public static final int OFFLINE = 0xFF707070;

    /** The readings the block at {@code pos} offers, in the order the screen lists them. */
    public static List<String> available(ServerLevel level, BlockPos pos) {
        List<String> out = new ArrayList<>();
        out.add(NAME);
        if (find(level, pos, Capabilities.EnergyStorage.BLOCK) != null) {
            out.add(ENERGY);
            out.add(ENERGY_PERCENT);
        }
        if (find(level, pos, Capabilities.ItemHandler.BLOCK) != null) {
            out.add(ITEMS);
            out.add(ITEM_SLOTS);
            out.add(TOP_ITEM);
        }
        if (find(level, pos, Capabilities.FluidHandler.BLOCK) != null) {
            out.add(FLUID);
            out.add(FLUID_PERCENT);
        }
        if (find(level, pos, GasHandler.BLOCK) != null) {
            out.add(GAS);
            out.add(GAS_PERCENT);
        }
        if (air(level, pos) != null) {
            out.add(AIR_O2);
            out.add(AIR_CO2);
            out.add(AIR_TOTAL);
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) {
            MachineReadings.available(entity, out);
        }
        out.add(REDSTONE);
        return out;
    }

    /** Reads {@code reading} from the block at {@code pos}; "—" if it can't (gone, unloaded, or not that kind). */
    public static Value read(ServerLevel level, BlockPos pos, String reading) {
        if (!level.isLoaded(pos)) {
            return new Value("—", -1.0F, OFFLINE);
        }
        BlockState state = level.getBlockState(pos);
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) {
            Value machine = MachineReadings.read(level, pos, entity, reading);
            if (machine != null) {
                return machine;
            }
        }
        switch (reading) {
            case NAME -> {
                return Value.of(state.getBlock().getName().getString());
            }
            case ENERGY, ENERGY_PERCENT -> {
                IEnergyStorage energy = find(level, pos, Capabilities.EnergyStorage.BLOCK);
                if (energy == null) {
                    break;
                }
                return energy(reading, energy.getEnergyStored(), energy.getMaxEnergyStored());
            }
            case ITEMS, ITEM_SLOTS, TOP_ITEM -> {
                IItemHandler items = find(level, pos, Capabilities.ItemHandler.BLOCK);
                if (items == null) {
                    break;
                }
                long count = 0;
                int used = 0;
                ItemStack top = ItemStack.EMPTY;
                for (int slot = 0; slot < items.getSlots(); slot++) {
                    ItemStack stack = items.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        count += stack.getCount();
                        used++;
                        if (stack.getCount() > top.getCount()) {
                            top = stack;
                        }
                    }
                }
                float fraction = items.getSlots() == 0 ? 0.0F : (float) used / items.getSlots();
                return switch (reading) {
                    case ITEMS -> new Value(number(count), -1.0F, NORMAL, count);
                    case ITEM_SLOTS -> new Value(used + " / " + items.getSlots(), fraction,
                            fraction >= 1.0F ? WARNING : NORMAL, used);
                    default -> Value.of(top.isEmpty() ? "—" : top.getCount() + " " + top.getHoverName().getString());
                };
            }
            case FLUID, FLUID_PERCENT -> {
                IFluidHandler fluids = find(level, pos, Capabilities.FluidHandler.BLOCK);
                if (fluids == null || fluids.getTanks() == 0) {
                    break;
                }
                long amount = 0;
                long capacity = 0;
                FluidStack kind = FluidStack.EMPTY;
                for (int tank = 0; tank < fluids.getTanks(); tank++) {
                    FluidStack stack = fluids.getFluidInTank(tank);
                    amount += stack.getAmount();
                    capacity += fluids.getTankCapacity(tank);
                    if (kind.isEmpty() && !stack.isEmpty()) {
                        kind = stack;
                    }
                }
                return fluid(reading, amount, capacity, kind.isEmpty() ? "" : " " + kind.getHoverName().getString());
            }
            case GAS, GAS_PERCENT -> {
                GasHandler gas = find(level, pos, GasHandler.BLOCK);
                if (gas == null) {
                    break;
                }
                GasStack contents = gas.contents();
                return gas(reading, contents.total(), gas.capacity(), " " + gas.kind().kindLabel().getString());
            }
            case AIR_O2, AIR_CO2, AIR_TOTAL -> {
                AirReading air = air(level, pos);
                if (air == null) {
                    break;
                }
                if (!air.enclosed()) {
                    return new Value("NO SEAL", 0.0F, DANGER);
                }
                return switch (reading) {
                    case AIR_O2 -> {
                        float o2 = (float) air.o2Pressure();
                        yield new Value(percent(o2), Math.min(1.0F, o2), o2 < 0.4F ? DANGER : o2 < 0.7F ? WARNING : NORMAL,
                                Math.round(o2 * 100.0F));
                    }
                    case AIR_CO2 -> {
                        float co2 = (float) air.co2Fraction();
                        yield new Value(String.format(Locale.ROOT, "%.1f%%", co2 * 100.0F), Math.min(1.0F, co2 / 0.04F),
                                co2 >= 0.04F ? DANGER : co2 >= 0.02F ? WARNING : NORMAL, Math.round(co2 * 1000.0F) / 10.0);
                    }
                    default -> {
                        float total = (float) air.pressure();
                        yield new Value(percent(total) + (air.leaking() ? " BREACH" : ""), Math.min(1.0F, total),
                                air.leaking() ? DANGER : NORMAL, Math.round(total * 100.0F));
                    }
                };
            }
            case REDSTONE -> {
                int signal = level.getBestNeighborSignal(pos);
                return new Value(Integer.toString(signal), signal / 15.0F, signal > 0 ? NORMAL : OFFLINE, signal);
            }
            default -> {
            }
        }
        return new Value("—", -1.0F, OFFLINE);
    }

    private static Value energy(String reading, long stored, long capacity) {
        float fraction = capacity <= 0 ? 0.0F : (float) stored / capacity;
        int colour = fraction < 0.1F ? DANGER : fraction < 0.25F ? WARNING : NORMAL;
        return reading.equals(ENERGY)
                ? new Value(number(stored) + " / " + number(capacity) + " FE", fraction, colour, stored)
                : new Value(percent(fraction), fraction, colour, Math.round(fraction * 100.0F));
    }

    private static Value fluid(String reading, long amount, long capacity, String kind) {
        float fraction = capacity <= 0 ? 0.0F : (float) amount / capacity;
        return reading.equals(FLUID)
                ? new Value(number(amount) + " mB" + kind, fraction, NORMAL, amount)
                : new Value(percent(fraction), fraction, NORMAL, Math.round(fraction * 100.0F));
    }

    private static Value gas(String reading, double amount, double capacity, String kind) {
        float fraction = capacity <= 0.0 ? 0.0F : (float) (amount / capacity);
        int colour = fraction < 0.1F ? WARNING : NORMAL;
        return reading.equals(GAS)
                ? new Value(String.format(Locale.ROOT, "%.0f / %.0f%s", amount, capacity, kind), fraction, colour, Math.round(amount))
                : new Value(percent(fraction), fraction, colour, Math.round(fraction * 100.0F));
    }

    /**
     * A summable reading ({@link #SUMMABLE}) of all the {@code blocks} added up: their amounts and
     * capacities together. Blocks without it, or not loaded, are left out; "—" if none have it.
     */
    public static Value total(ServerLevel level, List<BlockPos> blocks, String reading) {
        double amount = 0.0;
        double capacity = 0.0;
        int counted = 0;
        for (BlockPos pos : blocks) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            switch (reading) {
                case ENERGY, ENERGY_PERCENT -> {
                    IEnergyStorage energy = find(level, pos, Capabilities.EnergyStorage.BLOCK);
                    if (energy != null) {
                        amount += energy.getEnergyStored();
                        capacity += energy.getMaxEnergyStored();
                        counted++;
                    }
                }
                case ITEMS -> {
                    IItemHandler items = find(level, pos, Capabilities.ItemHandler.BLOCK);
                    if (items != null) {
                        for (int slot = 0; slot < items.getSlots(); slot++) {
                            amount += items.getStackInSlot(slot).getCount();
                        }
                        counted++;
                    }
                }
                case FLUID, FLUID_PERCENT -> {
                    IFluidHandler fluids = find(level, pos, Capabilities.FluidHandler.BLOCK);
                    if (fluids != null) {
                        for (int tank = 0; tank < fluids.getTanks(); tank++) {
                            amount += fluids.getFluidInTank(tank).getAmount();
                            capacity += fluids.getTankCapacity(tank);
                        }
                        counted++;
                    }
                }
                case GAS, GAS_PERCENT -> {
                    GasHandler gas = find(level, pos, GasHandler.BLOCK);
                    if (gas != null) {
                        amount += gas.contents().total();
                        capacity += gas.capacity();
                        counted++;
                    }
                }
                default -> {
                }
            }
        }
        if (counted == 0) {
            return new Value("—", -1.0F, OFFLINE);
        }
        return switch (reading) {
            case ENERGY, ENERGY_PERCENT -> energy(reading, (long) amount, (long) capacity);
            case ITEMS -> new Value(number((long) amount), -1.0F, NORMAL, amount);
            case FLUID, FLUID_PERCENT -> fluid(reading, (long) amount, (long) capacity, "");
            default -> gas(reading, amount, capacity, "");
        };
    }

    /**
     * The air at the block: its own cell if air fills it (a monitor, a vent), else the worst of the cells
     * around it (a wall between rooms reads the worse room). Null off the airless worlds.
     */
    private static @Nullable AirReading air(ServerLevel level, BlockPos pos) {
        AirReading own = AirSpaces.read(level, pos);
        if (own != null && own.enclosed()) {
            return own;
        }
        return AirSpaces.readAround(level, pos);
    }

    /** The capability from inside the block, else from any face. */
    private static <T> @Nullable T find(ServerLevel level, BlockPos pos, BlockCapability<T, @Nullable Direction> capability) {
        T found = level.getCapability(capability, pos, null);
        if (found != null) {
            return found;
        }
        for (Direction side : Direction.values()) {
            found = level.getCapability(capability, pos, side);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    static String number(long value) {
        if (value >= 10_000_000) {
            return String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0);
        }
        if (value >= 100_000) {
            return String.format(Locale.ROOT, "%.0fk", value / 1_000.0);
        }
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String percent(float fraction) {
        return Math.round(fraction * 100.0F) + "%";
    }
}

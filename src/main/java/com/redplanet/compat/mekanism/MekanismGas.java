package com.redplanet.compat.mekanism;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.gas.Gas;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasStack;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The bridge between Red Planet gas and Mekanism chemicals. Loaded only when Mekanism is installed
 * (every caller checks first), so its Mekanism imports never resolve otherwise.
 *
 * <p>Two gases cross: oxygen ({@code mekanism:oxygen}) and hydrogen ({@code mekanism:hydrogen}).
 * Mekanism has no methane or CO2, so a methane tank shows Mekanism nothing, and an air tank shows it
 * only the oxygen in its air: Mekanism draws oxygen out and leaves the CO2 behind, and oxygen put in
 * goes in as clean air. One block of gas is {@link Tuning#MEKANISM_MB_PER_BLOCK} mB.
 *
 * <p>Red Planet tanks answer Mekanism's chemical capability on every face their gas setting allows, so
 * Mekanism tubes and machines fill and drain them. Going the other way, {@link #asGasHandler} lets our
 * machines push into Mekanism's tanks and tubes.
 */
public final class MekanismGas {
    private MekanismGas() {}

    /** Mekanism's own capability, found by its name: the same instance Mekanism registers. */
    public static final BlockCapability<IChemicalHandler, @Nullable Direction> CHEMICAL =
            BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_handler"),
                    IChemicalHandler.class);

    private static final ResourceLocation OXYGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "oxygen");
    private static final ResourceLocation HYDROGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen");

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlock(CHEMICAL,
                (level, pos, state, blockEntity, side) -> wrap(level.getCapability(GasHandler.BLOCK, pos, state, blockEntity, side)),
                RedPlanetBlocks.STORAGE_TANK.get(), RedPlanetBlocks.HYDROGEN_TANK.get(), RedPlanetBlocks.METHANE_TANK.get(),
                RedPlanetBlocks.OXYGEN_PROPELLANT_TANK.get());
        event.registerBlockEntity(CHEMICAL, RedPlanetBlockEntities.ELECTROLYZER.get(),
                (electrolyzer, side) -> wrap(electrolyzer.gas(side)));
    }

    /** The Mekanism chemical for a kind of gas, or null if Mekanism has none. */
    private static @Nullable Holder<Chemical> chemical(Gas kind) {
        ResourceLocation id = switch (kind) {
            case O2 -> OXYGEN;
            case H2 -> HYDROGEN;
            default -> null;
        };
        if (id == null) {
            return null;
        }
        return MekanismAPI.CHEMICAL_REGISTRY.containsKey(id)
                ? MekanismAPI.CHEMICAL_REGISTRY.getHolder(id).<Holder<Chemical>>map(h -> h).orElse(null) : null;
    }

    private static long mb(double blocks) {
        return (long) Math.floor(blocks * Tuning.MEKANISM_MB_PER_BLOCK + 1.0E-6);
    }

    private static double blocks(long mb) {
        return mb / (double) Tuning.MEKANISM_MB_PER_BLOCK;
    }

    /** Our handler as a Mekanism chemical handler, or null if its gas has no Mekanism chemical. */
    private static @Nullable IChemicalHandler wrap(@Nullable GasHandler handler) {
        if (handler == null) {
            return null;
        }
        Holder<Chemical> chemical = chemical(handler.kind());
        if (chemical == null) {
            return null;
        }
        Gas gas = handler.kind();
        return new IChemicalHandler() {
            @Override
            public int getChemicalTanks() {
                return 1;
            }

            @Override
            public ChemicalStack getChemicalInTank(int tank) {
                long amount = mb(handler.contents().get(gas));
                return amount <= 0 ? ChemicalStack.EMPTY : new ChemicalStack(chemical, amount);
            }

            @Override
            public void setChemicalInTank(int tank, ChemicalStack stack) {
                // Not supported: Mekanism only calls this on its own tanks.
            }

            @Override
            public long getChemicalTankCapacity(int tank) {
                return mb(handler.capacity());
            }

            @Override
            public boolean isValid(int tank, ChemicalStack stack) {
                return stack.is(chemical);
            }

            @Override
            public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
                if (stack.isEmpty() || !stack.is(chemical)) {
                    return stack;
                }
                double taken = handler.insert(new GasStack(Map.of(gas, blocks(stack.getAmount()))), action.simulate());
                long left = stack.getAmount() - mb(taken);
                return left <= 0 ? ChemicalStack.EMPTY : stack.copyWithAmount(left);
            }

            @Override
            public ChemicalStack extractChemical(int tank, long amount, Action action) {
                if (amount <= 0) {
                    return ChemicalStack.EMPTY;
                }
                GasStack out = handler.extract(blocks(amount), action.simulate());
                double wanted = out.get(gas);
                // Air comes out as a mixture: give Mekanism the oxygen and put the CO2 back.
                double rest = out.total() - wanted;
                if (rest > 1.0E-9 && action.execute()) {
                    GasStack back = new GasStack(Map.of(Gas.CO2, out.co2()));
                    handler.insert(back, false);
                }
                long given = mb(wanted);
                return given <= 0 ? ChemicalStack.EMPTY : new ChemicalStack(chemical, given);
            }
        };
    }

    /**
     * A Mekanism tank, tube or machine on {@code face} of the block at {@code pos}, as one of our gas
     * handlers for {@code kind}, or null if there is none or Mekanism has no such chemical.
     */
    public static @Nullable GasHandler asGasHandler(ServerLevel level, BlockPos pos, Direction face, Gas kind) {
        Holder<Chemical> chemical = chemical(kind);
        if (chemical == null) {
            return null;
        }
        IChemicalHandler handler = level.getCapability(CHEMICAL, pos, face);
        if (handler == null) {
            return null;
        }
        return new GasHandler() {
            @Override
            public Gas kind() {
                return kind;
            }

            @Override
            public GasStack contents() {
                long total = 0;
                for (int i = 0; i < handler.getChemicalTanks(); i++) {
                    ChemicalStack stack = handler.getChemicalInTank(i);
                    if (stack.is(chemical)) {
                        total += stack.getAmount();
                    }
                }
                return new GasStack(Map.of(kind, blocks(total)));
            }

            @Override
            public double capacity() {
                long total = 0;
                for (int i = 0; i < handler.getChemicalTanks(); i++) {
                    total += handler.getChemicalTankCapacity(i);
                }
                return blocks(total);
            }

            @Override
            public double insert(GasStack stack, boolean simulate) {
                // Oxygen only out of air: Mekanism has no CO2 to take.
                long amount = mb(stack.get(kind == Gas.O2 ? Gas.O2 : kind));
                if (amount <= 0 || !GasHandler.allOf(stack, kind)) {
                    return 0.0;
                }
                ChemicalStack left = handler.insertChemical(new ChemicalStack(chemical, amount), Action.get(!simulate));
                return blocks(amount - left.getAmount());
            }

            @Override
            public GasStack extract(double amount, boolean simulate) {
                ChemicalStack out = handler.extractChemical(new ChemicalStack(chemical, mb(amount)), Action.get(!simulate));
                return out.isEmpty() ? GasStack.EMPTY : new GasStack(Map.of(kind, blocks(out.getAmount())));
            }
        };
    }
}

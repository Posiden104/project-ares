package com.redplanet.gas;

import com.redplanet.habitat.AirRoute;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.habitat.StorageTankBlock;
import com.redplanet.habitat.StorageTankBlockEntity;
import com.redplanet.habitat.SupplyVentBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Where a machine that makes gas sends it: out of one of its faces, into whatever is there.
 *
 * <ul>
 *   <li>A <b>duct</b> joined on that face: the run's rooms and tanks. Air goes first into the rooms the
 *       run's supply vents face (up to full pressure), then into the air storage tanks on the run that
 *       take gas in. Any other gas goes into the run's tanks of that gas. Nothing goes down a run that
 *       mixes gases or carries another kind.
 *   <li>Anything with Red Planet's gas capability on that face ({@link GasHandler#BLOCK}).
 *   <li>With Mekanism installed, anything with Mekanism's chemical capability, for oxygen and hydrogen.
 * </ul>
 */
public final class GasPorts {
    private GasPorts() {}

    private static final boolean MEKANISM = ModList.get().isLoaded("mekanism");

    /**
     * Offers {@code stack} out of the {@code side} face of the block at {@code pos}. Returns how much was
     * taken. {@code stack} holds one kind of gas (air counts as one).
     */
    public static double offer(ServerLevel level, BlockPos pos, Direction side, GasStack stack) {
        double total = stack.total();
        if (total <= 1.0E-9) {
            return 0.0;
        }
        BlockPos cell = pos.relative(side);
        if (!level.isLoaded(cell)) {
            return 0.0;
        }
        BlockState state = level.getBlockState(cell);
        Gas kind = kindOf(stack);
        if (DuctNetworks.isDuct(state)) {
            return DuctNetworks.joined(level, pos, side) ? intoRun(level, DuctNetworks.get(level, cell), kind, stack) : 0.0;
        }
        GasHandler handler = neighbour(level, cell, side.getOpposite(), kind);
        return handler == null ? 0.0 : handler.insert(stack, false);
    }

    /** What is on {@code face} of the block at {@code pos} that can take or give {@code kind}, if anything. */
    public static @Nullable GasHandler neighbour(ServerLevel level, BlockPos pos, Direction face, Gas kind) {
        GasHandler ours = level.getCapability(GasHandler.BLOCK, pos, face);
        if (ours != null) {
            return ours.kind() == kind ? ours : null;
        }
        if (MEKANISM) {
            return com.redplanet.compat.mekanism.MekanismGas.asGasHandler(level, pos, face, kind);
        }
        return null;
    }

    private static double intoRun(ServerLevel level, DuctNetworks.Network network, Gas kind, GasStack stack) {
        Gas carries = network.kind();
        if (network.mixed() || (carries != null && carries != kind)) {
            return 0.0;
        }
        double total = stack.total();
        double left = total;
        if (kind == Gas.O2) {
            // Rooms first, through the run's supply vents, as an oxygen generator does.
            List<AirRoute> routes = new ArrayList<>(network.vents().size());
            for (BlockPos ventPos : network.vents()) {
                if (level.isLoaded(ventPos) && level.getBlockEntity(ventPos) instanceof SupplyVentBlockEntity vent) {
                    AirSpace room = vent.trackedRoom(level);
                    if (room == null) {
                        room = vent.room(level);
                    }
                    if (room != null && !room.isDead() && !room.leaking()) {
                        AirRoute.to(routes, room).vents.add(vent);
                    }
                }
            }
            if (!routes.isEmpty()) {
                left -= AirRoute.feed(level, routes, left, 1.0, 1.0, stack.co2() / total);
            }
            for (BlockPos tankPos : network.tanks()) {
                if (left <= 1.0E-9) {
                    break;
                }
                if (level.isLoaded(tankPos) && StorageTankBlock.tankAt(level, tankPos) instanceof StorageTankBlockEntity tank) {
                    left -= tank.insert(scaled(stack, left / total), false);
                }
            }
            // Then oxygen propellant tanks, which take only pure oxygen (an electrolyzer's, say).
            if (left > 1.0E-9 && stack.co2() <= 1.0E-9) {
                left -= intoTanks(level, network, kind, scaled(stack, left / total));
            }
            return total - left;
        }
        left -= intoTanks(level, network, kind, stack);
        return total - left;
    }

    /** Shares {@code stack} out over the run's gas tanks of {@code kind}. Returns how much they took. */
    private static double intoTanks(ServerLevel level, DuctNetworks.Network network, Gas kind, GasStack stack) {
        double total = stack.total();
        double left = total;
        List<GasHandler> tanks = new ArrayList<>();
        for (BlockPos tankPos : network.gasTanks()) {
            if (level.isLoaded(tankPos) && level.getCapability(GasHandler.BLOCK, tankPos, null) instanceof GasHandler tank
                    && tank.kind() == kind) {
                tanks.add(tank);
            }
        }
        for (int i = 0; i < tanks.size() && left > 1.0E-9; i++) {
            double share = left / (tanks.size() - i);
            left -= tanks.get(i).insert(scaled(stack, share / total), false);
        }
        return total - left;
    }

    /** The kind of gas in a stack: air if it is all air, otherwise its first gas. */
    public static Gas kindOf(GasStack stack) {
        for (Gas gas : stack.amounts().keySet()) {
            return gas.kind();
        }
        return Gas.O2;
    }

    /** The same mixture, {@code factor} as much of it. */
    public static GasStack scaled(GasStack stack, double factor) {
        java.util.EnumMap<Gas, Double> out = new java.util.EnumMap<>(Gas.class);
        for (Map.Entry<Gas, Double> entry : stack.amounts().entrySet()) {
            out.put(entry.getKey(), entry.getValue() * factor);
        }
        return new GasStack(out);
    }
}

package com.redplanet.habitat;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasStack;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A hydrogen, methane or propellant tank's gas, and its sharing with the other tanks of its gas on a duct run.
 *
 * <p>Every {@link #SHARE_INTERVAL} ticks, through each face whose gas setting gives out and that is
 * joined to a duct, it fills every tank of its gas on that run that takes gas in and is emptier than
 * it is: half the difference, at most {@link Tuning#GAS_FLOW_PER_TICK} a tick. So tanks on one run
 * end up equally full. Gas is never made or lost here.
 */
public class GasTankBlockEntity extends BlockEntity implements MachineSides.Holder, GasHandler {
    /** Ticks between shares. */
    private static final int SHARE_INTERVAL = 10;

    private final MachineSides sides = new MachineSides(this, MachineSides.NONE).gas(MachineSides.ALL);
    /** Gas held, in blocks of air at full pressure. */
    private double amount;
    /** What clients were last sent, in thousandths full. */
    private int sentFill = -1;

    public GasTankBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.GAS_TANK.get(), pos, state);
    }

    @Override
    public MachineSides sides() {
        return sides;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GasTankBlockEntity tank) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), SHARE_INTERVAL) != 0) {
            return;
        }
        boolean blocked = tank.share(level, pos);
        if (state.getValue(GasTankBlock.BLOCKED) != blocked) {
            level.setBlock(pos, state.setValue(GasTankBlock.BLOCKED, blocked), Block.UPDATE_CLIENTS);
        }
        int fill = (int) Math.round(tank.fraction() * 1000.0);
        if (fill != tank.sentFill) {
            tank.sentFill = fill;
            level.sendBlockUpdated(pos, tank.getBlockState(), tank.getBlockState(), Block.UPDATE_CLIENTS);
            level.updateNeighbourForOutputSignal(pos, tank.getBlockState().getBlock());
        }
    }

    /** Shares down each duct run it gives out to. Returns whether a run it is joined to mixes gases. */
    private boolean share(Level level, BlockPos pos) {
        boolean blocked = false;
        for (Direction side : Direction.values()) {
            BlockPos cell = pos.relative(side);
            if (!level.isLoaded(cell) || !DuctNetworks.isDuct(level.getBlockState(cell))
                    || !DuctNetworks.joined(level, pos, side)) {
                continue;
            }
            DuctNetworks.Network network = DuctNetworks.get(level, cell);
            if (network.mixed()) {
                blocked = true;
                continue;
            }
            if (!sides.get(MachineSides.Resource.GAS, side).givesOut()) {
                continue;
            }
            for (BlockPos other : network.gasTanks()) {
                if (amount <= 1.0E-9) {
                    break;
                }
                if (other.equals(pos) || !level.isLoaded(other)
                        || !(level.getBlockEntity(other) instanceof GasTankBlockEntity them) || them.kind() != kind()) {
                    continue;
                }
                double move = Math.min((amount - them.amount) / 2.0, Tuning.GAS_FLOW_PER_TICK * SHARE_INTERVAL);
                move = Math.min(move, them.space());
                if (move > 1.0E-6) {
                    amount -= move;
                    them.amount += move;
                    them.setChanged();
                    setChanged();
                }
            }
        }
        return blocked;
    }

    // --- Its gas ---

    @Override
    public Gas kind() {
        return getBlockState().getBlock() instanceof GasTankBlock block ? block.gas() : Gas.H2;
    }

    @Override
    public GasStack contents() {
        return new GasStack(Map.of(kind(), amount));
    }

    @Override
    public double capacity() {
        return getBlockState().getBlock() instanceof GasTankBlock block ? block.capacity() : Tuning.GAS_TANK_CAPACITY;
    }

    public double amount() {
        return amount;
    }

    public double space() {
        return Math.max(0.0, capacity() - amount);
    }

    public double fraction() {
        return Mth.clamp(amount / capacity(), 0.0, 1.0);
    }

    public int comparatorSignal() {
        return amount <= 1.0E-6 ? 0 : Math.max(1, (int) Math.floor(fraction() * 15.0));
    }

    @Override
    public double insert(GasStack stack, boolean simulate) {
        if (!GasHandler.allOf(stack, kind())) {
            return 0.0;
        }
        // The oxygen propellant tank holds pure oxygen: air with any CO2 in it is refused whole.
        if (kind() == Gas.O2 && stack.co2() > 1.0E-9) {
            return 0.0;
        }
        double taken = Math.min(stack.total(), space());
        if (!simulate && taken > 0.0) {
            amount += taken;
            setChanged();
        }
        return taken;
    }

    @Override
    public GasStack extract(double wanted, boolean simulate) {
        double out = Math.min(wanted, amount);
        if (out <= 0.0) {
            return GasStack.EMPTY;
        }
        if (!simulate) {
            amount -= out;
            if (amount < 1.0E-9) {
                amount = 0.0;
            }
            setChanged();
        }
        return new GasStack(Map.of(kind(), out));
    }

    /** What a face shows of it, as that face's gas setting says. */
    public @Nullable GasHandler gas(@Nullable Direction side) {
        return GasHandler.onFace(this, sides, side);
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.putDouble("amount", amount);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        amount = Mth.clamp(tag.getDouble("amount"), 0.0, capacity());
    }

    /** Clients get its fill and face settings, for the look-at tooltips and the wrench readout. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = sides.updateTag();
        tag.putDouble("amount", amount);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // --- The item keeps its gas and its face settings ---

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        GasStack stored = components.get(RedPlanetDataComponents.STORED_AIR.get());
        if (stored != null) {
            // One gas per tank: it keeps its own gas and nothing else.
            amount = Mth.clamp(stored.get(kind()), 0.0, capacity());
        }
        sides.apply(components.get(RedPlanetDataComponents.MACHINE_SIDES.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (amount > 1.0E-6) {
            components.set(RedPlanetDataComponents.STORED_AIR.get(), contents());
        }
        sides.collect(components);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("amount");
        MachineSides.removeFrom(tag);
    }
}

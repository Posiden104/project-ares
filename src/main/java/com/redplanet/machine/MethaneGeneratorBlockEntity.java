package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasPorts;
import com.redplanet.gas.GasStack;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.power.EnergyPush;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The methane generator: burns methane for power, {@link Tuning#METHANE_GENERATOR_OUTPUT_PER_TICK} FE a
 * tick while it has some, {@link Tuning#METHANE_FE_PER_BLOCK} FE from each block of it.
 *
 * <p>Methane comes in on any face: from a methane tank or a Sabatier reactor against it, or the methane
 * tanks on a duct run joined to it. Power goes out of every face, pushed like the RTG's. It only burns
 * while its store has room, so methane is kept, not wasted, when nothing is drawing power.
 *
 * <p>Algae is bio-fuel for it: each one fed in, by hand or by hopper, digests into
 * {@link Tuning#ALGAE_METHANE} blocks of methane, if the tank has room.
 */
public class MethaneGeneratorBlockEntity extends PoweredBlockEntity implements MachineSides.Holder {
    /** How often it draws methane in, in ticks. */
    private static final int DRAW_INTERVAL = 10;

    private final MachineEnergy energy = new MachineEnergy(Tuning.METHANE_GENERATOR_BUFFER, 0,
            Tuning.METHANE_GENERATOR_PUSH_PER_TICK, this::setChanged);
    private final MachineSides sides = new MachineSides(this, MachineSides.GENERATOR);
    private double methane;
    /** Power made but not yet a whole FE. */
    private double owed;

    public MethaneGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.METHANE_GENERATOR.get(), pos, state);
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    @Override
    public MachineSides sides() {
        return sides;
    }

    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MethaneGeneratorBlockEntity generator) {
        ServerLevel server = (ServerLevel) level;
        if (Math.floorMod(level.getGameTime() + pos.asLong(), DRAW_INTERVAL) == 0) {
            generator.draw(server);
        }
        boolean lit = generator.burn();
        for (Direction side : Direction.values()) {
            if (generator.sides.get(side) == MachineSides.Mode.OUTPUT) {
                EnergyPush.toSide(level, pos, generator.energy, side, Tuning.METHANE_GENERATOR_PUSH_PER_TICK);
            }
        }
        if (state.getValue(MethaneGeneratorBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(MethaneGeneratorBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    /** One tick's burning, if there is methane and room for the power. Returns whether it burned. */
    private boolean burn() {
        int out = Tuning.METHANE_GENERATOR_OUTPUT_PER_TICK;
        double fuel = (double) out / Tuning.METHANE_FE_PER_BLOCK;
        if (methane < fuel || energy.getMaxEnergyStored() - energy.getEnergyStored() < out) {
            return false;
        }
        methane -= fuel;
        energy.generate(out);
        setChanged();
        return true;
    }

    /** Tops its store up from every face. */
    private void draw(ServerLevel level) {
        for (Direction side : Direction.values()) {
            double room = Tuning.METHANE_GENERATOR_TANK - methane;
            if (room <= 1.0E-9) {
                return;
            }
            BlockPos there = worldPosition.relative(side);
            if (!level.isLoaded(there)) {
                continue;
            }
            if (DuctNetworks.isDuct(level.getBlockState(there))) {
                if (!DuctNetworks.joined(level, worldPosition, side)) {
                    continue;
                }
                for (BlockPos tankPos : DuctNetworks.get(level, there).gasTanks()) {
                    if (room <= 1.0E-9) {
                        break;
                    }
                    if (level.isLoaded(tankPos) && level.getCapability(GasHandler.BLOCK, tankPos, null) instanceof GasHandler tank
                            && tank.kind() == Gas.CH4) {
                        double got = tank.extract(room, false).total();
                        methane += got;
                        room -= got;
                    }
                }
            } else {
                GasHandler next = GasPorts.neighbour(level, there, side.getOpposite(), Gas.CH4);
                if (next != null) {
                    methane += next.extract(room, false).total();
                }
            }
        }
        setChanged();
    }

    /** Takes methane in on any face. */
    public GasHandler gas(@Nullable Direction side) {
        return new GasHandler() {
            @Override
            public Gas kind() {
                return Gas.CH4;
            }

            @Override
            public GasStack contents() {
                return new GasStack(Map.of(Gas.CH4, methane));
            }

            @Override
            public double capacity() {
                return Tuning.METHANE_GENERATOR_TANK;
            }

            @Override
            public double insert(GasStack stack, boolean simulate) {
                double in = Math.min(stack.get(Gas.CH4), Tuning.METHANE_GENERATOR_TANK - methane);
                if (in <= 0.0) {
                    return 0.0;
                }
                if (!simulate) {
                    methane += in;
                    setChanged();
                }
                return in;
            }

            @Override
            public GasStack extract(double amount, boolean simulate) {
                return GasStack.EMPTY;
            }
        };
    }

    /** Digests one algae into methane, if there is room for it. Returns whether it took it. */
    public boolean feedAlgae() {
        if (Tuning.METHANE_GENERATOR_TANK - methane < Tuning.ALGAE_METHANE - 1.0E-9) {
            return false;
        }
        methane += Tuning.ALGAE_METHANE;
        setChanged();
        return true;
    }

    /** What hoppers and pipes see: a slot that takes algae and turns it straight into methane. */
    private final net.neoforged.neoforge.items.IItemHandler algaeInput = new net.neoforged.neoforge.items.IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public net.minecraft.world.item.ItemStack getStackInSlot(int slot) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }

        @Override
        public net.minecraft.world.item.ItemStack insertItem(int slot, net.minecraft.world.item.ItemStack stack,
                boolean simulate) {
            if (!isItemValid(slot, stack)) {
                return stack;
            }
            int room = (int) Math.floor((Tuning.METHANE_GENERATOR_TANK - methane) / Tuning.ALGAE_METHANE + 1.0E-9);
            int taken = Math.min(room, stack.getCount());
            if (taken <= 0) {
                return stack;
            }
            if (!simulate) {
                for (int i = 0; i < taken; i++) {
                    feedAlgae();
                }
            }
            return stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public net.minecraft.world.item.ItemStack extractItem(int slot, int amount, boolean simulate) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
            return stack.is(com.redplanet.item.RedPlanetItems.ALGAE.get());
        }
    };

    public net.neoforged.neoforge.items.IItemHandler algaeInput() {
        return algaeInput;
    }

    public Component statusMessage() {
        return Component.translatable("message.redplanet.methane_generator.status",
                String.format(java.util.Locale.ROOT, "%.1f", methane), energy.getEnergyStored(), energy.getMaxEnergyStored());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putDouble("methane", methane);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        energy.setStored(tag.getInt("energy"));
        methane = tag.getDouble("methane");
    }

    /** Clients are sent the face settings, for the wrench's readout and the look-at tooltips. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return sides.updateTag();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}

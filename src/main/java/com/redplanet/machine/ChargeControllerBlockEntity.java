package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.EnergyPush;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A solar charge controller: takes power in on five faces and passes it out of the front, never
 * offering more than the block in front has room for.
 *
 * <p>That is the whole trick. Solar panels push unregulated power, and a full battery they push into
 * is overcharged. A controller in between buffers what the battery cannot take and only hands it on
 * when there is room, so the battery is never pushed past full.
 */
public class ChargeControllerBlockEntity extends PoweredBlockEntity
        implements MachineSides.Holder, com.redplanet.power.FlowMeter.Holder {
    /** Power in and out over the last second, for the sneaking look-at tooltip. */
    private final com.redplanet.power.FlowMeter flow = new com.redplanet.power.FlowMeter();
    private final MachineEnergy energy = new MachineEnergy(Tuning.CHARGE_CONTROLLER_BUFFER,
            Tuning.CHARGE_CONTROLLER_THROUGHPUT, Tuning.CHARGE_CONTROLLER_THROUGHPUT, this::setChanged).meter(flow);

    @Override
    public com.redplanet.power.FlowMeter flow() {
        return flow;
    }

    /** The front face: power out only. */
    private final IEnergyStorage output = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return energy.extractEnergy(amount, simulate);
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return energy.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    /** The other faces: power in only. */
    private final IEnergyStorage input = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return energy.receiveEnergy(amount, simulate);
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return energy.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    /** A face set both ways: takes power in and gives it out, evening out with other storage. */
    private final IEnergyStorage both = new EnergyPush.BothWays() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return energy.receiveEnergy(amount, simulate);
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return energy.extractEnergy(amount, simulate);
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return energy.getMaxEnergyStored();
        }
    };

    /** Which faces take power in, give it out, or are disconnected. Placed: out of the front, in elsewhere. */
    private final MachineSides sides = new MachineSides(this, MachineSides.STORAGE);

    public ChargeControllerBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.CHARGE_CONTROLLER.get(), pos, state);
        sides.setDefault(state.getValue(ChargeControllerBlock.FACING), MachineSides.Mode.OUTPUT);
    }

    @Override
    public MachineSides sides() {
        return sides;
    }

    /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return flow.write(sides.updateTag());
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        if (side == null) {
            return energy;
        }
        return switch (sides.get(side)) {
            case INPUT -> input;
            case OUTPUT -> output;
            case INPUT_OUTPUT -> both;
            case DISABLED -> null;
        };
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChargeControllerBlockEntity controller) {
        int before = controller.energy.getEnergyStored();
        // Regulated, out of every output face, within the controller's one throughput limit.
        int budget = Tuning.CHARGE_CONTROLLER_THROUGHPUT;
        for (Direction side : Direction.values()) {
            MachineSides.Mode mode = controller.sides.get(side);
            if (budget > 0 && mode.givesOut()) {
                int was = controller.energy.getEnergyStored();
                if (mode == MachineSides.Mode.INPUT_OUTPUT) {
                    EnergyPush.toSideBalanced(level, pos, controller.energy, side, budget);
                } else {
                    EnergyPush.toSide(level, pos, controller.energy, side, budget);
                }
                budget -= was - controller.energy.getEnergyStored();
            }
        }
        boolean active = controller.energy.getEnergyStored() < before;
        if (state.getValue(ChargeControllerBlock.ACTIVE) != active) {
            level.setBlock(pos, state.setValue(ChargeControllerBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        if (controller.flow.tick()) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        sides.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setStored(tag.getInt("energy"));
        sides.load(tag);
        flow.read(tag);
    }
}

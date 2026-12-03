package com.redplanet.machine;

import net.minecraft.core.Direction;
import com.redplanet.power.MachineSides;
import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A habitat lamp: full light while it has power, dark without. The powered step up from glow sticks.
 */
public class LampBlock extends BaseEntityBlock {
    public static final MapCodec<LampBlock> CODEC = simpleCodec(LampBlock::new);
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public LampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, RedPlanetBlockEntities.LAMP.get(), Entity::serverTick);
    }

    /** The lamp's small buffer and its on/off decision. */
    public static class Entity extends PoweredBlockEntity implements MachineSides.Holder {
        private final MachineEnergy energy =
                new MachineEnergy(Tuning.LAMP_BUFFER, Tuning.LAMP_MAX_INPUT, 0, this::setChanged);

        public Entity(BlockPos pos, BlockState state) {
            super(RedPlanetBlockEntities.LAMP.get(), pos, state);
        }

        /** Which faces take power in; a wrench can disconnect any of them. */
        private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER);

        @Override
        public MachineSides sides() {
            return sides;
        }

        /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
        @Override
        public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
            return sides.updateTag();
        }

        @Override
        public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
            return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
        }

        /** The power store on a face, or nothing on a disconnected one. */
        public @Nullable IEnergyStorage energy(@Nullable Direction side) {
            return sides.connected(side) ? energy : null;
        }

        @Override
        public MachineEnergy buffer() {
            return energy;
        }

        static void serverTick(Level level, BlockPos pos, BlockState state, Entity lamp) {
            boolean lit = lamp.energy.consume(Tuning.LAMP_COST_PER_TICK);
            if (state.getValue(LIT) != lit) {
                level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_ALL);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            sides.save(tag);
            tag.putInt("energy", energy.getEnergyStored());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            sides.load(tag);
            energy.setStored(tag.getInt("energy"));
        }
    }
}

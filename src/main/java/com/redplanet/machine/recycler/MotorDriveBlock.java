package com.redplanet.machine.recycler;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * An electric motor that drives the machine under it. Set on top of a recycler, it takes the place of
 * the recycler's hand crank: the recycler runs by itself, paying {@link Tuning#RECYCLER_COST_PER_TICK}
 * from the motor's store for each tick it grinds. Power comes in from cables on any face.
 */
public class MotorDriveBlock extends BaseEntityBlock {
    public static final MapCodec<MotorDriveBlock> CODEC = simpleCodec(MotorDriveBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Driving something right now: lights the lamp on its terminal box. */
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");

    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    public MotorDriveBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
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
        return level.isClientSide ? null
                : createTickerHelper(type, RedPlanetBlockEntities.MOTOR_DRIVE.get(), Entity::serverTick);
    }

    /** The motor's power store, and whether it drove anything lately. */
    public static class Entity extends PoweredBlockEntity implements MachineSides.Holder {
        private final MachineEnergy energy =
                new MachineEnergy(Tuning.MOTOR_DRIVE_BUFFER, Tuning.MOTOR_DRIVE_MAX_INPUT, 0, this::setChanged);
        private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER);
        /** The game time it last drove the machine under it. */
        private long lastDriven = Long.MIN_VALUE / 2;

        public Entity(BlockPos pos, BlockState state) {
            super(RedPlanetBlockEntities.MOTOR_DRIVE.get(), pos, state);
        }

        /**
         * Pays for one tick of driving the machine under it; false (and nothing taken) without the
         * power.
         */
        public boolean drive(int fe) {
            if (level == null || !energy.consume(fe)) {
                return false;
            }
            lastDriven = level.getGameTime();
            return true;
        }

        @Override
        public MachineSides sides() {
            return sides;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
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

        static void serverTick(Level level, BlockPos pos, BlockState state, Entity motor) {
            boolean running = level.getGameTime() - motor.lastDriven <= 2;
            if (state.getValue(RUNNING) != running) {
                level.setBlock(pos, state.setValue(RUNNING, running), Block.UPDATE_ALL);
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

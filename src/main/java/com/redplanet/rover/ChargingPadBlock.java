package com.redplanet.rover;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.GasHandler;
import com.redplanet.gas.GasStack;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.habitat.StorageTankBlock;
import com.redplanet.habitat.StorageTankBlockEntity;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A low plate the rover parks over. Power from cables charges the rover's battery, and air from the
 * base's storage tanks fills its air tank: from a tank right beside the pad, or any tank on a duct run
 * that touches it.
 *
 * <p>The rover only has to be over the pad: any part of it above the plate counts.
 */
public class ChargingPadBlock extends BaseEntityBlock {
    public static final MapCodec<ChargingPadBlock> CODEC = simpleCodec(ChargingPadBlock::new);
    /** Lit while it is passing power or air to a rover. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

    public ChargingPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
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
                : createTickerHelper(type, RedPlanetBlockEntities.CHARGING_PAD.get(), Entity::serverTick);
    }

    public static class Entity extends PoweredBlockEntity implements MachineSides.Holder {
        private final MachineEnergy energy = new MachineEnergy(Tuning.CHARGING_PAD_BUFFER,
                Tuning.CHARGING_PAD_MAX_INPUT, 0, this::setChanged);
        private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER);
        /** Air drawn from a tank but less than one suit-tank unit, kept for next time. */
        private double airOwed;

        public Entity(BlockPos pos, BlockState state) {
            super(RedPlanetBlockEntities.CHARGING_PAD.get(), pos, state);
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

        public @Nullable IEnergyStorage energy(@Nullable Direction side) {
            return sides.connected(side) ? energy : null;
        }

        @Override
        public MachineEnergy buffer() {
            return energy;
        }

        static void serverTick(Level level, BlockPos pos, BlockState state, Entity pad) {
            boolean active = false;
            List<RoverEntity> rovers = level.getEntitiesOfClass(RoverEntity.class,
                    new AABB(pos).expandTowards(0.0, 1.0, 0.0), RoverEntity::isAlive);
            if (!rovers.isEmpty()) {
                RoverEntity rover = rovers.get(0);
                int wanted = Math.min(Tuning.ROVER_CHARGE_PER_TICK, pad.energy.getEnergyStored());
                int given = rover.charge(wanted);
                if (given > 0) {
                    pad.energy.consume(given);
                    active = true;
                }
                if (pad.fillAir(level, pos, rover)) {
                    active = true;
                }
            }
            if (state.getValue(ACTIVE) != active) {
                level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_ALL);
            }
        }

        /** Draws air for the rover from the tanks this pad reaches. True if any went in. */
        private boolean fillAir(Level level, BlockPos pos, RoverEntity rover) {
            int room = Tuning.ROVER_AIR_CAPACITY - rover.air();
            if (room <= 0) {
                return false;
            }
            double wanted = Math.min(Tuning.CHARGING_PAD_AIR_PER_TICK, (double) room / Tuning.TANK_UNITS_PER_AIR);
            double got = 0.0;
            for (GasHandler tank : tanks(level, pos)) {
                if (got >= wanted) {
                    break;
                }
                GasStack out = tank.extract(wanted - got, false);
                // Only the oxygen is breathable; the CO2 that came with it is vented.
                got += out.air() - out.co2();
            }
            if (got <= 0.0) {
                return false;
            }
            airOwed += got * Tuning.TANK_UNITS_PER_AIR;
            int whole = (int) airOwed;
            airOwed -= whole;
            rover.fillAir(whole);
            setChanged();
            return true;
        }

        /** The air tanks beside the pad, and on any duct run touching it. */
        private static List<GasHandler> tanks(Level level, BlockPos pos) {
            Set<BlockPos> found = new LinkedHashSet<>();
            for (Direction side : Direction.values()) {
                if (side == Direction.UP) {
                    continue;
                }
                BlockPos next = pos.relative(side);
                if (StorageTankBlock.tankAt(level, next) != null) {
                    found.add(next);
                } else if (DuctNetworks.isDuct(level.getBlockState(next))
                        && DuctNetworks.gasFace(level, next, level.getBlockState(next), side.getOpposite())) {
                    found.addAll(DuctNetworks.get(level, next).tanks());
                }
            }
            List<GasHandler> tanks = new ArrayList<>();
            for (BlockPos at : found) {
                StorageTankBlockEntity tank = StorageTankBlock.tankAt(level, at);
                GasHandler handler = tank == null ? null : tank.gas(null);
                if (handler != null && handler.kind() == com.redplanet.gas.Gas.O2) {
                    tanks.add(handler);
                }
            }
            return tanks;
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

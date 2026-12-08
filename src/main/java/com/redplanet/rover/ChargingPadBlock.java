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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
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
 *
 * <p>Two blocks by two. Each block is a {@link Corner}; the north-west one is the pad's heart, with the
 * block entity (power, air, wrench sides), and the others hand everything to it. Placing the item lays
 * all four, forward and to the right of the block clicked. Any of them going takes the rest, and only
 * the heart drops the item.
 */
public class ChargingPadBlock extends BaseEntityBlock {
    public static final MapCodec<ChargingPadBlock> CODEC = simpleCodec(ChargingPadBlock::new);
    /** Lit while it is passing power or air to a rover. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    /** Which quarter of the pad this block is. */
    public static final EnumProperty<Corner> CORNER = EnumProperty.create("corner", Corner.class);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

    /** A quarter of the pad, by its offset from the north-west one. */
    public enum Corner implements StringRepresentable {
        NORTH_WEST("north_west", 0, 0),
        NORTH_EAST("north_east", 1, 0),
        SOUTH_WEST("south_west", 0, 1),
        SOUTH_EAST("south_east", 1, 1);

        private final String name;
        public final int dx;
        public final int dz;

        Corner(String name, int dx, int dz) {
            this.name = name;
            this.dx = dx;
            this.dz = dz;
        }

        static Corner of(int dx, int dz) {
            return dz == 0 ? (dx == 0 ? NORTH_WEST : NORTH_EAST) : (dx == 0 ? SOUTH_WEST : SOUTH_EAST);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public ChargingPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(CORNER, Corner.NORTH_WEST));
    }

    /** Where the pad's heart (the north-west block, with the block entity) is, from any of its blocks. */
    public static BlockPos heart(BlockPos pos, BlockState state) {
        Corner corner = state.getValue(CORNER);
        return pos.offset(-corner.dx, 0, -corner.dz);
    }

    /** The pad's four blocks, from its heart. */
    public static List<BlockPos> parts(BlockPos heart) {
        return List.of(heart, heart.east(), heart.south(), heart.south().east());
    }

    /** The pad at {@code pos}, from any of its blocks, or null. */
    public static @Nullable Entity padAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChargingPadBlock)) {
            return null;
        }
        return level.getBlockEntity(heart(pos, state)) instanceof Entity pad ? pad : null;
    }

    /**
     * Lays out from the block clicked, forward and to the right; all four places must be free. The
     * clicked block takes whichever corner it turns out to be.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Direction forward = context.getHorizontalDirection();
        BlockPos far = pos.relative(forward).relative(forward.getClockWise());
        BlockPos heart = new BlockPos(Math.min(pos.getX(), far.getX()), pos.getY(), Math.min(pos.getZ(), far.getZ()));
        for (BlockPos part : parts(heart)) {
            if (!part.equals(pos) && !context.getLevel().getBlockState(part).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(CORNER, Corner.of(pos.getX() - heart.getX(), pos.getZ() - heart.getZ()));
    }

    /** Lays the other three blocks, and gives the heart the item's charge and sides if it was not the one placed. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            @Nullable net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        BlockPos heart = heart(pos, state);
        for (BlockPos part : parts(heart)) {
            if (!part.equals(pos)) {
                level.setBlock(part, state.setValue(CORNER, Corner.of(part.getX() - heart.getX(), part.getZ() - heart.getZ())),
                        Block.UPDATE_ALL);
            }
        }
        if (!heart.equals(pos) && level.getBlockEntity(heart) instanceof Entity pad) {
            pad.applyComponentsFromItemStack(stack);
        }
    }

    /** Breaking any block in creative takes the whole pad without dropping it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos heart = heart(pos, state);
            if (!heart.equals(pos) && level.getBlockState(heart).getBlock() instanceof ChargingPadBlock) {
                level.setBlock(heart, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * One block gone takes the rest: the heart is broken (dropping the pad, with its charge) if it is
     * still there, and the others are cleared.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level.isClientSide || newState.is(this)) {
            return;
        }
        BlockPos heart = heart(pos, state);
        for (BlockPos part : parts(heart)) {
            if (part.equals(pos) || !(level.getBlockState(part).getBlock() instanceof ChargingPadBlock)) {
                continue;
            }
            if (part.equals(heart)) {
                level.destroyBlock(part, true);
            } else {
                level.setBlock(part, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, CORNER);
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
        return state.getValue(CORNER) == Corner.NORTH_WEST ? new Entity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(CORNER) != Corner.NORTH_WEST ? null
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
                    new AABB(pos).expandTowards(1.0, 1.0, 1.0), RoverEntity::isAlive);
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
                if (pad.fillFuel(level, pos, rover)) {
                    active = true;
                }
                if (active) {
                    rover.markCharging();
                }
            }
            for (BlockPos part : parts(pos)) {
                BlockState there = level.getBlockState(part);
                if (there.getBlock() instanceof ChargingPadBlock && there.getValue(ACTIVE) != active) {
                    level.setBlock(part, there.setValue(ACTIVE, active), Block.UPDATE_ALL);
                }
            }
        }

        /** Draws air for the rover from the tanks this pad reaches. True if any went in. */
        private boolean fillAir(Level level, BlockPos pos, RoverEntity rover) {
            int room = rover.airCapacity() - rover.air();
            if (room <= 0) {
                return false;
            }
            double wanted = Math.min(Tuning.CHARGING_PAD_AIR_PER_TICK, (double) room / Tuning.TANK_UNITS_PER_AIR);
            double got = 0.0;
            for (GasHandler tank : tanks(level, pos, com.redplanet.gas.Gas.O2)) {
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

        /**
         * Fills a rover's fuel cell from the hydrogen or methane tanks this pad reaches: whichever gas is
         * already in it, or methane before hydrogen into an empty one. True if any went in.
         */
        private boolean fillFuel(Level level, BlockPos pos, RoverEntity rover) {
            if (!rover.has(RoverUpgrade.FUEL_CELL)) {
                return false;
            }
            for (com.redplanet.gas.Gas gas : List.of(com.redplanet.gas.Gas.CH4, com.redplanet.gas.Gas.H2)) {
                if (!rover.takesFuel(gas)) {
                    continue;
                }
                double wanted = Math.min(Tuning.CHARGING_PAD_FUEL_PER_TICK, Tuning.ROVER_FUEL_CAPACITY - rover.fuel());
                double got = 0.0;
                for (GasHandler tank : tanks(level, pos, gas)) {
                    if (got >= wanted) {
                        break;
                    }
                    got += tank.extract(wanted - got, false).get(gas);
                }
                if (got > 0.0) {
                    rover.addFuel(gas, got);
                    return true;
                }
            }
            return false;
        }

        /** The tanks of a gas (air, as {@link com.redplanet.gas.Gas#O2}) beside the pad, and on any duct run touching it. */
        private static List<GasHandler> tanks(Level level, BlockPos heart, com.redplanet.gas.Gas kind) {
            Set<BlockPos> found = new LinkedHashSet<>();
            for (BlockPos pos : parts(heart)) for (Direction side : Direction.values()) {
                if (side == Direction.UP) {
                    continue;
                }
                BlockPos next = pos.relative(side);
                if (level.getBlockState(next).getBlock() instanceof ChargingPadBlock) {
                    continue;
                }
                if (StorageTankBlock.tankAt(level, next) != null
                        || level.getBlockEntity(next) instanceof com.redplanet.habitat.GasTankBlockEntity) {
                    found.add(next);
                } else if (DuctNetworks.isDuct(level.getBlockState(next))
                        && DuctNetworks.gasFace(level, next, level.getBlockState(next), side.getOpposite())) {
                    found.addAll(DuctNetworks.get(level, next).tanks());
                    found.addAll(DuctNetworks.get(level, next).gasTanks());
                }
            }
            List<GasHandler> tanks = new ArrayList<>();
            for (BlockPos at : found) {
                StorageTankBlockEntity tank = StorageTankBlock.tankAt(level, at);
                GasHandler handler = tank != null ? tank.gas(null)
                        : level.getBlockEntity(at) instanceof com.redplanet.habitat.GasTankBlockEntity gasTank ? gasTank : null;
                if (handler != null && handler.kind() == kind) {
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

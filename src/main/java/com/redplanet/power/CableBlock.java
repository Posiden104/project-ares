package com.redplanet.power;

import com.mojang.serialization.MapCodec;
import com.redplanet.machine.SolarPanelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Power cable. Joins to other cables, to solar panels, and to anything that takes or gives power, and
 * carries power between them as one {@link PowerNetworks network}. Holds no power itself.
 *
 * <p>The six connection properties are only for the model and the hitbox. What the network actually
 * reaches is worked out from the blocks around it, so a connection that has not been drawn yet still
 * carries power.
 *
 * <p>A solar panel is only four pixels tall, so an arm at the cable's own height would float above it.
 * Toward a panel beside it the cable drops to the ground and runs in at the panel's height
 * ({@link Link#PANEL}). A panel's top is its cells and never takes a cable.
 */
public class CableBlock extends Block {
    public static final MapCodec<CableBlock> CODEC = simpleCodec(CableBlock::new);

    /** What a cable joins on one side, which decides the arm drawn there. */
    public enum Link implements StringRepresentable {
        NONE("none"),
        CABLE("cable"),
        PANEL("panel");

        private final String name;

        Link(String name) {
            this.name = name;
        }

        public boolean connected() {
            return this != NONE;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Link> NORTH = EnumProperty.create("north", Link.class);
    public static final EnumProperty<Link> EAST = EnumProperty.create("east", Link.class);
    public static final EnumProperty<Link> SOUTH = EnumProperty.create("south", Link.class);
    public static final EnumProperty<Link> WEST = EnumProperty.create("west", Link.class);
    public static final EnumProperty<Link> UP = EnumProperty.create("up", Link.class);
    public static final EnumProperty<Link> DOWN = EnumProperty.create("down", Link.class);

    public static final Map<Direction, EnumProperty<Link>> PROPERTY_BY_DIRECTION = new EnumMap<>(Map.of(
            Direction.NORTH, NORTH, Direction.EAST, EAST, Direction.SOUTH, SOUTH,
            Direction.WEST, WEST, Direction.UP, UP, Direction.DOWN, DOWN));

    // Hitboxes, in pixels. The arm toward a side panel runs along the ground, joined to the core by a riser.
    private static final VoxelShape CORE = Block.box(6, 6, 6, 10, 10, 10);
    private static final VoxelShape RISER = Block.box(6, 0, 6, 10, 6, 10);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(6, 6, 0, 10, 10, 6),
            Direction.SOUTH, Block.box(6, 6, 10, 10, 10, 16),
            Direction.WEST, Block.box(0, 6, 6, 6, 10, 10),
            Direction.EAST, Block.box(10, 6, 6, 16, 10, 10),
            Direction.UP, Block.box(6, 10, 6, 10, 16, 10),
            Direction.DOWN, RISER));
    private static final Map<Direction, VoxelShape> LOW_ARM = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(6, 0, 0, 10, 4, 6),
            Direction.SOUTH, Block.box(6, 0, 10, 10, 4, 16),
            Direction.WEST, Block.box(0, 0, 6, 6, 4, 10),
            Direction.EAST, Block.box(10, 0, 6, 16, 4, 10)));

    private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

    public CableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (EnumProperty<Link> property : PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, Link.NONE);
        }
        registerDefaultState(state);
        for (BlockState each : stateDefinition.getPossibleStates()) {
            shapes.put(each, makeShape(each));
        }
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /** The most power a network of this cable carries in a tick, in FE. Iron; copper carries more. */
    public int throughput() {
        return com.redplanet.Tuning.CABLE_THROUGHPUT;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    private static VoxelShape makeShape(BlockState state) {
        VoxelShape shape = CORE;
        for (Direction side : Direction.values()) {
            Link link = state.getValue(PROPERTY_BY_DIRECTION.get(side));
            if (link == Link.PANEL && side.getAxis().isHorizontal()) {
                shape = Shapes.or(shape, LOW_ARM.get(side), RISER);
            } else if (link.connected()) {
                shape = Shapes.or(shape, ARM.get(side));
            }
        }
        return shape.optimize();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.values()) {
            BlockPos neighbour = context.getClickedPos().relative(side);
            state = state.setValue(PROPERTY_BY_DIRECTION.get(side),
                    link(context.getLevel(), neighbour, context.getLevel().getBlockState(neighbour), side));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbourState,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(side), link(level, neighbourPos, neighbourState, side));
    }

    /** What a cable joins on its {@code side}: a conduit, or anything with power on that face. */
    private static Link link(LevelAccessor level, BlockPos neighbourPos, BlockState neighbour, Direction side) {
        if (PowerNetworks.isConduit(neighbour)) {
            // Only through a face the neighbour opens: never onto a panel's cells, nor a sealed cable's
            // closed side.
            if (!PowerNetworks.opens(neighbour, side.getOpposite())) {
                return Link.NONE;
            }
            // A panel beside the cable is lower than the arm, so the arm drops to meet its edge.
            return neighbour.getBlock() instanceof SolarPanelBlock && side.getAxis().isHorizontal()
                    ? Link.PANEL : Link.CABLE;
        }
        boolean powered = !neighbour.isAir() && level instanceof Level world
                && world.getCapability(Capabilities.EnergyStorage.BLOCK, neighbourPos, side.getOpposite()) != null;
        return powered ? Link.CABLE : Link.NONE;
    }

    // --- Keep the network cache honest ---

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            PowerNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            PowerNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        PowerNetworks.invalidate(level, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /**
     * What a cable answers on one face: it takes power in and passes it straight on to the rest of its
     * network, leaving out whoever pushed it. It holds nothing and gives nothing out on request.
     */
    public static IEnergyStorage energy(Level level, BlockPos pos, @Nullable Direction side) {
        return new IEnergyStorage() {
            @Override
            public int receiveEnergy(int amount, boolean simulate) {
                return PowerNetworks.deliver(level, PowerNetworks.get(level, pos), amount,
                        side == null ? null : pos.relative(side), false, simulate);
            }

            @Override
            public int extractEnergy(int amount, boolean simulate) {
                return 0;
            }

            @Override
            public int getEnergyStored() {
                return 0;
            }

            @Override
            public int getMaxEnergyStored() {
                return 0;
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
    }
}

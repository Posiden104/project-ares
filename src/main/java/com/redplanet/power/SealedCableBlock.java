package com.redplanet.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * A sealed cable: a sealed access panel with a cable in it (see {@link com.redplanet.block.AccessPanels}),
 * airtight like any wall, that carries power through its sides. Build it into a habitat wall to bring
 * power in without leaving a hole. With copper cable in it ({@link #COPPER}) it carries copper's share.
 *
 * <p>Every face starts connected. A wrench used on a face disconnects it (and connects it again), so
 * a run can pass beside a machine or another cable without joining it. Otherwise it is a
 * {@link CableBlock} in all but shape: it holds no power and is part of whatever
 * {@link PowerNetworks network} it touches.
 */
public class SealedCableBlock extends Block {
    public static final MapCodec<SealedCableBlock> CODEC = simpleCodec(SealedCableBlock::new);

    /** Whether each face connects. */
    public static final Map<Direction, BooleanProperty> OPEN_BY_DIRECTION = new EnumMap<>(Map.of(
            Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST,
            Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN));

    /** Copper cable inside, so it carries copper's throughput and gives copper cable back. */
    public static final BooleanProperty COPPER = BooleanProperty.create("copper");

    public SealedCableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty property : OPEN_BY_DIRECTION.values()) {
            state = state.setValue(property, true);
        }
        registerDefaultState(state.setValue(COPPER, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH,
                BlockStateProperties.WEST, BlockStateProperties.UP, BlockStateProperties.DOWN, COPPER);
    }

    public static boolean isOpen(BlockState state, Direction face) {
        return state.getValue(OPEN_BY_DIRECTION.get(face));
    }

    /** The wrench: connects or disconnects one face. Returns whether it is now connected. */
    public static boolean toggle(Level level, BlockPos pos, BlockState state, Direction face) {
        boolean open = !isOpen(state, face);
        level.setBlock(pos, state.setValue(OPEN_BY_DIRECTION.get(face), open), Block.UPDATE_ALL);
        level.invalidateCapabilities(pos);
        PowerNetworks.invalidate(level, pos);
        return open;
    }

    // --- Keep the network cache honest ---

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PowerNetworks.invalidate(level, pos);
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

    /** A face's view onto the network, like a plain cable's; nothing at all on a disconnected face. */
    public static @Nullable IEnergyStorage energy(Level level, BlockPos pos, BlockState state, @Nullable Direction side) {
        if (side != null && !isOpen(state, side)) {
            return null;
        }
        return CableBlock.energy(level, pos, side);
    }

    /** A sealed access panel holding this: shift-use with an empty hand takes it out. See {@link com.redplanet.block.AccessPanels}. */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        return com.redplanet.block.AccessPanels.remove(state, level, pos, player);
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos,
            BlockState state) {
        return com.redplanet.block.AccessPanels.pick();
    }
}

package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A sealed duct: a full block of wall with a duct through it. Build it into a habitat wall to bring a
 * duct run through without leaving a gap. It joins ducts, generators and supply vents on every face,
 * and is part of their {@link DuctNetworks network}. A wrench in gas mode cuts a face, as on a duct.
 *
 * <p>A plain duct also holds air back, but it is a thin pipe, and a wall with a pipe in it looks open.
 */
public class SealedDuctBlock extends Block {
    public static final MapCodec<SealedDuctBlock> CODEC = simpleCodec(SealedDuctBlock::new);

    public SealedDuctBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty property : DuctBlock.CUT_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
    }

    /** Which faces a wrench has cut; see {@link DuctBlock#CUT_BY_DIRECTION}. */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DuctBlock.CUT_BY_DIRECTION.values().toArray(new BooleanProperty[0]));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            DuctNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            DuctNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        DuctNetworks.invalidate(level, pos);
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

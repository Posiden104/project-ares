package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A sealed duct: a full block of wall with a duct through it. Build it into a habitat wall to bring a
 * duct run through without leaving a gap. It joins ducts, generators and supply vents on every face,
 * and is part of their {@link DuctNetworks network}.
 *
 * <p>A plain duct also holds air back, but it is a thin pipe, and a wall with a pipe in it looks open.
 */
public class SealedDuctBlock extends Block {
    public static final MapCodec<SealedDuctBlock> CODEC = simpleCodec(SealedDuctBlock::new);

    public SealedDuctBlock(BlockBehaviour.Properties properties) {
        super(properties);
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
}

package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A thin layer on the ground that you walk over: cable bundles, ship debris, sparking wire, a leak. No
 * collision and no seal (it is on the leak list), so a room with one on its floor still leaks as if
 * the floor were open there.
 */
public class FloorDebrisBlock extends Block {
    public static final MapCodec<FloorDebrisBlock> CODEC = simpleCodec(FloorDebrisBlock::new);
    private static final VoxelShape LAYER = Block.box(0, 0, 0, 16, 1, 16);

    public FloorDebrisBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LAYER;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}

package com.redplanet.beacon;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The antenna dish: caps a signal beacon's mast of hull frames and carries its signal much further
 * ({@link SignalBeaconBlock#LONG_RANGE}). On its own it does nothing.
 */
public class AntennaDishBlock extends Block {
    public static final MapCodec<AntennaDishBlock> CODEC = simpleCodec(AntennaDishBlock::new);
    /** A mount on the mast, the dish, and the feed horn standing up out of it. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(6, 0, 6, 10, 4, 10), Block.box(1, 4, 1, 15, 7, 15),
            Block.box(7, 7, 7, 9, 13, 9));

    public AntennaDishBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}

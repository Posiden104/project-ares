package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A radioisotope generator salvaged from the wreck: a small, steady trickle of power that never runs
 * out. See {@link com.redplanet.Tuning#RTG_OUTPUT_PER_TICK} for why it is sized to exactly one
 * oxygen generator.
 */
public class RtgBlock extends BaseEntityBlock {
    public static final MapCodec<RtgBlock> CODEC = simpleCodec(RtgBlock::new);

    public RtgBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RtgBlockEntity(pos, state);
    }

    /** Server only: power is decided on the server and nowhere else. */
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, RedPlanetBlockEntities.RTG.get(), RtgBlockEntity::serverTick);
    }
}

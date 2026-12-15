package com.redplanet.mainframe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A mainframe power port: a face block that takes FE from cables on any side and gives it to its
 * mainframe's terminal (see {@link MainframePortBlockEntity}). Each port is an endpoint of whatever cable
 * network touches it, so ports fed by separate runs each take their run's full amount.
 */
public class MainframePortBlock extends BaseEntityBlock {
    public static final MapCodec<MainframePortBlock> CODEC = simpleCodec(MainframePortBlock::new);
    /** Part of a working mainframe: its light is on. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public MainframePortBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MainframePortBlockEntity(pos, state);
    }
}

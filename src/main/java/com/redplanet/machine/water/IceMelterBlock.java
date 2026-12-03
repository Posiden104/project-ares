package com.redplanet.machine.water;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Melts ice and permafrost into water. See {@link IceMelterBlockEntity}. */
public class IceMelterBlock extends WaterMachineBlock {
    public static final MapCodec<IceMelterBlock> CODEC = simpleCodec(IceMelterBlock::new);

    public IceMelterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends WaterMachineBlockEntity> type() {
        return RedPlanetBlockEntities.ICE_MELTER.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IceMelterBlockEntity(pos, state);
    }
}

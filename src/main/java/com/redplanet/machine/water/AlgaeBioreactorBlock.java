package com.redplanet.machine.water;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A tank of algae that turns a room's CO2 back into air. See {@link AlgaeBioreactorBlockEntity}. */
public class AlgaeBioreactorBlock extends WaterMachineBlock {
    public static final MapCodec<AlgaeBioreactorBlock> CODEC = simpleCodec(AlgaeBioreactorBlock::new);

    public AlgaeBioreactorBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends WaterMachineBlockEntity> type() {
        return RedPlanetBlockEntities.ALGAE_BIOREACTOR.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AlgaeBioreactorBlockEntity(pos, state);
    }
}

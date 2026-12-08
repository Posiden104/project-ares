package com.redplanet.machine.water;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Hydrogen and CO2 into methane and water. See {@link SabatierReactorBlockEntity}. */
public class SabatierReactorBlock extends WaterMachineBlock {
    public static final MapCodec<SabatierReactorBlock> CODEC = simpleCodec(SabatierReactorBlock::new);

    public SabatierReactorBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** The gas a face joins a duct with: hydrogen at the back, methane at the top, none elsewhere. */
    public static @Nullable Gas gasAt(BlockState state, Direction face) {
        if (face == state.getValue(FACING).getOpposite()) {
            return Gas.H2;
        }
        return face == Direction.UP ? Gas.CH4 : null;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends WaterMachineBlockEntity> type() {
        return RedPlanetBlockEntities.SABATIER_REACTOR.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SabatierReactorBlockEntity(pos, state);
    }
}

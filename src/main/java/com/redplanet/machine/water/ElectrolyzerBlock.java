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

/** Splits water into oxygen and hydrogen. See {@link ElectrolyzerBlockEntity}. */
public class ElectrolyzerBlock extends WaterMachineBlock {
    public static final MapCodec<ElectrolyzerBlock> CODEC = simpleCodec(ElectrolyzerBlock::new);

    public ElectrolyzerBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** What comes out of a face: hydrogen out of the back, oxygen out of every other face. */
    public static Gas gasOut(BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite() ? Gas.H2 : Gas.O2;
    }

    /** Used empty-handed: opens its screen (tanks, power and dump modes). */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hitResult) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ElectrolyzerBlockEntity electrolyzer) {
            player.openMenu(electrolyzer, pos);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends WaterMachineBlockEntity> type() {
        return RedPlanetBlockEntities.ELECTROLYZER.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectrolyzerBlockEntity(pos, state);
    }
}

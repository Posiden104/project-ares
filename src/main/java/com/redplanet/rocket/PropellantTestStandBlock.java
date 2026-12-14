package com.redplanet.rocket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A creative-only stand-in for a rocket's tanks, so a fuel loader can be tested before the rocket
 * exists. It holds one tier 1 rocket's methane and oxygen. Use it to read what it holds; use it while
 * sneaking to empty it.
 */
public class PropellantTestStandBlock extends BaseEntityBlock {
    public static final MapCodec<PropellantTestStandBlock> CODEC = simpleCodec(PropellantTestStandBlock::new);

    public PropellantTestStandBlock(BlockBehaviour.Properties properties) {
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
        return new PropellantTestStandBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof PropellantTestStandBlockEntity stand) {
            if (player.isShiftKeyDown()) {
                stand.empty();
                player.displayClientMessage(Component.translatable("message.redplanet.propellant_test_stand.emptied"), true);
            } else {
                player.displayClientMessage(stand.readout(), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PropellantTestStandBlockEntity stand
                ? FuelLoaderBlockEntity.signal(stand) : 0;
    }
}

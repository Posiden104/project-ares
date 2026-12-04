package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.ShipDoorBlock;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A ship's airlock door that the crash jammed shut. It will not open, by hand or by redstone, until it
 * is repaired with {@link #REPAIR_COST} scrap metal, after which it is an ordinary ship door.
 */
public class DamagedAirlockDoorBlock extends ShipDoorBlock {
    public static final MapCodec<ShipDoorBlock> CODEC = simpleCodec(DamagedAirlockDoorBlock::new);
    public static final BooleanProperty JAMMED = BooleanProperty.create("jammed");
    public static final int REPAIR_COST = 4;

    public DamagedAirlockDoorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(JAMMED, true));
    }

    @Override
    public MapCodec<ShipDoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(JAMMED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(JAMMED, true);
    }

    @Override
    public void setOpen(@Nullable Entity entity, Level level, BlockState state, BlockPos pos, boolean open) {
        if (open && state.getValue(JAMMED)) {
            return; // jammed: nothing opens it, neither a hand nor a redstone signal
        }
        super.setOpen(entity, level, state, pos, open);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(JAMMED)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.door.jammed", REPAIR_COST), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(JAMMED) || !stack.is(RedPlanetItems.SCRAP_METAL.get())) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (stack.getCount() < REPAIR_COST) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.door.jammed", REPAIR_COST), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            stack.shrink(REPAIR_COST);
            BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
            for (BlockPos half : new BlockPos[] {lower, lower.above()}) {
                BlockState there = level.getBlockState(half);
                if (there.getBlock() instanceof DamagedAirlockDoorBlock) {
                    level.setBlock(half, there.setValue(JAMMED, false), Block.UPDATE_ALL);
                }
            }
            level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.8F);
            player.displayClientMessage(Component.translatable("message.redplanet.door.repaired"), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}

package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The empty sealed access panel: an airtight block of wall with a socket through it. Use a cable,
 * copper cable, duct, fluid pipe or signal wire on it to seal one in ({@link AccessPanels}).
 */
public class SealedAccessPanelBlock extends Block {
    public static final MapCodec<SealedAccessPanelBlock> CODEC = simpleCodec(SealedAccessPanelBlock::new);

    public SealedAccessPanelBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        return AccessPanels.insert(stack, level, pos, player);
    }
}

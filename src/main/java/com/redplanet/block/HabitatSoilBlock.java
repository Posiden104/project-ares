package com.redplanet.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/**
 * Regolith washed with meltwater until things will grow in it: the bio dome's ground.
 *
 * <p>It is dirt as far as plants are concerned (it is in {@code minecraft:dirt}, which is what
 * saplings and most plants check), and a hoe tills it into vanilla farmland. Bare regolith is
 * neither — nothing grows on the planet's own surface.
 */
public class HabitatSoilBlock extends Block {
    public HabitatSoilBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockState getToolModifiedState(
            BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate) {
        if (itemAbility == ItemAbilities.HOE_TILL && context.getItemInHand().canPerformAction(itemAbility)) {
            // The same conditions vanilla puts on tilling dirt: from above or the side, with room above.
            BlockPos pos = context.getClickedPos();
            if (context.getClickedFace() != Direction.DOWN && context.getLevel().getBlockState(pos.above()).isAir()) {
                return Blocks.FARMLAND.defaultBlockState();
            }
            return null;
        }
        return super.getToolModifiedState(state, context, itemAbility, simulate);
    }
}

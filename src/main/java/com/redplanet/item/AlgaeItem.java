package com.redplanet.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BonemealableBlock;

/**
 * Algae from a bioreactor. Eaten, it is a little food. Used on a crop or sapling, it works as
 * fertiliser, the same as bone meal and under the same rule: only inside a pressurized room
 * ({@code DomeGrowth}). Fed to a methane generator it is fuel, and the fabricator presses it into
 * bioplastic.
 */
public class AlgaeItem extends Item {
    public AlgaeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof BonemealableBlock)) {
            return InteractionResult.PASS; // not a plant: eat it instead
        }
        if (BoneMealItem.applyBonemeal(context.getItemInHand(), context.getLevel(), context.getClickedPos(),
                context.getPlayer())) {
            if (!context.getLevel().isClientSide) {
                context.getLevel().levelEvent(1505, context.getClickedPos(), 15); // the bone meal sparkle
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }
}

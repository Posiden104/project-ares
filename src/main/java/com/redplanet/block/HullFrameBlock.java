package com.redplanet.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Exposed structural ribs.
 *
 * <p>Behaves like iron bars, except for one piece of vanilla face-hiding that is wrong for an open
 * lattice. {@link IronBarsBlock#skipRendering} drops the faces between two <i>vertically stacked</i>
 * panes unconditionally. On a solid pane like glass that is free — those caps are buried inside the
 * join and nobody can see them. On a lattice you can see right through the gaps, so the missing
 * caps read as a hole punched through the middle of a stack.
 *
 * <p>The horizontal case is kept: where two frames actually connect side to side, hiding the pair
 * of touching arm faces is correct and avoids drawing both of them.
 */
public class HullFrameBlock extends IronBarsBlock {

    public HullFrameBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentBlockState, Direction side) {
        if (adjacentBlockState.is(this)) {
            if (!side.getAxis().isHorizontal()) {
                // Vanilla returns true here. Keep the caps.
                return false;
            }
            return state.getValue(PROPERTY_BY_DIRECTION.get(side))
                    && adjacentBlockState.getValue(PROPERTY_BY_DIRECTION.get(side.getOpposite()));
        }
        return super.skipRendering(state, adjacentBlockState, side);
    }
}

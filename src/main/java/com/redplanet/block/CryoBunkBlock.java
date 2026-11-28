package com.redplanet.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Crew quarters: a cryo bunk you can sleep in and respawn at.
 *
 * <p>A real {@link BedBlock} underneath, on purpose. Vanilla recognises beds by type in several
 * places — setting the respawn point, finding a stand-up spot on respawn, skipping the night — and
 * subclassing keeps every one of them working with no extra code. It relies on the Red Planet's
 * dimension type having {@code bed_works: true}; in a dimension without it, beds explode.
 *
 * <p>The one thing changed is how it is drawn. A vanilla bed has no block model — it is drawn by a
 * block entity renderer from a dyed bed texture. This draws from an ordinary JSON model instead, so
 * it needs no block entity at all.
 */
public class CryoBunkBlock extends BedBlock {

    public CryoBunkBlock(BlockBehaviour.Properties properties) {
        super(DyeColor.LIGHT_GRAY, properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** No block entity: the bed one exists only to feed the bed renderer, which this does not use. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }
}

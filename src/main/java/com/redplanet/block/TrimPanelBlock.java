package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The trimmed habitat panel: a white panel with a blue band along one edge of each side face, and
 * plain panel on its top and bottom so a stripe never shows on a floor or a ceiling.
 *
 * <p>The band is a skirting line ({@link Half#BOTTOM}) or, flipped, a ceiling line ({@link Half#TOP}).
 * It is placed like a slab: against a ceiling, or high on the side of a block, it goes to the top.
 */
public class TrimPanelBlock extends Block {
    public static final MapCodec<TrimPanelBlock> CODEC = simpleCodec(TrimPanelBlock::new);
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;

    public TrimPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HALF, Half.BOTTOM));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        boolean top = face == Direction.DOWN
                || (face != Direction.UP && context.getClickLocation().y - pos.getY() > 0.5);
        return defaultBlockState().setValue(HALF, top ? Half.TOP : Half.BOTTOM);
    }
}

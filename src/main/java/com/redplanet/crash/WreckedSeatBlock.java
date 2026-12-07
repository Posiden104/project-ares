package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.Wrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A crash seat, each one wrecked its own way. {@link #DAMAGE}: 0, the right armrest left and the back
 * leaning right; 1, the same mirrored (left armrest, back leaning left); 2, the back torn off and lying
 * on the ground behind; 3, both armrests gone, the cushion split and the back folded forward over it.
 * Placed at random; a wrench steps through them.
 */
public class WreckedSeatBlock extends CrashDecorBlock implements Wrenchable {
    public static final MapCodec<WreckedSeatBlock> CODEC = simpleCodec(p -> new WreckedSeatBlock(p, 2, 0, 2, 14, 15, 14));
    public static final int VARIANTS = 4;
    public static final IntegerProperty DAMAGE = IntegerProperty.create("damage", 0, VARIANTS - 1);

    public WreckedSeatBlock(BlockBehaviour.Properties properties, double x1, double y1, double z1, double x2, double y2, double z2) {
        super(properties, x1, y1, z1, x2, y2, z2);
        registerDefaultState(defaultBlockState().setValue(DAMAGE, 0));
    }

    @Override
    protected MapCodec<? extends CrashDecorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DAMAGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(DAMAGE, context.getLevel().getRandom().nextInt(VARIANTS));
    }

    @Override
    public void wrench(Level level, BlockPos pos, BlockState state, Player player, Direction face) {
        int next = (state.getValue(DAMAGE) + 1) % VARIANTS;
        level.setBlock(pos, state.setValue(DAMAGE, next), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 0.8F);
        player.displayClientMessage(Component.translatable("message.redplanet.wrecked_seat." + next), true);
    }
}

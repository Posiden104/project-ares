package com.redplanet.beacon;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The signal beacon: a transmitter that marks where it stands on the HUD of everyone within range, so a
 * crew can find the ship (or the base) again.
 *
 * <p>It needs a mast: at least {@link #MAST_FRAMES} hull frames stacked straight up on top of it. With
 * that it reaches {@link #SHORT_RANGE} blocks. Cap the mast with an {@link RedPlanetBlocks#ANTENNA_DISH
 * antenna dish} and it reaches {@link #LONG_RANGE}. Use it with an empty hand to read its state.
 *
 * <p>The beacons themselves are kept by {@link SignalBeacons}, so they still show from far away, where
 * their chunks are not loaded.
 */
public class SignalBeaconBlock extends Block {
    public static final MapCodec<SignalBeaconBlock> CODEC = simpleCodec(SignalBeaconBlock::new);
    /** Hull frames a mast needs. */
    public static final int MAST_FRAMES = 3;
    /** Range with a bare mast, in blocks: eight chunks. */
    public static final int SHORT_RANGE = 8 * 16;
    /** Range with an antenna dish on the mast, in blocks: sixty-four chunks. */
    public static final int LONG_RANGE = 64 * 16;
    /** The tallest mast it looks up, so a frame tower to the sky costs nothing. */
    private static final int MAX_MAST = 32;

    public SignalBeaconBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /** How far the beacon at {@code pos} reaches with the mast it has now, in blocks; 0 without a mast. */
    public static int range(BlockGetter level, BlockPos pos) {
        int frames = 0;
        BlockPos.MutableBlockPos at = pos.mutable().move(0, 1, 0);
        while (frames < MAX_MAST && level.getBlockState(at).is(RedPlanetBlocks.HULL_FRAME.get())) {
            frames++;
            at.move(0, 1, 0);
        }
        if (frames < MAST_FRAMES) {
            return 0;
        }
        return level.getBlockState(at).is(RedPlanetBlocks.ANTENNA_DISH.get()) ? LONG_RANGE : SHORT_RANGE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            SignalBeacons.get(server).put(pos, range(level, pos));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level instanceof ServerLevel server && !newState.is(this)) {
            SignalBeacons.get(server).remove(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!level.isClientSide) {
            int range = range(level, pos);
            if (level instanceof ServerLevel server) {
                SignalBeacons.get(server).put(pos, range);
            }
            player.displayClientMessage(range == 0
                    ? Component.translatable("message.redplanet.signal_beacon.no_mast", MAST_FRAMES)
                    : Component.translatable(range == LONG_RANGE
                            ? "message.redplanet.signal_beacon.dish" : "message.redplanet.signal_beacon.mast", range), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.habitat.AirReading;
import com.redplanet.habitat.AirSpaces;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A pressure door: a ship door that will not open while the air on its two sides differs by more than
 * {@link Tuning#PRESSURE_DOOR_MAX_DIFFERENCE}, by hand or by redstone. It always closes. Pump or fill
 * the airlock first, and it opens; a door that would vent a room into the dark stays shut.
 *
 * <p>Off the Red Planet both sides always match.
 */
public class PressureDoorBlock extends DoorBlock {
    public static final MapCodec<PressureDoorBlock> CODEC = simpleCodec(PressureDoorBlock::new);

    public PressureDoorBlock(BlockBehaviour.Properties properties) {
        super(ShipDoorBlock.SHIP, properties);
    }

    @Override
    public MapCodec<PressureDoorBlock> codec() {
        return CODEC;
    }

    /** The lower half of the door this half belongs to. */
    private static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    /** The pressures on the door's two sides, in full pressures: the side it faces, then the other. */
    public static double[] sides(ServerLevel level, BlockState state, BlockPos pos) {
        BlockPos lower = lower(state, pos);
        Direction facing = state.getValue(FACING);
        return new double[] {pressure(level, lower.relative(facing)), pressure(level, lower.relative(facing.getOpposite()))};
    }

    private static double pressure(ServerLevel level, BlockPos pos) {
        AirReading air = AirSpaces.read(level, pos);
        return air == null ? 0.0 : air.pressure();
    }

    /** Whether the air on its two sides is close enough for it to open. */
    public static boolean matched(ServerLevel level, BlockState state, BlockPos pos) {
        double[] sides = sides(level, state, pos);
        return Math.abs(sides[0] - sides[1]) <= Tuning.PRESSURE_DOOR_MAX_DIFFERENCE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!state.getValue(OPEN) && level instanceof ServerLevel server && !matched(server, state, pos)) {
            double[] sides = sides(server, state, pos);
            player.displayClientMessage(Component.translatable("message.redplanet.pressure_door.locked",
                    Math.round(sides[1] * 100), Math.round(sides[0] * 100)).withStyle(ChatFormatting.RED), true);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.6F);
            return InteractionResult.CONSUME;
        }
        if (!state.getValue(OPEN) && level.isClientSide) {
            // The server decides; it sends the door's new state back if it opened.
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    /** A redstone signal opens it only when the sides match; losing the signal always closes it. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos,
            boolean movedByPiston) {
        boolean powered = level.hasNeighborSignal(pos)
                || level.hasNeighborSignal(pos.relative(state.getValue(HALF) == DoubleBlockHalf.LOWER
                        ? Direction.UP : Direction.DOWN));
        if (powered && !state.getValue(OPEN) && level instanceof ServerLevel server && !matched(server, state, pos)) {
            if (state.getValue(POWERED) != powered) {
                level.setBlock(pos, state.setValue(POWERED, true), Block.UPDATE_CLIENTS);
            }
            return;
        }
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, movedByPiston);
    }
}

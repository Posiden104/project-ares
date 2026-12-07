package com.redplanet.machine.workbench;

import com.mojang.serialization.MapCodec;
import com.redplanet.machine.tier2.LongMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The suit workbench: a two-block bench where suit upgrades are fitted into space suit pieces. It needs
 * power, and nothing else. See {@link SuitWorkbenchBlockEntity}.
 */
public class SuitWorkbenchBlock extends LongMachineBlock {
    public static final MapCodec<SuitWorkbenchBlock> CODEC = simpleCodec(SuitWorkbenchBlock::new);

    public SuitWorkbenchBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.HEAD));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isHead(state) ? new SuitWorkbenchBlockEntity(pos, state) : null;
    }

    @Override
    protected void spill(Level level, BlockPos head) {
        if (level.getBlockEntity(head) instanceof SuitWorkbenchBlockEntity bench) {
            Containers.dropItemStack(level, head.getX(), head.getY(), head.getZ(), bench.rack().getStackInSlot(0));
            bench.rack().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY);
        }
    }

    @Override
    protected void open(Level level, BlockPos head, Player player) {
        if (level.getBlockEntity(head) instanceof SuitWorkbenchBlockEntity bench) {
            player.openMenu(bench, head);
        }
    }
}

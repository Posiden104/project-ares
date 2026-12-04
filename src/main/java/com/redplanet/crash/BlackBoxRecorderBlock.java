package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The black box: a recorder from the ship's data core. Its first use per player tells the crash's story
 * in chat and grants the {@code redplanet:crash_log} advancement, which is what remembers it was read.
 */
public class BlackBoxRecorderBlock extends CrashDecorBlock {
    public static final MapCodec<BlackBoxRecorderBlock> CODEC = simpleCodec(p -> new BlackBoxRecorderBlock(p, 3, 0, 3, 13, 8, 13));
    public static final ResourceLocation CRASH_LOG = ResourceLocation.fromNamespaceAndPath("redplanet", "crash_log");

    public BlackBoxRecorderBlock(BlockBehaviour.Properties properties, double x1, double y1, double z1, double x2, double y2, double z2) {
        super(properties, x1, y1, z1, x2, y2, z2);
    }

    @Override
    protected MapCodec<? extends CrashDecorBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        MinecraftServer server = serverPlayer.getServer();
        AdvancementHolder log = server == null ? null : server.getAdvancements().get(CRASH_LOG);
        if (log == null) {
            return InteractionResult.SUCCESS;
        }
        boolean first = !serverPlayer.getAdvancements().getOrStartProgress(log).isDone();
        if (first) {
            for (String criterion : log.value().criteria().keySet()) {
                serverPlayer.getAdvancements().award(log, criterion);
            }
            serverPlayer.sendSystemMessage(Component.translatable("message.redplanet.black_box.1"));
            serverPlayer.sendSystemMessage(Component.translatable("message.redplanet.black_box.2"));
            serverPlayer.sendSystemMessage(Component.translatable("message.redplanet.black_box.3"));
        } else {
            serverPlayer.sendSystemMessage(Component.translatable("message.redplanet.black_box.again"));
        }
        return InteractionResult.SUCCESS;
    }
}

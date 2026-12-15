package com.redplanet.rocket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * An assembled tier 1 rocket, from its five parts. It is placed only on a finished launch pad (a 3×3 of
 * pad blocks); anywhere else the player is told why not.
 *
 * <p>R3 stops here: the rocket entity that stands on the pad, takes fuel and flies is R4. Until then a
 * finished pad says it is ready and the rocket stays in the hand.
 */
public class RocketItem extends RocketPartItem {
    public RocketItem(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clicked = context.getClickedPos();
        if (level.isClientSide || player == null) {
            return InteractionResult.SUCCESS;
        }
        if (!LaunchPads.isPad(level, clicked)) {
            player.displayClientMessage(Component.translatable("message.redplanet.rocket.needs_pad")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        LaunchPads.Found pad = LaunchPads.find(level, clicked);
        if (!pad.finished()) {
            player.displayClientMessage(Component.translatable("message.redplanet.rocket.pad_unfinished", pad.best(),
                    LaunchPads.SIZE * LaunchPads.SIZE).withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        player.displayClientMessage(Component.translatable("message.redplanet.rocket.pad_ready")
                .withStyle(ChatFormatting.YELLOW), true);
        return InteractionResult.CONSUME;
    }
}

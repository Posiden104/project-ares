package com.redplanet.rover;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/** A trailer, folded up: use it on the ground to set it down, its tow bar the way you face. */
public class TrailerItem extends Item {
    public TrailerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        Player player = context.getPlayer();
        float yaw = player == null ? 0.0F : player.getYRot();
        ItemStack stack = context.getItemInHand();
        if (!TrailerEntity.place(level, pos, yaw, stack)) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.redplanet.rover.no_room"), true);
            }
            return InteractionResult.FAIL;
        }
        level.playSound(null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.NEUTRAL, 0.8F, 1.0F);
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.redplanet.trailer").withStyle(ChatFormatting.GRAY));
        if (stack.has(DataComponents.CONTAINER)) {
            lines.add(Component.translatable("tooltip.redplanet.rover.cargo").withStyle(ChatFormatting.GRAY));
        }
    }
}

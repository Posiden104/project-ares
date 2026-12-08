package com.redplanet.machine.hangar;

import com.redplanet.item.RedPlanetDataComponents;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The Hangar Remote: used on a hangar controller or its door, it links to that hangar; used anywhere else
 * (or with the hangar key), it presses the button. See {@link HangarRemote}.
 */
public class HangarRemoteItem extends Item {
    public HangarRemoteItem(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (HangarRemote.link(context.getLevel(), context.getClickedPos(), context.getItemInHand(), context.getPlayer())) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            HangarRemote.press(server, stack.get(RedPlanetDataComponents.HANGAR_LINK.get()), player.position(), player);
        }
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.redplanet.hangar_remote").withStyle(net.minecraft.ChatFormatting.GRAY));
        HangarRemote.tooltip(stack.get(RedPlanetDataComponents.HANGAR_LINK.get()), lines);
    }
}

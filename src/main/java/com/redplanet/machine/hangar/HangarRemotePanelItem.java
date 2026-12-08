package com.redplanet.machine.hangar;

import com.redplanet.item.RedPlanetDataComponents;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/**
 * The Hangar Remote Panel as an item: used on a hangar controller or its door it links to that hangar
 * instead of being placed; anywhere else it places the panel, which keeps the link.
 */
public class HangarRemotePanelItem extends BlockItem {
    public HangarRemotePanelItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (HangarRemote.link(context.getLevel(), context.getClickedPos(), context.getItemInHand(), context.getPlayer())) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.redplanet.hangar_remote_panel").withStyle(net.minecraft.ChatFormatting.GRAY));
        HangarRemote.tooltip(stack.get(RedPlanetDataComponents.HANGAR_LINK.get()), lines);
    }
}

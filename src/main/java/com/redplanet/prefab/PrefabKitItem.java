package com.redplanet.prefab;

import com.redplanet.item.RedPlanetDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** A prefab kit, named for the building it makes. One kit block serves every blueprint. */
public class PrefabKitItem extends BlockItem {
    public PrefabKitItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** A kit for this blueprint. */
    public static ItemStack of(net.minecraft.world.item.Item kit, ResourceLocation blueprint) {
        ItemStack stack = new ItemStack(kit);
        stack.set(RedPlanetDataComponents.BLUEPRINT.get(), blueprint);
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation blueprint = stack.get(RedPlanetDataComponents.BLUEPRINT.get());
        return blueprint == null ? super.getName(stack)
                : Component.translatable("item.redplanet.prefab_kit.named", Prefabs.name(blueprint));
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (!context.getItemInHand().has(RedPlanetDataComponents.BLUEPRINT.get())) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide) {
                context.getPlayer().displayClientMessage(Component.translatable("message.redplanet.prefab.no_blueprint"), true);
            }
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(stack.has(RedPlanetDataComponents.BLUEPRINT.get())
                ? "tooltip.redplanet.prefab_kit" : "tooltip.redplanet.prefab_kit.blank").withStyle(ChatFormatting.GRAY));
    }
}

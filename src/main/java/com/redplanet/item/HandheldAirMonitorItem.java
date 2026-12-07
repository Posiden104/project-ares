package com.redplanet.item;

import com.redplanet.habitat.LeakTracer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The handheld air monitor: its screen reads the air where you stand. Use it to look for the leak: a
 * light flies from it to where the air gets out ({@link LeakTracer}).
 */
public class HandheldAirMonitorItem extends Item {
    public HandheldAirMonitorItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            LeakTracer.trace(server, BlockPos.containing(player.getEyePosition()),
                    player.getEyePosition().add(player.getLookAngle().scale(0.5)).add(0, -0.3, 0), player);
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}

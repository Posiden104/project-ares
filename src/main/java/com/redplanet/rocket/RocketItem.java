package com.redplanet.rocket;

import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.weather.RedPlanetEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * An assembled tier 1 rocket, from its five parts. Used on a finished launch pad (a 3×3 of pad blocks) it
 * stands up in the middle as a {@link RocketEntity}; anywhere else the player is told why not. A rocket
 * picked back up with a wrench keeps its fuel on the item.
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
        BlockPos centre = pad.centre();
        double x = centre.getX() + 0.5;
        double y = centre.getY() + 1.0;
        double z = centre.getZ() + 0.5;
        if (!level.getEntitiesOfClass(RocketEntity.class, new AABB(centre).inflate(1.0, 0.0, 1.0).expandTowards(0, 6, 0))
                .isEmpty()) {
            player.displayClientMessage(Component.translatable("message.redplanet.rocket.pad_taken")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        RocketEntity rocket = RedPlanetEntities.ROCKET.get().create(level);
        if (rocket == null) {
            return InteractionResult.FAIL;
        }
        // Its window and door face the player who stood it up.
        float yaw = Mth.wrapDegrees(Math.round(player.getYRot() / 90.0F) * 90.0F + 180.0F);
        rocket.moveTo(x, y, z, yaw, 0.0F);
        if (!level.noCollision(rocket, rocket.getBoundingBox())) {
            player.displayClientMessage(Component.translatable("message.redplanet.rocket.no_room")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        RocketEntity.Propellant fuel = stack.get(RedPlanetDataComponents.ROCKET_PROPELLANT.get());
        if (fuel != null) {
            rocket.setPropellant(fuel.methane(), fuel.oxygen());
        }
        rocket.setPad(centre);
        ((ServerLevel) level).addFreshEntity(rocket);
        level.playSound(null, x, y, z, net.minecraft.sounds.SoundEvents.NETHERITE_BLOCK_PLACE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.6F);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RocketEntity.Propellant fuel = stack.get(RedPlanetDataComponents.ROCKET_PROPELLANT.get());
        if (fuel != null) {
            tooltip.add(Component.translatable("tooltip.redplanet.rocket.fuel", String.format("%.0f", fuel.methane()),
                    String.format("%.0f", fuel.oxygen())).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}

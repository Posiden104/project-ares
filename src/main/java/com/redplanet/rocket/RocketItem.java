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
 * An assembled rocket, from its parts: tier 1 from aluminium alloy, tier 2 from nitinol, the tier 3 ship from
 * triad alloy. Used on a finished launch pad (a 3×3 of pad blocks) it stands up in the middle as a
 * {@link RocketEntity}; on a moon it stands on any solid ground, as it does when it lands there. The tier 3
 * ship is too heavy for either: it is stood up only on a heavy pad (5×5), in any world. Anywhere else the player is told why not. A rocket
 * picked back up with a wrench keeps its fuel on the item.
 */
public class RocketItem extends RocketPartItem {
    private final int tier;

    public RocketItem(Item.Properties properties, int tier) {
        super(properties.stacksTo(1));
        this.tier = tier;
    }

    public int tier() {
        return tier;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clicked = context.getClickedPos();
        if (level.isClientSide || player == null) {
            return InteractionResult.SUCCESS;
        }
        BlockPos centre;
        boolean ship = tier >= RocketEntity.SHIP_TIER;
        if (LaunchPads.isPad(level, clicked)) {
            LaunchPads.Found pad = LaunchPads.findToPlace(level, clicked, tier);
            if (!pad.finished()) {
                player.displayClientMessage(Component.translatable(ship ? "message.redplanet.rocket.heavy_pad_unfinished"
                        : "message.redplanet.rocket.pad_unfinished", pad.best(), pad.needed()).withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            centre = pad.centre();
        } else if (!ship && com.redplanet.RedPlanetDimensions.isMoon(level.dimension())
                && context.getClickedFace() == net.minecraft.core.Direction.UP
                && level.getBlockState(clicked).isFaceSturdy(level, clicked, net.minecraft.core.Direction.UP)) {
            centre = clicked;
        } else {
            player.displayClientMessage(Component.translatable(ship ? "message.redplanet.rocket.needs_heavy_pad"
                            : "message.redplanet.rocket.needs_pad")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        double x = centre.getX() + 0.5;
        double y = centre.getY() + 1.0;
        double z = centre.getZ() + 0.5;
        if (!level.getEntitiesOfClass(RocketEntity.class, new AABB(centre).inflate(ship ? 2.0 : 1.0, 0.0, ship ? 2.0 : 1.0).expandTowards(0, 6, 0))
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
        // The tier first: it decides the rocket's size and its tanks.
        rocket.setTier(tier);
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
        rocket.setPad(LaunchPads.isPad(level, centre) ? centre : null);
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
            Component held = tier >= RocketEntity.SHIP_TIER
                    ? Component.translatable("tooltip.redplanet.rocket.fuel_methane", String.format("%.0f", fuel.methane()))
                    : Component.translatable("tooltip.redplanet.rocket.fuel", String.format("%.0f", fuel.methane()),
                            String.format("%.0f", fuel.oxygen()));
            tooltip.add(held.copy().withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}

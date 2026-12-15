package com.redplanet.rocket;

import com.redplanet.RedPlanet;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

/** Keeps the pilot in the seat while the rocket is in the air. */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class RocketEvents {
    private RocketEvents() {}

    /**
     * Sneaking doesn't get a player out of a flying rocket. Only the sneak key is stopped: death, a
     * teleport command or the rocket being removed still take the rider out.
     */
    @SubscribeEvent
    public static void onDismount(EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityBeingMounted() instanceof RocketEntity rocket)
                || !(event.getEntityMounting() instanceof Player player)) {
            return;
        }
        if (rocket.flying() && !rocket.travelling() && !rocket.isRemoved() && player.isAlive() && player.isShiftKeyDown()) {
            event.setCanceled(true);
            if (!player.level().isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.launch.stay_seated")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }
    }
}

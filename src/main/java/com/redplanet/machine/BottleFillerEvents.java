package com.redplanet.machine;

import com.redplanet.RedPlanet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Using a bottle filler while sneaking swaps tanks, whatever is in hand. Vanilla skips a block's use
 * for a sneaking player holding anything, so this catches the click first.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class BottleFillerEvents {
    private BottleFillerEvents() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isSecondaryUseActive()
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof BottleFillerBlock)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player
                && event.getLevel().getBlockEntity(event.getPos()) instanceof BottleFillerBlockEntity filler) {
            filler.swap(player);
        }
    }
}

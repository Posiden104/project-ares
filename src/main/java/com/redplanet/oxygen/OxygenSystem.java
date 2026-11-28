package com.redplanet.oxygen;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDamageTypes;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.environment.MarsGravity;
import com.redplanet.habitat.SealedRoomCheck;
import com.redplanet.network.RedPlanetPayloads;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Drains, refills and enforces oxygen. Server-side only.
 *
 * <p>The shape of a tick: work out whether this player is breathing, move the tank accordingly,
 * punish an empty tank, then tell the client. Nothing here consults the client, and nothing here
 * runs on it.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class OxygenSystem {
    private OxygenSystem() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        // Keep the low-gravity modifiers correct. Normally a no-op — this is a cheap self-heal for
        // any path that puts a player in a dimension without firing a dimension-change event.
        MarsGravity.refresh(player);

        PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
        boolean airless = RedPlanetDimensions.isAirless(player.level().dimension());

        // Creative and spectator players are not the audience for a survival hazard.
        boolean exempt = player.isCreative() || player.isSpectator();

        boolean breathing = !airless || exempt || SealedRoomCheck.isSealed(player);

        if (breathing) {
            oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
            oxygen.resetSuffocation();
        } else {
            oxygen.drain(Tuning.OXYGEN_DRAIN_PER_TICK);
            if (oxygen.isEmpty()) {
                suffocate(player, oxygen);
            }
        }

        // Only players who can actually run out need the gauge.
        if (airless && !exempt) {
            boolean sealed = breathing;
            if (oxygen.shouldSync(sealed)) {
                RedPlanetPayloads.sendOxygen(player, oxygen.getOxygen(), Tuning.MAX_OXYGEN, sealed);
            }
        }
    }

    /**
     * An empty tank is a slow decline, not a kill. The effects land first and are the warning; the
     * damage is paced so a player always has time to get back inside.
     */
    private static void suffocate(ServerPlayer player, PlayerOxygen oxygen) {
        // Short, constantly refreshed effects, so they lift almost immediately once breathing again.
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false));
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0, true, false));

        if (oxygen.tickSuffocation()) {
            player.hurt(
                    RedPlanetDamageTypes.source(player.level(), RedPlanetDamageTypes.OXYGEN_DEPRIVATION),
                    Tuning.SUFFOCATION_DAMAGE);
        }
    }

    // --- Make sure a client is told the state after any event that gives it a fresh world view ---

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getData(RedPlanetAttachments.OXYGEN).invalidateSync();
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getData(RedPlanetAttachments.OXYGEN).invalidateSync();
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
            oxygen.setOxygen(Tuning.MAX_OXYGEN);
            oxygen.resetSuffocation();
            oxygen.invalidateSync();
        }
    }
}

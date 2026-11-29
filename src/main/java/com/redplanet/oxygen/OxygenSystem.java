package com.redplanet.oxygen;

import com.redplanet.weather.DustStorm;
import net.minecraft.core.BlockPos;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDamageTypes;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.environment.PlanetGravity;
import com.redplanet.habitat.RoomState;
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
        // any path that puts a player in a world without firing a dimension-change event.
        PlanetGravity.refresh(player);

        PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
        boolean airless = RedPlanetDimensions.isAirless(player.level().dimension());

        // Creative and spectator players are not the audience for a survival hazard.
        boolean exempt = player.isCreative() || player.isSpectator();

        if (!airless || exempt) {
            // Somewhere with an atmosphere, or not playing survival: always breathing, and no gauge.
            oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
            oxygen.resetSuffocation();
            return;
        }

        RoomState room = currentRoom(player, oxygen);
        switch (room) {
            case PRESSURISED -> {
                oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
                oxygen.resetSuffocation();
            }
            case SEALED -> {
                // Holding what air there is, and slowly losing it. Sealing buys time; only a
                // generator gives it back.
                if (oxygen.tickLeak()) {
                    oxygen.drain(Tuning.OXYGEN_DRAIN_PER_TICK);
                }
            }
            case OPEN -> {
                oxygen.drain(Tuning.OXYGEN_DRAIN_PER_TICK);
                if (inStorm(player)) {
                    oxygen.drain(1);
                }
            }
        }

        if (room != RoomState.PRESSURISED && oxygen.isEmpty()) {
            suffocate(player, oxygen);
        }

        if (oxygen.shouldSync(room)) {
            RedPlanetPayloads.sendOxygen(player, oxygen.getOxygen(), Tuning.MAX_OXYGEN, room);
        }
    }

    /**
     * Out under the sky in a storm at least half strength: grit in the seals costs extra air, every
     * {@link Tuning#STORM_EXTRA_DRAIN_INTERVAL} ticks.
     */
    private static boolean inStorm(ServerPlayer player) {
        return player.tickCount % Tuning.STORM_EXTRA_DRAIN_INTERVAL == 0
                && DustStorm.intensity(player.level()) >= 0.5F
                && player.level().canSeeSky(BlockPos.containing(player.getEyePosition()));
    }

    /**
     * The room the player is in.
     *
     * <p>The sealed-room test is a flood fill, so it runs on an interval and its answer is reused in
     * between. Somewhere with an atmosphere never pays for it at all.
     */
    private static RoomState currentRoom(ServerPlayer player, PlayerOxygen oxygen) {
        if (oxygen.shouldRecheckSeal()) {
            oxygen.setRoomCached(SealedRoomCheck.check(player));
        }
        return oxygen.getRoomCached();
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
            PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
            oxygen.invalidateSync();
            oxygen.invalidateSeal();
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
            oxygen.invalidateSync();
            oxygen.invalidateSeal();
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
            oxygen.setOxygen(Tuning.MAX_OXYGEN);
            oxygen.resetSuffocation();
            oxygen.invalidateSync();
            oxygen.invalidateSeal();
        }
    }
}

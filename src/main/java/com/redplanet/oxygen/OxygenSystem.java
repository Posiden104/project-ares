package com.redplanet.oxygen;

import com.redplanet.weather.DustStorm;
import net.minecraft.core.BlockPos;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDamageTypes;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.RedPlanetSounds;
import com.redplanet.Tuning;
import net.minecraft.sounds.SoundSource;
import com.redplanet.environment.PlanetGravity;
import com.redplanet.habitat.RoomState;
import com.redplanet.habitat.SealedRoomCheck;
import com.redplanet.network.RedPlanetPayloads;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.SpaceSuit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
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

        ItemStack chest = SpaceSuit.tankedChest(player);
        boolean complete = SpaceSuit.isComplete(player);
        boolean breached = complete && SpaceSuit.isBreached(player);

        if (!airless || exempt) {
            // Somewhere with an atmosphere, or not playing survival: always breathing, and no gauge.
            // The suit tank is left alone; only an oxygen generator's tank slots fill it.
            oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
            oxygen.resetSuffocation();
            flushTank(oxygen, chest, true);
            return;
        }

        RoomState room = currentRoom(player, oxygen);

        // How much air breathing costs this tick, before the suit has its say.
        int cost = switch (room) {
            case PRESSURISED -> 0;
            // Holding what air there is, and slowly losing it. Sealing buys time; only a generator
            // gives it back.
            case SEALED -> oxygen.tickLeak() ? Tuning.OXYGEN_DRAIN_PER_TICK : 0;
            case OPEN -> Tuning.OXYGEN_DRAIN_PER_TICK + (inStorm(player) ? 1 : 0);
        };

        if (room == RoomState.OPEN && player.tickCount % Tuning.STORM_SUIT_WEAR_INTERVAL == 0 && exposedToStorm(player)) {
            wearSuit(player);
        }

        int tank = tankLevel(oxygen, chest);
        if (room == RoomState.PRESSURISED) {
            // Breathing the room's air. The worn tank is left alone: it is not plugged into anything,
            // and only an oxygen generator's tank slots refill it.
            oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
            oxygen.resetSuffocation();
        } else if (complete && tank > 0) {
            // A complete suit breathes from its tank and keeps the wearer's own air topped up. A
            // broken piece leaks: the tank pays double.
            int suitCost = cost * (breached ? Tuning.BROKEN_SUIT_DRAIN_MULTIPLIER : 1);
            int topUp = Math.min(Tuning.OXYGEN_REFILL_PER_TICK, Tuning.PLAYER_MAX_OXYGEN - oxygen.getOxygen());
            int fromTank = Math.min(tank, suitCost + topUp);
            oxygen.addTankDebt(fromTank);
            // Whatever the tank covered goes to the cost first, then to topping up; any shortfall on
            // the cost (the tank just ran dry) comes out of the player's own air.
            int coveredCost = Math.min(suitCost, fromTank);
            oxygen.refill(fromTank - coveredCost);
            int unpaid = suitCost - coveredCost;
            if (unpaid > 0) {
                oxygen.drain(breached ? (unpaid + 1) / Tuning.BROKEN_SUIT_DRAIN_MULTIPLIER : unpaid);
            }
        } else {
            // No working suit: the player's own lungs, at the plain rate.
            oxygen.drain(cost);
        }

        if (room != RoomState.PRESSURISED && oxygen.isEmpty()) {
            suffocate(player, oxygen);
        }

        flushTank(oxygen, chest, false);

        int shownTank = tankLevel(oxygen, chest);
        int suitFlags = (complete ? 1 : 0) | (breached ? 2 : 0);
        if (oxygen.shouldSync(room, shownTank, suitFlags)) {
            RedPlanetPayloads.sendOxygen(player, oxygen.getOxygen(), Tuning.PLAYER_MAX_OXYGEN, room,
                    shownTank, Tuning.SUIT_TANK_CAPACITY, suitFlags);
        }
    }

    /** The worn tank's real level, counting what has not been written to the item yet; -1 if none. */
    private static int tankLevel(PlayerOxygen oxygen, ItemStack chest) {
        if (chest.isEmpty()) {
            return -1;
        }
        int stored = chest.getOrDefault(RedPlanetDataComponents.INSTALLED_TANK, 0);
        return Math.max(0, Math.min(Tuning.SUIT_TANK_CAPACITY, stored - oxygen.tankDebt()));
    }

    /**
     * Writes the pending tank change to the chest piece, once a second (or now, if {@code force}).
     * With no tank worn there is nothing to write it to, and it is dropped — at most a second's air.
     */
    private static void flushTank(PlayerOxygen oxygen, ItemStack chest, boolean force) {
        if (oxygen.tankDebt() == 0 || (!force && !oxygen.tankFlushDue())) {
            return;
        }
        int level = tankLevel(oxygen, chest);
        oxygen.takeTankDebt();
        if (level >= 0) {
            chest.set(RedPlanetDataComponents.INSTALLED_TANK, level);
        }
    }

    /**
     * Out under the sky in a storm at least half strength: grit in the seals costs extra air, every
     * {@link Tuning#STORM_EXTRA_DRAIN_INTERVAL} ticks.
     */
    private static boolean inStorm(ServerPlayer player) {
        return player.tickCount % Tuning.STORM_EXTRA_DRAIN_INTERVAL == 0 && exposedToStorm(player);
    }

    /** Under open sky in a storm at least half strength. */
    private static boolean exposedToStorm(ServerPlayer player) {
        return DustStorm.intensity(player.level()) >= 0.5F
                && player.level().canSeeSky(BlockPos.containing(player.getEyePosition()));
    }

    /**
     * Blowing grit scours every worn suit piece by one point. Suit pieces stop at broken rather than
     * breaking ({@link com.redplanet.item.SpaceSuitItem#damageItem}), so a storm can ruin a suit's
     * seals but never strip it off the wearer.
     */
    private static void wearSuit(ServerPlayer player) {
        boolean worn = false;
        for (EquipmentSlot slot : SpaceSuit.SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (piece.getItem() instanceof com.redplanet.item.SpaceSuitItem && !com.redplanet.item.SpaceSuitItem.isBroken(piece)) {
                piece.hurtAndBreak(1, player, slot);
                worn = true;
            }
        }
        if (worn) {
            // Grit pattering on the visor, heard by the wearer alone.
            player.playNotifySound(RedPlanetSounds.SUIT_GRIT.get(), SoundSource.PLAYERS,
                    0.55F, 0.9F + player.getRandom().nextFloat() * 0.2F);
        }
    }

    /**
     * Writes the worn tank's pending change to the chest piece now. Call before anything else reads or
     * replaces the fitted tank, or up to a second of use would be lost or double counted.
     */
    public static void flushTankNow(ServerPlayer player) {
        flushTank(player.getData(RedPlanetAttachments.OXYGEN), SpaceSuit.tankedChest(player), true);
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
            oxygen.setOxygen(Tuning.PLAYER_MAX_OXYGEN);
            oxygen.resetSuffocation();
            oxygen.invalidateSync();
            oxygen.invalidateSeal();
        }
    }
}

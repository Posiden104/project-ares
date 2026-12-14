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
import com.redplanet.habitat.AirReading;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import com.redplanet.network.OxygenSyncPayload;
import com.redplanet.habitat.SealedRoomCheck;
import com.redplanet.network.RedPlanetPayloads;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.SpaceSuit;
import com.redplanet.item.SuitUpgrade;
import com.redplanet.rover.RoverEntity;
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

    /** A pressurised rover's cabin with air in the tank: a small, sealed, full, clean room. */
    private static final AirReading CABIN_AIR = new AirReading(true, 24, 1.0, 1.0, 0.0, false);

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

        switchToSpare(player, oxygen);
        ItemStack chest = SpaceSuit.tankedChest(player);
        boolean complete = SpaceSuit.isComplete(player);
        boolean breached = complete && SpaceSuit.isBreached(player);

        if (!airless || exempt) {
            // Somewhere with an atmosphere, or not playing survival: always breathing.
            // The suit tank is left alone; only an oxygen generator's tank slots fill it.
            oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
            oxygen.resetSuffocation();
            oxygen.setCo2Takeover(false);
            flushTank(oxygen, chest, true);
            if (airless) {
                // Still told the air, for the handheld monitor; the HUD hides itself in creative.
                sync(player, oxygen, chest, complete, breached, SealedRoomCheck.player(player));
            }
            return;
        }

        // In a pressurised rover's cabin with air in its tank, the cabin is the room: full, clean air,
        // out of the storm. The rover's tank pays for the breathing (below).
        RoverEntity cabin = RoverEntity.ridden(player) instanceof RoverEntity closed && closed.cabinAir(player)
                ? closed : null;
        AirReading air = cabin != null ? CABIN_AIR : SealedRoomCheck.player(player);
        boolean sheltered = air.enclosed();
        // Breathing the room's air at all: anything from 40% O2 pressure up.
        boolean roomAir = air.breathable() || air.thin();
        double co2 = air.co2Fraction();

        // At 4% CO2 a complete suit with air in its tank takes over, beeping once, and hands back to
        // room air below 3%.
        int tank = tankLevel(oxygen, chest);
        boolean suitReady = complete && tank > 0;
        if (suitReady && roomAir && co2 >= Tuning.CO2_NAUSEA) {
            oxygen.setCo2Takeover(true);
        } else if (!suitReady || !roomAir || co2 < Tuning.CO2_SUIT_RELEASE) {
            oxygen.setCo2Takeover(false);
        }
        boolean takeover = oxygen.co2Takeover();
        boolean breathable = air.breathable() && !takeover;
        if (cabin == null && air.breathable() && player.tickCount % 20 == 0) {
            com.redplanet.advancement.Milestones.award(player, com.redplanet.advancement.Milestones.ROOM_AIR);
        }

        // How much air breathing costs this tick, before the suit has its say. Thin air (40-70% O2
        // pressure) costs half; anything less is as good as outside. On suit air for the CO2, the
        // suit pays it all.
        int cost;
        if (takeover) {
            cost = Tuning.OXYGEN_DRAIN_PER_TICK;
        } else if (breathable) {
            cost = 0;
        } else if (air.thin()) {
            cost = oxygen.tickThin() ? Tuning.OXYGEN_DRAIN_PER_TICK : 0;
        } else {
            cost = Tuning.OXYGEN_DRAIN_PER_TICK + (!sheltered && inStorm(player) ? 1 : 0);
        }

        // A rebreather scrubs and reuses some of the suit's air: one tick in so many costs nothing.
        if (complete && player.tickCount % Tuning.SUIT_REBREATHER_FREE_EVERY == 0
                && SuitUpgrade.worn(player, SuitUpgrade.REBREATHER)) {
            cost = 0;
        }

        if (!sheltered && player.tickCount % Tuning.STORM_SUIT_WEAR_INTERVAL == 0 && exposedToStorm(player)) {
            wearSuit(player);
        }

        if (breathable) {
            // Breathing the room's air. The worn tank is left alone: it is not plugged into anything,
            // and only an oxygen generator's tank slots refill it.
            oxygen.refill(Tuning.OXYGEN_REFILL_PER_TICK);
            oxygen.resetSuffocation();
            if (cabin != null) {
                // A rover cabin's air is the rover's tank: each rider breathes it down as a suit would,
                // and a worn suit's tank is plugged in and topped up as in the open rover.
                cabin.drawAir(Tuning.OXYGEN_DRAIN_PER_TICK);
                if (complete && tank >= 0 && tank < Tuning.SUIT_TANK_CAPACITY) {
                    int got = cabin.drawAir(Math.min(Tuning.ROVER_SUIT_REFILL_PER_TICK, Tuning.SUIT_TANK_CAPACITY - tank));
                    if (got > 0) {
                        oxygen.addTankDebt(-got);
                    }
                }
            }
        } else if (complete && RoverEntity.ridden(player) instanceof RoverEntity rover && rover.air() > 0) {
            // Seated in a rover, the suit is plugged into the rover's air: the rover pays for the
            // breathing, tops the wearer up, and slowly refills the suit tank too.
            int suitCost = cost * (breached ? Tuning.BROKEN_SUIT_DRAIN_MULTIPLIER : 1);
            int topUp = Math.min(Tuning.OXYGEN_REFILL_PER_TICK, Tuning.PLAYER_MAX_OXYGEN - oxygen.getOxygen());
            int toTank = tank < 0 ? 0 : Math.min(Tuning.ROVER_SUIT_REFILL_PER_TICK, Tuning.SUIT_TANK_CAPACITY - tank);
            int got = rover.drawAir(suitCost + topUp + toTank);
            int coveredCost = Math.min(suitCost, got);
            got -= coveredCost;
            int toWearer = Math.min(topUp, got);
            oxygen.refill(toWearer);
            got -= toWearer;
            if (got > 0) {
                oxygen.addTankDebt(-got);
            }
            int unpaid = suitCost - coveredCost;
            if (unpaid > 0) {
                oxygen.drain(breached ? (unpaid + 1) / Tuning.BROKEN_SUIT_DRAIN_MULTIPLIER : unpaid);
            }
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
            // No working suit: the player's own lungs, at the band's rate.
            oxygen.drain(cost);
        }

        if (!breathable && oxygen.isEmpty()) {
            suffocate(player, oxygen);
        }

        // Breathing room air turns some of it into CO2: all of it at full rate, half in thin air,
        // where the rest comes from the suit or the player's own lungs. On suit air, none.
        if (roomAir && !takeover) {
            AirSpace room = cabin != null ? null : SealedRoomCheck.playerRoom(player);
            if (room != null) {
                AirSpaces.breathe(player.serverLevel(), room, breathable ? Tuning.CO2_PER_TICK : Tuning.CO2_PER_TICK / 2.0);
            }
            breatheCo2(player, oxygen, co2);
        } else {
            oxygen.resetCo2Harm();
        }

        flushTank(oxygen, chest, false);
        sync(player, oxygen, chest, complete, breached, air);
    }

    /**
     * What breathing CO2-laden air does: nausea from 4%, and from 8% slowness and a slow hurt too.
     * The effects are short and refreshed, so they lift soon after the air is clean.
     */
    private static void breatheCo2(ServerPlayer player, PlayerOxygen oxygen, double co2) {
        if (co2 < Tuning.CO2_NAUSEA) {
            oxygen.resetCo2Harm();
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, true, false));
        if (co2 < Tuning.CO2_HARMFUL) {
            oxygen.resetCo2Harm();
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false));
        if (oxygen.tickCo2Harm()) {
            player.hurt(RedPlanetDamageTypes.source(player.level(), RedPlanetDamageTypes.CO2_POISONING),
                    Tuning.CO2_DAMAGE);
        }
    }

    /** Tells the client its state, when something worth telling it has changed. */
    private static void sync(ServerPlayer player, PlayerOxygen oxygen, ItemStack chest, boolean complete,
            boolean breached, AirReading air) {
        // With a spare tank rack, the HUD's tank bar is both tanks together.
        int shownTank = tankLevel(oxygen, chest);
        int shownCapacity = Tuning.SUIT_TANK_CAPACITY;
        ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
        if (SuitUpgrade.has(worn, SuitUpgrade.TWIN_TANKS)) {
            Integer spare = worn.get(RedPlanetDataComponents.SPARE_TANK);
            shownCapacity *= 2;
            if (spare != null) {
                shownTank = Math.max(0, shownTank) + spare;
            }
        }
        int suitFlags = (complete ? OxygenSyncPayload.SUIT_COMPLETE : 0) | (breached ? OxygenSyncPayload.SUIT_BREACHED : 0)
                | (oxygen.co2Takeover() ? OxygenSyncPayload.SUIT_CO2 : 0);
        OxygenSyncPayload payload = OxygenSyncPayload.of(oxygen.getOxygen(), Tuning.PLAYER_MAX_OXYGEN, shownTank,
                shownCapacity, suitFlags, air);
        // Pressure and CO2 to the nearest tenth of a percent, packed with the flags; the low bit is
        // whether the player is indoors.
        long packed = ((long) payload.pressure() << 40) | ((long) payload.o2() << 20) | ((long) payload.co2() << 4)
                | payload.airFlags();
        if (oxygen.shouldSync(air.enclosed(), packed, shownTank, suitFlags)) {
            RedPlanetPayloads.sendOxygen(player, payload);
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
            if (piece.getItem() instanceof com.redplanet.item.SpaceSuitItem && !com.redplanet.item.SpaceSuitItem.isBroken(piece)
                    && !SuitUpgrade.has(piece, SuitUpgrade.GRIT_SEALS)) {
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
     * Twin tanks: when the worn tank is empty (or gone) and the spare has air, the two swap places, so
     * the suit breathes from the spare and the empty tank waits in the spare slot to be swapped out.
     */
    private static void switchToSpare(ServerPlayer player, PlayerOxygen oxygen) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        Integer spare = chest.get(RedPlanetDataComponents.SPARE_TANK);
        if (spare == null || spare <= 0 || !SuitUpgrade.has(chest, SuitUpgrade.TWIN_TANKS)) {
            return;
        }
        Integer main = chest.get(RedPlanetDataComponents.INSTALLED_TANK);
        if (main != null && main - oxygen.tankDebt() > 0) {
            return;
        }
        flushTank(oxygen, chest, true);
        main = chest.get(RedPlanetDataComponents.INSTALLED_TANK);
        chest.set(RedPlanetDataComponents.INSTALLED_TANK, spare);
        if (main == null) {
            chest.remove(RedPlanetDataComponents.SPARE_TANK);
        } else {
            chest.set(RedPlanetDataComponents.SPARE_TANK, main);
        }
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.PISTON_EXTEND,
                SoundSource.PLAYERS, 0.4F, 1.8F);
    }

    /**
     * Writes the worn tank's pending change to the chest piece now. Call before anything else reads or
     * replaces the fitted tank, or up to a second of use would be lost or double counted.
     */
    public static void flushTankNow(ServerPlayer player) {
        flushTank(player.getData(RedPlanetAttachments.OXYGEN), SpaceSuit.tankedChest(player), true);
    }

    /**
     * Takes {@code amount} from the worn suit tank for something other than breathing (the jump jet).
     * Returns false, taking nothing, if the tank holds less than that.
     */
    public static boolean spendTankAir(ServerPlayer player, int amount) {
        PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
        if (tankLevel(oxygen, SpaceSuit.tankedChest(player)) < amount) {
            return false;
        }
        oxygen.addTankDebt(amount);
        return true;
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
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
            oxygen.invalidateSync();
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
            oxygen.setOxygen(Tuning.PLAYER_MAX_OXYGEN);
            oxygen.resetSuffocation();
            oxygen.invalidateSync();
        }
    }
}

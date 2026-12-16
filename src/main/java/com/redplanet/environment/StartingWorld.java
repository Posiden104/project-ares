package com.redplanet.environment;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.oxygen.RedPlanetAttachments;
import com.redplanet.item.SpaceSuit;
import com.redplanet.worldgen.CrashSite;
import com.redplanet.worldgen.CrashSiteData;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The game starts on Vermillion.
 *
 * <p>Vanilla hard-codes the overworld as where a new player appears, and changing that properly
 * means patching player placement. Instead, a player who has never arrived is moved on their first
 * tick and given a forced respawn point there, which needs no mixins and behaves correctly for
 * every player independently on a server.
 *
 * <p>Moved on the first <i>tick</i> rather than from the login event on purpose: a dimension change
 * while the player is still being added to the world is fragile, and one tick later the join has
 * finished.
 *
 * <p>What this makes the opening minutes: you land with about four minutes of air and no shelter.
 * The regolith digs by hand and the sand it drops is a placeable block, so the first thing a player
 * does is dig in and seal a hole over their head. That is the intended first lesson.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class StartingWorld {
    private StartingWorld() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.getData(RedPlanetAttachments.ARRIVED)) {
            if (NEEDS_SITE_CHECK.remove(player.getUUID())) {
                healMissingWreck(player);
            }
            return;
        }

        ServerLevel target = player.server.getLevel(RedPlanetDimensions.RED_PLANET);
        if (target == null) {
            // An existing world created without this mod has no Red Planet to send anyone to.
            // Mark them arrived anyway so this does not run the check every tick forever.
            player.setData(RedPlanetAttachments.ARRIVED, true);
            RedPlanet.LOGGER.warn(
                    "No Vermillion dimension in this world, so {} stays in the overworld.",
                    player.getGameProfile().getName());
            return;
        }

        // Set before the move, not after: if anything goes wrong mid-teleport, this must not become
        // a loop that teleports the player again every tick.
        player.setData(RedPlanetAttachments.ARRIVED, true);

        // The first arrival in a world brings the ship down; everyone after wakes in the same wreck.
        CrashSiteData site = CrashSiteData.get(target);
        if (!site.isBuilt()) {
            CrashSite.build(target, 0, 0, site);
        }
        CrashSite.placeLocker(target, site);

        BlockPos landing = CrashSite.landing(site);
        place(player, target, landing);
        // They wake in their suit, tank full, helmet cracked in the crash: it leaks, so the tank runs
        // at double rate (two minutes) until the repair kit in the locker is used.
        SpaceSuit.equipStarter(player);
        RedPlanet.LOGGER.info("{} wakes in the wreck at {}", player.getGameProfile().getName(), landing);
    }

    /**
     * Players who have logged in since the server started and are still to be checked against the
     * world: once each, on their first tick. Not saved — it only ever matters for this session.
     */
    private static final Set<UUID> NEEDS_SITE_CHECK = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            NEEDS_SITE_CHECK.add(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NEEDS_SITE_CHECK.remove(event.getEntity().getUUID());
    }

    /**
     * Repairs a player who is recorded as having arrived in a world that has no wreck.
     *
     * <p>That combination happens when the server dies between a player's arrival and the next world
     * save: the player's data is written as soon as they log out, but the world is not. They come back
     * remembered as arrived, onto terrain where their wreck never existed, with no locker and nothing
     * that would ever build one. Seen in a real session (MODLOG gotcha 22).
     *
     * <p>{@link CrashSite#build} now saves the level immediately, which closes most of that window;
     * this covers the rest, and repairs worlds that already lost their wreck.
     */
    private static void healMissingWreck(ServerPlayer player) {
        ServerLevel target = player.server.getLevel(RedPlanetDimensions.RED_PLANET);
        if (target == null) {
            return;
        }
        CrashSiteData site = CrashSiteData.get(target);
        if (site.isBuilt()) {
            return;
        }
        CrashSite.build(target, 0, 0, site);
        CrashSite.placeLocker(target, site);
        BlockPos landing = CrashSite.landing(site);
        // Rebuilt around wherever they were standing — possibly inside what is now a wall — so they
        // are moved into the cabin rather than left where the hull just appeared.
        place(player, target, landing);
        RedPlanet.LOGGER.warn(
                "{} had arrived but this world has no wreck (lost to an unsaved shutdown?). Rebuilt it at {}.",
                player.getGameProfile().getName(), site.origin());
    }

    /** Where a player arriving on Vermillion is put: the crash site, once it is built. */
    public static BlockPos home(ServerLevel target) {
        CrashSiteData site = CrashSiteData.get(target);
        return site.isBuilt() ? CrashSite.landing(site) : Landing.find(target, 0, 0);
    }

    /**
     * Vanilla clears a forced respawn point and falls back to the overworld world spawn if the spot
     * turns out to be blocked, and it does so <i>before</i> the respawn event fires. So rather than
     * trusting the respawn config alone, this puts anyone who has arrived but woke up somewhere else
     * back where they belong.
     *
     * <p>The exception is someone who flew home and slept in a bed there: vanilla keeps the respawn point of a
     * player it could put at their bed, and forgets it when it couldn't, so a respawn point in this world means
     * they woke where they chose to. Without a bed in the Overworld, death there leads back to Vermillion, as it
     * does on a moon without a bunk.
     */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.getData(RedPlanetAttachments.ARRIVED)) {
            return;
        }
        if (RedPlanetDimensions.isAirless(player.level().dimension())) {
            // On Vermillion, or on a moon at a bunk they slept in there.
            return;
        }
        if (player.getRespawnPosition() != null && player.getRespawnDimension() == player.level().dimension()) {
            // At the bed they slept in, back home.
            return;
        }

        ServerLevel target = player.server.getLevel(RedPlanetDimensions.RED_PLANET);
        if (target == null) {
            return;
        }

        BlockPos landing = home(target);
        place(player, target, landing);
        RedPlanet.LOGGER.info(
                "{} respawned off-world, returned to Vermillion at {}",
                player.getGameProfile().getName(), landing);
    }

    private static void place(ServerPlayer player, ServerLevel target, BlockPos landing) {
        player.changeDimension(new DimensionTransition(
                target,
                landing.getBottomCenter(),
                Vec3.ZERO,
                player.getYRot(),
                player.getXRot(),
                DimensionTransition.DO_NOTHING));

        // forced = true so this survives the spot being awkward; sendMessage = false because the
        // player did not ask for a spawn point, they just woke up here.
        player.setRespawnPosition(RedPlanetDimensions.RED_PLANET, landing, player.getYRot(), true, false);
    }
}

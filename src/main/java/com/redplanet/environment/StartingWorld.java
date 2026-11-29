package com.redplanet.environment;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.oxygen.RedPlanetAttachments;
import com.redplanet.worldgen.CrashSite;
import com.redplanet.worldgen.CrashSiteData;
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
 * The game starts on the Red Planet.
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
            return;
        }

        ServerLevel target = player.server.getLevel(RedPlanetDimensions.RED_PLANET);
        if (target == null) {
            // An existing world created without this mod has no Red Planet to send anyone to.
            // Mark them arrived anyway so this does not run the check every tick forever.
            player.setData(RedPlanetAttachments.ARRIVED, true);
            RedPlanet.LOGGER.warn(
                    "No Red Planet dimension in this world, so {} stays in the overworld.",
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
        RedPlanet.LOGGER.info("{} wakes in the wreck at {}", player.getGameProfile().getName(), landing);
    }

    /** Where someone who has arrived belongs: the wreck if there is one, otherwise open ground. */
    private static BlockPos home(ServerLevel target) {
        CrashSiteData site = CrashSiteData.get(target);
        return site.isBuilt() ? CrashSite.landing(site) : Landing.find(target, 0, 0);
    }

    /**
     * Vanilla clears a forced respawn point and falls back to the overworld world spawn if the spot
     * turns out to be blocked, and it does so <i>before</i> the respawn event fires. So rather than
     * trusting the respawn config alone, this puts anyone who has arrived but woke up somewhere else
     * back where they belong.
     */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.getData(RedPlanetAttachments.ARRIVED)) {
            return;
        }
        if (RedPlanetDimensions.RED_PLANET.equals(player.level().dimension())) {
            return;
        }

        ServerLevel target = player.server.getLevel(RedPlanetDimensions.RED_PLANET);
        if (target == null) {
            return;
        }

        BlockPos landing = home(target);
        place(player, target, landing);
        RedPlanet.LOGGER.info(
                "{} respawned off-world, returned to the Red Planet at {}",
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

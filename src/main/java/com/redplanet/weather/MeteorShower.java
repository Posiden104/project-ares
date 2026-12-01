package com.redplanet.weather;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.worldgen.Meteor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Meteor showers: every few days, a couple of minutes when the sky streaks with falling rock.
 *
 * <p>Most streaks burn up high. Every so often one comes all the way down somewhere around a player,
 * and it can come down on anything. On clear ground it blasts a crater and leaves a slag meteor in
 * it, sometimes with ore inside; on a build it does damage; a player caught under it in the open dies
 * (see {@link MeteorImpact}).
 *
 * <p>Two phases, calm and shower, counted down on the server and saved with the planet like
 * {@link DustStorm}.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class MeteorShower extends SavedData {
    private static final String NAME = "redplanet_meteor_shower";

    private boolean active;
    private int remaining = Tuning.METEOR_FIRST_CALM;

    public static MeteorShower get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(MeteorShower::new, MeteorShower::load), NAME);
    }

    public boolean active() {
        return active;
    }

    public int remaining() {
        return remaining;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == RedPlanetDimensions.RED_PLANET) {
            get(level).tick(level);
        }
    }

    private void tick(ServerLevel level) {
        if (--remaining <= 0) {
            set(level, !active);
            return;
        }
        if (remaining % 200 == 0) {
            setDirty();
        }
        if (!active) {
            return;
        }
        RandomSource rng = level.getRandom();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            if (rng.nextInt(Tuning.METEOR_STREAK_EVERY) == 0) {
                streak(level, player, rng);
            }
            if (rng.nextInt(Tuning.METEOR_IMPACT_EVERY) == 0) {
                impact(level, player, rng, rng.nextFloat() < Tuning.METEOR_ORE_CHANCE);
            }
        }
    }

    /** Starts or ends a shower now. Also what the command uses. */
    public void set(ServerLevel level, boolean shower) {
        RandomSource rng = level.getRandom();
        active = shower;
        remaining = shower
                ? Mth.randomBetweenInclusive(rng, Tuning.METEOR_SHOWER_MIN, Tuning.METEOR_SHOWER_MAX)
                : Mth.randomBetweenInclusive(rng, Tuning.METEOR_CALM_MIN, Tuning.METEOR_CALM_MAX);
        setDirty();
        Component message = Component.translatable(shower
                ? "message.redplanet.meteors.start" : "message.redplanet.meteors.end").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(message);
        }
    }

    /** A meteor that burns up high over the plains, somewhere the player can see it. */
    private static void streak(ServerLevel level, ServerPlayer player, RandomSource rng) {
        double angle = rng.nextDouble() * Math.PI * 2;
        double distance = 20 + rng.nextDouble() * 50;
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        int burnAt = player.getBlockY() + 40 + rng.nextInt(40);
        level.addFreshEntity(MeteorEntity.aimed(level, x, burnAt, z, true, false, player.position()));
    }

    /**
     * Sends a shower meteor down around a player: anywhere within
     * {@link Tuning#METEOR_MAX_DISTANCE}, spread evenly over that area, the player's own spot and
     * their habitat included. Returns whether one was sent (not if the spot picked is not loaded).
     */
    public static boolean impact(ServerLevel level, ServerPlayer player, RandomSource rng, boolean ore) {
        double angle = rng.nextDouble() * Math.PI * 2;
        // The square root spreads hits evenly over the circle instead of bunching them at its middle.
        double distance = Math.sqrt(rng.nextDouble()) * Tuning.METEOR_MAX_DISTANCE;
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        return aimAt(level, player, x, z, ore);
    }

    /**
     * Sends one onto clear natural ground well away from the player, where it will leave a crater and
     * harm nothing. For the command. Tries a few spots.
     */
    public static boolean impactClear(ServerLevel level, ServerPlayer player, RandomSource rng, boolean ore) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double distance = 24 + rng.nextDouble() * (Tuning.METEOR_MAX_DISTANCE - 24);
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            if (level.hasChunkAt(new net.minecraft.core.BlockPos(x, player.getBlockY(), z))
                    && Meteor.siteIsClear(level, Heightmap.Types.MOTION_BLOCKING, x, z, 4)) {
                return aimAt(level, player, x, z, ore);
            }
        }
        return false;
    }

    /** Sends one down on exactly this column, whatever is there. */
    public static boolean aimAt(ServerLevel level, ServerPlayer player, int x, int z, boolean ore) {
        if (!level.hasChunkAt(new net.minecraft.core.BlockPos(x, player.getBlockY(), z))) {
            return false;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        level.addFreshEntity(MeteorEntity.aimed(level, x, surface, z, false, ore, player.position()));
        return true;
    }

    private static MeteorShower load(CompoundTag tag, HolderLookup.Provider registries) {
        MeteorShower shower = new MeteorShower();
        shower.active = tag.getBoolean("active");
        shower.remaining = Math.max(1, tag.getInt("remaining"));
        return shower;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("active", active);
        tag.putInt("remaining", remaining);
        return tag;
    }
}

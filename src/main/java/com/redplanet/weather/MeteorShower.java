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
 * {@link DustStorm}. In the meteor fields they are more common: the calm runs out
 * {@link Tuning#METEOR_FIELDS_CALM_SPEED} times as fast while anyone is there, and shower meteors come
 * down around a player there {@link Tuning#METEOR_FIELDS_IMPACT_FACTOR} times as often.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class MeteorShower extends SavedData {
    private static final String NAME = "redplanet_meteor_shower";

    private boolean active;
    private int remaining = Tuning.METEOR_FIRST_CALM;
    /**
     * The side of the sky this shower comes from, as a compass angle: every meteor of one shower comes
     * in from it, as if the planet had run into a single stream of rock.
     */
    private double heading;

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
        // The calm runs out faster while anyone is in the meteor fields: showers are more common there.
        remaining -= !active && anyoneInFields(level) ? Tuning.METEOR_FIELDS_CALM_SPEED : 1;
        if (remaining <= 0) {
            set(level, !active);
            return;
        }
        if (remaining % 200 == 0) {
            setDirty();
        }
        RandomSource rng = level.getRandom();
        if (!active) {
            // Between showers, very rarely, a lone meteor from anywhere.
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && rng.nextInt(Tuning.METEOR_STRAY_EVERY) == 0) {
                    impact(level, player, rng, rng.nextFloat() < Tuning.METEOR_ORE_CHANCE,
                            rng.nextDouble() * Math.PI * 2);
                }
            }
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            if (rng.nextInt(Tuning.METEOR_STREAK_EVERY) == 0) {
                streak(level, player, rng, heading);
            }
            int every = inFields(level, player)
                    ? Tuning.METEOR_IMPACT_EVERY / Tuning.METEOR_FIELDS_IMPACT_FACTOR : Tuning.METEOR_IMPACT_EVERY;
            if (rng.nextInt(every) == 0) {
                impact(level, player, rng, rng.nextFloat() < Tuning.METEOR_ORE_CHANCE, heading);
            }
        }
    }

    /** The meteor fields biome, where meteors fall more often. */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> METEOR_FIELDS =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, RedPlanet.id("meteor_fields"));

    /** Whether the player stands in the meteor fields. */
    public static boolean inFields(ServerLevel level, ServerPlayer player) {
        return level.getBiome(player.blockPosition()).is(METEOR_FIELDS);
    }

    private static boolean anyoneInFields(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && inFields(level, player)) {
                return true;
            }
        }
        return false;
    }

    /** The side of the sky the current (or last) shower comes from. */
    public double heading() {
        return heading;
    }

    /** Starts or ends a shower now. Also what the command uses. */
    public void set(ServerLevel level, boolean shower) {
        RandomSource rng = level.getRandom();
        if (active && !shower) {
            for (ServerPlayer player : level.players()) {
                if (player.isAlive() && !player.isSpectator()) {
                    com.redplanet.advancement.Milestones.award(player, com.redplanet.advancement.Milestones.METEORS_WEATHERED);
                }
            }
        }
        active = shower;
        if (shower) {
            heading = rng.nextDouble() * Math.PI * 2;
        }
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

    /** No shower now, with the next one due in {@code ticks}. For the command and tests. */
    public void calmFor(int ticks) {
        active = false;
        remaining = Math.max(1, ticks);
        setDirty();
    }

    /** A meteor that burns up high over the plains, somewhere the player can see it. */
    private static void streak(ServerLevel level, ServerPlayer player, RandomSource rng, double heading) {
        double angle = rng.nextDouble() * Math.PI * 2;
        double distance = 20 + rng.nextDouble() * 50;
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        int burnAt = player.getBlockY() + 40 + rng.nextInt(40);
        level.addFreshEntity(MeteorEntity.aimed(level, x, burnAt, z, true, false, spread(heading, rng)));
    }

    /**
     * Sends a shower meteor down around a player: anywhere within
     * {@link Tuning#METEOR_MAX_DISTANCE}, spread evenly over that area, the player's own spot and
     * their habitat included. Returns whether one was sent (not if the spot picked is not loaded).
     */
    public static boolean impact(ServerLevel level, ServerPlayer player, RandomSource rng, boolean ore, double heading) {
        double angle = rng.nextDouble() * Math.PI * 2;
        // The square root spreads hits evenly over the circle instead of bunching them at its middle.
        double distance = Math.sqrt(rng.nextDouble()) * Tuning.METEOR_MAX_DISTANCE;
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        return aimAt(level, player, x, z, ore, spread(heading, rng));
    }

    /** A shower's heading, give or take a little, so the streaks run near-parallel but not ruler-straight. */
    private static double spread(double heading, RandomSource rng) {
        return heading + (rng.nextDouble() - 0.5) * 0.25;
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
                return aimAt(level, player, x, z, ore, get(level).heading);
            }
        }
        return false;
    }

    /** Sends one down on exactly this column, whatever is there. */
    public static boolean aimAt(ServerLevel level, ServerPlayer player, int x, int z, boolean ore) {
        return aimAt(level, player, x, z, ore, get(level).heading);
    }

    /** Sends one down on exactly this column from the given side of the sky. */
    public static boolean aimAt(ServerLevel level, ServerPlayer player, int x, int z, boolean ore, double heading) {
        if (!level.hasChunkAt(new net.minecraft.core.BlockPos(x, player.getBlockY(), z))) {
            return false;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        level.addFreshEntity(MeteorEntity.aimed(level, x, surface, z, false, ore, heading));
        return true;
    }

    private static MeteorShower load(CompoundTag tag, HolderLookup.Provider registries) {
        MeteorShower shower = new MeteorShower();
        shower.active = tag.getBoolean("active");
        shower.remaining = Math.max(1, tag.getInt("remaining"));
        shower.heading = tag.getDouble("heading");
        return shower;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("active", active);
        tag.putInt("remaining", remaining);
        tag.putDouble("heading", heading);
        return tag;
    }
}

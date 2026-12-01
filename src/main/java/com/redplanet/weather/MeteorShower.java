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
 * <p>Most streaks burn up high. Every so often one comes all the way down somewhere near a player,
 * blasts a crater and leaves a slag meteor in it — sometimes with ore inside (see {@link Meteor}).
 * They only land on untouched ground, never on a build or over a dug-out room, so a shower is a
 * spectacle and a free ore delivery rather than a threat to a habitat. Standing next to one when it
 * lands still hurts.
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
     * Sends a meteor down onto open, untouched ground near a player. Tries a few spots; if none is
     * clear (the player is in a built-up area or the ground is all cliffs), nothing lands this time.
     * Returns whether one was sent.
     */
    public static boolean impact(ServerLevel level, ServerPlayer player, RandomSource rng, boolean ore) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double distance = Tuning.METEOR_MIN_DISTANCE
                    + rng.nextDouble() * (Tuning.METEOR_MAX_DISTANCE - Tuning.METEOR_MIN_DISTANCE);
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.hasChunkAt(new net.minecraft.core.BlockPos(x, player.getBlockY(), z))
                    || !Meteor.siteIsClear(level, Heightmap.Types.MOTION_BLOCKING, x, z, 4)) {
                continue;
            }
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            level.addFreshEntity(MeteorEntity.aimed(level, x, surface, z, false, ore, player.position()));
            return true;
        }
        return false;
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

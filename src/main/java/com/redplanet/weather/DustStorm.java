package com.redplanet.weather;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.network.RedPlanetPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Red Planet's dust storms: the planet's one piece of weather, and the reason a habitat cannot
 * run on solar alone.
 *
 * <p>A storm is a cycle of four phases (calm, rising, raging, fading), counted down on the server
 * and saved with the planet, so a storm in progress survives a restart. Its {@link #intensity()} goes
 * 0 to 1 and back across the rise and fade, and everything a storm does reads that one number:
 * <ul>
 *   <li>solar panels lose up to {@link Tuning#STORM_SOLAR_PENALTY} of their output;
 *   <li>a player in the open, under the sky, loses oxygen faster;
 *   <li>clients thicken and tint the fog and blow dust past the camera (client-side only).
 * </ul>
 * The RTG does not care, which is what it is for.
 *
 * <p>Vanilla rain is not used: every dimension but the overworld shares the overworld's weather, so
 * the planet would storm whenever it rained at home.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class DustStorm extends SavedData {
    private static final String NAME = "redplanet_dust_storm";

    public enum Phase {
        CALM, RISING, RAGING, FADING;

        static Phase byId(int id) {
            Phase[] values = values();
            return id >= 0 && id < values.length ? values[id] : CALM;
        }
    }

    private Phase phase = Phase.CALM;
    /** Ticks left in the current phase. */
    private int remaining = Tuning.STORM_FIRST_CALM;
    /** How long the current phase was when it began, for the ramps. */
    private int length = Tuning.STORM_FIRST_CALM;

    public static DustStorm get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(DustStorm::new, DustStorm::load), NAME);
    }

    /** The storm's strength on the Red Planet right now, 0 to 1. Zero anywhere else. */
    public static float intensity(Level level) {
        if (!(level instanceof ServerLevel server) || server.dimension() != RedPlanetDimensions.RED_PLANET) {
            return 0.0F;
        }
        return get(server).intensity();
    }

    public Phase phase() {
        return phase;
    }

    public int remaining() {
        return remaining;
    }

    public float intensity() {
        float done = length <= 0 ? 1.0F : 1.0F - (float) remaining / length;
        return switch (phase) {
            case CALM -> 0.0F;
            case RISING -> Mth.clamp(done, 0.0F, 1.0F);
            case RAGING -> 1.0F;
            case FADING -> Mth.clamp(1.0F - done, 0.0F, 1.0F);
        };
    }

    // --- The cycle ---

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == RedPlanetDimensions.RED_PLANET) {
            get(level).tick(level);
        }
    }

    private void tick(ServerLevel level) {
        if (--remaining <= 0) {
            enter(level, next(phase), level.getRandom());
            return;
        }
        if ((phase == Phase.RISING || phase == Phase.FADING) && remaining % 20 == 0) {
            // The ramps are what clients see change; the steady phases only need the change itself.
            broadcast(level);
        }
        // A count-down can afford to lose a few seconds in a crash, so it is only marked now and then.
        if (remaining % 200 == 0) {
            setDirty();
        }
    }

    private static Phase next(Phase phase) {
        return switch (phase) {
            case CALM -> Phase.RISING;
            case RISING -> Phase.RAGING;
            case RAGING -> Phase.FADING;
            case FADING -> Phase.CALM;
        };
    }

    /** Moves to a phase now, with a fresh length for it. Also what the storm command uses. */
    public void enter(ServerLevel level, Phase to, RandomSource random) {
        if (phase == Phase.FADING && to == Phase.CALM) {
            for (ServerPlayer player : level.players()) {
                if (player.isAlive() && !player.isSpectator()) {
                    com.redplanet.advancement.Milestones.award(player, com.redplanet.advancement.Milestones.STORM_WEATHERED);
                }
            }
        }
        phase = to;
        length = switch (to) {
            case CALM -> Mth.randomBetweenInclusive(random, Tuning.STORM_CALM_MIN, Tuning.STORM_CALM_MAX);
            case RISING, FADING -> Tuning.STORM_RAMP;
            case RAGING -> Mth.randomBetweenInclusive(random, Tuning.STORM_RAGE_MIN, Tuning.STORM_RAGE_MAX);
        };
        remaining = length;
        setDirty();
        announce(level, to);
        broadcast(level);
    }

    /** Calm now, with the next storm due in {@code ticks}. For the command and tests. */
    public void calmFor(ServerLevel level, int ticks) {
        phase = Phase.CALM;
        length = Math.max(1, ticks);
        remaining = length;
        setDirty();
        broadcast(level);
    }

    private static void announce(ServerLevel level, Phase phase) {
        String key = switch (phase) {
            case RISING -> "message.redplanet.storm.rising";
            case FADING -> "message.redplanet.storm.fading";
            default -> null;
        };
        if (key == null) {
            return;
        }
        Component message = Component.translatable(key).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(message);
        }
    }

    /** Tells everyone on the planet the current intensity. */
    private void broadcast(ServerLevel level) {
        float intensity = intensity();
        for (ServerPlayer player : level.players()) {
            RedPlanetPayloads.sendStorm(player, intensity);
        }
    }

    // --- A client arriving needs the current state, not the next change ---

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event.getEntity());
    }

    private static void sync(Player entity) {
        if (entity instanceof ServerPlayer player && player.level() instanceof ServerLevel level
                && level.dimension() == RedPlanetDimensions.RED_PLANET) {
            RedPlanetPayloads.sendStorm(player, get(level).intensity());
        }
    }

    // --- Saving ---

    private static DustStorm load(CompoundTag tag, HolderLookup.Provider registries) {
        DustStorm storm = new DustStorm();
        storm.phase = Phase.byId(tag.getInt("phase"));
        storm.remaining = Math.max(1, tag.getInt("remaining"));
        storm.length = Math.max(storm.remaining, tag.getInt("length"));
        return storm;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("phase", phase.ordinal());
        tag.putInt("remaining", remaining);
        tag.putInt("length", length);
        return tag;
    }
}

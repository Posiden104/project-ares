package com.redplanet.mainframe;

import com.mojang.serialization.Codec;
import com.redplanet.RedPlanetServerConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * A course between two worlds, which the Astrogation Mainframe plots and a course plot carries. A course
 * works both ways, so the four worlds make six routes. Costs are FE, set per world in
 * {@link RedPlanetServerConfig}; these are the defaults (owner, 2026-12-13).
 */
public enum Route implements StringRepresentable {
    VERMILLION_VANGUARD(World.VERMILLION, World.VANGUARD, 10_000_000L),
    VERMILLION_SENTINEL(World.VERMILLION, World.SENTINEL, 25_000_000L),
    VANGUARD_SENTINEL(World.VANGUARD, World.SENTINEL, 15_000_000L),
    VERMILLION_OVERWORLD(World.VERMILLION, World.OVERWORLD, 100_000_000L),
    VANGUARD_OVERWORLD(World.VANGUARD, World.OVERWORLD, 100_000_000L),
    SENTINEL_OVERWORLD(World.SENTINEL, World.OVERWORLD, 100_000_000L);

    /** The four worlds a course can join. */
    public enum World {
        VERMILLION("vermillion", "Vermillion", 0),
        VANGUARD("vanguard", "Vanguard", 1),
        SENTINEL("sentinel", "Sentinel", 2),
        OVERWORLD("overworld", "the Overworld", 3);

        private final String name;
        private final String english;
        private final int tier;

        World(String name, String english, int tier) {
            this.name = name;
            this.english = english;
            this.tier = tier;
        }

        /** The rocket tier that first reaches it: 1 Vanguard, 2 Sentinel, 3 the Overworld. */
        public int tier() {
            return tier;
        }

        /** The world a level is, or null for a level no course leads from (the Nether, the End). */
        public static @org.jetbrains.annotations.Nullable World of(
                net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level) {
            if (com.redplanet.RedPlanetDimensions.RED_PLANET.equals(level)) {
                return VERMILLION;
            }
            if (com.redplanet.RedPlanetDimensions.VANGUARD.equals(level)) {
                return VANGUARD;
            }
            if (com.redplanet.RedPlanetDimensions.SENTINEL.equals(level)) {
                return SENTINEL;
            }
            if (net.minecraft.world.level.Level.OVERWORLD.equals(level)) {
                return OVERWORLD;
            }
            return null;
        }

        /** The level this world is. */
        public net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level() {
            return switch (this) {
                case VERMILLION -> com.redplanet.RedPlanetDimensions.RED_PLANET;
                case VANGUARD -> com.redplanet.RedPlanetDimensions.VANGUARD;
                case SENTINEL -> com.redplanet.RedPlanetDimensions.SENTINEL;
                case OVERWORLD -> net.minecraft.world.level.Level.OVERWORLD;
            };
        }

        /** The plain name, for the config file's comments, which are not translated. */
        public String english() {
            return english;
        }

        public Component title() {
            return Component.translatable("world.redplanet." + name);
        }

        /** The name without its "the", for a route's two ends. */
        public Component shortTitle() {
            return Component.translatable("world.redplanet." + name + (this == OVERWORLD ? ".short" : ""));
        }
    }

    public static final Codec<Route> CODEC = StringRepresentable.fromEnum(Route::values);
    public static final StreamCodec<ByteBuf, Route> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], Route::ordinal);

    private final World from;
    private final World to;
    private final long defaultCost;

    Route(World from, World to, long defaultCost) {
        this.from = from;
        this.to = to;
        this.defaultCost = defaultCost;
    }

    public World from() {
        return from;
    }

    public World to() {
        return to;
    }

    /** The rocket tier a flight on it needs: that of the harder of its two worlds to reach. */
    public int tier() {
        return Math.max(from.tier(), to.tier());
    }

    public boolean touches(World world) {
        return from == world || to == world;
    }

    /** The end of the route that isn't {@code here}. */
    public World other(World here) {
        return from == here ? to : from;
    }

    public long defaultCost() {
        return defaultCost;
    }

    /** FE to plot it, from the server config. Server side only. */
    public long cost() {
        return RedPlanetServerConfig.routeCost(this);
    }

    /** "Vermillion – Vanguard". */
    public Component title() {
        return Component.translatable("route.redplanet.between", from.shortTitle(), to.shortTitle());
    }

    /** The config file's key: {@code vermillionVanguard}. */
    public String configKey() {
        String[] parts = getSerializedName().split("_");
        return parts[0] + Character.toUpperCase(parts[1].charAt(0)) + parts[1].substring(1);
    }

    public static Route byOrdinal(int ordinal) {
        Route[] all = values();
        return all[Math.floorMod(ordinal, all.length)];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

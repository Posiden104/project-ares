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
        VERMILLION("vermillion", "Vermillion"),
        VANGUARD("vanguard", "Vanguard"),
        SENTINEL("sentinel", "Sentinel"),
        OVERWORLD("overworld", "the Overworld");

        private final String name;
        private final String english;

        World(String name, String english) {
            this.name = name;
            this.english = english;
        }

        /** The plain name, for the config file's comments, which are not translated. */
        public String english() {
            return english;
        }

        public Component title() {
            return Component.translatable("world.redplanet." + name);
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

    public long defaultCost() {
        return defaultCost;
    }

    /** FE to plot it, from the server config. Server side only. */
    public long cost() {
        return RedPlanetServerConfig.routeCost(this);
    }

    /** "Vermillion – Vanguard". */
    public Component title() {
        return Component.translatable("route.redplanet.between", from.title(), to.title());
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

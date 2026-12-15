package com.redplanet;

import com.redplanet.mainframe.Route;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-world settings a pack maker or server owner may want to change: so far, how much power plotting
 * each course takes. Everything else about balance stays in {@link Tuning}.
 *
 * <p>Saved in {@code config/redplanet-server.toml} (NeoForge 21.1 keeps server configs there, not per
 * world); a pack ships its own copy of that file. Read on the server only.
 */
public final class RedPlanetServerConfig {
    private RedPlanetServerConfig() {}

    public static final ModConfigSpec SPEC;

    private static final Map<Route, ModConfigSpec.LongValue> ROUTE_COSTS = new EnumMap<>(Route.class);

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("The Astrogation Mainframe: FE to plot each course. A course works both ways.")
                .push("routeCosts");
        for (Route route : Route.values()) {
            ROUTE_COSTS.put(route, builder
                    .comment("FE to plot " + route.from().english() + " to " + route.to().english() + ".")
                    .translation("redplanet.configuration.route." + route.getSerializedName())
                    .defineInRange(route.configKey(), route.defaultCost(), 1L, Long.MAX_VALUE / 4));
        }
        builder.pop();
        SPEC = builder.build();
    }

    /** FE to plot a route, from the config once it is loaded, otherwise the built-in value. */
    public static long routeCost(Route route) {
        ModConfigSpec.LongValue value = ROUTE_COSTS.get(route);
        return SPEC.isLoaded() ? value.get() : route.defaultCost();
    }
}

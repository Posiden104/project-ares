package com.redplanet.habitat;

import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * A room that something can send air to: directly, through one of its own faces, or through
 * {@link SupplyVentBlockEntity supply vents} at the end of a duct run (each of which lets only so much
 * through a tick). Used by oxygen generators and storage tanks.
 */
public final class AirRoute {
    public final AirSpace room;
    public boolean direct;
    public final List<SupplyVentBlockEntity> vents = new ArrayList<>(1);

    private AirRoute(AirSpace room) {
        this.room = room;
    }

    /** How much more it can take this tick, as far as the way in goes. */
    public double way(long now) {
        if (direct) {
            return Double.MAX_VALUE;
        }
        double total = 0.0;
        for (SupplyVentBlockEntity vent : vents) {
            total += vent.available(now);
        }
        return total;
    }

    /** Records what went in through the vents, first vent first. */
    public void through(long now, double amount) {
        if (direct) {
            return;
        }
        for (int i = 0; i < vents.size() && amount > 0.0; i++) {
            amount -= vents.get(i).use(now, amount);
        }
    }

    /** The route to {@code room} in the list, added if it is not there yet. */
    public static AirRoute to(List<AirRoute> routes, AirSpace room) {
        for (AirRoute route : routes) {
            if (route.room == room) {
                return route;
            }
        }
        AirRoute route = new AirRoute(room);
        routes.add(route);
        return route;
    }

    /**
     * Shares up to {@code amount} of air between the rooms below {@code below}, filling them no further
     * than {@code toPressure}, {@code co2Share} of it CO2. Returns how much went in altogether.
     */
    public static double feed(ServerLevel level, List<AirRoute> routes, double amount, double below,
            double toPressure, double co2Share) {
        long now = level.getGameTime();
        List<AirRoute> wanting = new ArrayList<>(routes.size());
        for (AirRoute route : routes) {
            if (route.room.pressure() < below - 1.0E-6 && route.way(now) > 0.0) {
                wanting.add(route);
            }
        }
        double left = amount;
        for (int i = 0; i < wanting.size() && left > 1.0E-9; i++) {
            AirRoute route = wanting.get(i);
            double offer = Math.min(left / (wanting.size() - i), route.way(now));
            double added = AirSpaces.addAir(level, route.room, offer, toPressure, co2Share);
            route.through(now, added);
            left -= added;
        }
        return amount - left;
    }
}

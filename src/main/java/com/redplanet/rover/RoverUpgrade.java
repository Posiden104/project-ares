package com.redplanet.rover;

/**
 * What a factory rover can be fitted with, kept as bits on the rover and on its item
 * ({@link com.redplanet.item.RedPlanetDataComponents#ROVER_UPGRADES}).
 *
 * <ul>
 *   <li>{@link #SOLAR}: a panel on the roof, a slow trickle charge by day. It gathers dust like ground
 *       panels; a brush or a panel sweeper wipes it.
 *   <li>{@link #FUEL_CELL}: a tank of hydrogen or methane, filled at a charging pad from the base's gas
 *       tanks, that tops the battery up as it drains.
 *   <li>{@link #ALLOY}: the hangar built it on an alloy chassis: faster, and cheaper to run. Not fitted
 *       afterwards; it comes from the part the rover was built from.
 * </ul>
 */
public enum RoverUpgrade {
    SOLAR(1),
    FUEL_CELL(2),
    ALLOY(4);

    public final int bit;

    RoverUpgrade(int bit) {
        this.bit = bit;
    }

    public boolean in(int bits) {
        return (bits & bit) != 0;
    }
}

package com.redplanet.habitat;

import com.redplanet.Tuning;

/**
 * What the air is like at one spot, as breathing, plants and the monitors see it.
 *
 * @param enclosed    in a closed space rather than outdoors (an empty sealed room is enclosed at 0%)
 * @param volume      the space's size in blocks; 0 outdoors
 * @param pressure    total pressure as a fraction of full
 * @param o2Pressure  pressure less the CO2's share: what breathing goes by
 * @param co2Fraction how much of the air is CO2
 * @param leaking     the space has a hole to the outside and is losing its air
 */
public record AirReading(boolean enclosed, int volume, double pressure, double o2Pressure, double co2Fraction,
        boolean leaking) {
    /** Outdoors on an airless world, or too big a space to hold air. */
    public static final AirReading OPEN = new AirReading(false, 0, 0.0, 0.0, 0.0, false);

    /** Somewhere with a real atmosphere: anywhere off an airless world. */
    public static final AirReading ATMOSPHERE = new AirReading(false, 0, 1.0, 1.0, 0.0, false);

    /** A closed space nobody has put any air into. */
    public static AirReading vacuum(int volume) {
        return new AirReading(true, volume, 0.0, 0.0, 0.0, false);
    }

    /** Fully breathable: lungs refill, crops grow and water stays liquid. */
    public boolean breathable() {
        return o2Pressure >= Tuning.BREATHABLE_O2_PRESSURE - 1.0E-9;
    }

    /** Thin air: breathing costs half. */
    public boolean thin() {
        return !breathable() && o2Pressure >= Tuning.THIN_O2_PRESSURE - 1.0E-9;
    }

    /** The worse of two readings for breathing; an outdoor reading always loses. */
    public static AirReading worse(AirReading a, AirReading b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return b.o2Pressure < a.o2Pressure ? b : a;
    }
}

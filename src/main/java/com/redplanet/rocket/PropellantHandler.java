package com.redplanet.rocket;

import com.redplanet.RedPlanet;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.jetbrains.annotations.Nullable;

/**
 * Something a fuel loader fills: a rocket's tanks of methane and oxygen. Amounts are in blocks of gas at
 * full pressure, as everywhere else.
 *
 * <p>Exposed as {@link #BLOCK} by the propellant test stand, and as {@link #ENTITY} by the rocket, so the
 * loader fills either without knowing which.
 */
public interface PropellantHandler {
    BlockCapability<PropellantHandler, @Nullable Direction> BLOCK =
            BlockCapability.createSided(RedPlanet.id("propellant"), PropellantHandler.class);

    /** The same, on an entity: the rocket. */
    net.neoforged.neoforge.capabilities.EntityCapability<PropellantHandler, @Nullable Void> ENTITY =
            net.neoforged.neoforge.capabilities.EntityCapability.createVoid(RedPlanet.id("propellant"),
                    PropellantHandler.class);

    double methane();

    double oxygen();

    double methaneCapacity();

    double oxygenCapacity();

    /**
     * Takes in {@code methane} and {@code oxygen}. The loader only offers what {@link #methaneSpace()} and
     * {@link #oxygenSpace()} say there is room for, so both are taken whole.
     */
    void fill(double methane, double oxygen);

    default double methaneSpace() {
        return Math.max(0.0, methaneCapacity() - methane());
    }

    default double oxygenSpace() {
        return Math.max(0.0, oxygenCapacity() - oxygen());
    }

    /** How full it is: the emptier of its two tanks, 0 to 1. */
    default double fraction() {
        double m = methaneCapacity() <= 0.0 ? 1.0 : methane() / methaneCapacity();
        double o = oxygenCapacity() <= 0.0 ? 1.0 : oxygen() / oxygenCapacity();
        return Math.max(0.0, Math.min(1.0, Math.min(m, o)));
    }
}

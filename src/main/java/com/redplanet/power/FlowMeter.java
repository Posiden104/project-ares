package com.redplanet.power;

import net.minecraft.nbt.CompoundTag;

/**
 * Counts the power going into and out of a store, and keeps each as an average over the last second,
 * for the look-at tooltips (sneak on a charge controller or capacitor bank).
 *
 * <p>The store reports every real (not simulated) receive and extract ({@link MachineEnergy#meter}); the
 * owner calls {@link #tick} each server tick and sends a block update when it says the averages
 * changed, which is at most once a second. The averages go to clients in the update tag and are never
 * saved.
 */
public final class FlowMeter {
    private static final int WINDOW = 20;

    private long inTotal;
    private long outTotal;
    private int ticks;
    private float inRate;
    private float outRate;

    /** For the clients that read the meter: a block entity that has one. */
    public interface Holder {
        FlowMeter flow();
    }

    public void in(int fe) {
        inTotal += fe;
    }

    public void out(int fe) {
        outTotal += fe;
    }

    /** One server tick gone. True when a second has passed and the averages changed. */
    public boolean tick() {
        if (++ticks < WINDOW) {
            return false;
        }
        float in = Math.round(inTotal * 10.0F / WINDOW) / 10.0F;
        float out = Math.round(outTotal * 10.0F / WINDOW) / 10.0F;
        ticks = 0;
        inTotal = 0;
        outTotal = 0;
        boolean changed = in != inRate || out != outRate;
        inRate = in;
        outRate = out;
        return changed;
    }

    /** Average FE a tick in, over the last second. */
    public float inRate() {
        return inRate;
    }

    /** Average FE a tick out, over the last second. */
    public float outRate() {
        return outRate;
    }

    /** Puts the averages on a block's update tag. */
    public CompoundTag write(CompoundTag tag) {
        tag.putFloat("fe_in", inRate);
        tag.putFloat("fe_out", outRate);
        return tag;
    }

    /** Takes the averages from an update tag, on the client; a saved tag has none and changes nothing. */
    public void read(CompoundTag tag) {
        if (tag.contains("fe_in")) {
            inRate = tag.getFloat("fe_in");
            outRate = tag.getFloat("fe_out");
        }
    }

    /** "12 FE/t", or "1.5 FE/t" under ten. */
    public static String format(float rate) {
        return rate >= 10.0F || rate == Math.floor(rate) ? Integer.toString(Math.round(rate)) : String.format("%.1f", rate);
    }
}

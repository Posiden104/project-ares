package com.redplanet.gas;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * A kind of gas that can sit in a tank or move through a duct. Amounts are in blocks of air at full
 * pressure, as everywhere else in the mod.
 *
 * <p>Air is not a gas of its own here: it is a mixture of {@link #O2} and {@link #CO2}, which is how the
 * rooms have always counted it. Hydrogen and methane are named now so saves and networks can carry
 * them; nothing makes them yet (the electrolyzer and the Sabatier reactor will). See
 * {@code docs/gas-system.md}.
 */
public enum Gas implements StringRepresentable {
    O2("o2"),
    CO2("co2"),
    H2("h2"),
    CH4("ch4");

    public static final Codec<Gas> CODEC = StringRepresentable.fromEnum(Gas::values);

    private final String name;

    Gas(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /**
     * What a duct run or tank of this gas counts as: air (written {@link #O2}) for oxygen and CO2, which
     * always travel together, or the gas itself.
     */
    public Gas kind() {
        return this == CO2 ? O2 : this;
    }

    /** Its name for players: "Air" for oxygen and CO2 as a kind, otherwise the gas. */
    public net.minecraft.network.chat.Component kindLabel() {
        return net.minecraft.network.chat.Component.translatable("gas.redplanet." + (kind() == O2 ? "air" : name));
    }

    /** Whether this gas is part of air, the oxygen and CO2 mixture rooms breathe. */
    public boolean isAir() {
        return this == O2 || this == CO2;
    }
}

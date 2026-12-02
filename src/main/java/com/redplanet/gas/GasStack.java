package com.redplanet.gas;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.EnumMap;
import java.util.Map;

/**
 * An amount of gas: how much of each {@link Gas} it holds, in blocks of air at full pressure. A storage
 * tank's contents, on the block and on its item.
 *
 * <p>Air is the {@link Gas#O2 oxygen} and {@link Gas#CO2 CO2} in it, so {@link #air()} and {@link #co2()}
 * read exactly what a tank held before gases had names. Old items saved as {@code {air, co2}} still
 * read, as that same air.
 */
public record GasStack(Map<Gas, Double> amounts) {
    public static final GasStack EMPTY = new GasStack(Map.of());

    public GasStack {
        EnumMap<Gas, Double> copy = new EnumMap<>(Gas.class);
        amounts.forEach((gas, amount) -> {
            if (amount > 1.0E-9) {
                copy.put(gas, amount);
            }
        });
        amounts = Map.copyOf(copy);
    }

    /** Air: {@code air} blocks of it in all, {@code co2} of which is CO2 and the rest oxygen. */
    public static GasStack ofAir(double air, double co2) {
        double carbon = Math.max(0.0, Math.min(air, co2));
        return new GasStack(Map.of(Gas.O2, Math.max(0.0, air - carbon), Gas.CO2, carbon));
    }

    public double get(Gas gas) {
        return amounts.getOrDefault(gas, 0.0);
    }

    /** All the gas in it. */
    public double total() {
        double total = 0.0;
        for (double amount : amounts.values()) {
            total += amount;
        }
        return total;
    }

    /** The air in it, CO2 included. */
    public double air() {
        return get(Gas.O2) + get(Gas.CO2);
    }

    /** The CO2 in its air. */
    public double co2() {
        return get(Gas.CO2);
    }

    /** Whether everything in it is air (or it is empty). */
    public boolean isAir() {
        for (Gas gas : amounts.keySet()) {
            if (!gas.isAir()) {
                return false;
            }
        }
        return true;
    }

    public boolean isEmpty() {
        return amounts.isEmpty();
    }

    // --- Saving ---

    private static final Codec<GasStack> GASES = Codec.unboundedMap(Gas.CODEC, Codec.DOUBLE)
            .fieldOf("gases").codec().xmap(GasStack::new, GasStack::amounts);

    /** How a storage tank item held its air before gases had names. Read only. */
    private static final Codec<GasStack> LEGACY_AIR = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("air").forGetter(GasStack::air),
            Codec.DOUBLE.fieldOf("co2").forGetter(GasStack::co2)).apply(instance, GasStack::ofAir));

    /** Writes the gases by name; reads that or the old {@code {air, co2}}. */
    public static final Codec<GasStack> CODEC = Codec.withAlternative(GASES, LEGACY_AIR);

    public static final StreamCodec<ByteBuf, GasStack> STREAM_CODEC = ByteBufCodecs.<ByteBuf, Gas, Double, Map<Gas, Double>>map(
                    size -> new EnumMap<>(Gas.class),
                    ByteBufCodecs.idMapper(i -> Gas.values()[i], Enum::ordinal),
                    ByteBufCodecs.DOUBLE)
            .map(GasStack::new, GasStack::amounts);
}

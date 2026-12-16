package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Sentinel's ground height, as a density function like {@link VanguardTerrain}, whose crater maths it uses.
 *
 * <p>Sentinel is old and soft: long, low swells, and wide craters that the dust has filled until only a
 * shallow dip and a faint rim are left. Here and there a young crater has punched through, deep enough for its
 * floor to stay in shadow, which is where its dry ice lies.
 */
public record SentinelTerrain(DensityFunction.NoiseHolder noise, double baseHeight) implements DensityFunction.SimpleFunction {
    public static final MapCodec<SentinelTerrain> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(SentinelTerrain::noise),
            Codec.DOUBLE.fieldOf("base_height").forGetter(SentinelTerrain::baseHeight))
            .apply(i, SentinelTerrain::new));
    public static final KeyDispatchDataCodec<SentinelTerrain> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    private static final ThreadLocal<ColumnCache> COLUMNS = ThreadLocal.withInitial(ColumnCache::new);

    @Override
    public double compute(FunctionContext context) {
        return COLUMNS.get().get(noise.noise(), context.blockX(), context.blockZ(), this::height) / VanguardTerrain.SCALE;
    }

    /** The surface height at a column, in blocks. */
    public double height(int x, int z) {
        double h = baseHeight + 9.0 * noise.getValue(x * 0.35, 0.0, z * 0.35);
        // Filled craters: wide and barely there.
        h += VanguardTerrain.craters(noise, x, z, 96, 0.7, 14.0, 44.0, 0.07, 0.02, 41);
        // Young ones, deep.
        h += VanguardTerrain.craters(noise, x, z, 150, 0.6, 12.0, 20.0, 0.7, 0.1, 53);
        return Mth.clamp(h, -40.0, 280.0);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SentinelTerrain(visitor.visitNoise(noise), baseHeight));
    }

    @Override
    public double minValue() {
        return -40.0 / VanguardTerrain.SCALE;
    }

    @Override
    public double maxValue() {
        return 280.0 / VanguardTerrain.SCALE;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}

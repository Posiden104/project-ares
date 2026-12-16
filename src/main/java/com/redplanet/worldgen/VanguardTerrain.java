package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Vanguard's ground height, as a density function: the height of the surface over (x, z), divided by
 * {@link #SCALE}, for the noise settings to set against a gradient in y. Wrapped in {@code minecraft:cache_2d}
 * there, so it runs once a column.
 *
 * <p>Vanguard is a small, battered moon:
 * <ul>
 *   <li>gentle rolling ground from one noise;
 *   <li>craters everywhere, bowls with raised rims, from a few blocks to 80 across, scattered by a grid
 *       with one chance of a crater in each cell (two grids: big and small);
 *   <li>long parallel grooves, shallow trenches a few blocks wide, all running the same way, that fade in and
 *       out along their length;
 *   <li>one great crater, 300 blocks across, away from the middle, as its sky texture shows.
 * </ul>
 *
 * <p>Everything random comes from the world seed through the noise, so each world's moon is its own.
 */
public record VanguardTerrain(DensityFunction.NoiseHolder noise, double baseHeight) implements DensityFunction.SimpleFunction {
    public static final MapCodec<VanguardTerrain> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(VanguardTerrain::noise),
            Codec.DOUBLE.fieldOf("base_height").forGetter(VanguardTerrain::baseHeight))
            .apply(i, VanguardTerrain::new));
    public static final KeyDispatchDataCodec<VanguardTerrain> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Blocks of height per unit of density: the noise settings' gradient falls 1 for every 16 blocks. */
    public static final double SCALE = 16.0;

    private static final int BIG_CELL = 112;
    private static final int SMALL_CELL = 28;
    private static final double GROOVE_SPACING = 38.0;
    private static final double GROOVE_ANGLE = 0.35;
    private static final double GREAT_X = 700.0;
    private static final double GREAT_Z = -520.0;
    private static final double GREAT_RADIUS = 150.0;

    private static final ThreadLocal<ColumnCache> COLUMNS = ThreadLocal.withInitial(ColumnCache::new);

    @Override
    public double compute(FunctionContext context) {
        return COLUMNS.get().get(noise.noise(), context.blockX(), context.blockZ(), this::height) / SCALE;
    }

    /** The surface height at a column, in blocks. */
    public double height(int x, int z) {
        double h = baseHeight + 5.0 * noise.getValue(x * 0.6, 0.0, z * 0.6);
        h += craters(noise, x, z, BIG_CELL, 0.75, 10.0, 40.0, 0.4, 0.12, 11);
        h += craters(noise, x, z, SMALL_CELL, 0.45, 2.5, 7.0, 0.4, 0.12, 23);
        h += grooves(x, z);
        double great = Math.sqrt(sq(x - GREAT_X) + sq(z - GREAT_Z)) / GREAT_RADIUS;
        h += crater(great, GREAT_RADIUS * 0.28, GREAT_RADIUS * 0.07);
        return Mth.clamp(h, -40.0, 280.0);
    }

    /**
     * The craters of one grid: each cell has a {@code chance} of one, anywhere in it, sized from min to max,
     * {@code depth} radii deep inside a rim {@code rim} radii high.
     */
    static double craters(DensityFunction.NoiseHolder noise, int x, int z, int cell, double chance, double minRadius,
            double maxRadius, double depth, double rim, int salt) {
        int cx = Math.floorDiv(x, cell);
        int cz = Math.floorDiv(z, cell);
        double total = 0.0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int gx = cx + i;
                int gz = cz + j;
                if (random(noise, gx, gz, salt) > chance) {
                    continue;
                }
                double size = random(noise, gx, gz, salt + 1);
                double radius = minRadius + (maxRadius - minRadius) * size * size;
                // Anywhere in its cell: a crater reaches at most 1.5 radii, less than a cell, so the 3×3 of cells
                // around a column holds every crater that can touch it.
                double px = (gx + random(noise, gx, gz, salt + 2)) * cell;
                double pz = (gz + random(noise, gx, gz, salt + 3)) * cell;
                double t = Math.sqrt(sq(x - px) + sq(z - pz)) / radius;
                total += crater(t, radius * depth, radius * rim);
            }
        }
        return total;
    }

    /** A crater's profile at {@code t} radii from its middle: a bowl {@code depth} deep inside a rim {@code rim} high. */
    private static double crater(double t, double depth, double rim) {
        if (t < 1.0) {
            return rim - depth * (1.0 - t * t);
        }
        if (t < 1.5) {
            double f = 1.0 - (t - 1.0) / 0.5;
            return rim * f * f;
        }
        return 0.0;
    }

    /** The grooves: parallel trenches, each its own width, deepening and fading along its length. */
    private double grooves(int x, int z) {
        double cos = Math.cos(GROOVE_ANGLE);
        double sin = Math.sin(GROOVE_ANGLE);
        double across = x * cos + z * sin;
        double along = -x * sin + z * cos;
        double index = Math.floor(across / GROOVE_SPACING + 0.5);
        double off = Math.abs(across - index * GROOVE_SPACING);
        double width = 2.0 + 2.5 * random(noise, (int) index, 7, 31);
        if (off >= width) {
            return 0.0;
        }
        double strength = noise.getValue(along * 0.35, 40.0 + index * 13.0, index * 97.0) * 2.0 + 0.3;
        if (strength <= 0.0) {
            return 0.0;
        }
        double f = off / width;
        return -Math.min(strength, 1.0) * 3.0 * (1.0 - f * f);
    }

    /**
     * A number from 0 to 1 for a grid cell, the same every time for the same world. A hash of the cell, mixed
     * with the seeded noise far out where nothing else samples it, so each world places its craters its own way.
     */
    private static double random(DensityFunction.NoiseHolder noise, int gx, int gz, int salt) {
        long h = gx * 0x9E3779B97F4A7C15L ^ gz * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        double hashed = (h >>> 11) * 0x1.0p-53;
        double seeded = noise.getValue(gx * 13.7 + 20000.0, salt * 3.1, gz * 13.7 - 20000.0) * 1000.0;
        double mixed = hashed + seeded;
        return mixed - Math.floor(mixed);
    }

    private static double sq(double v) {
        return v * v;
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new VanguardTerrain(visitor.visitNoise(noise), baseHeight));
    }

    @Override
    public double minValue() {
        return -40.0 / SCALE;
    }

    @Override
    public double maxValue() {
        return 280.0 / SCALE;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}

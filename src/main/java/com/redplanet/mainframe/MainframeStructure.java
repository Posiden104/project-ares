package com.redplanet.mainframe;

import com.redplanet.block.RedPlanetBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Astrogation Mainframe's shape: a 6×6×6 hollow cube. Its 12 edges and 8 corners are
 * {@linkplain RedPlanetBlocks#MAINFRAME_CASING casing}; every other shell block, the 4×4 middle of each
 * face, is a face position, which takes casing, mainframe glass, a power port or the terminal. There is
 * exactly one terminal. The 4×4×4 inside is not checked: it is only for show.
 *
 * <p>The terminal sits on a face with its screen facing out, so the cube lies behind it. Which of the 16
 * face positions it fills is not known, so every placement is tried and the one closest to complete
 * wins: that is the one the player is told about.
 */
public final class MainframeStructure {
    private MainframeStructure() {}

    public static final int SIZE = 6;

    /** What a shell block must be, for the missing-block message. */
    public enum Need {
        CASING,
        FACE
    }

    /**
     * One placement checked. {@code problems} counts the shell blocks that are wrong; zero means it is
     * complete. {@code firstProblem} is the nearest wrong one to the terminal, and what it should be.
     */
    public record Result(BlockPos origin, int problems, @Nullable BlockPos firstProblem, @Nullable Need need,
            List<BlockPos> ports, int extraTerminals) {
        public boolean complete() {
            return problems == 0;
        }
    }

    /** Checks every placement of the cube behind the terminal and returns the closest to complete. */
    public static Result check(Level level, BlockPos terminal, Direction facing) {
        Direction back = facing.getOpposite();
        // The two axes across the face, each as a positive direction.
        Direction across1 = facing.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP;
        Direction across2 = facing.getAxis() == Direction.Axis.X ? Direction.SOUTH
                : facing.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
        Result best = null;
        for (int a = 1; a <= 4; a++) {
            for (int b = 1; b <= 4; b++) {
                BlockPos corner = terminal.relative(across1, -a).relative(across2, -b);
                // The cube runs from the terminal's face backwards, SIZE deep.
                BlockPos far = corner.relative(across1, SIZE - 1).relative(across2, SIZE - 1).relative(back, SIZE - 1);
                BlockPos min = new BlockPos(Math.min(corner.getX(), far.getX()), Math.min(corner.getY(), far.getY()),
                        Math.min(corner.getZ(), far.getZ()));
                Result result = checkAt(level, min, terminal);
                if (best == null || result.problems < best.problems) {
                    best = result;
                }
                if (best.complete()) {
                    return best;
                }
            }
        }
        return best;
    }

    /** Checks the cube whose lowest corner is {@code min}. */
    public static Result checkAt(Level level, BlockPos min, BlockPos terminal) {
        int problems = 0;
        int extraTerminals = 0;
        BlockPos first = null;
        Need firstNeed = null;
        double firstDistance = Double.MAX_VALUE;
        List<BlockPos> ports = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    int outer = (x == 0 || x == SIZE - 1 ? 1 : 0) + (y == 0 || y == SIZE - 1 ? 1 : 0)
                            + (z == 0 || z == SIZE - 1 ? 1 : 0);
                    if (outer == 0) {
                        continue; // inside
                    }
                    pos.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                    BlockState state = level.getBlockState(pos);
                    boolean ok;
                    Need need;
                    if (outer >= 2) {
                        need = Need.CASING;
                        ok = state.is(RedPlanetBlocks.MAINFRAME_CASING.get());
                    } else {
                        need = Need.FACE;
                        if (state.is(RedPlanetBlocks.MAINFRAME_TERMINAL.get()) && !pos.equals(terminal)) {
                            extraTerminals++;
                            ok = false;
                        } else {
                            ok = isFaceBlock(state);
                        }
                        if (state.is(RedPlanetBlocks.MAINFRAME_POWER_PORT.get())) {
                            ports.add(pos.immutable());
                        }
                    }
                    if (!ok) {
                        problems++;
                        double distance = pos.distSqr(terminal);
                        if (distance < firstDistance) {
                            firstDistance = distance;
                            first = pos.immutable();
                            firstNeed = need;
                        }
                    }
                }
            }
        }
        return new Result(min, problems, first, firstNeed, List.copyOf(ports), extraTerminals);
    }

    /** What a face position takes. */
    public static boolean isFaceBlock(BlockState state) {
        return state.is(RedPlanetBlocks.MAINFRAME_CASING.get()) || state.is(RedPlanetBlocks.MAINFRAME_GLASS.get())
                || state.is(RedPlanetBlocks.MAINFRAME_POWER_PORT.get()) || state.is(RedPlanetBlocks.MAINFRAME_TERMINAL.get());
    }

    /** Whether a block is part of a mainframe's shell, so changing it may break one. */
    public static boolean isShellBlock(BlockState state) {
        return isFaceBlock(state);
    }
}

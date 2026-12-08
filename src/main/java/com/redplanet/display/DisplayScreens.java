package com.redplanet.display;

import com.redplanet.Tuning;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Joining display panels into big screens. Panels touching edge to edge on a wall, facing the same way,
 * are one group; if the group fills its bounding rectangle exactly (and is no more than
 * {@link Tuning#DISPLAY_MAX_SIZE} panels each way) it is one screen, its master the top-left panel as
 * seen from in front. Otherwise every panel of the group stands alone.
 *
 * <p>Worked out again whenever a panel is placed or broken, one tick later (a new panel's block entity
 * doesn't exist yet while it is being placed). When screens join, the master keeps its own setup, or
 * takes the first one it finds among the others.
 */
public final class DisplayScreens {
    private DisplayScreens() {}

    /** A panel was placed at {@code pos}, or broken there: look again at it and at its neighbours. */
    static void reformAround(Level level, BlockPos pos, Direction facing, boolean placed) {
        if (placed) {
            level.scheduleTick(pos, level.getBlockState(pos).getBlock(), 1);
            return;
        }
        for (Direction side : plane(facing)) {
            BlockPos next = pos.relative(side);
            BlockState state = level.getBlockState(next);
            if (state.getBlock() instanceof DisplayPanelBlock && state.getValue(DisplayPanelBlock.FACING) == facing) {
                level.scheduleTick(next, state.getBlock(), 1);
            }
        }
    }

    /** The four directions across a wall facing {@code facing}. */
    private static Direction[] plane(Direction facing) {
        return new Direction[] {Direction.UP, Direction.DOWN, facing.getClockWise(), facing.getCounterClockWise()};
    }

    /** Works out the screen the panel at {@code start} is part of, and sets every panel of it. */
    public static void reform(Level level, BlockPos start) {
        BlockState first = level.getBlockState(start);
        if (!(first.getBlock() instanceof DisplayPanelBlock)) {
            return;
        }
        Direction facing = first.getValue(DisplayPanelBlock.FACING);
        Direction right = DisplayPanelBlock.right(facing);
        int limit = Tuning.DISPLAY_MAX_SIZE * Tuning.DISPLAY_MAX_SIZE + 1;

        List<BlockPos> group = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start.immutable());
        seen.add(start.immutable());
        while (!open.isEmpty() && group.size() < limit) {
            BlockPos at = open.poll();
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof DisplayPanelBlock) || state.getValue(DisplayPanelBlock.FACING) != facing) {
                continue;
            }
            group.add(at);
            for (Direction side : plane(facing)) {
                BlockPos next = at.relative(side);
                if (seen.add(next) && level.isLoaded(next)) {
                    open.add(next);
                }
            }
        }

        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE, minR = Integer.MAX_VALUE, maxR = Integer.MIN_VALUE;
        for (BlockPos at : group) {
            int r = across(at, right);
            minY = Math.min(minY, at.getY());
            maxY = Math.max(maxY, at.getY());
            minR = Math.min(minR, r);
            maxR = Math.max(maxR, r);
        }
        int width = maxR - minR + 1;
        int height = maxY - minY + 1;
        boolean screen = group.size() < limit && group.size() == width * height
                && width <= Tuning.DISPLAY_MAX_SIZE && height <= Tuning.DISPLAY_MAX_SIZE;

        if (!screen) {
            for (BlockPos at : group) {
                connect(level, at, false, false, false, false);
                if (level.getBlockEntity(at) instanceof DisplayPanelBlockEntity panel) {
                    panel.setScreen(at, 1, 1);
                }
            }
            return;
        }

        // The top-left panel as seen from in front: the highest row, furthest to the viewer's left.
        BlockPos master = null;
        for (BlockPos at : group) {
            if (at.getY() == maxY && across(at, right) == minR) {
                master = at;
            }
        }
        if (master == null) {
            return;
        }
        DisplayPanelBlockEntity masterPanel = level.getBlockEntity(master) instanceof DisplayPanelBlockEntity found ? found : null;
        for (BlockPos at : group) {
            int r = across(at, right);
            connect(level, at, at.getY() < maxY, at.getY() > minY, r > minR, r < maxR);
            if (level.getBlockEntity(at) instanceof DisplayPanelBlockEntity panel) {
                panel.setScreen(master, width, height);
            }
        }
        if (masterPanel != null && !masterPanel.hasSetup()) {
            for (BlockPos at : group) {
                if (!at.equals(master) && level.getBlockEntity(at) instanceof DisplayPanelBlockEntity other && other.hasSetup()) {
                    masterPanel.adoptSetup(other);
                    break;
                }
            }
        }
    }

    /** How far along the viewer's right {@code pos} is. */
    private static int across(BlockPos pos, Direction right) {
        return pos.getX() * right.getStepX() + pos.getZ() * right.getStepZ();
    }

    private static void connect(Level level, BlockPos pos, boolean up, boolean down, boolean left, boolean right) {
        BlockState state = level.getBlockState(pos);
        BlockState next = state.setValue(DisplayPanelBlock.UP, up).setValue(DisplayPanelBlock.DOWN, down)
                .setValue(DisplayPanelBlock.LEFT, left).setValue(DisplayPanelBlock.RIGHT, right);
        if (next != state) {
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }
}

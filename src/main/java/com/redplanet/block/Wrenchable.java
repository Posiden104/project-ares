package com.redplanet.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block a wrench adjusts in place: a plain use (not sneaking) steps it to its next setting. The wrench
 * asks this before anything else, so it works on blocks that are not machines.
 */
public interface Wrenchable {
    /** Steps the block on, server side, telling {@code player} what it is now. */
    void wrench(Level level, BlockPos pos, BlockState state, Player player, Direction face);
}

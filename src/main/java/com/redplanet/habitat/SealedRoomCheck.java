package com.redplanet.habitat;

import net.minecraft.server.level.ServerPlayer;

/**
 * Answers "is this player inside a sealed, pressurised habitat?".
 *
 * <p>This is the single seam between the oxygen system and habitats. In M1 it always answers no:
 * there is nothing on Mars to be sealed inside yet, so oxygen simply drains anywhere on an airless
 * world, which is what establishes the pressure the habitat is the answer to.
 *
 * <p>M2 replaces the body of {@link #isSealed} with the real test — a flood fill out from the
 * player, bounded by a block budget, that fails on reaching sky or an unsealed gap, with the result
 * cached per room and invalidated when a block in it changes. The oxygen system does not change
 * when that lands.
 */
public final class SealedRoomCheck {
    private SealedRoomCheck() {}

    /**
     * Whether the player is somewhere with breathable, contained air.
     *
     * <p>Server-side only: the client is never asked this, it is told the answer.
     */
    public static boolean isSealed(ServerPlayer player) {
        return false;
    }
}

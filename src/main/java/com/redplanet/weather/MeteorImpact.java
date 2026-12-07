package com.redplanet.weather;

import com.redplanet.RedPlanetDamageTypes;
import com.redplanet.RedPlanetTags;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.worldgen.Meteor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What happens where a meteor comes down, in three parts:
 *
 * <ol>
 *   <li>a blast that hurts and knocks back what is near;
 *   <li>death for any player it lands on out in the open, whatever they are wearing;
 *   <li>on clear natural ground, a {@link Meteor} crater. Anywhere else (a roof, a wall, a solar
 *       field) no crater is dug; instead every block close to the hit has a chance of being damaged.
 * </ol>
 *
 * <p>The blast comes first on purpose: items dropped by a player it kills, or by a block broken
 * afterwards, must not be caught in it.
 */
public final class MeteorImpact {
    private MeteorImpact() {}

    public static void land(ServerLevel level, @Nullable Entity meteor, int x, int z, boolean ore, RandomSource rng) {
        // Read now, not when it was aimed: something may have been built while it fell.
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        double cx = x + 0.5;
        double cz = z + 0.5;

        level.explode(meteor, RedPlanetDamageTypes.source(level, RedPlanetDamageTypes.METEOR_BLAST), null,
                cx, surface + 1.0, cz, Tuning.METEOR_BLAST, false, Level.ExplosionInteraction.NONE);
        killUnder(level, cx, surface, cz);

        int radius = 3 + rng.nextInt(2);
        if (Meteor.siteIsClear(level, Heightmap.Types.MOTION_BLOCKING, x, z, radius)) {
            Meteor.strike(level, Heightmap.Types.MOTION_BLOCKING, x, z, radius, ore, rng);
        } else {
            damage(level, new BlockPos(x, surface, z), rng);
        }
    }

    /**
     * A direct hit. Only on a player with nothing over their head: under any roof they get the blast
     * at most. That also stops a hit just outside a wall from reaching through it.
     */
    private static void killUnder(ServerLevel level, double cx, int surface, double cz) {
        // A copy: a death can change the level's player list while it is being walked.
        for (ServerPlayer player : List.copyOf(level.players())) {
            double dx = player.getX() - cx;
            double dz = player.getZ() - cz;
            if (!player.isAlive() || player.isSpectator()
                    || dx * dx + dz * dz > Tuning.METEOR_DIRECT_HIT_RADIUS * Tuning.METEOR_DIRECT_HIT_RADIUS
                    || player.getY() < surface - 0.5 || player.getY() > surface + 6) {
                continue;
            }
            int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ());
            if (roof > Mth.floor(player.getEyeY())) {
                continue;
            }
            // More than any health there is. Creative players are still immune, and a totem still works.
            player.hurt(RedPlanetDamageTypes.source(level, RedPlanetDamageTypes.METEOR_STRIKE), 1000.0F);
        }
        // A rover out in the open is wrecked the same way.
        double reach = Tuning.METEOR_DIRECT_HIT_RADIUS + 1.0;
        for (com.redplanet.rover.RoverEntity rover : level.getEntitiesOfClass(com.redplanet.rover.RoverEntity.class,
                new net.minecraft.world.phys.AABB(cx - reach, surface - 0.5, cz - reach, cx + reach, surface + 6, cz + reach))) {
            int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, rover.getBlockX(), rover.getBlockZ());
            if (roof <= Mth.floor(rover.getY() + 1.0)) {
                rover.hurt(RedPlanetDamageTypes.source(level, RedPlanetDamageTypes.METEOR_STRIKE), 1000.0F);
            }
        }
    }

    /**
     * Damage around a hit that dug no crater: each block in reach rolls
     * {@link Tuning#METEOR_DAMAGE_CHANCE}. The planet's own rock is left as it is, apart from loose
     * regolith on the surface, which scorches.
     */
    private static void damage(ServerLevel level, BlockPos centre, RandomSource rng) {
        int reach = Tuning.METEOR_DAMAGE_RADIUS;
        // Decide what is hit before changing anything, so one broken block cannot change the rest.
        List<BlockPos> hit = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-reach, -reach, -reach),
                centre.offset(reach, reach, reach))) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && pos.distSqr(centre) <= (reach + 0.5) * (reach + 0.5)
                    && rng.nextFloat() < Tuning.METEOR_DAMAGE_CHANCE) {
                hit.add(pos.immutable());
            }
        }
        for (BlockPos pos : hit) {
            damageBlock(level, pos);
        }
    }

    private static void damageBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        // Gone already (the other half of a door, say), water, or unbreakable.
        if (state.isAir() || state.liquid() || state.getDestroySpeed(level, pos) < 0) {
            return;
        }
        if (state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES)
                || state.is(RedPlanetBlocks.CRACKED_VIEWPORT.get())) {
            level.destroyBlock(pos, false);
        } else if (Meteor.isNatural(state)) {
            if (state.is(RedPlanetBlocks.REGOLITH.get()) && level.getBlockState(pos.above()).isAir()) {
                level.setBlock(pos, RedPlanetBlocks.SCORCHED_REGOLITH.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        } else if (state.is(RedPlanetBlocks.TORN_HULL_PLATING.get()) || state.is(RedPlanetBlocks.HULL_FRAME.get())) {
            return; // already wrecked
        } else if (state.is(RedPlanetTags.SHIP_HULL)) {
            change(level, pos, state, RedPlanetBlocks.TORN_HULL_PLATING.get().defaultBlockState());
        } else if (state.is(RedPlanetBlocks.RTG.get())) {
            change(level, pos, state, RedPlanetBlocks.BROKEN_RTG.get().defaultBlockState());
        } else {
            // Everything else is knocked loose: it drops itself, and a container spills what is in it.
            level.destroyBlock(pos, true);
        }
    }

    /** Swaps a block for its damaged form, with the breaking sound and chips of the old one. */
    private static void change(ServerLevel level, BlockPos pos, BlockState from, BlockState to) {
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(from));
        level.setBlock(pos, to, Block.UPDATE_ALL);
    }
}

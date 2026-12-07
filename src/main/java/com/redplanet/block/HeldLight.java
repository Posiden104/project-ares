package com.redplanet.block;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.item.Flashlights;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Light a player carries: a glow stick held in either hand, and a flashlight's beam (see
 * {@link Flashlights}).
 *
 * <p>There is no dynamic lighting in vanilla, so this does it the server way: invisible glowing
 * {@link HeldLightBlock}s sit in the air where the light should be and are moved when the holder moves.
 * A held glow stick is one at the head (or feet, if the head is in a block); a flashlight is a few
 * along the line the holder is looking down, dimmer the further out they are. Every player sees them,
 * and they need nothing on the client.
 *
 * <p>Placed and removed without neighbour or shape updates ({@link #FLAGS}), so walking past a cable,
 * a vent or a door does not make them re-check themselves every step. The light engine still updates.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class HeldLight {
    private HeldLight() {}

    /** Tell clients, nothing else: no neighbour updates, no shape updates. */
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Each player's lights: the world they are in, and each position's brightness. */
    private record Lit(ResourceKey<Level> dimension, Map<BlockPos, Integer> points) {}

    private static final Map<UUID, Lit> LIT = new ConcurrentHashMap<>();

    /** Whether any player's light is meant to be at this position right now. */
    static boolean isLit(ServerLevel level, BlockPos pos) {
        for (Lit lit : LIT.values()) {
            if (lit.dimension() == level.dimension() && lit.points().containsKey(pos)) {
                return true;
            }
        }
        return false;
    }

    /** The brightest any player wants this position, or 0. */
    private static int wantedLevel(ResourceKey<Level> dimension, BlockPos pos) {
        int best = 0;
        for (Lit lit : LIT.values()) {
            if (lit.dimension() == dimension) {
                best = Math.max(best, lit.points().getOrDefault(pos, 0));
            }
        }
        return best;
    }

    public static boolean holding(Player player) {
        return isGlowStick(player.getMainHandItem()) || isGlowStick(player.getOffhandItem());
    }

    /** By the block the item places, which does not depend on when the item was registered. */
    private static boolean isGlowStick(net.minecraft.world.item.ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem item
                && item.getBlock() == RedPlanetBlocks.GLOW_STICK.get();
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.serverLevel().getGameTime() % 2 != 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Lit before = LIT.get(player.getUUID());
        Map<BlockPos, Integer> points = new HashMap<>();
        if (!player.isSpectator() && player.isAlive()) {
            if (holding(player)) {
                BlockPos head = BlockPos.containing(player.getEyePosition());
                BlockPos at = canLight(level, head) ? head
                        : canLight(level, player.blockPosition()) ? player.blockPosition() : null;
                if (at != null) {
                    points.put(at, Tuning.HELD_GLOW_STICK_LIGHT);
                } else if (before != null && before.dimension() == level.dimension()) {
                    // Squeezed into a gap with no air at head or feet: keep the nearest old one.
                    for (Map.Entry<BlockPos, Integer> old : before.points().entrySet()) {
                        if (old.getKey().distSqr(head) <= 2) {
                            points.put(old.getKey(), old.getValue());
                            break;
                        }
                    }
                }
            }
            com.redplanet.rover.RoverEntity rover = com.redplanet.rover.RoverEntity.ridden(player);
            if (rover != null && rover.getControllingPassenger() == player) {
                com.redplanet.rover.RoverLights.beam(rover, (pos, brightness) -> {
                    if (canLight(level, pos)) {
                        points.merge(pos.immutable(), brightness, Math::max);
                    }
                });
            }
            Flashlights.beam(player, (pos, brightness) -> {
                if (canLight(level, pos)) {
                    points.merge(pos.immutable(), brightness, Math::max);
                }
            });
        }
        Lit after = points.isEmpty() ? null : new Lit(level.dimension(), points);
        if (Objects.equals(before, after)) {
            return;
        }
        if (after != null) {
            LIT.put(player.getUUID(), after);
        } else {
            LIT.remove(player.getUUID());
        }
        if (after != null) {
            for (Map.Entry<BlockPos, Integer> point : after.points().entrySet()) {
                show(level, point.getKey());
            }
        }
        if (before != null) {
            ServerLevel old = player.server.getLevel(before.dimension());
            if (old != null) {
                for (BlockPos pos : before.points().keySet()) {
                    if (after == null || after.dimension() != before.dimension() || !after.points().containsKey(pos)) {
                        show(old, pos);
                    }
                }
            }
        }
    }

    /**
     * Brings one position into line with what every player wants there: a light at the brightest level
     * asked for, or plain air if nobody wants one.
     */
    private static void show(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        boolean ours = state.is(RedPlanetBlocks.HELD_LIGHT.get());
        int wanted = wantedLevel(level.dimension(), pos);
        if (wanted > 0) {
            if (!ours && !state.is(Blocks.AIR) && !state.is(Blocks.CAVE_AIR)) {
                return;
            }
            BlockState light = RedPlanetBlocks.HELD_LIGHT.get().defaultBlockState()
                    .setValue(HeldLightBlock.LEVEL, Math.min(15, wanted));
            if (state != light) {
                level.setBlock(pos, light, FLAGS);
            }
        } else if (ours) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    /** Only plain air is ever replaced; another holder's light is shared rather than replaced. */
    private static boolean canLight(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(RedPlanetBlocks.HELD_LIGHT.get());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Lit lit = LIT.remove(player.getUUID());
            ServerLevel level = lit == null ? null : player.server.getLevel(lit.dimension());
            if (level != null) {
                for (BlockPos pos : lit.points().keySet()) {
                    show(level, pos);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        // Lights left in the world clear themselves on their next tick, since nobody is listed.
        LIT.clear();
    }
}

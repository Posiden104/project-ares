package com.redplanet.block;

import com.redplanet.RedPlanet;
import java.util.Map;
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
 * A glow stick held in either hand lights the space around you.
 *
 * <p>There is no dynamic lighting in vanilla, so this does it the server way: an invisible glowing
 * {@link HeldLightBlock} sits in the air at the holder's head (or feet, if the head is in a block) and
 * is moved when they move. Every player sees it, and it needs nothing on the client.
 *
 * <p>Placed and removed without neighbour or shape updates ({@link #FLAGS}), so walking past a cable,
 * a vent or a door does not make them re-check themselves every step. The light engine still updates.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class HeldLight {
    private HeldLight() {}

    /** Tell clients, nothing else: no neighbour updates, no shape updates. */
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private record Lit(ResourceKey<Level> dimension, BlockPos pos) {}

    /** Where each holder's light is now. */
    private static final Map<UUID, Lit> LIT = new ConcurrentHashMap<>();

    /** Whether a holder's light is meant to be at this position right now. */
    static boolean isLit(ServerLevel level, BlockPos pos) {
        Lit here = new Lit(level.dimension(), pos);
        return LIT.containsValue(here);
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
        Lit before = LIT.get(player.getUUID());
        Lit after = null;
        if (holding(player) && !player.isSpectator() && player.isAlive()) {
            ServerLevel level = player.serverLevel();
            BlockPos head = BlockPos.containing(player.getEyePosition());
            BlockPos at = canLight(level, head) ? head
                    : canLight(level, player.blockPosition()) ? player.blockPosition() : null;
            if (at != null) {
                after = new Lit(level.dimension(), at);
            } else if (before != null && before.dimension() == level.dimension()
                    && before.pos().distSqr(head) <= 2) {
                // Squeezed into a gap with no air at head or feet: keep the last one, it is close.
                after = before;
            }
        }
        if (java.util.Objects.equals(before, after)) {
            return;
        }
        if (after != null) {
            LIT.put(player.getUUID(), after);
            ServerLevel level = player.serverLevel();
            if (!level.getBlockState(after.pos()).is(RedPlanetBlocks.HELD_LIGHT.get())) {
                level.setBlock(after.pos(), RedPlanetBlocks.HELD_LIGHT.get().defaultBlockState(), FLAGS);
            }
        } else {
            LIT.remove(player.getUUID());
        }
        if (before != null) {
            unlight(player, before);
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

    /** Takes a light away now, unless another holder's light is at the same spot. */
    private static void unlight(ServerPlayer player, Lit lit) {
        if (LIT.containsValue(lit)) {
            return;
        }
        ServerLevel level = player.server.getLevel(lit.dimension());
        if (level != null && level.hasChunkAt(lit.pos()) && level.getBlockState(lit.pos()).is(RedPlanetBlocks.HELD_LIGHT.get())) {
            level.setBlock(lit.pos(), Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Lit lit = LIT.remove(player.getUUID());
            if (lit != null) {
                unlight(player, lit);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        // Lights left in the world clear themselves on their next tick, since nobody is listed.
        LIT.clear();
    }
}

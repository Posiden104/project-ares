package com.redplanet.farming;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.habitat.RoomState;
import com.redplanet.habitat.SealedRoomCheck;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.BlockGrowFeatureEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Nothing grows on the Red Planet except inside a pressurised room: the bio dome.
 *
 * <p>Gates the three ways vanilla plants grow, all on the server:
 * <ul>
 *   <li>crops, stems, cactus, sugar cane and the like advancing on a random tick ({@link CropGrowEvent});
 *   <li>saplings becoming trees, and mushrooms and fungi becoming huge ones ({@link BlockGrowFeatureEvent});
 *   <li>bone meal, which skips both of the above ({@link BonemealEvent}).
 * </ul>
 *
 * <p>Any plant mod whose crops fire the standard events is gated the same way, for free.
 *
 * <p>The answer per position is cached for a few seconds. Each plant only asks about once a minute on
 * average (that is how often random ticks land on a block), but a field of them under bone meal, or a
 * dome ticked faster by a mod, would otherwise run the room's flood fill over and over for the same
 * room.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class DomeGrowth {
    private DomeGrowth() {}

    /** How long a position's answer is trusted, in ticks. */
    private static final long CACHE_TICKS = 100;
    private static final int CACHE_MAX = 8192;

    /** Packed position → (game time the answer expires, shifted left one) | (1 if pressurised). */
    private static final Long2LongOpenHashMap CACHE = new Long2LongOpenHashMap();

    @SubscribeEvent
    public static void onCropGrow(CropGrowEvent.Pre event) {
        if (!canGrow(event.getLevel(), event.getPos())) {
            event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }

    @SubscribeEvent
    public static void onGrowFeature(BlockGrowFeatureEvent event) {
        if (!canGrow(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBonemeal(BonemealEvent event) {
        // Fired on the client too, which cannot run the room check. The server's answer is what
        // counts; the client at worst shows bone meal particles that come to nothing.
        if (event.getLevel().isClientSide() || !event.isValidBonemealTarget()) {
            return;
        }
        if (!canGrow(event.getLevel(), event.getPos())) {
            event.setSuccessful(false);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        // Game time restarts with the next world loaded in this JVM; old expiries would outlive it.
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    /** Whether a plant at this position may grow. Anywhere but the Red Planet, always. */
    public static boolean canGrow(LevelAccessor accessor, BlockPos pos) {
        if (!(accessor instanceof ServerLevel level) || level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return true;
        }
        long now = level.getGameTime();
        long key = pos.asLong();
        synchronized (CACHE) {
            if (CACHE.containsKey(key)) {
                long entry = CACHE.get(key);
                if ((entry >>> 1) > now) {
                    return (entry & 1) == 1;
                }
            }
        }
        boolean pressurised = SealedRoomCheck.checkAround(level, pos) == RoomState.PRESSURISED;
        synchronized (CACHE) {
            if (CACHE.size() >= CACHE_MAX) {
                CACHE.clear();
            }
            CACHE.put(key, ((now + CACHE_TICKS) << 1) | (pressurised ? 1 : 0));
        }
        return pressurised;
    }
}

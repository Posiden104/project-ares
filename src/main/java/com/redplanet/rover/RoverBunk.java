package com.redplanet.rover;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A rover's bunk as a respawn point: the pressurised rover's, or a cryo bunk in a hand-built rover's
 * sealed cabin. Getting into such a rover makes its bunk
 * the player's respawn point, until they set another (a bed or a cryo bunk). The point follows the
 * rover while they ride it.
 *
 * <p>On respawning, the player is sent to where the rover was last seen and, once it has loaded, put
 * in a free seat. If no rover with that bunk turns up within {@link Tuning#ROVER_BUNK_SEARCH_TICKS}
 * (it was wrecked, or folded into an item, or stored in a hangar), the bunk is forgotten and the
 * player goes back to the respawn point they would have had.
 *
 * <p>The bunk is kept in the player's persisted data, which survives death: the rover's bunk id,
 * dimension and last position.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class RoverBunk {
    private RoverBunk() {}

    private static final String KEY = "redplanet_rover_bunk";

    /** Players just respawned at a rover's last place, waiting for it to load. */
    private static final Map<UUID, Search> SEARCHES = new HashMap<>();

    private record Search(UUID bunkId, ResourceKey<Level> fallbackLevel, Vec3 fallback, int deadline) {}

    private static CompoundTag persisted(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) {
            data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static @Nullable CompoundTag bunk(Player player) {
        CompoundTag persisted = persisted(player);
        return persisted.contains(KEY) ? persisted.getCompound(KEY) : null;
    }

    private static void forget(Player player) {
        persisted(player).remove(KEY);
    }

    private static void save(ServerPlayer player, RoverEntity rover) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", rover.bunkId());
        tag.putString("dim", rover.level().dimension().location().toString());
        tag.putDouble("x", rover.getX());
        tag.putDouble("y", rover.getY());
        tag.putDouble("z", rover.getZ());
        persisted(player).put(KEY, tag);
    }

    /** Getting in: the rover's bunk becomes the player's respawn point, saying so if it is new. */
    static void claim(ServerPlayer player, RoverEntity rover) {
        if (rover.bunkId() == null) {
            return;
        }
        CompoundTag old = bunk(player);
        boolean same = old != null && old.hasUUID("id") && old.getUUID("id").equals(rover.bunkId());
        save(player, rover);
        if (!same) {
            player.displayClientMessage(Component.translatable("message.redplanet.rover_bunk.set"), true);
        }
    }

    /** Riding: the point moves with the rover. */
    static void follow(ServerPlayer player, RoverEntity rover) {
        if (rover.bunkId() == null) {
            return;
        }
        CompoundTag old = bunk(player);
        if (old != null && old.hasUUID("id") && old.getUUID("id").equals(rover.bunkId())) {
            save(player, rover);
        }
    }

    /** A bed, a cryo bunk or a command sets another point: the rover's bunk is forgotten. */
    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        Player player = event.getEntity();
        if (event.getNewSpawn() == null || !(player instanceof ServerPlayer server)) {
            return;
        }
        // Respawning copies the old point onto the new player before it joins the level: not a new point.
        if (!server.isAddedToLevel()) {
            return;
        }
        boolean changed = !event.getNewSpawn().equals(server.getRespawnPosition())
                || event.getSpawnLevel() != server.getRespawnDimension();
        if (changed) {
            forget(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CompoundTag tag = bunk(player);
        if (tag == null || !tag.hasUUID("id")) {
            return;
        }
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("dim")));
        ServerLevel level = player.server.getLevel(dim);
        if (level == null) {
            forget(player);
            return;
        }
        SEARCHES.put(player.getUUID(), new Search(tag.getUUID("id"), player.level().dimension(), player.position(),
                player.tickCount + Tuning.ROVER_BUNK_SEARCH_TICKS));
        player.teleportTo(level, tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"), player.getYRot(), player.getXRot());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (SEARCHES.isEmpty() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Search search = SEARCHES.get(player.getUUID());
        if (search == null) {
            return;
        }
        AABB around = player.getBoundingBox().inflate(12.0);
        for (RoverEntity rover : player.serverLevel().getEntitiesOfClass(RoverEntity.class, around,
                r -> r.isAlive() && search.bunkId().equals(r.bunkId()))) {
            SEARCHES.remove(player.getUUID());
            if (!player.startRiding(rover)) {
                player.teleportTo(rover.getX(), rover.getY(), rover.getZ());
            }
            player.displayClientMessage(Component.translatable("message.redplanet.rover_bunk.woke"), true);
            return;
        }
        if (player.tickCount >= search.deadline()) {
            SEARCHES.remove(player.getUUID());
            forget(player);
            ServerLevel back = player.server.getLevel(search.fallbackLevel());
            if (back != null) {
                player.teleportTo(back, search.fallback().x, search.fallback().y, search.fallback().z,
                        player.getYRot(), player.getXRot());
            }
            player.displayClientMessage(Component.translatable("message.redplanet.rover_bunk.gone"), false);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SEARCHES.remove(event.getEntity().getUUID());
    }
}

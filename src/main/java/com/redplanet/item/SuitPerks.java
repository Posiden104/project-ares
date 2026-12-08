package com.redplanet.item;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.oxygen.OxygenSystem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The server's half of the suit upgrades that act every tick or on a key: the magnetic pickup and the
 * jump jet.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class SuitPerks {
    private SuitPerks() {}

    /** The magnetic pickup: every other tick, loose items in range drift to the wearer. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player instanceof ServerPlayer) || player.tickCount % 2 != 0 || player.isShiftKeyDown()
                || player.isSpectator() || !SuitUpgrade.worn(player, SuitUpgrade.MAGNETIC_PICKUP)) {
            return;
        }
        double range = Tuning.SUIT_MAGNET_RANGE;
        Vec3 target = player.position().add(0, 0.5, 0);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(range), item -> item.isAlive() && !item.hasPickUpDelay())) {
            Vec3 way = target.subtract(item.position());
            double distance = way.length();
            if (distance > range || distance < 0.5) {
                continue;
            }
            item.setDeltaMovement(way.scale(Tuning.SUIT_MAGNET_PULL / distance));
            item.hasImpulse = true;
        }
    }

    /**
     * A jump jet fired: the client has already kicked the wearer upward (movement is the client's), so
     * this pays for it from the suit tank and forgives the fall it interrupted. A jet without the
     * upgrade or without the air is ignored; the client checks both before firing.
     */
    public static void jumpJet(ServerPlayer player) {
        if (!SuitUpgrade.worn(player, SuitUpgrade.JUMP_JET)
                || !OxygenSystem.spendTankAir(player, Tuning.SUIT_JUMP_JET_AIR)) {
            return;
        }
        player.fallDistance = 0.0F;
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 8, 0.2, 0.05, 0.2, 0.02);
        level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4F, 1.8F);
    }
}

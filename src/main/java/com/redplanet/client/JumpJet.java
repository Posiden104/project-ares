package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.item.SuitUpgrade;
import com.redplanet.network.PlayerActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The jump jet's trigger: pressing jump again in mid-air, once per jump, with jet boots on and air in
 * the suit tank. The player's movement is the client's, so the kick is given here and the server is
 * asked to pay for it ({@code SuitPerks.jumpJet}).
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class JumpJet {
    private JumpJet() {}

    private static boolean jumpWasDown;
    /** Fired since the wearer last stood on something. */
    private static boolean spent;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        boolean down = minecraft.options.keyJump.isDown();
        boolean pressed = down && !jumpWasDown;
        jumpWasDown = down;
        if (player.onGround() || player.isInWater() || player.onClimbable() || player.isPassenger()) {
            spent = false;
            return;
        }
        if (!pressed || spent || player.getAbilities().flying || minecraft.screen != null
                || !SuitUpgrade.worn(player, SuitUpgrade.JUMP_JET)
                || ClientOxygenState.tankAmount() < Tuning.SUIT_JUMP_JET_AIR) {
            return;
        }
        spent = true;
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, Math.max(motion.y, 0.0) + Tuning.SUIT_JUMP_JET_BOOST, motion.z);
        player.fallDistance = 0.0F;
        PacketDistributor.sendToServer(new PlayerActionPayload(PlayerActionPayload.JUMP_JET, 0));
    }
}

package com.redplanet.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.redplanet.RedPlanet;
import com.redplanet.network.PlayerActionPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The light key (L by default): switches a worn flashlight helmet's lamps, or a flashlight in hand.
 *
 * <p>L is also vanilla's advancements key. While both are on the same key, pressing it switches the
 * light and does not open the advancements screen; rebinding either key in Controls separates them.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class LightKey {
    private LightKey() {}

    public static final KeyMapping TOGGLE = new KeyMapping("key.redplanet.toggle_light", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_L, "key.categories.redplanet");

    /** The gravity key (G by default): switches worn gravity boots on and off. */
    public static final KeyMapping GRAVITY = new KeyMapping("key.redplanet.toggle_gravity", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.redplanet");

    /** The hangar key (H by default): presses a hangar remote in hand, or one built into the rover ridden. */
    public static final KeyMapping HANGAR = new KeyMapping("key.redplanet.hangar_remote", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.redplanet");

    /** The launch key (R by default): in a rocket's seat, starts its countdown, or stops a countdown running. */
    public static final KeyMapping LAUNCH = new KeyMapping("key.redplanet.launch", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.redplanet");

    /** The flight plan key (V by default): in a rocket's seat, where it could go and land. */
    public static final KeyMapping FLIGHT_PLAN = new KeyMapping("key.redplanet.flight_plan", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.redplanet");

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(FLIGHT_PLAN);
        event.register(LAUNCH);
        event.register(TOGGLE);
        event.register(GRAVITY);
        event.register(HANGAR);
    }

    /** Before vanilla reads its keys this tick, so a shared key can be taken from the advancements key. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        boolean launch = false;
        while (LAUNCH.consumeClick()) {
            launch = true;
        }
        if (launch && minecraft.player.getVehicle() instanceof com.redplanet.rocket.RocketEntity) {
            PacketDistributor.sendToServer(com.redplanet.network.RocketLaunchPayload.INSTANCE);
        }
        boolean plan = false;
        while (FLIGHT_PLAN.consumeClick()) {
            plan = true;
        }
        if (plan && minecraft.player.getVehicle() instanceof com.redplanet.rocket.RocketEntity) {
            PacketDistributor.sendToServer(com.redplanet.network.FlightPlanChoicePayload.ASK);
        }
        boolean hangar = false;
        while (HANGAR.consumeClick()) {
            hangar = true;
        }
        if (hangar) {
            PacketDistributor.sendToServer(new PlayerActionPayload(PlayerActionPayload.HANGAR_REMOTE, 0));
        }
        boolean gravity = false;
        while (GRAVITY.consumeClick()) {
            gravity = true;
        }
        if (gravity) {
            PacketDistributor.sendToServer(new PlayerActionPayload(PlayerActionPayload.TOGGLE_GRAVITY, 0));
        }
        boolean pressed = false;
        while (TOGGLE.consumeClick()) {
            pressed = true;
        }
        if (!pressed) {
            return;
        }
        PacketDistributor.sendToServer(new PlayerActionPayload(PlayerActionPayload.TOGGLE_LIGHT, 0));
        if (minecraft.options.keyAdvancements.same(TOGGLE)) {
            while (minecraft.options.keyAdvancements.consumeClick()) {
                // Swallowed: the press was for the light.
            }
        }
    }
}

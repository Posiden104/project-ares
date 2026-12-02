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

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE);
    }

    /** Before vanilla reads its keys this tick, so a shared key can be taken from the advancements key. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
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

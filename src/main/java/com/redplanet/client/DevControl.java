package com.redplanet.client;

import com.redplanet.RedPlanet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.neoforge.client.ClientHooks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * A dev-only remote control for the test client, so an agent can check screens without touching the
 * user's mouse, keyboard or desktop.
 *
 * <p>Off unless the JVM has {@code -Dredplanet.devcontrol=true} (the {@code clientAutoJoin} run config
 * sets it). Then, twice a second, it looks for {@code devcontrol.txt} in the game directory, deletes
 * it, and runs its lines one per tick:
 *
 * <ul>
 *   <li>{@code use} — use the block under the crosshair with the main hand.</li>
 *   <li>{@code useitem} — use the item in the main hand (open a book, say).</li>
 *   <li>{@code key <code>} — press a key in the open screen, by GLFW key code.</li>
 *   <li>{@code inventory} — open the player's own inventory screen.</li>
 *   <li>{@code advancements} — open the advancements screen.</li>
 *   <li>{@code respawn} — leave the death screen.</li>
 *   <li>{@code click <x> <y> [button]} — click a container screen at panel-relative coordinates.</li>
 *   <li>{@code scroll <x> <y> <amount>} — mouse wheel at panel-relative coordinates (window pixels on
 *       other screens).</li>
 *   <li>{@code mouse <x> <y>} — move the game's cursor to window pixels, for hover tooltips.</li>
 *   <li>{@code shot <name>} — save a screenshot through Minecraft's own path ({@code screenshots/}).</li>
 *   <li>{@code close} — close the open screen.</li>
 *   <li>{@code wait <ticks>} — pause the script.</li>
 *   <li>{@code sneak on|off} — hold or release the sneak key (for sneak-use).</li>
 *   <li>{@code hold forward|back|left|right on|off} — hold or release a movement key (to drive).</li>
 *   <li>{@code camera first|back|front} — switch the camera between first and third person.</li>
 *   <li>{@code flightplan} — press the flight plan key, in a rocket's seat.</li>
 *   <li>{@code light} — press the light key (flashlight, helmet lamps or a rover's headlights).</li>
 *   <li>{@code useentity} — use the entity under the crosshair with the main hand (get in a rover).</li>
 * </ul>
 *
 * <p>Each command is logged as {@code [devcontrol]}, so the client log is the transcript.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class DevControl {
    private DevControl() {}

    private static final boolean ENABLED = Boolean.getBoolean("redplanet.devcontrol");
    private static final Deque<String> PENDING = new ArrayDeque<>();
    private static int ticks;
    private static int waiting;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (++ticks % 10 == 0) {
            Path file = mc.gameDirectory.toPath().resolve("devcontrol.txt");
            if (Files.exists(file)) {
                try {
                    List<String> lines = Files.readAllLines(file);
                    Files.delete(file);
                    lines.stream().map(String::trim).filter(l -> !l.isEmpty()).forEach(PENDING::add);
                } catch (IOException e) {
                    RedPlanet.LOGGER.warn("[devcontrol] could not read {}", file, e);
                }
            }
        }
        if (waiting > 0) {
            waiting--;
            return;
        }
        String line = PENDING.poll();
        if (line != null) {
            try {
                run(mc, line.split("\\s+"));
            } catch (RuntimeException e) {
                RedPlanet.LOGGER.warn("[devcontrol] {} failed", line, e);
            }
        }
    }

    private static void run(Minecraft mc, String[] args) {
        switch (args[0]) {
            case "use" -> {
                HitResult hit = mc.hitResult;
                if (mc.player != null && mc.gameMode != null && hit instanceof BlockHitResult block
                        && hit.getType() == HitResult.Type.BLOCK) {
                    mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, block);
                    RedPlanet.LOGGER.info("[devcontrol] use {}", block.getBlockPos());
                } else {
                    RedPlanet.LOGGER.info("[devcontrol] use: no block under the crosshair");
                }
            }
            case "useitem" -> {
                if (mc.player != null && mc.gameMode != null) {
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                RedPlanet.LOGGER.info("[devcontrol] useitem");
            }
            case "key" -> {
                // A key press sent to the open screen, by GLFW key code (267 = page down).
                if (mc.screen != null) {
                    boolean handled = mc.screen.keyPressed(Integer.parseInt(args[1]), 0, 0);
                    RedPlanet.LOGGER.info("[devcontrol] key {} -> {}", args[1], handled);
                } else {
                    RedPlanet.LOGGER.info("[devcontrol] key: no screen open");
                }
            }
            case "respawn" -> {
                if (mc.player != null && mc.player.isDeadOrDying()) {
                    mc.player.respawn();
                    mc.setScreen(null);
                }
                RedPlanet.LOGGER.info("[devcontrol] respawn");
            }
            case "advancements" -> {
                // The advancements screen, as the L key opens it.
                if (mc.player != null) {
                    mc.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(
                            mc.player.connection.getAdvancements()));
                }
                RedPlanet.LOGGER.info("[devcontrol] advancements");
            }
            case "inventory" -> {
                if (mc.player != null) {
                    mc.setScreen(new InventoryScreen(mc.player));
                }
                RedPlanet.LOGGER.info("[devcontrol] inventory");
            }
            case "click", "scroll" -> {
                if (mc.screen instanceof AbstractContainerScreen<?> screen) {
                    double x = screen.getGuiLeft() + Double.parseDouble(args[1]);
                    double y = screen.getGuiTop() + Double.parseDouble(args[2]);
                    int button = args.length > 3 && args[0].equals("click") ? Integer.parseInt(args[3]) : 0;
                    // Through NeoForge's screen hooks, as a real mouse is, so screen event listeners
                    // (like the suit tank slot overlay) see the click too.
                    boolean handled = args[0].equals("click")
                            ? press(screen, x, y, button) | release(screen, x, y, button)
                            : screen.mouseScrolled(x, y, 0, Double.parseDouble(args[3]));
                    RedPlanet.LOGGER.info("[devcontrol] {} {} {} -> {}", args[0], args[1], args[2], handled);
                } else if (mc.screen != null) {
                    // Any other screen: x and y are window pixels, as on a screenshot. Held in a local,
                    // since a click can close the screen before the release.
                    net.minecraft.client.gui.screens.Screen screen = mc.screen;
                    double scale = mc.getWindow().getGuiScale();
                    double x = Double.parseDouble(args[1]) / scale;
                    double y = Double.parseDouble(args[2]) / scale;
                    boolean handled = args[0].equals("click")
                            ? screen.mouseClicked(x, y, 0) | screen.mouseReleased(x, y, 0)
                            : screen.mouseScrolled(x, y, 0, Double.parseDouble(args[3]));
                    RedPlanet.LOGGER.info("[devcontrol] {} {} {} (gui {} {}) -> {}", args[0], args[1], args[2], x, y,
                            handled);
                } else {
                    RedPlanet.LOGGER.info("[devcontrol] {}: no container screen open ({})", args[0], mc.screen);
                }
            }
            case "mouse" -> {
                // Moves the game's own idea of the cursor to window pixels x, y, as a real mouse move
                // would (for hover tooltips), without touching the system cursor.
                try {
                    java.lang.reflect.Method onMove = net.minecraft.client.MouseHandler.class.getDeclaredMethod(
                            "onMove", long.class, double.class, double.class);
                    onMove.setAccessible(true);
                    onMove.invoke(mc.mouseHandler, mc.getWindow().getWindow(), Double.parseDouble(args[1]),
                            Double.parseDouble(args[2]));
                    RedPlanet.LOGGER.info("[devcontrol] mouse {} {}", args[1], args[2]);
                } catch (ReflectiveOperationException e) {
                    RedPlanet.LOGGER.warn("[devcontrol] mouse failed", e);
                }
            }
            case "type" -> {
                // Types text into the focused box of the open screen.
                if (mc.screen != null) {
                    for (char c : String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).toCharArray()) {
                        mc.screen.charTyped(c, 0);
                    }
                    RedPlanet.LOGGER.info("[devcontrol] typed");
                }
            }
            case "shot" -> {
                String name = args.length > 1 ? args[1] + ".png" : null;
                Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                        message -> RedPlanet.LOGGER.info("[devcontrol] shot: {}", message.getString()));
            }
            case "close" -> {
                if (mc.player != null && mc.screen != null) {
                    mc.player.closeContainer();
                }
                RedPlanet.LOGGER.info("[devcontrol] close");
            }
            case "wait" -> waiting = Integer.parseInt(args[1]);
            case "pos" -> {
                if (mc.player != null) {
                    RedPlanet.LOGGER.info("[devcontrol] pos {} {} {} ground={}", mc.player.getX(), mc.player.getY(),
                            mc.player.getZ(), mc.player.onGround());
                }
            }
            case "sneak" -> {
                // Holds the sneak key down (or lets it go), as the player's own input sees it.
                boolean down = args.length > 1 && args[1].equals("on");
                mc.options.keyShift.setDown(down);
                RedPlanet.LOGGER.info("[devcontrol] sneak {}", down);
            }
            case "hold" -> {
                net.minecraft.client.KeyMapping key = switch (args[1]) {
                    case "forward" -> mc.options.keyUp;
                    case "back" -> mc.options.keyDown;
                    case "left" -> mc.options.keyLeft;
                    case "right" -> mc.options.keyRight;
                    case "jump" -> mc.options.keyJump;
                    default -> null;
                };
                boolean down = args.length > 2 && args[2].equals("on");
                if (key != null) {
                    key.setDown(down);
                }
                RedPlanet.LOGGER.info("[devcontrol] hold {} {}", args[1], down);
            }
            case "camera" -> {
                mc.options.setCameraType(switch (args.length > 1 ? args[1] : "first") {
                    case "back" -> net.minecraft.client.CameraType.THIRD_PERSON_BACK;
                    case "front" -> net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
                    default -> net.minecraft.client.CameraType.FIRST_PERSON;
                });
                RedPlanet.LOGGER.info("[devcontrol] camera {}", mc.options.getCameraType());
            }
            case "remote" -> {
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.redplanet.network.PlayerActionPayload(
                        com.redplanet.network.PlayerActionPayload.HANGAR_REMOTE, 0));
                RedPlanet.LOGGER.info("[devcontrol] remote");
            }
            case "launch" -> {
                // The launch key's request, sent whether or not the player is in a rocket, to test refusals.
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        com.redplanet.network.RocketLaunchPayload.INSTANCE);
                RedPlanet.LOGGER.info("[devcontrol] launch");
            }
            case "flightplan" -> {
                // The flight plan key's request.
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        com.redplanet.network.FlightPlanChoicePayload.ASK);
                RedPlanet.LOGGER.info("[devcontrol] flightplan");
            }
            case "light" -> {
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.redplanet.network.PlayerActionPayload(
                        com.redplanet.network.PlayerActionPayload.TOGGLE_LIGHT, 0));
                RedPlanet.LOGGER.info("[devcontrol] light");
            }
            case "useentity" -> {
                if (mc.player != null && mc.gameMode != null
                        && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) {
                    var result = mc.gameMode.interact(mc.player, hit.getEntity(), InteractionHand.MAIN_HAND);
                    RedPlanet.LOGGER.info("[devcontrol] useentity {} -> {}", hit.getEntity(), result);
                } else {
                    RedPlanet.LOGGER.info("[devcontrol] useentity: no entity under the crosshair");
                }
            }
            default -> RedPlanet.LOGGER.info("[devcontrol] unknown command {}", args[0]);
        }
    }

    private static boolean press(Screen screen, double x, double y, int button) {
        if (ClientHooks.onScreenMouseClickedPre(screen, x, y, button)) {
            return true;
        }
        return ClientHooks.onScreenMouseClickedPost(screen, x, y, button, screen.mouseClicked(x, y, button));
    }

    private static boolean release(Screen screen, double x, double y, int button) {
        if (ClientHooks.onScreenMouseReleasedPre(screen, x, y, button)) {
            return true;
        }
        return ClientHooks.onScreenMouseReleasedPost(screen, x, y, button, screen.mouseReleased(x, y, button));
    }
}

package com.redplanet.item;

import com.redplanet.Tuning;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What flashlights and the flashlight helmet share: a charge that runs down while the light is on, a
 * capacitor cell to put it back, a switch, and the beam itself.
 *
 * <p>A cell is spent whole. Putting a fresh one in starts the timer again from full, however much the
 * old one had left, and the old one is gone.
 *
 * <p>The beam is drawn by {@link com.redplanet.block.HeldLight}, which asks {@link #beam} where its
 * lights go each time it updates.
 */
public final class Flashlights {
    private Flashlights() {}

    /** Charge is counted down this often, by this many ticks, so the item is not resent every tick. */
    static final int DRAIN_INTERVAL = 20;

    public static boolean isLight(ItemStack stack) {
        return stack.getItem() instanceof FlashlightItem || isHelmetLight(stack);
    }

    /** A flashlight helmet, or a suit helmet with lamps fitted ({@link SuitUpgrade#HELMET_LIGHTS}). */
    public static boolean isHelmetLight(ItemStack stack) {
        return SuitUpgrade.has(stack, SuitUpgrade.HELMET_LIGHTS);
    }

    public static int charge(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.LIGHT_CHARGE.get(), 0);
    }

    public static boolean isOn(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.LIGHT_ON.get(), false);
    }

    /** On and charged: actually shining. */
    public static boolean shining(ItemStack stack) {
        return isLight(stack) && isOn(stack) && charge(stack) > 0;
    }

    /** A fresh light, as it comes out of the fabricator: a full cell, switched off. */
    public static ItemStack charged(ItemStack stack) {
        stack.set(RedPlanetDataComponents.LIGHT_CHARGE.get(), Tuning.FLASHLIGHT_CHARGE);
        return stack;
    }

    /** Runs a shining light's charge down. Called from the item's inventory tick, wherever it is. */
    public static void drain(ItemStack stack, Player player) {
        if (player.level().isClientSide || !shining(stack) || player.tickCount % DRAIN_INTERVAL != 0) {
            return;
        }
        int left = Math.max(0, charge(stack) - DRAIN_INTERVAL);
        stack.set(RedPlanetDataComponents.LIGHT_CHARGE.get(), left);
        if (left == 0) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.4F, 0.6F);
            player.displayClientMessage(Component.translatable("message.redplanet.light.dead")
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    /**
     * Puts a fresh capacitor cell in from the player's inventory, spending it. Returns whether there was
     * one. Creative players need none.
     */
    static boolean recharge(ItemStack light, Player player) {
        if (!player.getAbilities().instabuild) {
            int slot = findCell(player);
            if (slot < 0) {
                player.displayClientMessage(Component.translatable("message.redplanet.light.no_cell")
                        .withStyle(ChatFormatting.RED), true);
                return false;
            }
            player.getInventory().getItem(slot).shrink(1);
        }
        light.set(RedPlanetDataComponents.LIGHT_CHARGE.get(), Tuning.FLASHLIGHT_CHARGE);
        light.set(RedPlanetDataComponents.LIGHT_ON.get(), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
        player.displayClientMessage(Component.translatable("message.redplanet.light.recharged"), true);
        return true;
    }

    private static int findCell(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof BatteryCellItem) {
                return i;
            }
        }
        return -1;
    }

    /** Switches a light on or off. A dead one switched on tries a fresh cell first. */
    static void toggle(ItemStack light, Player player) {
        if (charge(light) <= 0) {
            recharge(light, player);
            return;
        }
        boolean on = !isOn(light);
        light.set(RedPlanetDataComponents.LIGHT_ON.get(), on);
        player.level().playSound(null, player.blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS,
                0.5F, on ? 1.6F : 1.2F);
    }

    /**
     * The L key: switches a driven rover's headlights; otherwise the helmet's lamps if a flashlight
     * helmet is worn, otherwise a flashlight in either hand.
     */
    public static void toggleKey(ServerPlayer player) {
        com.redplanet.rover.RoverEntity rover = com.redplanet.rover.RoverEntity.ridden(player);
        if (rover != null && rover.getControllingPassenger() == player) {
            rover.toggleLights(player);
            return;
        }
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (isHelmetLight(helmet)) {
            toggle(helmet, player);
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof FlashlightItem) {
                toggle(held, player);
                return;
            }
        }
    }

    /**
     * Where this player's beam lights go and how bright: for a shining flashlight in either hand, and
     * for a shining flashlight helmet worn. Points stop short of the first solid block the beam meets.
     */
    public static void beam(ServerPlayer player, BiConsumer<BlockPos, Integer> light) {
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (isHelmetLight(helmet) && shining(helmet)) {
            cast(player, Tuning.HELMET_BEAM, light);
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof FlashlightItem && shining(held)) {
                cast(player, Tuning.FLASHLIGHT_BEAM, light);
                break;
            }
        }
    }

    private static void cast(ServerPlayer player, int[][] points, BiConsumer<BlockPos, Integer> light) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double reach = points[points.length - 1][0] + 0.5;
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(reach)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double stop = hit.getType() == HitResult.Type.MISS ? reach : hit.getLocation().distanceTo(eye) - 0.6;
        for (int[] point : points) {
            double distance = Math.min(point[0], stop);
            if (distance < 0.5) {
                distance = 0.5;
            }
            light.accept(BlockPos.containing(eye.add(look.scale(distance))), point[1]);
            if (point[0] >= stop) {
                // The rest of the beam is the wall it lit; one bright spot on it is enough.
                break;
            }
        }
    }

    /** The charge bar: full width with a whole cell. */
    static int barWidth(ItemStack stack) {
        return Math.round(13.0F * charge(stack) / Tuning.FLASHLIGHT_CHARGE);
    }

    static int barColour(ItemStack stack) {
        float share = (float) charge(stack) / Tuning.FLASHLIGHT_CHARGE;
        return net.minecraft.util.Mth.hsvToRgb(share / 3.0F, 1.0F, 1.0F);
    }

    /** "Light: 7 min left (on)", for the tooltips. */
    public static Component status(ItemStack stack) {
        int seconds = charge(stack) / 20;
        Component left = seconds <= 0
                ? Component.translatable("tooltip.redplanet.light.dead").withStyle(ChatFormatting.RED)
                : Component.translatable("tooltip.redplanet.light.left", seconds / 60, seconds % 60)
                        .withStyle(ChatFormatting.GRAY);
        return left;
    }
}

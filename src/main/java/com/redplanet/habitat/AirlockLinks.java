package com.redplanet.habitat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Linking airlock controllers with the wrench in config mode: use it on a controller to pick that
 * controller, then:
 * <ul>
 *   <li>on doors, to link them (or unlink them, if they already are). When the controller finishes a
 *       cycle, each linked door whose two sides are at the same pressure opens;</li>
 *   <li>on storage tanks, to link them: the controller then fills and empties the airlock from those
 *       tanks only, while air has a way between them (touching, or a duct run to a supply vent facing
 *       in);</li>
 *   <li>on the top of any other block, to make the space above it the airlock's inside, or clear it if
 *       it already was.</li>
 * </ul>
 *
 * <p>The pick is kept per player on the server and forgotten on restart; the links are kept on the
 * controller ({@link AirlockControllerBlockEntity#doors()}).
 */
public final class AirlockLinks {
    /** How far from its controller a door may be. */
    public static final int RANGE = 16;

    private record Pick(ResourceKey<Level> dimension, BlockPos pos) {}

    private static final Map<UUID, Pick> PICKED = new HashMap<>();

    private AirlockLinks() {}

    /** The door's lower half, where a link is kept. */
    public static BlockPos doorBase(BlockPos pos, BlockState state) {
        return state.hasProperty(DoorBlock.HALF) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER
                ? pos.below() : pos;
    }

    /**
     * A config-mode wrench used on a block, on the server. Returns whether it was a controller or a door,
     * so the wrench does nothing else.
     */
    public static boolean wrench(Level level, BlockPos pos, BlockState state, Player player,
            net.minecraft.core.Direction face, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof AirlockControllerBlockEntity controller) {
            Pick current = PICKED.get(player.getUUID());
            if (current != null && current.pos.equals(pos) && current.dimension == level.dimension()) {
                PICKED.remove(player.getUUID());
                tell(player, Component.translatable("message.redplanet.airlock_link.dropped"), ChatFormatting.GRAY);
            } else {
                PICKED.put(player.getUUID(), new Pick(level.dimension(), pos.immutable()));
                tell(player, Component.translatable("message.redplanet.airlock_link.picked",
                        controller.doors().size()), ChatFormatting.AQUA);
            }
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.5F);
            return true;
        }
        Pick pick = PICKED.get(player.getUUID());
        AirlockControllerBlockEntity controller = pick != null && pick.dimension == level.dimension()
                && level.getBlockEntity(pick.pos) instanceof AirlockControllerBlockEntity picked ? picked : null;
        StorageTankBlockEntity tank = StorageTankBlock.tankAt(level, pos) instanceof StorageTankBlockEntity found ? found : null;
        if (!(state.getBlock() instanceof DoorBlock)) {
            if (controller == null) {
                return false; // nothing picked: a plain block top or a tank means nothing to the wrench
            }
            if (tank != null) {
                return linkTank(level, player, controller, tank.getBlockPos());
            }
            if (face == net.minecraft.core.Direction.UP) {
                return setInside(level, player, controller, pos.above());
            }
            return false;
        }
        if (controller == null) {
            tell(player, Component.translatable("message.redplanet.airlock_link.pick_first"), ChatFormatting.GOLD);
            return true;
        }
        BlockPos door = doorBase(pos, state);
        if (!door.closerThan(pick.pos, RANGE)) {
            tell(player, Component.translatable("message.redplanet.airlock_link.too_far", RANGE), ChatFormatting.RED);
            return true;
        }
        boolean linked = controller.toggleDoor(door);
        tell(player, Component.translatable(linked
                ? "message.redplanet.airlock_link.linked" : "message.redplanet.airlock_link.unlinked"),
                linked ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, linked ? 1.8F : 1.0F);
        return true;
    }

    private static boolean linkTank(Level level, Player player, AirlockControllerBlockEntity controller, BlockPos tank) {
        if (!tank.closerThan(controller.getBlockPos(), RANGE)) {
            tell(player, Component.translatable("message.redplanet.airlock_link.too_far", RANGE), ChatFormatting.RED);
            return true;
        }
        boolean linked = controller.toggleTank(tank);
        if (!linked) {
            tell(player, Component.translatable("message.redplanet.airlock_link.tank_unlinked"), ChatFormatting.GRAY);
        } else if (level instanceof net.minecraft.server.level.ServerLevel server && !controller.reaches(server, tank)) {
            tell(player, Component.translatable("message.redplanet.airlock_link.tank_no_path"), ChatFormatting.GOLD);
        } else {
            tell(player, Component.translatable("message.redplanet.airlock_link.tank_linked"), ChatFormatting.GREEN);
        }
        level.playSound(null, tank, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, linked ? 1.8F : 1.0F);
        return true;
    }

    private static boolean setInside(Level level, Player player, AirlockControllerBlockEntity controller, BlockPos cell) {
        if (!cell.closerThan(controller.getBlockPos(), RANGE)) {
            tell(player, Component.translatable("message.redplanet.airlock_link.too_far", RANGE), ChatFormatting.RED);
            return true;
        }
        boolean set = controller.toggleInside(cell);
        tell(player, Component.translatable(set
                ? "message.redplanet.airlock_link.inside_set" : "message.redplanet.airlock_link.inside_cleared"),
                set ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        level.playSound(null, cell, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, set ? 1.8F : 1.0F);
        return true;
    }

    private static void tell(Player player, Component message, ChatFormatting colour) {
        player.displayClientMessage(message.copy().withStyle(colour), true);
    }
}

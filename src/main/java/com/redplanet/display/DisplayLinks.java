package com.redplanet.display;

import com.redplanet.Tuning;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Linking blocks to a display with the wrench in config mode: use it on a display panel to pick that
 * panel's screen, then on any block within {@link Tuning#DISPLAY_LINK_RANGE} blocks to link it (or
 * unlink it, if it already was). Use it on the picked screen again to put it down.
 *
 * <p>The pick is kept per player on the server and forgotten on restart; the links are kept on the
 * screen's master panel.
 */
public final class DisplayLinks {
    private record Pick(ResourceKey<Level> dimension, BlockPos pos) {}

    private static final Map<UUID, Pick> PICKED = new HashMap<>();

    private DisplayLinks() {}

    /** The screen this player has picked, if it is still there. */
    public static @Nullable BlockPos picked(Player player) {
        Pick pick = PICKED.get(player.getUUID());
        return pick == null ? null : pick.pos;
    }

    /**
     * A config-mode wrench used on a block, on the server. Returns whether it did anything, so the wrench
     * does nothing else.
     */
    public static boolean wrench(Level level, BlockPos pos, BlockState state, Player player) {
        if (level.getBlockEntity(pos) instanceof DisplayPanelBlockEntity panel) {
            BlockPos master = panel.master();
            Pick current = PICKED.get(player.getUUID());
            if (current != null && current.pos.equals(master) && current.dimension == level.dimension()) {
                PICKED.remove(player.getUUID());
                tell(player, Component.translatable("message.redplanet.display_link.dropped"), ChatFormatting.GRAY);
            } else {
                PICKED.put(player.getUUID(), new Pick(level.dimension(), master.immutable()));
                tell(player, Component.translatable("message.redplanet.display_link.picked",
                        panel.screen().links().size()), ChatFormatting.AQUA);
            }
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.5F);
            return true;
        }
        Pick pick = PICKED.get(player.getUUID());
        if (pick == null || pick.dimension != level.dimension()
                || !(level.getBlockEntity(pick.pos) instanceof DisplayPanelBlockEntity screen)) {
            return false;
        }
        if (!pos.closerThan(pick.pos, Tuning.DISPLAY_LINK_RANGE)) {
            tell(player, Component.translatable("message.redplanet.display_link.too_far", Tuning.DISPLAY_LINK_RANGE),
                    ChatFormatting.RED);
            return true;
        }
        Boolean linked = screen.toggleLink(pos);
        if (linked == null) {
            tell(player, Component.translatable("message.redplanet.display_link.full", Tuning.DISPLAY_MAX_LINKS),
                    ChatFormatting.RED);
            return true;
        }
        tell(player, Component.translatable(linked ? "message.redplanet.display_link.linked"
                : "message.redplanet.display_link.unlinked", state.getBlock().getName()),
                linked ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, linked ? 1.8F : 1.0F);
        return true;
    }

    private static void tell(Player player, Component message, ChatFormatting colour) {
        player.displayClientMessage(message.copy().withStyle(colour), true);
    }
}

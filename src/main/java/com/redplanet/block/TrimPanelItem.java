package com.redplanet.block;

import com.redplanet.item.RedPlanetDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The trimmed habitat panel's item. It carries a placement mode ({@link RedPlanetDataComponents#TRIM_MODE}):
 * <b>auto</b>, the default, or one fixed band ({@link TrimPanelBlock#CYCLE}). Sneak-use it in the air to
 * step through them. In auto a panel copies the band of a trimmed panel it is placed against or beside,
 * and otherwise goes along the bottom or the top like a slab.
 */
public class TrimPanelItem extends BlockItem {
    public TrimPanelItem(TrimPanelBlock block, Properties properties) {
        super(block, properties);
    }

    /** The band this stack places, or null for auto. */
    public static @Nullable Direction mode(ItemStack stack) {
        int i = stack.getOrDefault(RedPlanetDataComponents.TRIM_MODE.get(), -1);
        return i < 0 || i >= TrimPanelBlock.CYCLE.length ? null : TrimPanelBlock.CYCLE[i];
    }

    private static Component label(@Nullable Direction mode) {
        return Component.translatable(mode == null ? "trim.redplanet.band.auto"
                : "trim.redplanet.band." + mode.getSerializedName());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive()) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide) {
            int i = stack.getOrDefault(RedPlanetDataComponents.TRIM_MODE.get(), -1) + 1;
            if (i >= TrimPanelBlock.CYCLE.length) {
                stack.remove(RedPlanetDataComponents.TRIM_MODE.get());
            } else {
                stack.set(RedPlanetDataComponents.TRIM_MODE.get(), i);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS,
                    0.3F, 1.6F);
            player.displayClientMessage(Component.translatable("message.redplanet.trim.place", label(mode(stack))), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.redplanet.trim.place", label(mode(stack))).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.trim.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}

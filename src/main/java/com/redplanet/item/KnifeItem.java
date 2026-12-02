package com.redplanet.item;

import com.redplanet.Tuning;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * A knife: cuts leaves off a tree whole, the way shears do, and picks apples from leaves still on the
 * tree. Iron, or titanium for twice the life.
 *
 * <p>Leaves drop themselves to anything that can do the shears' cutting ({@link ItemAbilities#SHEARS_DIG}),
 * so the knife only has to say it can. Picking is a use on oak or dark oak leaves: each try costs a
 * point of wear and finds an apple {@link Tuning#KNIFE_APPLE_CHANCE} of the time, and the leaves stay.
 */
public class KnifeItem extends Item {
    public KnifeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ability == ItemAbilities.SHEARS_DIG;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (state.is(BlockTags.LEAVES) || state.is(Blocks.COBWEB)) {
            return 15.0F;
        }
        return state.is(BlockTags.WOOL) || state.is(Blocks.VINE) ? 5.0F : 1.0F;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide && (state.getDestroySpeed(level, pos) != 0.0F || state.is(BlockTags.LEAVES))) {
            stack.hurtAndBreak(1, miner, EquipmentSlot.MAINHAND);
        }
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        Player player = context.getPlayer();
        if (!state.is(Blocks.OAK_LEAVES) && !state.is(Blocks.DARK_OAK_LEAVES) || player == null
                || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            player.getCooldowns().addCooldown(this, Tuning.KNIFE_PICK_COOLDOWN);
            server.playSound(null, context.getClickedPos(), SoundEvents.GROWING_PLANT_CROP, SoundSource.PLAYERS,
                    0.8F, 1.2F);
            if (server.random.nextFloat() < Tuning.KNIFE_APPLE_CHANCE) {
                Block.popResourceFromFace(server, context.getClickedPos(), context.getClickedFace(),
                        new ItemStack(Items.APPLE));
            }
            context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.redplanet.knife").withStyle(ChatFormatting.GRAY));
    }
}

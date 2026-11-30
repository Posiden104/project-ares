package com.redplanet.machine.battery;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * A battery bank. Takes power in on every face but the front, gives it out of the front.
 *
 * <p>Wears when overcharged by solar panels (see {@link BatteryBlockEntity}); any wrench — ours, or
 * any item in {@code c:tools/wrench} — repairs it from the front, or moves the output to whichever side
 * it is used on. Use it empty-handed to read its charge and health.
 */
public class BatteryBlock extends BaseEntityBlock {
    public static final MapCodec<BatteryBlock> CODEC = simpleCodec(BatteryBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** 0 good, 1 worn, 2 failing, 3 dead. Drives the front lights and the tooltip line. */
    public static final IntegerProperty CONDITION = IntegerProperty.create("condition", 0, 3);
    /** Being overcharged right now: the front flashes red. */
    public static final BooleanProperty OVERCHARGING = BooleanProperty.create("overcharging");

    public BatteryBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(CONDITION, 0).setValue(OVERCHARGING, false));
    }

    public static int conditionFor(int health) {
        if (health <= 0) {
            return 3;
        }
        if (health <= Tuning.BATTERY_MAX_HEALTH * 40 / 100) {
            return 2;
        }
        if (health <= Tuning.BATTERY_MAX_HEALTH * 75 / 100) {
            return 1;
        }
        return 0;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CONDITION, OVERCHARGING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BatteryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.BATTERY.get(), BatteryBlockEntity::serverTick);
    }

    /**
     * A wrench on one of its sides moves the output there; on its front (the output), or on its top
     * or bottom, it repairs it.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        Direction face = hit.getDirection();
        if (face.getAxis().isHorizontal() && face != state.getValue(FACING)) {
            level.setBlock(pos, state.setValue(FACING, face), Block.UPDATE_ALL);
            level.invalidateCapabilities(pos); // which face gives power out has changed
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.4F);
            player.displayClientMessage(Component.translatable("message.redplanet.battery.output_moved"), true);
            return ItemInteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof BatteryBlockEntity battery) {
            if (battery.repair(Tuning.WRENCH_REPAIR)) {
                if (stack.isDamageableItem()) {
                    stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                }
                level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6F, 1.3F);
                player.displayClientMessage(status(battery), true);
            } else {
                player.displayClientMessage(Component.translatable("message.redplanet.battery.no_repair"), true);
            }
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Empty-handed use reads out charge and health. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BatteryBlockEntity battery) {
            player.displayClientMessage(status(battery), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Component status(BatteryBlockEntity battery) {
        int percent = battery.health() * 100 / Tuning.BATTERY_MAX_HEALTH;
        return Component.translatable("message.redplanet.battery.status",
                        battery.stored(), battery.capacity(), percent)
                .withStyle(percent > 40 ? ChatFormatting.WHITE : ChatFormatting.RED);
    }
}

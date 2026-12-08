package com.redplanet.rover;

import com.redplanet.Tuning;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.weather.RedPlanetEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * A rover, folded up: use it on the ground to set it down, facing the way you face. It carries the
 * rover's charge, air, health and cargo, so picking it up with the wrench and putting it down again
 * changes nothing.
 */
public class RoverItem extends Item {
    private final java.util.function.Supplier<? extends net.minecraft.world.entity.EntityType<? extends RoverEntity>> type;
    private final int battery;
    private final int airCapacity;
    private final float maxHealth;

    /** A rover of {@code type}, whose battery, air tank and hull are as given, for the tooltip and charging. */
    public RoverItem(Properties properties,
            java.util.function.Supplier<? extends net.minecraft.world.entity.EntityType<? extends RoverEntity>> type,
            int battery, int airCapacity, float maxHealth) {
        super(properties.stacksTo(1));
        this.type = type;
        this.battery = battery;
        this.airCapacity = airCapacity;
        this.maxHealth = maxHealth;
    }

    /** The open rover. */
    public static RoverItem open(Properties properties) {
        return new RoverItem(properties, () -> RedPlanetEntities.ROVER.get(), Tuning.ROVER_BATTERY,
                Tuning.ROVER_AIR_CAPACITY, Tuning.ROVER_MAX_HEALTH);
    }

    /** The pressurised rover. */
    public static RoverItem pressurised(Properties properties) {
        return new RoverItem(properties, () -> RedPlanetEntities.PRESSURISED_ROVER.get(), Tuning.PRESSURISED_ROVER_BATTERY,
                Tuning.PRESSURISED_ROVER_AIR_CAPACITY, Tuning.PRESSURISED_ROVER_MAX_HEALTH);
    }

    public net.minecraft.world.entity.EntityType<? extends RoverEntity> entityType() {
        return type.get();
    }

    /** The battery of a rover of this kind, in FE. */
    public int battery() {
        return battery;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        RoverEntity rover = type.get().create(server);
        if (rover == null) {
            return InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        float yaw = player == null ? 0.0F : player.getYRot();
        rover.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        rover.setYBodyRot(yaw);
        rover.setYHeadRot(yaw);
        if (!level.noCollision(rover, rover.getBoundingBox())) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.redplanet.rover.no_room"), true);
            }
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        rover.fromItem(stack);
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            rover.setCustomName(stack.getHoverName());
        }
        server.addFreshEntity(rover);
        level.playSound(null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.NEUTRAL, 1.0F, 0.8F);
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int energy = stack.getOrDefault(RedPlanetDataComponents.STORED_ENERGY.get(), battery);
        int air = stack.getOrDefault(RedPlanetDataComponents.ROVER_AIR.get(), 0);
        float health = stack.getOrDefault(RedPlanetDataComponents.ROVER_HEALTH.get(), maxHealth);
        lines.add(Component.translatable("tooltip.redplanet.rover.charge", percent(energy, battery))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.redplanet.rover.air", percent(air, airCapacity))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.redplanet.rover.hull", percent(health, maxHealth))
                .withStyle(ChatFormatting.GRAY));
        if (stack.has(net.minecraft.core.component.DataComponents.CONTAINER)) {
            lines.add(Component.translatable("tooltip.redplanet.rover.cargo").withStyle(ChatFormatting.GRAY));
        }
        upgradeLines(stack, lines);
    }

    /** A line for each upgrade on a rover or wreck item, and the fuel cell's tank. */
    public static void upgradeLines(ItemStack stack, List<Component> lines) {
        int upgrades = stack.getOrDefault(RedPlanetDataComponents.ROVER_UPGRADES.get(), 0);
        for (RoverUpgrade upgrade : RoverUpgrade.values()) {
            if (upgrade.in(upgrades)) {
                lines.add(Component.translatable("tooltip.redplanet.rover.upgrade."
                        + upgrade.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        com.redplanet.gas.GasStack fuel = stack.get(RedPlanetDataComponents.ROVER_FUEL.get());
        if (RoverUpgrade.FUEL_CELL.in(upgrades) && fuel != null && !fuel.isEmpty()) {
            com.redplanet.gas.Gas gas = fuel.get(com.redplanet.gas.Gas.CH4) > 0 ? com.redplanet.gas.Gas.CH4 : com.redplanet.gas.Gas.H2;
            lines.add(Component.translatable("tooltip.redplanet.rover.fuel", gas.kindLabel(),
                    percent(fuel.get(gas), Tuning.ROVER_FUEL_CAPACITY)).withStyle(ChatFormatting.GRAY));
        }
    }

    private static int percent(double value, double whole) {
        return (int) Math.round(100.0 * value / whole);
    }
}

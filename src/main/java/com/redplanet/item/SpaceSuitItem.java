package com.redplanet.item;

import com.redplanet.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * A space suit piece.
 *
 * <p><b>It never breaks.</b> Like a Tinkers' tool it wears down to "broken" and stays there: one
 * point short of its maximum damage, it takes no more, protects nothing, and leaks — a complete suit
 * with any broken piece uses {@link Tuning#BROKEN_SUIT_DRAIN_MULTIPLIER}x the air from its tank. A
 * suit repair kit brings it back.
 *
 * <p>The chest piece has a slot for one O2 tank, worked like a bundle: right-click the chest piece
 * with a tank on the cursor to fit it, with an empty cursor to take it out. The tank's fill lives on
 * the chest piece ({@link RedPlanetDataComponents#INSTALLED_TANK}) while it is fitted.
 */
public class SpaceSuitItem extends ArmorItem {
    public SpaceSuitItem(Type type, Item.Properties properties) {
        super(RedPlanetArmorMaterials.SPACE_SUIT, type,
                properties.durability(type.getDurability(Tuning.SPACE_SUIT_DURABILITY)));
    }

    /** Whether this stack is a suit piece worn down to broken. */
    public static boolean isBroken(ItemStack stack) {
        return stack.getItem() instanceof SpaceSuitItem && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    /** Sets a stack to broken, e.g. the helmet a new arrival wakes up in. */
    public static ItemStack broken(ItemStack stack) {
        stack.setDamageValue(stack.getMaxDamage() - 1);
        return stack;
    }

    /** Damage stops at broken instead of destroying the piece. */
    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) {
        int headroom = stack.getMaxDamage() - 1 - stack.getDamageValue();
        return Math.max(0, Math.min(amount, headroom));
    }

    /**
     * A broken piece protects nothing, and its upgrades do nothing. Otherwise the piece's own armor, plus
     * what its upgrades add: servo joints, shock absorbers and armor plating are attributes.
     */
    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        if (isBroken(stack)) {
            return ItemAttributeModifiers.EMPTY;
        }
        ItemAttributeModifiers modifiers = super.getDefaultAttributeModifiers(stack);
        java.util.List<SuitUpgrade> upgrades = SuitUpgrade.on(stack);
        if (upgrades.isEmpty()) {
            return modifiers;
        }
        net.minecraft.world.entity.EquipmentSlotGroup group =
                net.minecraft.world.entity.EquipmentSlotGroup.bySlot(getEquipmentSlot());
        String piece = getType().getName();
        for (SuitUpgrade upgrade : upgrades) {
            switch (upgrade) {
                case SERVO_JOINTS -> {
                    modifiers = modifiers.withModifierAdded(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                            com.redplanet.RedPlanet.id("suit_servo_speed"), Tuning.SUIT_SERVO_SPEED,
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE), group);
                    modifiers = modifiers.withModifierAdded(Attributes.STEP_HEIGHT, new AttributeModifier(
                            com.redplanet.RedPlanet.id("suit_servo_step"), Tuning.SUIT_SERVO_STEP,
                            AttributeModifier.Operation.ADD_VALUE), group);
                }
                case SHOCK_ABSORBERS -> modifiers = modifiers.withModifierAdded(Attributes.FALL_DAMAGE_MULTIPLIER,
                        new AttributeModifier(com.redplanet.RedPlanet.id("suit_shock_absorbers"),
                                -Tuning.SUIT_SHOCK_ABSORPTION, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), group);
                case ARMOR_PLATING -> modifiers = plating(modifiers, group, piece,
                        Tuning.SUIT_PLATING_ARMOR, Tuning.SUIT_PLATING_TOUGHNESS, 0.0);
                case ABLATIVE_PLATING -> modifiers = plating(modifiers, group, piece,
                        Tuning.SUIT_ABLATIVE_ARMOR, Tuning.SUIT_ABLATIVE_TOUGHNESS, Tuning.SUIT_ABLATIVE_KNOCKBACK);
                case LATTICE_PLATING -> modifiers = plating(modifiers, group, piece,
                        Tuning.SUIT_LATTICE_ARMOR, Tuning.SUIT_LATTICE_TOUGHNESS, Tuning.SUIT_LATTICE_KNOCKBACK);
                default -> {}
            }
        }
        return modifiers;
    }

    /** A plating's armor, toughness and knockback resistance, added to the piece. */
    private static ItemAttributeModifiers plating(ItemAttributeModifiers modifiers,
            net.minecraft.world.entity.EquipmentSlotGroup group, String piece, double armor, double toughness,
            double knockback) {
        modifiers = modifiers.withModifierAdded(Attributes.ARMOR, new AttributeModifier(
                com.redplanet.RedPlanet.id("suit_plating_armor_" + piece), armor,
                AttributeModifier.Operation.ADD_VALUE), group);
        modifiers = modifiers.withModifierAdded(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(
                com.redplanet.RedPlanet.id("suit_plating_toughness_" + piece), toughness,
                AttributeModifier.Operation.ADD_VALUE), group);
        if (knockback > 0.0) {
            modifiers = modifiers.withModifierAdded(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                    com.redplanet.RedPlanet.id("suit_plating_knockback_" + piece), knockback,
                    AttributeModifier.Operation.ADD_VALUE), group);
        }
        return modifiers;
    }

    /** A helmet with lamps fitted runs them down while worn, as the flashlight helmet does. */
    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level,
            net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        if (getType() == Type.HELMET && entity instanceof Player player
                && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD) == stack
                && SuitUpgrade.has(stack, SuitUpgrade.HELMET_LIGHTS)) {
            Flashlights.drain(stack, player);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (isBroken(stack)) {
            tooltip.add(Component.translatable("tooltip.redplanet.space_suit.broken").withStyle(ChatFormatting.RED));
        }
        if (getType() == Type.CHESTPLATE) {
            Integer tank = stack.get(RedPlanetDataComponents.INSTALLED_TANK);
            tooltip.add(tank == null
                    ? Component.translatable("tooltip.redplanet.space_suit.no_tank").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("tooltip.redplanet.space_suit.tank", percent(tank))
                            .withStyle(ChatFormatting.AQUA));
            if (SuitUpgrade.has(stack, SuitUpgrade.TWIN_TANKS)) {
                Integer spare = stack.get(RedPlanetDataComponents.SPARE_TANK);
                tooltip.add(spare == null
                        ? Component.translatable("tooltip.redplanet.space_suit.no_spare").withStyle(ChatFormatting.GRAY)
                        : Component.translatable("tooltip.redplanet.space_suit.spare", percent(spare))
                                .withStyle(ChatFormatting.AQUA));
            }
        }
        if (getType() == Type.HELMET && SuitUpgrade.has(stack, SuitUpgrade.HELMET_LIGHTS)
                && !(this instanceof FlashlightHelmetItem)) {
            tooltip.add(Flashlights.status(stack));
        }
        for (SuitUpgrade upgrade : SuitUpgrade.on(stack)) {
            if (upgrade == SuitUpgrade.GRAVITY_BOOTS && !SuitUpgrade.gravityOn(stack)) {
                tooltip.add(Component.literal(" + ").append(upgrade.item().getDescription())
                        .append(Component.translatable("tooltip.redplanet.gravity_boots.off")).withStyle(ChatFormatting.GRAY));
                continue;
            }
            tooltip.add(Component.literal(" + ").append(upgrade.item().getDescription()).withStyle(ChatFormatting.GREEN));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }

    static int percent(int oxygen) {
        return Math.round(oxygen * 100.0F / Tuning.SUIT_TANK_CAPACITY);
    }

    // --- The chest piece's tank slot ---

    /** Clicking on the chest piece while holding something on the cursor. */
    @Override
    public boolean overrideOtherStackedOnMe(
            ItemStack stack, ItemStack cursor, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (getType() != Type.CHESTPLATE || action != ClickAction.SECONDARY || stack.getCount() != 1
                || !slot.allowModification(player)) {
            return false;
        }
        Integer fitted = stack.get(RedPlanetDataComponents.INSTALLED_TANK);
        if (cursor.isEmpty()) {
            if (fitted == null) {
                return false;
            }
            access.set(OxygenTankItem.withOxygen(new ItemStack(RedPlanetItems.OXYGEN_TANK.get()), fitted));
            stack.remove(RedPlanetDataComponents.INSTALLED_TANK);
            player.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 1.2F);
            return true;
        }
        if (cursor.is(RedPlanetItems.OXYGEN_TANK.get()) && fitted == null) {
            stack.set(RedPlanetDataComponents.INSTALLED_TANK, OxygenTankItem.oxygen(cursor));
            cursor.shrink(1);
            player.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 0.9F);
            return true;
        }
        return false;
    }
}

package com.redplanet.item;

import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * What a suit workbench can fit into a space suit piece. Each piece holds up to {@link #SLOTS} of them,
 * and each upgrade fits only the pieces it is made for ({@link #fits}).
 *
 * <p>The upgrades are kept on the piece as {@link RedPlanetDataComponents#SUIT_UPGRADES}, so they go
 * wherever the piece goes. What each one does is done where that thing is worked out:
 * <ul>
 *   <li>{@link #HELMET_LIGHTS}: {@link Flashlights} treats the helmet as a flashlight helmet.
 *   <li>{@link #AIR_ANALYZER}: the HUD reads out the air ({@code client.OxygenHud}).
 *   <li>{@link #TWIN_TANKS}: a spare tank slot ({@link SuitTanks}).
 *   <li>{@link #REBREATHER}: the suit pays less air ({@code OxygenSystem}).
 *   <li>{@link #SERVO_JOINTS}, {@link #SHOCK_ABSORBERS}, {@link #ARMOR_PLATING}: attributes on the
 *       piece ({@link SpaceSuitItem#getDefaultAttributeModifiers}).
 *   <li>{@link #GRAVITY_BOOTS}: {@code PlanetGravity} leaves the wearer at full gravity.
 *   <li>{@link #GRIT_SEALS}: dust storms do not wear the piece ({@code OxygenSystem}).
 * </ul>
 */
public enum SuitUpgrade implements StringRepresentable {
    HELMET_LIGHTS("helmet_lights", RedPlanetItems.UPGRADE_HELMET_LIGHTS, ArmorItem.Type.HELMET),
    AIR_ANALYZER("air_analyzer", RedPlanetItems.UPGRADE_AIR_ANALYZER, ArmorItem.Type.HELMET),
    TWIN_TANKS("twin_tanks", RedPlanetItems.UPGRADE_TWIN_TANKS, ArmorItem.Type.CHESTPLATE),
    REBREATHER("rebreather", RedPlanetItems.UPGRADE_REBREATHER, ArmorItem.Type.CHESTPLATE),
    SERVO_JOINTS("servo_joints", RedPlanetItems.UPGRADE_SERVO_JOINTS, ArmorItem.Type.LEGGINGS),
    GRAVITY_BOOTS("gravity_boots", RedPlanetItems.UPGRADE_GRAVITY_BOOTS, ArmorItem.Type.BOOTS),
    SHOCK_ABSORBERS("shock_absorbers", RedPlanetItems.UPGRADE_SHOCK_ABSORBERS, ArmorItem.Type.BOOTS),
    /** Fits any piece. */
    ARMOR_PLATING("armor_plating", RedPlanetItems.UPGRADE_ARMOR_PLATING, null),
    /** Fits any piece. */
    GRIT_SEALS("grit_seals", RedPlanetItems.UPGRADE_GRIT_SEALS, null);

    /** How many upgrades one piece holds. */
    public static final int SLOTS = 3;

    public static final Codec<SuitUpgrade> CODEC = StringRepresentable.fromEnum(SuitUpgrade::values);
    public static final StreamCodec<io.netty.buffer.ByteBuf, SuitUpgrade> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);

    private final String name;
    private final Supplier<? extends net.minecraft.world.item.Item> item;
    /** The piece it fits, or null for any. */
    private final ArmorItem.Type piece;

    SuitUpgrade(String name, Supplier<? extends net.minecraft.world.item.Item> item, ArmorItem.Type piece) {
        this.name = name;
        this.item = item;
        this.piece = piece;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public net.minecraft.world.item.Item item() {
        return item.get();
    }

    /** Whether it can go in this kind of piece. */
    public boolean fits(ArmorItem.Type type) {
        return piece == null || piece == type;
    }

    /** The upgrade this item is, or null. */
    public static SuitUpgrade of(ItemStack stack) {
        for (SuitUpgrade upgrade : values()) {
            if (stack.is(upgrade.item())) {
                return upgrade;
            }
        }
        return null;
    }

    /** The upgrades fitted to a piece, in slot order. Empty for anything else. */
    public static List<SuitUpgrade> on(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.SUIT_UPGRADES.get(), List.of());
    }

    /** Whether a piece has this upgrade. A flashlight helmet always has its lights. */
    public static boolean has(ItemStack stack, SuitUpgrade upgrade) {
        if (upgrade == HELMET_LIGHTS && stack.getItem() instanceof FlashlightHelmetItem) {
            return true;
        }
        return stack.getItem() instanceof SpaceSuitItem && on(stack).contains(upgrade);
    }

    /** Whether a piece could take this upgrade now: the right piece, not fitted yet, a slot free. */
    public static boolean canFit(ItemStack piece, SuitUpgrade upgrade) {
        if (!(piece.getItem() instanceof SpaceSuitItem suit) || !upgrade.fits(suit.getType())) {
            return false;
        }
        List<SuitUpgrade> fitted = on(piece);
        return fitted.size() < SLOTS && !has(piece, upgrade);
    }

    /** Fits an upgrade, at the end of the list. */
    public static void fit(ItemStack piece, SuitUpgrade upgrade) {
        List<SuitUpgrade> fitted = new ArrayList<>(on(piece));
        fitted.add(upgrade);
        piece.set(RedPlanetDataComponents.SUIT_UPGRADES.get(), List.copyOf(fitted));
    }

    /** Takes out the upgrade in this slot. */
    public static SuitUpgrade remove(ItemStack piece, int slot) {
        List<SuitUpgrade> fitted = new ArrayList<>(on(piece));
        if (slot < 0 || slot >= fitted.size()) {
            return null;
        }
        SuitUpgrade removed = fitted.remove(slot);
        if (fitted.isEmpty()) {
            piece.remove(RedPlanetDataComponents.SUIT_UPGRADES.get());
        } else {
            piece.set(RedPlanetDataComponents.SUIT_UPGRADES.get(), List.copyOf(fitted));
        }
        return removed;
    }

    /** Whether any worn piece has this upgrade. */
    public static boolean worn(net.minecraft.world.entity.LivingEntity entity, SuitUpgrade upgrade) {
        for (net.minecraft.world.entity.EquipmentSlot slot : SpaceSuit.SLOTS) {
            if (has(entity.getItemBySlot(slot), upgrade)) {
                return true;
            }
        }
        return false;
    }
}

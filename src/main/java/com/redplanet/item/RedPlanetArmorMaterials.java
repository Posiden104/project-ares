package com.redplanet.item;

import com.redplanet.RedPlanet;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/** Armor materials. */
public final class RedPlanetArmorMaterials {
    private RedPlanetArmorMaterials() {}

    public static final DeferredRegister<ArmorMaterial> MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, RedPlanet.MOD_ID);

    /**
     * The space suit: iron armor's protection, so wearing it is never a step down, plus the air
     * supply. Repaired with a suit repair kit, on an anvil or by using the kit while wearing the suit.
     * Its worn look is {@code textures/models/armor/space_suit_layer_1/2.png}.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SPACE_SUIT = MATERIALS.register(
            "space_suit",
            () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), defense -> {
                        defense.put(ArmorItem.Type.BOOTS, 2);
                        defense.put(ArmorItem.Type.LEGGINGS, 5);
                        defense.put(ArmorItem.Type.CHESTPLATE, 6);
                        defense.put(ArmorItem.Type.HELMET, 2);
                        defense.put(ArmorItem.Type.BODY, 5);
                    }),
                    9,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    () -> Ingredient.of(RedPlanetItems.SUIT_REPAIR_KIT.get()),
                    List.of(new ArmorMaterial.Layer(RedPlanet.id("space_suit"))),
                    0.0F,
                    0.0F));

    public static void register(IEventBus modBus) {
        MATERIALS.register(modBus);
    }
}

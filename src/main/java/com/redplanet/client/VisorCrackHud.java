package com.redplanet.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.redplanet.RedPlanet;
import com.redplanet.item.SpaceSuitItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The crack across a broken helmet's visor (textures/gui/visor_crack.png, from
 * tools/gen_visor_crack.py), stretched over the screen in first person while the helmet worn is
 * broken. Under the rest of the HUD, so the gauges stay readable.
 */
public final class VisorCrackHud {
    private static final ResourceLocation CRACK = RedPlanet.id("textures/gui/visor_crack.png");
    private static final int TEXTURE_W = 512, TEXTURE_H = 288;

    private VisorCrackHud() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        ItemStack helmet = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
        if (!(helmet.getItem() instanceof SpaceSuitItem) || !SpaceSuitItem.isBroken(helmet)) {
            return;
        }
        RenderSystem.enableBlend();
        graphics.blit(CRACK, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0, 0, TEXTURE_W, TEXTURE_H,
                TEXTURE_W, TEXTURE_H);
        RenderSystem.disableBlend();
    }
}

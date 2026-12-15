package com.redplanet.mixin;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Takes vanilla's moon out of Vermillion's and Vanguard's skies: the moon is drawn with a blank texture
 * there. {@code com.redplanet.client.Moons} draws Vanguard and Sentinel in Vermillion's sky, and
 * {@code com.redplanet.client.VanguardSky} Vermillion and Sentinel in Vanguard's. Every other dimension
 * keeps its moon.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    private static final ResourceLocation VANILLA_MOON = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");
    private static final ResourceLocation NO_MOON = RedPlanet.id("textures/environment/no_moon.png");

    @Shadow
    private ClientLevel level;

    @ModifyArg(method = "renderSky",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"),
            index = 1)
    private ResourceLocation redplanet$hideMoon(ResourceLocation texture) {
        if (VANILLA_MOON.equals(texture) && level != null && RedPlanetDimensions.isAirless(level.dimension())) {
            return NO_MOON;
        }
        return texture;
    }
}

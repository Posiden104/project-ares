package com.redplanet.compat.ctm;

import com.redplanet.RedPlanet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Turns connected textures on, but only when CTMLib is installed.
 *
 * <p>The connected models live in a resource pack bundled inside this mod
 * ({@code resources/resourcepacks/ctm}) rather than in the mod's own assets, because they name
 * CTMLib's model loader. A model referencing a loader that is not registered does not degrade
 * gracefully — it fails, and the block renders as the missing-model cube. Keeping them in a
 * separate pack that is only ever added when {@code ctm} is loaded means the mod's normal assets
 * stay valid on their own, and nobody is required to install anything.
 *
 * <p>{@code alwaysActive} is true: a player who has installed CTMLib wants connected textures, and
 * should not have to go and tick a resource pack to get them.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class CtmResourcePack {
    private CtmResourcePack() {}

    /** CTMLib's mod id. */
    public static final String CTM_MOD_ID = "ctm";

    @SubscribeEvent
    public static void addPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        if (!ModList.get().isLoaded(CTM_MOD_ID)) {
            return;
        }

        event.addPackFinders(
                RedPlanet.id("resourcepacks/ctm"),
                PackType.CLIENT_RESOURCES,
                Component.literal("Project Ares connected textures"),
                PackSource.BUILT_IN,
                true,
                Pack.Position.TOP);

        RedPlanet.LOGGER.info("CTMLib found — connected textures enabled.");
    }
}

package com.redplanet.block;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Dense regolith is hard on shovels: digging a block of it with any shovel but a titanium one costs
 * {@link Tuning#DENSE_REGOLITH_EXTRA_WEAR} more points of wear on top of the usual one.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class DenseRegolith {
    private DenseRegolith() {}

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getState().is(RedPlanetBlocks.DENSE_REGOLITH.get()) || event.getPlayer().isCreative()) {
            return;
        }
        ItemStack tool = event.getPlayer().getMainHandItem();
        if (tool.getItem() instanceof ShovelItem && !tool.is(RedPlanetItems.TITANIUM_SHOVEL.get())) {
            tool.hurtAndBreak(Tuning.DENSE_REGOLITH_EXTRA_WEAR, event.getPlayer(), EquipmentSlot.MAINHAND);
        }
    }
}

package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.SuitTankSlot;
import com.redplanet.network.SuitTankSlotPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The inventory screen grows a tab holding the suit's O2 tank slot while a space suit chest piece is
 * worn. The tab sits against the left edge beside the armor slots, or the right edge while the recipe
 * book is open over the left.
 *
 * <p>It is drawn over the vanilla screen and takes its clicks before the screen does; the tank itself
 * lives on the chest piece, so each click is sent to the server ({@link SuitTankSlot#click}), which
 * moves it and syncs the result back through the inventory menu.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class SuitTankSlotOverlay {
    private SuitTankSlotOverlay() {}

    private static final int TAB_W = 30;
    private static final int TAB_H = 32;
    /** Lined up with the chest armor slot, which sits 26 down the inventory panel. */
    private static final int TAB_Y = 19;
    private static final int SLOT = 18;

    /** A press on the slot was ours, so its release must not reach the screen either. */
    private static boolean swallowRelease;

    /** The tab, with a second slot under the first while the chest piece has twin tanks. */
    private record Tab(int x, int y, boolean spare) {
        int slotX() {
            return x + (TAB_W - SLOT) / 2;
        }

        int slotY() {
            return y + 7;
        }

        int spareY() {
            return slotY() + SLOT + 2;
        }

        int height() {
            return spare ? TAB_H + SLOT + 2 : TAB_H;
        }

        boolean overSlot(double mouseX, double mouseY) {
            return over(mouseX, mouseY, slotY());
        }

        boolean overSpare(double mouseX, double mouseY) {
            return spare && over(mouseX, mouseY, spareY());
        }

        private boolean over(double mouseX, double mouseY, int top) {
            return mouseX >= slotX() && mouseX < slotX() + SLOT && mouseY >= top && mouseY < top + SLOT;
        }
    }

    /** Where the tab goes on this screen, or null if there is none (no suit chest piece worn). */
    private static @Nullable Tab tab(Screen screen) {
        if (!(screen instanceof InventoryScreen inventory)) {
            return null;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null || !SuitTankSlot.hasSlot(player.getItemBySlot(EquipmentSlot.CHEST))) {
            return null;
        }
        boolean bookOpen = inventory.getRecipeBookComponent().isVisible();
        int x = bookOpen ? inventory.getGuiLeft() + inventory.getXSize() - 3 : inventory.getGuiLeft() - TAB_W + 3;
        return new Tab(x, inventory.getGuiTop() + TAB_Y, SuitTankSlot.hasSpare(player.getItemBySlot(EquipmentSlot.CHEST)));
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Tab tab = tab(event.getScreen());
        Player player = Minecraft.getInstance().player;
        if (tab == null || player == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.pose().pushPose();
        // Above the screen's own items, so the tab is never drawn under a slot's contents.
        graphics.pose().translate(0, 0, 100);
        panel(graphics, tab.x(), tab.y(), TAB_W, tab.height());
        graphics.pose().popPose();
        drawSlot(event, tab, player, tab.slotY(), false, tab.overSlot(event.getMouseX(), event.getMouseY()));
        if (tab.spare()) {
            drawSlot(event, tab, player, tab.spareY(), true, tab.overSpare(event.getMouseX(), event.getMouseY()));
        }
    }

    private static void drawSlot(ScreenEvent.Render.Post event, Tab tab, Player player, int y, boolean spare,
            boolean hovered) {
        GuiGraphics graphics = event.getGuiGraphics();
        Integer fitted = player.getItemBySlot(EquipmentSlot.CHEST).get(SuitTankSlot.component(spare));
        ItemStack shown = OxygenTankItem.withOxygen(new ItemStack(RedPlanetItems.OXYGEN_TANK.get()),
                fitted == null ? 0 : fitted);

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 100);
        slot(graphics, tab.slotX(), y);
        graphics.renderItem(shown, tab.slotX() + 1, y + 1);
        if (fitted == null) {
            // No tank: a faded outline of one, like vanilla's empty armor slots.
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 160);
            graphics.fill(tab.slotX() + 1, y + 1, tab.slotX() + 17, y + 17, 0xB08B8B8B);
            graphics.pose().popPose();
        } else {
            graphics.renderItemDecorations(Minecraft.getInstance().font, shown, tab.slotX() + 1, y + 1);
        }
        if (hovered) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 160);
            graphics.fill(tab.slotX() + 1, y + 1, tab.slotX() + 17, y + 17, 0x80FFFFFF);
            graphics.pose().popPose();
        }
        graphics.pose().popPose();

        if (hovered && ((InventoryScreen) event.getScreen()).getMenu().getCarried().isEmpty()) {
            if (fitted == null) {
                String key = spare ? "gui.redplanet.suit_spare_slot" : "gui.redplanet.suit_tank_slot";
                graphics.renderComponentTooltip(Minecraft.getInstance().font, List.of(
                                Component.translatable(key),
                                Component.translatable(key + ".empty").withStyle(ChatFormatting.GRAY)),
                        event.getMouseX(), event.getMouseY());
            } else {
                graphics.renderTooltip(Minecraft.getInstance().font, shown, event.getMouseX(), event.getMouseY());
            }
        }
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Tab tab = tab(event.getScreen());
        if (tab == null || (event.getButton() != 0 && event.getButton() != 1)) {
            return;
        }
        InventoryScreen screen = (InventoryScreen) event.getScreen();
        if (tab.overSlot(event.getMouseX(), event.getMouseY())) {
            PacketDistributor.sendToServer(new SuitTankSlotPayload(
                    screen.getMenu().containerId, Screen.hasShiftDown(), SuitTankSlotPayload.TANK_SLOT));
        } else if (tab.overSpare(event.getMouseX(), event.getMouseY())) {
            PacketDistributor.sendToServer(new SuitTankSlotPayload(
                    screen.getMenu().containerId, Screen.hasShiftDown(), SuitTankSlotPayload.SPARE_SLOT));
        } else if (Screen.hasShiftDown() && event.getButton() == 0 && fitsHovered(screen)) {
            // Shift-click on a tank with the suit's slot empty: fit it, like shift-clicking armor on.
            PacketDistributor.sendToServer(new SuitTankSlotPayload(
                    screen.getMenu().containerId, true, screen.getSlotUnderMouse().index));
        } else {
            return;
        }
        swallowRelease = true;
        event.setCanceled(true);
    }

    /** Whether the slot under the mouse holds a tank that a shift-click would fit into the suit. */
    private static boolean fitsHovered(InventoryScreen screen) {
        Slot slot = screen.getSlotUnderMouse();
        Player player = Minecraft.getInstance().player;
        return slot != null && player != null && slot.container == player.getInventory()
                && SuitTankSlot.wouldFit(player.getItemBySlot(EquipmentSlot.CHEST), slot.getItem());
    }

    @SubscribeEvent
    public static void onRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (swallowRelease) {
            swallowRelease = false;
            event.setCanceled(true);
        }
    }

    /** A raised panel in vanilla's container style. */
    private static void panel(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        graphics.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        graphics.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        graphics.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
    }

    /** A sunken slot well, like every vanilla slot. */
    private static void slot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + SLOT, y + SLOT, 0xFFFFFFFF);
        graphics.fill(x, y, x + SLOT - 1, y + SLOT - 1, 0xFF373737);
        graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xFF8B8B8B);
    }
}

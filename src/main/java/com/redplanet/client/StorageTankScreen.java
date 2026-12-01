package com.redplanet.client;

import com.redplanet.Tuning;
import com.redplanet.habitat.StorageTankBlockEntity;
import com.redplanet.network.StorageTankConfigPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sets what a storage tank does: hold, release or pump; what a redstone signal makes it do; and
 * whether it lets its air out by itself in an emergency. Shows how full it is, its CO2 and its power.
 * Every change is sent at once.
 */
public class StorageTankScreen extends Screen {
    private static final String[] MODES = {"hold", "release", "pump"};

    private final BlockPos pos;
    private int mode;
    private int redstone;
    private boolean emergency;

    private StorageTankScreen(BlockPos pos, StorageTankBlockEntity tank) {
        super(Component.translatable("gui.redplanet.storage_tank.title"));
        this.pos = pos;
        this.mode = tank.mode();
        this.redstone = tank.redstone();
        this.emergency = tank.emergency();
    }

    /** Opens the screen for the tank at {@code pos}, from the block's use. */
    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof StorageTankBlockEntity tank) {
            minecraft.setScreen(new StorageTankScreen(pos, tank));
        }
    }

    @Override
    protected void init() {
        int centre = width / 2;
        int top = height / 2 - 30;
        addRenderableWidget(Button.builder(modeLabel(), b -> {
            mode = (mode + 1) % StorageTankBlockEntity.MODE_COUNT;
            b.setMessage(modeLabel());
            send();
        }).bounds(centre - 100, top, 200, 20).build());
        addRenderableWidget(Button.builder(redstoneLabel(), b -> {
            redstone = (redstone + 1) % StorageTankBlockEntity.MODE_COUNT;
            b.setMessage(redstoneLabel());
            send();
        }).bounds(centre - 100, top + 24, 200, 20).build());
        addRenderableWidget(Button.builder(emergencyLabel(), b -> {
            emergency = !emergency;
            b.setMessage(emergencyLabel());
            send();
        }).bounds(centre - 100, top + 48, 200, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(centre - 50, top + 80, 100, 20).build());
    }

    private Component modeLabel() {
        return Component.translatable("gui.redplanet.storage_tank.mode",
                Component.translatable("gui.redplanet.storage_tank.mode." + MODES[mode]));
    }

    private Component redstoneLabel() {
        return Component.translatable("gui.redplanet.storage_tank.redstone." + MODES[redstone]);
    }

    private Component emergencyLabel() {
        return Component.translatable(emergency ? "gui.redplanet.storage_tank.emergency.on"
                : "gui.redplanet.storage_tank.emergency.off");
    }

    private void send() {
        PacketDistributor.sendToServer(new StorageTankConfigPayload(pos, mode, redstone, emergency));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centre = width / 2;
        int top = height / 2 - 30;
        graphics.drawCenteredString(font, title, centre, top - 52, 0xFFFFFF);
        if (minecraft == null || minecraft.level == null
                || !(minecraft.level.getBlockEntity(pos) instanceof StorageTankBlockEntity tank)) {
            return;
        }
        Component held = Component.translatable("gui.redplanet.storage_tank.held",
                Lcd.percent((float) tank.fraction()), Math.round(tank.air()), Math.round(Tuning.STORAGE_TANK_CAPACITY),
                Lcd.percentOneDecimal((float) tank.co2Share()));
        graphics.drawCenteredString(font, held, centre, top - 38, 0xA0A0A0);

        // The gauge: a bar across the screen, filled to how full it is.
        int left = centre - 100;
        int barTop = top - 26;
        graphics.fill(left, barTop, left + 200, barTop + 6, 0xFF202428);
        graphics.fill(left, barTop, left + (int) Math.round(200 * tank.fraction()), barTop + 6, 0xFF4FC3E8);

        Component status;
        int colour = 0xA0A0A0;
        if (tank.noPower()) {
            status = Component.translatable("gui.redplanet.storage_tank.status.no_power");
            colour = 0xFF5555;
        } else if (tank.emergencyActive()) {
            status = Component.translatable("gui.redplanet.storage_tank.status.emergency");
            colour = 0xFFAA00;
        } else {
            status = Component.translatable("gui.redplanet.storage_tank.status.power",
                    tank.energyStored(), Tuning.STORAGE_TANK_BUFFER, Tuning.STORAGE_TANK_PUMP_COST_PER_TICK);
        }
        graphics.drawCenteredString(font, status, centre, top - 14, colour);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package com.redplanet.client;

import com.redplanet.habitat.AirMonitorBlockEntity;
import com.redplanet.network.AirMonitorConfigPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sets a wall air monitor's redstone signal: which reading it follows, the threshold, and whether the
 * signal is on above or below it. Every change is sent at once.
 */
public class AirMonitorScreen extends Screen {
    private final BlockPos pos;
    private int signal;
    private int threshold;
    private boolean above;

    private Button signalButton;
    private Button aboveButton;

    private AirMonitorScreen(BlockPos pos, AirMonitorBlockEntity monitor) {
        super(Component.translatable("gui.redplanet.air_monitor.title"));
        this.pos = pos;
        this.signal = monitor.signal();
        this.threshold = monitor.threshold();
        this.above = monitor.above();
    }

    /** Opens the screen for the monitor at {@code pos}, from the block's use. */
    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof AirMonitorBlockEntity monitor) {
            minecraft.setScreen(new AirMonitorScreen(pos, monitor));
        }
    }

    @Override
    protected void init() {
        int centre = width / 2;
        int top = height / 2 - 50;
        signalButton = addRenderableWidget(Button.builder(signalLabel(), b -> {
            signal = (signal + 1) % AirMonitorBlockEntity.SIGNAL_COUNT;
            b.setMessage(signalLabel());
            send();
        }).bounds(centre - 100, top, 200, 20).build());

        int row = top + 30;
        addRenderableWidget(Button.builder(Component.literal("-10"), b -> nudge(-10)).bounds(centre - 100, row, 30, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-1"), b -> nudge(-1)).bounds(centre - 66, row, 26, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+1"), b -> nudge(1)).bounds(centre + 40, row, 26, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+10"), b -> nudge(10)).bounds(centre + 70, row, 30, 20).build());

        aboveButton = addRenderableWidget(Button.builder(aboveLabel(), b -> {
            above = !above;
            b.setMessage(aboveLabel());
            send();
        }).bounds(centre - 100, top + 60, 200, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(centre - 50, top + 95, 100, 20).build());
    }

    private void nudge(int by) {
        threshold = Mth.clamp(threshold + by, 0, 110);
        send();
    }

    private Component signalLabel() {
        return Component.translatable("gui.redplanet.air_monitor.signal",
                Component.translatable(switch (signal) {
                    case AirMonitorBlockEntity.SIGNAL_TOTAL -> "gui.redplanet.air_monitor.reading.total";
                    case AirMonitorBlockEntity.SIGNAL_CO2 -> "gui.redplanet.air_monitor.reading.co2";
                    case AirMonitorBlockEntity.SIGNAL_OFF -> "gui.redplanet.air_monitor.reading.off";
                    default -> "gui.redplanet.air_monitor.reading.o2";
                }));
    }

    private Component aboveLabel() {
        return Component.translatable(above ? "gui.redplanet.air_monitor.when_above" : "gui.redplanet.air_monitor.when_below");
    }

    private void send() {
        PacketDistributor.sendToServer(new AirMonitorConfigPayload(pos, signal, threshold, above));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centre = width / 2;
        int top = height / 2 - 50;
        graphics.drawCenteredString(font, title, centre, top - 34, 0xFFFFFF);
        if (minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(pos) instanceof AirMonitorBlockEntity monitor) {
            Component reading = Component.translatable("gui.redplanet.air_monitor.reading",
                    Lcd.percent(monitor.o2Pressure()), Lcd.percentOneDecimal(monitor.co2Fraction()),
                    Lcd.percent(monitor.pressure()));
            graphics.drawCenteredString(font, reading, centre, top - 20, 0xA0A0A0);
        }
        graphics.drawCenteredString(font, Component.translatable("gui.redplanet.air_monitor.threshold", threshold),
                centre, top + 36, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

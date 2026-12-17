package com.redplanet.client;

import com.redplanet.mainframe.Route;
import com.redplanet.network.FlightPlanChoicePayload;
import com.redplanet.network.FlightPlanPayload;
import com.redplanet.rocket.LandingBeacons;
import com.redplanet.rocket.RocketEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The flight plan: every world the rocket can set course for from here, and each place it could land there. One
 * button a choice; picking one sets the rocket to it and closes the screen. The server makes the list.
 */
public class FlightPlanScreen extends Screen {
    private static final int ROWS = 7;
    private static final int ROW = 22;
    private static final int WIDTH = 240;

    private final List<FlightPlanPayload.Option> options;
    private int page;

    private FlightPlanScreen(List<FlightPlanPayload.Option> options) {
        super(Component.translatable("gui.redplanet.flight_plan.title"));
        this.options = options;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).chosen()) {
                page = i / ROWS;
            }
        }
    }

    /** The server's answer to the flight plan key. */
    public static void accept(FlightPlanPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.getVehicle() instanceof RocketEntity && minecraft.screen == null) {
            minecraft.setScreen(new FlightPlanScreen(payload.options()));
        }
    }

    private int pages() {
        return Math.max(1, (options.size() + ROWS - 1) / ROWS);
    }

    private int top() {
        return height / 2 - (ROWS * ROW) / 2 - 2;
    }

    @Override
    protected void init() {
        int left = width / 2 - WIDTH / 2;
        Route.World here = minecraft == null || minecraft.level == null ? null : Route.World.of(minecraft.level.dimension());
        for (int row = 0; row < ROWS && page * ROWS + row < options.size(); row++) {
            FlightPlanPayload.Option option = options.get(page * ROWS + row);
            Button button = Button.builder(label(option, here), b -> choose(option))
                    .bounds(left, top() + row * ROW, WIDTH, 20).build();
            if (!option.flyable()) {
                button.active = false;
                button.setTooltip(Tooltip.create(Component.translatable("gui.redplanet.flight_plan.tier", option.route().tier())));
            }
            addRenderableWidget(button);
        }
        int bottom = top() + ROWS * ROW + 4;
        if (pages() > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1)).bounds(left, bottom, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
                    .bounds(left + WIDTH - 20, bottom, 20, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 50, bottom, 100, 20).build());
    }

    private static Component label(FlightPlanPayload.Option option, Route.World here) {
        Component world = here != null && option.route().touches(here) ? option.route().other(here).shortTitle()
                : option.route().title();
        Component where = option.beacon().<Component>map(pos -> LandingBeacons.Entry.title(pos, option.name()))
                .orElse(Component.translatable("gui.redplanet.flight_plan.usual"));
        MutableComponent text = Component.translatable("gui.redplanet.flight_plan.option", world, where);
        return option.chosen() ? Component.literal("> ").append(text).append(" <").withStyle(ChatFormatting.GREEN) : text;
    }

    private void turn(int by) {
        page = Math.floorMod(page + by, pages());
        rebuildWidgets();
    }

    private void choose(FlightPlanPayload.Option option) {
        PacketDistributor.sendToServer(new FlightPlanChoicePayload(Optional.of(option.route()), option.beacon()));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top() - 26, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable(options.isEmpty() ? "gui.redplanet.flight_plan.none"
                : "gui.redplanet.flight_plan.pick"), width / 2, top() - 13, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

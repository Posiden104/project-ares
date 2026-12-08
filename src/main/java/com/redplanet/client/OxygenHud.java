package com.redplanet.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The oxygen gauge: two vertical bars on the left of the screen, filling from the bottom.
 *
 * <ul>
 *   <li>The wide bar is the suit's O2 tank, shown whenever the worn chest piece has one fitted. Grey
 *       when the suit is incomplete (the tank feeds nothing), with a small cracked mark above it when
 *       a piece is broken (the tank drains twice as fast).
 *   <li>The thin bar just right of it is the player's own lungs, about 30 seconds of air, shown only
 *       while they are not full.
 * </ul>
 * Both turn amber, then red, as they run low. There are no numbers, and nothing about the room: the
 * air monitors are for that.
 *
 * <p>A third bar, right of those, is the flashlight helmet's charge, shown while one is worn: pale
 * yellow while the light is on, grey while it is off, amber then red as it runs low, with a bulb above.
 *
 * <p>Each bar has a small icon above it, a gas cylinder for the tank and a pair of lungs for your own
 * air, in the bar's colour.
 *
 * <p>Drawn with filled rectangles rather than a texture, so it ships no art.
 */
public final class OxygenHud {
    private OxygenHud() {}

    private static final int LEFT = 6;
    private static final int TANK_WIDTH = 6;
    private static final int LUNG_WIDTH = 2;
    private static final int GAP = 2;
    private static final int HEIGHT = 64;

    private static final int COLOUR_FRAME = 0xFF000000;
    private static final int COLOUR_TRACK = 0x80000000;
    private static final int COLOUR_OK = 0xFF4FC3F7;
    private static final int COLOUR_TANK = 0xFFB3E5FC;
    private static final int COLOUR_LOW = 0xFFFFB300;
    private static final int COLOUR_CRITICAL = 0xFFE53935;
    /** A tank in an incomplete suit feeds nothing: drawn grey. */
    private static final int COLOUR_IDLE_TANK = 0xFF8A8F96;

    /** A gas cylinder with its valve, 7 wide. */
    private static final String[] TANK_ICON = {
            "...#...",
            "..###..",
            ".#####.",
            ".#...#.",
            ".#...#.",
            ".#...#.",
            ".#...#.",
            ".#...#.",
            ".#...#.",
            ".#####."};
    /** A windpipe and two lungs, 7 wide. */
    private static final String[] LUNG_ICON = {
            "...#...",
            "...#...",
            ".##.##.",
            "###.###",
            "###.###",
            "###.###",
            ".##.##."};
    /** A light bulb on its screw base, 5 wide. */
    private static final String[] BULB_ICON = {
            ".###.",
            "#####",
            "#####",
            "#####",
            ".###.",
            "..#..",
            ".###.",
            ".###."};
    private static final int LIGHT_WIDTH = 4;
    private static final int COLOUR_LIGHT = 0xFFFFF59D;
    private static final int COLOUR_LIGHT_OFF = 0xFF8A8F96;

    /** Gap between an icon's bottom and the bar's frame. */
    private static final int ICON_GAP = 2;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        int top = (graphics.guiHeight() - HEIGHT) / 2;
        renderLight(graphics, minecraft, top);
        // Creative and spectator players are exempt server-side; hiding the gauge here keeps a last
        // reading from lingering after a gamemode change.
        if (minecraft.player.isCreative() || minecraft.player.isSpectator() || !ClientOxygenState.hasState()) {
            return;
        }

        int tankLeft = LEFT;
        int lungLeft = LEFT + TANK_WIDTH + GAP + twinOffset(minecraft);

        if (ClientOxygenState.hasTank() && twinOffset(minecraft) > 0) {
            // Twin tanks: a bar for each. The synced figure is both together; the spare's own fill is
            // on the chest piece, and only the main tank drains, so the main is what is left.
            net.minecraft.world.item.ItemStack chest =
                    minecraft.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
            Integer spareFill = chest.get(com.redplanet.item.RedPlanetDataComponents.SPARE_TANK.get());
            int spare = spareFill == null ? 0 : spareFill;
            int main = Math.max(0, ClientOxygenState.tankAmount() - spare);
            float capacity = com.redplanet.Tuning.SUIT_TANK_CAPACITY;
            boolean hasMain = chest.has(com.redplanet.item.RedPlanetDataComponents.INSTALLED_TANK.get());
            tankBar(graphics, tankLeft, top, hasMain ? Math.min(1.0F, main / capacity) : 0.0F, hasMain);
            tankBar(graphics, tankLeft + TANK_WIDTH + GAP, top, Math.min(1.0F, spare / capacity), spareFill != null);
        } else if (ClientOxygenState.hasTank()) {
            float tank = ClientOxygenState.tankFraction();
            int colour = !ClientOxygenState.suitComplete() ? COLOUR_IDLE_TANK : colourFor(tank, COLOUR_TANK);
            bar(graphics, tankLeft, top, TANK_WIDTH, tank, colour);
            icon(graphics, TANK_ICON, tankLeft + TANK_WIDTH / 2 - 3, top, colour);
            if (ClientOxygenState.suitComplete() && ClientOxygenState.suitBreached()) {
                crack(graphics, tankLeft + TANK_WIDTH / 2 - 3, top - TANK_ICON.length - ICON_GAP - 11);
            }
        }

        float lungs = ClientOxygenState.fraction();
        if (lungs < 0.999F) {
            int colour = colourFor(lungs, COLOUR_OK);
            bar(graphics, lungLeft, top, LUNG_WIDTH, lungs, colour);
            icon(graphics, LUNG_ICON, lungLeft + LUNG_WIDTH / 2 + 1, top, colour);
        }
        renderAnalyzer(graphics, minecraft, top + HEIGHT + 6);
    }

    /**
     * A helmet with an air analyzer reads out the air where its wearer stands, under the bars: total
     * pressure, O2 pressure and CO2, coloured as the air monitors colour them.
     */
    private static void renderAnalyzer(GuiGraphics graphics, Minecraft minecraft, int top) {
        net.minecraft.world.item.ItemStack helmet =
                minecraft.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (!com.redplanet.item.SuitUpgrade.has(helmet, com.redplanet.item.SuitUpgrade.AIR_ANALYZER)) {
            return;
        }
        float pressure = ClientOxygenState.pressure();
        float o2 = ClientOxygenState.o2Pressure();
        float co2 = ClientOxygenState.co2Fraction();
        if (!ClientOxygenState.sheltered() && !ClientOxygenState.atmosphere() && pressure <= 0.0F) {
            // Out in the open the room model has nothing; read the planet's own thin air instead.
            pressure = (float) com.redplanet.Tuning.PLANET_AIR_PRESSURE;
            o2 = 0.0F;
            co2 = (float) com.redplanet.Tuning.PLANET_AIR_CO2;
        }
        int o2Colour = o2 >= 0.7F ? COLOUR_OK : o2 >= 0.4F ? COLOUR_LOW : COLOUR_CRITICAL;
        int co2Colour = co2 >= com.redplanet.Tuning.CO2_HARMFUL ? COLOUR_CRITICAL
                : co2 >= com.redplanet.Tuning.CO2_NAUSEA ? COLOUR_LOW : COLOUR_OK;
        var font = minecraft.font;
        graphics.drawString(font, net.minecraft.network.chat.Component.translatable("hud.redplanet.analyzer.pressure",
                Math.round(pressure * 100)), LEFT - 2, top, o2Colour == COLOUR_OK ? 0xFFE0E0E0 : o2Colour, true);
        graphics.drawString(font, net.minecraft.network.chat.Component.translatable("hud.redplanet.analyzer.o2",
                Math.round(o2 * 100)), LEFT - 2, top + 10, o2Colour, true);
        graphics.drawString(font, net.minecraft.network.chat.Component.translatable("hud.redplanet.analyzer.co2",
                String.format(java.util.Locale.ROOT, co2 >= 0.1F ? "%.0f" : "%.1f", co2 * 100)), LEFT - 2, top + 20, co2Colour, true);
    }

    /**
     * The flashlight helmet's charge, in its own column right of the oxygen bars so it never moves
     * when the lung bar comes and goes. Shown in any game mode: the light drains in creative too.
     */
    private static void renderLight(GuiGraphics graphics, Minecraft minecraft, int top) {
        if (minecraft.player.isSpectator()) {
            return;
        }
        net.minecraft.world.item.ItemStack helmet =
                minecraft.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (!com.redplanet.item.Flashlights.isHelmetLight(helmet)) {
            return;
        }
        float charge = (float) com.redplanet.item.Flashlights.charge(helmet) / com.redplanet.Tuning.FLASHLIGHT_CHARGE;
        int colour = com.redplanet.item.Flashlights.isOn(helmet) ? colourFor(charge, COLOUR_LIGHT) : COLOUR_LIGHT_OFF;
        int left = LEFT + TANK_WIDTH + GAP + LUNG_WIDTH + GAP + 8 + twinOffset(minecraft);
        bar(graphics, left, top, LIGHT_WIDTH, charge, colour);
        icon(graphics, BULB_ICON, left + LIGHT_WIDTH / 2 - 2, top, colour);
    }

    /** A framed vertical bar filled from the bottom. */
    /** How far the lungs and light bars move right to make room for a twin-tank harness's second bar. */
    private static int twinOffset(Minecraft minecraft) {
        return com.redplanet.item.SuitUpgrade.has(minecraft.player.getItemBySlot(
                net.minecraft.world.entity.EquipmentSlot.CHEST), com.redplanet.item.SuitUpgrade.TWIN_TANKS)
                ? TANK_WIDTH + GAP : 0;
    }

    /** One of the twin tanks: an empty slot is just the dark track and a grey cylinder. */
    private static void tankBar(GuiGraphics graphics, int left, int top, float fraction, boolean fitted) {
        int colour = !fitted || !ClientOxygenState.suitComplete() ? COLOUR_IDLE_TANK : colourFor(fraction, COLOUR_TANK);
        bar(graphics, left, top, TANK_WIDTH, fraction, colour);
        icon(graphics, TANK_ICON, left + TANK_WIDTH / 2 - 3, top, colour);
        if (fitted && ClientOxygenState.suitComplete() && ClientOxygenState.suitBreached()) {
            crack(graphics, left + TANK_WIDTH / 2 - 3, top - TANK_ICON.length - ICON_GAP - 11);
        }
    }

    private static void bar(GuiGraphics graphics, int left, int top, int width, float fraction, int colour) {
        graphics.fill(left - 1, top - 1, left + width + 1, top + HEIGHT + 1, COLOUR_FRAME);
        graphics.fill(left, top, left + width, top + HEIGHT, COLOUR_TRACK);
        int filled = Math.round(HEIGHT * Math.max(0.0F, Math.min(1.0F, fraction)));
        if (filled > 0) {
            graphics.fill(left, top + HEIGHT - filled, left + width, top + HEIGHT, colour);
        }
    }

    /** A pixel icon sitting just above a bar whose top is at {@code barTop}: black outline, then colour. */
    private static void icon(GuiGraphics graphics, String[] rows, int left, int barTop, int colour) {
        int top = barTop - ICON_GAP - rows.length - 1;
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) == '#') {
                    graphics.fill(left + x - 1, top + y - 1, left + x + 2, top + y + 2, COLOUR_FRAME);
                }
            }
        }
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) == '#') {
                    graphics.fill(left + x, top + y, left + x + 1, top + y + 1, colour);
                }
            }
        }
    }

    /** A small red crack, drawn pixel by pixel: a broken suit piece. */
    private static void crack(GuiGraphics graphics, int left, int top) {
        int[][] pixels = {{3, 0}, {3, 1}, {2, 2}, {2, 3}, {3, 3}, {4, 4}, {4, 5}, {3, 6}, {1, 2}, {5, 4}, {0, 1}, {6, 5}};
        for (int[] p : pixels) {
            graphics.fill(left + p[0] - 1, top + p[1] - 1, left + p[0] + 2, top + p[1] + 2, COLOUR_FRAME);
        }
        for (int[] p : pixels) {
            graphics.fill(left + p[0], top + p[1], left + p[0] + 1, top + p[1] + 1, COLOUR_CRITICAL);
        }
    }

    private static int colourFor(float fraction, int ok) {
        if (fraction <= 0.15F) {
            return COLOUR_CRITICAL;
        }
        return fraction <= 0.35F ? COLOUR_LOW : ok;
    }
}

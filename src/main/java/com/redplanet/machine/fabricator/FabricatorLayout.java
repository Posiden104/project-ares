package com.redplanet.machine.fabricator;

/**
 * Where everything sits on a fabricating machine's screen, and how many slots it has. The fabricator
 * and the precision assembler share one menu and one screen; this is what differs. Pixels from the
 * panel's top-left; the menu places slots by it and the screen draws to it.
 *
 * @param waterX the coolant gauge's x, or -1 for a machine without one
 */
public record FabricatorLayout(int width, int height,
        int inputCols, int inputRows, int inputX, int inputY,
        int gridX, int gridY, int scrollX,
        int outputCols, int outputRows, int outputX, int outputY,
        int waterX, int gaugeX,
        int queueX, int queueY, int progressX, int progressY,
        int inventoryY) {

    public static final int GAUGE_Y = 18, GAUGE_W = 12, GAUGE_H = 54, WATER_W = 8;

    /** The fabricator: 2x3 inputs, one column of 3 outputs. */
    public static final FabricatorLayout TIER1 = new FabricatorLayout(176, 198,
            2, 3, 8, 18,
            50, 18, 124,
            1, 3, 136, 18,
            -1, 158,
            8, 80, 8, 100,
            116);

    /** The precision assembler (owner's call, issues.md): 4x4 inputs, 2x3 outputs, a coolant gauge. */
    public static final FabricatorLayout TIER2 = new FabricatorLayout(242, 198,
            4, 4, 8, 18,
            86, 18, 160,
            2, 3, 173, 18,
            212, 224,
            86, 80, 86, 100,
            116);

    public int inputSlots() {
        return inputCols * inputRows;
    }

    public int outputSlots() {
        return outputCols * outputRows;
    }

    public int totalSlots() {
        return inputSlots() + outputSlots();
    }
}

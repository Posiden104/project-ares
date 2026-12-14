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

    /** The search box's row, under the title and over the recipe grid; everything else starts below it. */
    public static final int SEARCH_Y = 17, SEARCH_H = 12;
    public static final int GAUGE_Y = 32, GAUGE_W = 12, GAUGE_H = 54, WATER_W = 8;

    /** The fabricator: 2x3 inputs, one column of 3 outputs. */
    public static final FabricatorLayout TIER1 = new FabricatorLayout(176, 212,
            2, 3, 8, 32,
            50, 32, 124,
            1, 3, 136, 32,
            -1, 158,
            8, 94, 8, 114,
            130);

    /** The precision assembler (owner's call, issues.md): 4x4 inputs, 2x3 outputs, a coolant gauge. */
    public static final FabricatorLayout TIER2 = new FabricatorLayout(242, 212,
            4, 4, 8, 32,
            86, 32, 160,
            2, 3, 173, 32,
            212, 224,
            86, 94, 86, 114,
            130);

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

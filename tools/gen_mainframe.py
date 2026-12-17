"""Art for R3: the Astrogation Mainframe (casing, glass, terminal, power port), the launch pad, and the
item icons for the blank data chip, course plot, the four rocket parts, the flight computer and the
assembled rocket.

Built from gen_textures.py's palette and pieces, so the mainframe reads as ship-grade hardware.

Run from the repository root: py -3.11 tools/gen_mainframe.py
"""
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

FRAME = (58, 64, 74, 255)
FRAME_LIGHT = (96, 104, 116, 255)
FRAME_DARK = (36, 40, 48, 255)
TRIM = (60, 150, 190, 255)
TRIM_DIM = (40, 88, 112, 255)
SCREEN = (14, 22, 26, 255)
SCREEN_TEXT = (110, 220, 240, 255)
SCREEN_DIM = (44, 96, 112, 255)
GREEN = (90, 220, 120, 255)
AMBER = (232, 163, 58, 255)
COPPER = (196, 112, 64, 255)
COPPER_DARK = (140, 76, 40, 255)
GLASS_TINT = (120, 180, 210, 120)
GLASS_EDGE = (176, 214, 232, 200)
PAD = (104, 108, 112, 255)
PAD_LIGHT = (132, 136, 140, 255)
PAD_DARK = (72, 76, 80, 255)
HAZARD = g.HAZARD
OUTLINE = (34, 36, 42, 255)
STEEL = (150, 156, 164, 255)
STEEL_LIGHT = (200, 206, 214, 255)
STEEL_DARK = (90, 96, 106, 255)
ALLOY = (176, 190, 200, 255)
ALLOY_LIGHT = (218, 228, 236, 255)
ALLOY_DARK = (118, 130, 142, 255)
RED = (196, 64, 48, 255)
RED_DARK = (140, 40, 32, 255)
FLAME = (255, 170, 60, 255)
BOARD = (40, 110, 70, 255)
BOARD_LIGHT = (70, 150, 100, 255)
GOLD = (226, 186, 64, 255)
CHIP = (40, 42, 48, 255)


def rect(img, x0, y0, x1, y1, fill, edge=None):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            on_edge = edge is not None and (x in (x0, x1) or y in (y0, y1))
            img.putpixel((x, y), edge if on_edge else fill)


# --- Blocks ---

def casing(rng):
    """Dark server-room steel: a bevelled frame with a thin blue trim line and two vents."""
    img = g.new_image(FRAME)
    for i in range(16):
        img.putpixel((i, 0), FRAME_LIGHT)
        img.putpixel((0, i), FRAME_LIGHT)
        img.putpixel((i, 15), FRAME_DARK)
        img.putpixel((15, i), FRAME_DARK)
    for i in range(2, 14):
        img.putpixel((i, 2), TRIM_DIM)
        img.putpixel((i, 13), TRIM_DIM)
    for y in (5, 7, 9):
        for x in range(4, 12):
            img.putpixel((x, y), FRAME_DARK)
    for cx, cy in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((cx, cy), FRAME_LIGHT)
    g.noise(img, rng, [FRAME_DARK, FRAME_LIGHT], 0.03)
    return img


def glass(rng):
    """A casing frame around a tinted pane."""
    img = g.new_image(GLASS_TINT)
    for i in range(16):
        for x, y in ((i, 0), (0, i), (i, 15), (15, i)):
            img.putpixel((x, y), FRAME)
    for i in range(1, 15):
        img.putpixel((i, 1), FRAME_LIGHT)
        img.putpixel((1, i), FRAME_LIGHT)
    for i in range(3, 7):
        img.putpixel((i + 1, 10 - i), GLASS_EDGE)
    return img


def _terminal(screen_lines, light):
    def draw(rng):
        img = casing(rng)
        rect(img, 2, 3, 13, 11, SCREEN, FRAME_DARK)
        for y, width, colour in screen_lines(rng):
            for x in range(4, 4 + width):
                img.putpixel((x, y), colour)
        # Keys under the screen, and a status lamp.
        for x in (3, 5, 7, 9):
            img.putpixel((x, 13), FRAME_LIGHT)
        img.putpixel((12, 13), light)
        return img
    return draw


def _off_lines(rng):
    return []


def _idle_lines(rng):
    return [(5, 6, SCREEN_DIM), (7, 8, SCREEN_DIM), (9, 4, SCREEN_TEXT)]


def _on_lines(rng):
    return [(5, 8, SCREEN_TEXT), (6, 5, SCREEN_DIM), (7, 7, SCREEN_TEXT), (8, 3, SCREEN_DIM), (9, 6, GREEN)]


terminal_front = _terminal(_off_lines, FRAME_DARK)
terminal_front_formed = _terminal(_idle_lines, AMBER)
terminal_front_on = _terminal(_on_lines, GREEN)


def _port(light):
    def draw(rng):
        img = casing(rng)
        # A copper socket in the middle, with a ring that lights when it is part of a working frame.
        for y in range(16):
            for x in range(16):
                d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
                if d <= 1.6:
                    img.putpixel((x, y), g.VOID)
                elif d <= 2.8:
                    img.putpixel((x, y), COPPER)
                elif d <= 3.6:
                    img.putpixel((x, y), COPPER_DARK)
                elif d <= 4.4:
                    img.putpixel((x, y), light)
        return img
    return draw


power_port = _port(TRIM_DIM)
power_port_on = _port(AMBER)


def pad_top(rng):
    """Heavy blast plate: four slabs, a hazard border, scorch."""
    img = g.new_image(PAD)
    for i in range(16):
        img.putpixel((i, 0), PAD_LIGHT)
        img.putpixel((0, i), PAD_LIGHT)
        img.putpixel((i, 15), PAD_DARK)
        img.putpixel((15, i), PAD_DARK)
        img.putpixel((i, 7), PAD_DARK)
        img.putpixel((7, i), PAD_DARK)
        img.putpixel((i, 8), PAD_LIGHT)
        img.putpixel((8, i), PAD_LIGHT)
    for cx, cy in ((3, 3), (12, 3), (3, 12), (12, 12)):
        img.putpixel((cx, cy), PAD_DARK)
    g.noise(img, rng, [PAD_DARK, g.SOOT_LIGHT], 0.06)
    return img


def pad_top_course(rng):
    """A pad block with a course plot in its slot: the chip in a lit recess."""
    img = pad_top(random.Random("redplanet:launch_pad_top"))
    rect(img, 4, 5, 11, 10, SCREEN, OUTLINE)
    rect(img, 6, 6, 9, 9, BOARD, CHIP)
    img.putpixel((5, 7), SCREEN_TEXT)
    img.putpixel((5, 8), SCREEN_TEXT)
    img.putpixel((10, 7), SCREEN_TEXT)
    img.putpixel((10, 8), SCREEN_TEXT)
    return img


def pad_side(rng):
    img = g.new_image(PAD_DARK)
    for x in range(16):
        for y in range(0, 4):
            img.putpixel((x, y), HAZARD if (x + y) % 6 < 3 else g.VOID)
        img.putpixel((x, 4), PAD_LIGHT)
    for y in range(5, 16):
        for x in range(16):
            img.putpixel((x, y), PAD if (x // 4 + y // 4) % 2 else PAD_DARK)
    g.noise(img, rng, [PAD_DARK, PAD], 0.05)
    return img


# --- Items ---

def blank_chip(rng=None):
    """A green chip card with gold contacts and a dark blank memory die."""
    img = g.new_image()
    rect(img, 3, 1, 12, 14, BOARD, OUTLINE)
    for y in range(2, 14):
        img.putpixel((4, y), BOARD_LIGHT)
    for x in (5, 7, 9, 11):
        img.putpixel((x, 13), GOLD)
        img.putpixel((x, 12), GOLD)
    rect(img, 5, 4, 10, 9, CHIP, OUTLINE)
    return img


def course_plot(rng=None):
    """The chip, its die lit with a little orbit line."""
    img = blank_chip()
    rect(img, 5, 4, 10, 9, SCREEN, OUTLINE)
    for x, y in ((6, 7), (7, 6), (8, 5), (9, 6)):
        img.putpixel((x, y), SCREEN_TEXT)
    img.putpixel((6, 8), GREEN)
    img.putpixel((9, 5), AMBER)
    return img


def nose_cone(rng=None):
    img = g.new_image()
    for y in range(1, 15):
        half = max(1, (y * 6) // 14)
        for x in range(8 - half, 8 + half):
            colour = ALLOY_LIGHT if x < 8 - half + 2 else ALLOY_DARK if x >= 8 + half - 1 else ALLOY
            img.putpixel((x, y), colour)
        img.putpixel((8 - half - 1, y), OUTLINE)
        img.putpixel((8 + half, y), OUTLINE)
    for x in range(1, 15):
        if img.getpixel((x, 11))[3]:
            img.putpixel((x, 11), RED)
            img.putpixel((x, 12), RED_DARK)
    img.putpixel((7, 0), OUTLINE)
    img.putpixel((8, 0), OUTLINE)
    return img


def fuel_tank(rng=None):
    img = g.new_image()
    rect(img, 3, 1, 12, 14, ALLOY, OUTLINE)
    for y in range(2, 14):
        img.putpixel((4, y), ALLOY_LIGHT)
        img.putpixel((11, y), ALLOY_DARK)
    for y in (4, 5):
        for x in range(4, 12):
            img.putpixel((x, y), (226, 164, 40, 255))
    for y in (10, 11):
        for x in range(4, 12):
            img.putpixel((x, y), (64, 160, 220, 255))
    return img


def engine(rng=None):
    """A titanium bell under a pump housing."""
    img = g.new_image()
    rect(img, 5, 1, 10, 5, STEEL, OUTLINE)
    img.putpixel((6, 2), STEEL_LIGHT)
    img.putpixel((9, 3), COPPER)
    for y in range(6, 15):
        half = 2 + (y - 6) * 5 // 8
        for x in range(8 - half, 8 + half):
            img.putpixel((x, y), STEEL_LIGHT if x == 8 - half else STEEL_DARK if x == 8 + half - 1 else STEEL)
        img.putpixel((8 - half - 1, y), OUTLINE)
        img.putpixel((8 + half, y), OUTLINE)
    for x in range(2, 14):
        if img.getpixel((x, 14))[3]:
            img.putpixel((x, 14), FLAME if x % 2 else STEEL_DARK)
    return img


def fins(rng=None):
    img = g.new_image()
    for side in (-1, 1):
        for y in range(4, 15):
            reach = (y - 4) * 5 // 10 + 1
            for i in range(reach):
                x = 7 - i if side < 0 else 8 + i
                img.putpixel((x - side * 1, y), RED if i < reach - 1 else RED_DARK)
    rect(img, 6, 1, 9, 14, ALLOY, OUTLINE)
    return img


def flight_computer(rng=None):
    img = g.new_image()
    rect(img, 1, 3, 14, 13, STEEL_DARK, OUTLINE)
    rect(img, 3, 5, 12, 10, SCREEN, OUTLINE)
    for x, y in ((4, 8), (5, 7), (6, 7), (7, 6), (8, 6), (9, 7), (10, 8)):
        img.putpixel((x, y), SCREEN_TEXT)
    for x in (4, 6, 8, 10):
        img.putpixel((x, 12), STEEL_LIGHT)
    img.putpixel((12, 12), GREEN)
    return img


def rocket(rng=None):
    """The whole tier 1 rocket, standing."""
    img = g.new_image()
    # Body.
    rect(img, 6, 3, 9, 12, ALLOY, OUTLINE)
    for y in range(4, 12):
        img.putpixel((7, y), ALLOY_LIGHT)
    # Nose.
    for y, (x0, x1) in ((0, (7, 8)), (1, (7, 8)), (2, (6, 9))):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), RED if y < 2 else RED_DARK)
    img.putpixel((7, 7), SCREEN_TEXT)
    # Fins and bell.
    for y in range(9, 14):
        img.putpixel((5, y), RED)
        img.putpixel((10, y), RED)
    img.putpixel((4, 13), RED_DARK)
    img.putpixel((11, 13), RED_DARK)
    rect(img, 6, 13, 9, 13, STEEL_DARK)
    img.putpixel((7, 14), FLAME)
    img.putpixel((8, 14), FLAME)
    img.putpixel((7, 15), (255, 220, 120, 255))
    return img


BLOCKS = {
    "mainframe_casing": casing,
    "mainframe_glass": glass,
    "mainframe_terminal_front": terminal_front,
    "mainframe_terminal_front_formed": terminal_front_formed,
    "mainframe_terminal_front_on": terminal_front_on,
    "mainframe_power_port": power_port,
    "mainframe_power_port_on": power_port_on,
    "launch_pad_top": pad_top,
    "launch_pad_top_course": pad_top_course,
    "launch_pad_side": pad_side,
}

ITEMS = {
    "blank_data_chip": blank_chip,
    "course_plot": course_plot,
    "nose_cone": nose_cone,
    "rocket_fuel_tank": fuel_tank,
    "rocket_engine": engine,
    "rocket_fins": fins,
    "flight_computer": flight_computer,
    "rocket": rocket,
}


def main() -> None:
    for name, draw in BLOCKS.items():
        draw(random.Random(f"redplanet:{name}")).save(g.OUT_DIR / f"{name}.png")
        print("wrote block", name)
    for name, draw in ITEMS.items():
        draw(random.Random(f"redplanet:{name}")).save(g.ITEM_OUT_DIR / f"{name}.png")
        print("wrote item", name)


if __name__ == "__main__":
    main()

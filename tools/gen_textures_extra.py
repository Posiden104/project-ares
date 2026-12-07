#!/usr/bin/env python3
"""Textures for the crashed-ship pieces, the scrap items, the solar post and tracker, and the signal
beacon. Kept apart from gen_textures.py so they can be drawn without re-running the whole set; it
borrows that file's palette and helpers.

    py -3.11 tools/gen_textures_extra.py

Needs Pillow. Animated textures are written as vertical strips with a .mcmeta beside them.
"""
from __future__ import annotations

import json
import random

from PIL import Image

import gen_textures as g

SIZE = g.SIZE
BLOCK = g.OUT_DIR
ITEM = g.ITEM_OUT_DIR

CASING = (58, 62, 68, 255)
CASING_LIGHT = (86, 92, 100, 255)
CASING_DARK = (34, 37, 41, 255)
SCREEN_GLASS = (14, 20, 18, 255)
SCREEN_GLINT = (52, 66, 64, 255)
SCREEN_GREEN = (110, 230, 140, 255)
SCREEN_GREEN_DIM = (40, 120, 70, 255)
SCREEN_AMBER = (240, 170, 60, 255)
KEY = (46, 49, 54, 255)
KEY_TOP = (96, 101, 108, 255)
KEY_RED = (190, 60, 50, 255)
FABRIC = (92, 40, 36, 255)
FABRIC_DARK = (66, 28, 26, 255)
FABRIC_LIGHT = (118, 56, 50, 255)
FOAM = (214, 196, 150, 255)
FOAM_DARK = (176, 156, 112, 255)
COPPER = (214, 120, 62, 255)
COPPER_DARK = (150, 78, 40, 255)


def img(fill=g.CLEAR):
    return Image.new("RGBA", (SIZE, SIZE), fill)


def fill(im, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1):
            im.putpixel((x, y), c)


def bevel(im, x0, y0, x1, y1, light, dark):
    for x in range(x0, x1):
        im.putpixel((x, y0), light)
        im.putpixel((x, y1 - 1), dark)
    for y in range(y0, y1):
        im.putpixel((x0, y), light)
        im.putpixel((x1 - 1, y), dark)


# --- Consoles ---

def console_casing(rng):
    """The console cabinet: dark painted steel, bevelled, with two rows of vent slots."""
    im = img(CASING)
    g.noise(im, rng, [CASING_LIGHT, CASING_DARK], 0.06)
    bevel(im, 0, 0, SIZE, SIZE, CASING_LIGHT, CASING_DARK)
    for y in (4, 7):
        for x in range(3, 13):
            im.putpixel((x, y), CASING_DARK)
    for x, y in ((2, 12), (13, 12)):
        im.putpixel((x, y), g.RIVET)
    return im


def console_keys(rng):
    """A keyboard deck: rows of keys, a red one, a strip of status lights."""
    im = img(CASING_DARK)
    for row, y in enumerate((2, 5, 8)):
        for x in range(1, 15, 2):
            im.putpixel((x, y), KEY_TOP)
            im.putpixel((x, y + 1), KEY)
    im.putpixel((13, 11), KEY_RED)
    im.putpixel((13, 12), (120, 36, 30, 255))
    for x in range(2, 10):
        im.putpixel((x, 12), (24, 26, 28, 255))
    im.putpixel((3, 12), (80, 200, 110, 255))
    im.putpixel((5, 12), SCREEN_AMBER)
    bevel(im, 0, 0, SIZE, SIZE, CASING_LIGHT, (20, 22, 24, 255))
    return im


def console_screen_dead(rng):
    """A dead screen: black glass in a frame, a glint, and a crack from a corner."""
    im = img(CASING)
    fill(im, 1, 1, 15, 15, SCREEN_GLASS)
    bevel(im, 0, 0, SIZE, SIZE, CASING_LIGHT, CASING_DARK)
    for i in range(3):
        im.putpixel((3 + i, 3), SCREEN_GLINT)
    im.putpixel((3, 4), SCREEN_GLINT)
    x, y = 14, 13
    for _ in range(9):
        im.putpixel((x, y), (120, 130, 128, 255))
        x -= 1
        y -= rng.choice((0, 1))
    return im


def console_screen_frames(rng):
    """The flickering screen: lines of green text that stutter, blank out and come back."""
    frames = []
    lines = [[rng.random() < 0.7 for _ in range(12)] for _ in range(6)]
    for f in range(12):
        im = img(CASING)
        fill(im, 1, 1, 15, 15, SCREEN_GLASS)
        bevel(im, 0, 0, SIZE, SIZE, CASING_LIGHT, CASING_DARK)
        if f in (4, 9):  # blanked out
            frames.append(im)
            continue
        dim = f in (3, 5, 10)
        colour = SCREEN_GREEN_DIM if dim else SCREEN_GREEN
        shift = f % 6
        for row in range(6):
            text = lines[(row + shift) % 6]
            for col, on in enumerate(text):
                if on and not (row == 5 and col > 5):
                    im.putpixel((2 + col, 2 + row * 2), colour)
        if f in (2, 7):  # a band of static
            for x in range(1, 15):
                if rng.random() < 0.6:
                    im.putpixel((x, 7 + rng.randint(0, 1)), (180, 220, 190, 255))
        if f % 2 == 0:
            im.putpixel((2 + 6, 12), SCREEN_AMBER)  # a blinking cursor
        frames.append(im)
    return frames


# --- Emergency light ---

def _lens(colour, glow):
    im = img((40, 40, 40, 255))
    fill(im, 2, 2, 14, 14, colour)
    for y in range(2, 14):
        for x in range(2, 14):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 3.5:
                im.putpixel((x, y), glow)
    # The cage over the lens.
    for x in range(1, 15):
        im.putpixel((x, 5), (70, 72, 76, 255))
        im.putpixel((x, 10), (70, 72, 76, 255))
    for y in range(1, 15):
        im.putpixel((7, y), (70, 72, 76, 255))
        im.putpixel((8, y), (70, 72, 76, 255))
    bevel(im, 0, 0, SIZE, SIZE, (96, 98, 104, 255), (28, 28, 30, 255))
    return im


WHITE = ((226, 230, 220, 255), (255, 255, 248, 255))
RED = ((200, 40, 32, 255), (255, 120, 100, 255))
WHITE_DIM = ((96, 98, 94, 255), (140, 142, 136, 255))
RED_DIM = ((86, 22, 18, 255), (130, 40, 34, 255))


def light_frames(on, off):
    """A slow pulse: bright, fading to dim and back. The game interpolates between the frames."""
    return [_lens(*on), _lens(*off)]


# --- Seat, salvage, scrap ---

def seat_cushion(rng):
    """Torn seat fabric: dark red, stitched in panels, with foam showing through a rip."""
    im = img(FABRIC)
    g.noise(im, rng, [FABRIC_DARK, FABRIC_LIGHT], 0.18)
    for x in range(SIZE):
        im.putpixel((x, 5), FABRIC_DARK)
        im.putpixel((x, 10), FABRIC_DARK)
    for (x, y) in ((9, 2), (10, 3), (10, 4), (11, 5), (11, 6), (12, 7), (12, 8)):
        im.putpixel((x, y), FOAM)
        im.putpixel((x - 1, y), FOAM_DARK)
    bevel(im, 0, 0, SIZE, SIZE, FABRIC_LIGHT, FABRIC_DARK)
    return im


def salvage_panel(rng):
    """A loose hull panel: bolts missing, one corner bent out, wiring showing in the gap."""
    im = g.hull_plating(random.Random("redplanet:hull_plating"))
    fill(im, 2, 2, 14, 14, g.HULL_SHADOW)
    fill(im, 3, 3, 13, 13, g.HULL)
    g.noise(im, rng, [g.HULL_LIGHT, g.HULL_SHADOW], 0.08)
    # The gap where it is prised up, with wires inside.
    for x in range(9, 14):
        im.putpixel((x, 12), g.VOID)
        im.putpixel((x, 13), g.VOID)
    im.putpixel((10, 13), COPPER)
    im.putpixel((12, 12), (200, 60, 50, 255))
    im.putpixel((11, 13), (220, 200, 60, 255))
    for y in range(9, 12):
        im.putpixel((13, y), g.TEAR_EDGE)
    # One bolt left, three empty holes.
    im.putpixel((3, 3), g.RIVET)
    for x, y in ((12, 3), (3, 12)):
        im.putpixel((x, y), g.VOID)
    for i in range(3, 9):
        im.putpixel((i, 2), g.HAZARD if i % 2 else g.HULL_SHADOW)
    return im


def scrap_metal(rng):
    """A bent offcut of hull plate with a torn edge and a rivet hole."""
    im = img()
    pts = [(3, 4), (12, 2), (14, 9), (9, 14), (2, 11)]
    for y in range(SIZE):
        for x in range(SIZE):
            inside = True
            for i in range(len(pts)):
                (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % len(pts)]
                if (x2 - x1) * (y - y1) - (y2 - y1) * (x - x1) < 0:
                    inside = False
                    break
            if inside:
                c = g.HULL_LIGHT if x + y < 12 else g.HULL if x + y < 19 else g.HULL_SHADOW
                if rng.random() < 0.12:
                    c = g.HULL_DARK
                im.putpixel((x, y), c)
    for x, y in ((12, 3), (13, 5), (13, 7), (12, 9)):
        im.putpixel((x, y), g.TEAR_EDGE)
    im.putpixel((6, 8), g.VOID)
    for x in range(4, 10):
        im.putpixel((x, x + 1), g.HULL_DARK)  # the bend
    return im


def circuit_scrap(rng):
    """Half a circuit board, snapped across, with a chip hanging off and a scorch mark."""
    im = img()
    board, board_dark = (44, 120, 62, 255), (26, 78, 40, 255)
    for y in range(3, 14):
        for x in range(2, 14):
            if x - 2 < 10 - (y - 3) * 0.4 + (1 if (y % 3 == 0) else 0):
                im.putpixel((x, y), board)
    for y in range(3, 14):
        im.putpixel((2, y), board_dark)
    for x, y in ((4, 5), (5, 5), (6, 5), (6, 6), (6, 7), (4, 10), (5, 10), (6, 10)):
        im.putpixel((x, y), COPPER)
    fill(im, 8, 6, 11, 9, (30, 30, 34, 255))
    for x, y in ((3, 11), (4, 12), (5, 11)):
        im.putpixel((x, y), (20, 24, 20, 255))
    for x in range(3, 9, 2):
        im.putpixel((x, 13), (230, 190, 70, 255))
    return im


# --- Solar post junction and tracker ---

def solar_junction(rng):
    """The junction box at a solar post's foot: a casing with a hazard band and copper terminals."""
    im = g.supply_locker_top(random.Random("redplanet:supply_locker_top"))
    for x in range(SIZE):
        if (x // 2) % 2 == 0:
            im.putpixel((x, 1), g.HAZARD)
            im.putpixel((x, 14), g.HAZARD)
    fill(im, 5, 5, 11, 11, CASING_DARK)
    fill(im, 6, 6, 10, 10, COPPER)
    for x, y in ((7, 7), (8, 8)):
        im.putpixel((x, y), COPPER_DARK)
    return im


def solar_tracker_side(rng):
    """The tracker's drum: steel with a motor's windings showing through a window, and a glass eye."""
    im = g.supply_locker_top(random.Random("redplanet:supply_locker_top"))
    fill(im, 3, 4, 13, 12, CASING_DARK)
    for y in range(5, 11):
        for x in range(4, 9):
            im.putpixel((x, y), COPPER if (x + y) % 2 else COPPER_DARK)
    fill(im, 10, 6, 12, 9, (150, 200, 230, 255))  # the sun sensor
    im.putpixel((10, 6), (230, 245, 255, 255))
    return im


def solar_tracker_top(rng):
    """The tracker's turntable: a ring of bolts round a bearing."""
    im = g.supply_locker_top(random.Random("redplanet:supply_locker_top"))
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 5.5 <= d < 6.5:
                im.putpixel((x, y), CASING_DARK)
            elif d < 2.5:
                im.putpixel((x, y), CASING_LIGHT)
    for x, y in ((7, 2), (13, 7), (8, 13), (2, 8)):
        im.putpixel((x, y), g.RIVET)
    return im


# --- Signal beacon and antenna ---

def signal_beacon_side(rng):
    """The beacon's cabinet: casing with a transmitter grille and a row of lamps."""
    im = img(CASING)
    g.noise(im, rng, [CASING_LIGHT, CASING_DARK], 0.06)
    bevel(im, 0, 0, SIZE, SIZE, CASING_LIGHT, CASING_DARK)
    for y in range(4, 11, 2):
        for x in range(3, 13):
            im.putpixel((x, y), CASING_DARK)
    for x, c in ((4, (80, 200, 110, 255)), (7, SCREEN_AMBER), (10, (200, 60, 50, 255))):
        im.putpixel((x, 13), c)
    return im


def signal_beacon_top(rng):
    """The beacon's top: four small solar cells that keep it running, around the mast socket."""
    im = img(CASING)
    bevel(im, 0, 0, SIZE, SIZE, CASING_LIGHT, CASING_DARK)
    cell = (28, 44, 96, 255)
    cell_light = (52, 78, 150, 255)
    grid = (120, 136, 170, 255)
    for ox, oy in ((1, 1), (9, 1), (1, 9), (9, 9)):
        fill(im, ox, oy, ox + 6, oy + 6, cell)
        for i in range(6):
            im.putpixel((ox + 2, oy + i), grid)
            im.putpixel((ox + i, oy + 2), grid)
        # A glint in the corner of each cell.
        im.putpixel((ox + 4, oy + 4), cell_light)
        im.putpixel((ox + 5, oy + 3), cell_light)
    # The mast socket where the cells meet.
    fill(im, 7, 7, 9, 9, (20, 22, 24, 255))
    return im


def antenna_dish(rng):
    """The dish's face: pale panels in rings, the feed at the centre."""
    im = img()
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 7.8:
                c = (214, 218, 222, 255) if int(d) % 3 else (176, 182, 188, 255)
                im.putpixel((x, y), c)
    fill(im, 7, 7, 9, 9, (60, 64, 70, 255))
    return im


def save(im, folder, name):
    im.save(folder / f"{name}.png", optimize=True)
    print(f"wrote {folder.name}/{name}.png")


def save_strip(frames, folder, name, frametime, interpolate=False):
    strip = Image.new("RGBA", (SIZE, SIZE * len(frames)))
    for i, frame in enumerate(frames):
        strip.paste(frame, (0, i * SIZE))
    strip.save(folder / f"{name}.png", optimize=True)
    meta = {"animation": {"frametime": frametime}}
    if interpolate:
        meta["animation"]["interpolate"] = True
    with open(folder / f"{name}.png.mcmeta", "w") as f:
        json.dump(meta, f, indent=2)
        f.write("\n")
    print(f"wrote {folder.name}/{name}.png ({len(frames)} frames)")


def main():
    def rng(name):
        return random.Random(f"redplanet:{name}")

    for name, draw in {
        "console_casing": console_casing,
        "console_keys": console_keys,
        "console_screen_dead": console_screen_dead,
        "seat_cushion": seat_cushion,
        "salvage_panel": salvage_panel,
        "solar_junction": solar_junction,
        "solar_tracker_side": solar_tracker_side,
        "solar_tracker_top": solar_tracker_top,
        "signal_beacon_side": signal_beacon_side,
        "signal_beacon_top": signal_beacon_top,
        "antenna_dish": antenna_dish,
    }.items():
        save(draw(rng(name)), BLOCK, name)
    save_strip(console_screen_frames(rng("console_screen")), BLOCK, "console_screen", 3)
    save(_lens(*WHITE), BLOCK, "emergency_light_white")
    save(_lens(*RED), BLOCK, "emergency_light_red")
    save_strip(light_frames(WHITE, WHITE_DIM), BLOCK, "emergency_light_white_pulse", 30, interpolate=True)
    save_strip(light_frames(RED, RED_DIM), BLOCK, "emergency_light_red_pulse", 30, interpolate=True)
    save(scrap_metal(rng("item:scrap_metal")), ITEM, "scrap_metal")
    save(circuit_scrap(rng("item:circuit_scrap")), ITEM, "circuit_scrap")


if __name__ == "__main__":
    main()

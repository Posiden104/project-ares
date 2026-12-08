#!/usr/bin/env python3
"""Item icons for the four rover parts the hangar builds from: chassis, wheel, battery pack and
control console.

    py -3.11 tools/gen_rover_parts.py

Uses the palette of tools/gen_textures.py. Writes textures/item/rover_<part>.png.
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

STEEL = (150, 156, 164, 255)
STEEL_LIGHT = (196, 202, 210, 255)
STEEL_DARK = (88, 94, 104, 255)
OUTLINE = (40, 42, 48, 255)
TYRE = (46, 44, 44, 255)
TYRE_LIGHT = (78, 74, 72, 255)
HUB = (204, 168, 72, 255)
CELL = (64, 120, 176, 255)
CELL_LIGHT = (110, 168, 220, 255)
COPPER = (196, 112, 64, 255)
SCREEN = (40, 150, 120, 255)
SCREEN_LIGHT = (120, 230, 190, 255)
LAMP = (255, 214, 96, 255)
RED = (190, 60, 48, 255)


def rect(img, x0, y0, x1, y1, fill, edge=None):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            on_edge = edge is not None and (x in (x0, x1) or y in (y0, y1))
            img.putpixel((x, y), edge if on_edge else fill)


def chassis():
    """A ladder frame seen from above: two rails, three cross members, four axle stubs."""
    img = g.new_image()
    rect(img, 3, 1, 5, 14, STEEL, OUTLINE)
    rect(img, 10, 1, 12, 14, STEEL, OUTLINE)
    for y in (3, 7, 12):
        rect(img, 5, y, 10, y + 1, STEEL_DARK, None)
    for y in (2, 12):
        rect(img, 1, y, 2, y + 1, STEEL_LIGHT, None)
        rect(img, 13, y, 14, y + 1, STEEL_LIGHT, None)
    for y in range(2, 14):
        img.putpixel((4, y), STEEL_LIGHT)
        img.putpixel((11, y), STEEL_LIGHT)
    return img


def wheel():
    """A chunky tyre with treads and a gold hub."""
    img = g.new_image()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 7.4:
                if d > 6.6:
                    colour = OUTLINE
                elif d > 4.2:
                    colour = TYRE_LIGHT if (x + y) % 3 == 0 else TYRE
                elif d > 3.6:
                    colour = STEEL_DARK
                elif d > 1.4:
                    colour = STEEL if x + y < 15 else STEEL_DARK
                else:
                    colour = HUB
                img.putpixel((x, y), colour)
    return img


def battery_pack():
    """A case of four cells side by side, with copper terminals."""
    img = g.new_image()
    rect(img, 1, 4, 14, 14, STEEL_DARK, OUTLINE)
    for i in range(4):
        x0 = 2 + i * 3
        rect(img, x0, 6, x0 + 2, 13, CELL, None)
        for y in range(6, 13):
            img.putpixel((x0, y), CELL_LIGHT)
    rect(img, 3, 2, 4, 3, COPPER, None)
    rect(img, 11, 2, 12, 3, COPPER, None)
    img.putpixel((3, 5), RED)
    img.putpixel((12, 5), STEEL_LIGHT)
    return img


def console():
    """A sloped dashboard: a screen, buttons and a lamp."""
    img = g.new_image()
    rect(img, 1, 3, 14, 13, STEEL, OUTLINE)
    rect(img, 3, 5, 10, 9, SCREEN, OUTLINE)
    for x in range(4, 10):
        img.putpixel((x, 7 if x % 2 else 6), SCREEN_LIGHT)
    rect(img, 12, 5, 12, 6, LAMP, None)
    for x, colour in ((3, RED), (5, LAMP), (7, SCREEN_LIGHT), (9, STEEL_LIGHT)):
        img.putpixel((x, 11), colour)
    rect(img, 2, 14, 13, 14, STEEL_DARK, None)
    return img


def main():
    g.ITEM_OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, make in (("rover_chassis", chassis), ("rover_wheel", wheel),
                       ("rover_battery_pack", battery_pack), ("rover_console", console)):
        make().save(g.ITEM_OUT_DIR / f"{name}.png", optimize=True)
    print("rover part icons written")


if __name__ == "__main__":
    main()

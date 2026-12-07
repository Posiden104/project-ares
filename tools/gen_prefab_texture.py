#!/usr/bin/env python3
"""Textures for the prefab kit (docs/prefabs.md): a banded orange crate with a blueprint plate.

    py -3.11 tools/gen_prefab_texture.py

Needs Pillow. The model is a 14x12x14 box (pixels 1-15 across, 4-16 down on the sides), so only
those parts of each 16x16 texture show.
"""
from __future__ import annotations

import random
from pathlib import Path

from PIL import Image

BLOCK = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/block"

PANEL = (196, 104, 44, 255)
PANEL_LIGHT = (218, 128, 62, 255)
PANEL_DARK = (150, 76, 32, 255)
BAND = (92, 98, 106, 255)
BAND_LIGHT = (140, 147, 155, 255)
BAND_DARK = (60, 64, 70, 255)
RIVET = (190, 196, 202, 255)
PLATE = (40, 92, 160, 255)
PLATE_DARK = (28, 64, 116, 255)
LINE = (210, 230, 250, 255)
STRIPE = (222, 176, 40, 255)
STRIPE_DARK = (34, 34, 36, 255)


def noisy(colour, rng, spread=8):
    r, g, b, a = colour
    d = rng.randint(-spread, spread)
    return (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a)


def panel_fill(img, rng, x0, y0, x1, y1):
    """Planked panel: vertical boards with a light top edge and dark seams."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = PANEL
            if (x - x0) % 4 == 3:
                c = PANEL_DARK
            elif (x - x0) % 4 == 0:
                c = PANEL_LIGHT
            img.putpixel((x, y), noisy(c, rng, 6))


def band_rect(img, rng, x0, y0, x1, y1):
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = BAND
            if y == y0 or x == x0:
                c = BAND_LIGHT
            elif y == y1 - 1 or x == x1 - 1:
                c = BAND_DARK
            img.putpixel((x, y), noisy(c, rng, 4))


def side(rng):
    img = Image.new("RGBA", (16, 16), BAND)
    panel_fill(img, rng, 1, 4, 15, 16)
    # Metal edges round the visible face, and a band across the middle.
    band_rect(img, rng, 1, 4, 15, 6)
    band_rect(img, rng, 1, 14, 15, 16)
    band_rect(img, rng, 1, 4, 3, 16)
    band_rect(img, rng, 13, 4, 15, 16)
    band_rect(img, rng, 1, 9, 15, 11)
    for x, y in ((2, 5), (13, 5), (2, 15), (13, 15), (2, 10), (13, 10)):
        img.putpixel((x, y), RIVET)
    return img


def front(rng):
    img = side(rng)
    # A blueprint plate over the band: a little house drawn in white lines.
    for y in range(6, 14):
        for x in range(4, 12):
            img.putpixel((x, y), noisy(PLATE if (x + y) % 5 else PLATE_DARK, rng, 4))
    house = [
        (7, 7), (8, 7),
        (6, 8), (9, 8),
        (5, 9), (10, 9),
        (5, 10), (10, 10), (5, 11), (10, 11), (5, 12), (10, 12),
        (6, 12), (9, 12), (7, 12), (8, 12),
        (7, 11), (8, 11),
    ]
    for x, y in house:
        img.putpixel((x, y), LINE)
    return img


def top(rng):
    img = Image.new("RGBA", (16, 16), BAND)
    panel_fill(img, rng, 1, 1, 15, 15)
    band_rect(img, rng, 1, 1, 15, 3)
    band_rect(img, rng, 1, 13, 15, 15)
    band_rect(img, rng, 1, 1, 3, 15)
    band_rect(img, rng, 13, 1, 15, 15)
    # Hazard stripes across the lid's middle, so it reads as a kit, not a chest.
    for y in range(7, 9):
        for x in range(3, 13):
            img.putpixel((x, y), STRIPE if (x + y) // 2 % 2 else STRIPE_DARK)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), RIVET)
    return img


def bottom(rng):
    img = Image.new("RGBA", (16, 16), BAND)
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), noisy(BAND_DARK if (x // 4 + y // 4) % 2 else BAND, rng, 4))
    return img


def main():
    rng = random.Random(51)
    BLOCK.mkdir(parents=True, exist_ok=True)
    side(rng).save(BLOCK / "prefab_kit_side.png")
    front(rng).save(BLOCK / "prefab_kit_front.png")
    top(rng).save(BLOCK / "prefab_kit_top.png")
    bottom(rng).save(BLOCK / "prefab_kit_bottom.png")
    print("wrote prefab kit textures to", BLOCK)


if __name__ == "__main__":
    main()

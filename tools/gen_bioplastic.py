#!/usr/bin/env python3
"""The bioplastic item icon: a folded, translucent pale-green sheet.

    py -3.11 tools/gen_bioplastic.py

Uses the palette of tools/gen_textures.py. Writes textures/item/bioplastic.png.
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

SHEET = (176, 222, 150, 210)
SHEET_LIGHT = (214, 244, 192, 220)
SHEET_DARK = (112, 168, 96, 230)
EDGE = (70, 118, 64, 255)


def bioplastic(rng: random.Random):
    img = g.new_image()
    # A sheet folded over itself: the back leaf, then the front leaf, offset down and right.
    for y in range(2, 11):
        for x in range(2, 12):
            edge = x in (2, 11) or y in (2, 10)
            img.putpixel((x, y), EDGE if edge else SHEET_DARK)
    for y in range(5, 14):
        for x in range(4, 14):
            edge = x in (4, 13) or y in (5, 13)
            colour = EDGE if edge else (SHEET_LIGHT if (x + y) % 5 == 0 else SHEET)
            if not edge and rng.random() < 0.08:
                colour = SHEET_LIGHT
            img.putpixel((x, y), colour)
    # A highlight along the fold.
    for x in range(5, 13):
        img.putpixel((x, 6), SHEET_LIGHT)
    return img


def main():
    g.ITEM_OUT_DIR.mkdir(parents=True, exist_ok=True)
    bioplastic(random.Random("redplanet:item:bioplastic")).save(g.ITEM_OUT_DIR / "bioplastic.png", optimize=True)
    print("bioplastic icon written")


if __name__ == "__main__":
    main()

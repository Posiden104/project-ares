#!/usr/bin/env python3
"""Textures for the pressure door: the ship door with a pressure dial on its upper half and a hazard
band across its lower half.

    py -3.11 tools/gen_pressure_door.py

Uses the ship door's own drawing in tools/gen_textures.py. Writes textures/block/pressure_door_top.png,
pressure_door_bottom.png and textures/item/pressure_door.png.
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

HAZ_Y = (232, 184, 40, 255)
HAZ_K = (32, 32, 35, 255)
RIM = (58, 62, 68, 255)
FACE = (214, 220, 206, 255)
NEEDLE = (200, 50, 40, 255)
GREEN = (90, 200, 110, 255)


def top(rng: random.Random):
    img = g.bulkhead_door_top(rng)
    # A round dial, centre (8, 9), radius 3: rim, face, a green safe arc and a red needle.
    for y in range(5, 14):
        for x in range(4, 13):
            d = ((x - 8) ** 2 + (y - 9) ** 2) ** 0.5
            if d <= 3.6:
                img.putpixel((x, y), RIM if d > 2.6 else FACE)
    for x, y in ((6, 8), (6, 7), (7, 7)):
        img.putpixel((x, y), GREEN)
    for x, y in ((8, 9), (9, 8), (10, 7)):
        img.putpixel((x, y), NEEDLE)
    return img


def bottom(rng: random.Random):
    img = g.ship_door_bottom(rng)
    # Hazard stripes along the kick plate.
    for y in range(11, 14):
        for x in range(1, 15):
            img.putpixel((x, y), HAZ_Y if ((x + y) // 2) % 2 == 0 else HAZ_K)
    return img


def main():
    top(random.Random("redplanet:pressure_door_top")).save(g.OUT_DIR / "pressure_door_top.png", optimize=True)
    bottom(random.Random("redplanet:pressure_door_bottom")).save(g.OUT_DIR / "pressure_door_bottom.png", optimize=True)
    g.ITEM_OUT_DIR.mkdir(parents=True, exist_ok=True)
    g._door_item(top, bottom, "pressure_door")(random.Random("redplanet:item:pressure_door")).save(
        g.ITEM_OUT_DIR / "pressure_door.png", optimize=True)
    print("pressure door textures written")


if __name__ == "__main__":
    main()

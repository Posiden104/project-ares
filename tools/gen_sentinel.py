#!/usr/bin/env python3
"""Textures for R6 (Sentinel): its dust, rock and wolframite ore, tungsten and triad alloy, and the tier 3 ship's
parts.

Uses gen_vanguard.py's recolouring, so the second moon matches the first in style but pale and warm instead of
grey. The triad parts are the tier 1 part icons with their white turned dark violet-grey and their red turned
orange, as the ship's entity texture is (gen_rocket.py). Fixed seeds, so re-running gives the same files.

    py -3.11 tools/gen_sentinel.py
"""

from __future__ import annotations

import colorsys
import random

from PIL import Image

import gen_textures as gt
from gen_vanguard import BLOCKS, ITEMS, ore, tint


def rng(name: str) -> random.Random:
    return random.Random(f"redplanet:sentinel:{name}")


def triad(img: Image.Image) -> Image.Image:
    """Tier 1 to tier 3: reds turn orange, whites and light greys turn triad alloy's dark violet-grey."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.35 and (h < 0.06 or h > 0.94):
                nr, ng, nb = colorsys.hsv_to_rgb(0.08, s, min(1.0, v * 1.2))
                px[x, y] = (int(nr * 255), int(ng * 255), int(nb * 255), a)
            elif s < 0.15 and v > 0.45:
                px[x, y] = (int(r * 0.47), int(g * 0.45), int(b * 0.56), a)
    return out


def sentinel_rock() -> Image.Image:
    return tint(gt.rust_stone(random.Random("redplanet:rust_stone")), (118, 108, 98), (178, 168, 154))


def sentinel_dust() -> Image.Image:
    """Nearly flat: fine powder, with a few darker grains."""
    img = tint(gt.regolith(random.Random("redplanet:regolith")), (186, 174, 156), (218, 208, 190))
    r = rng("dust")
    for _ in range(7):
        img.putpixel((r.randrange(16), r.randrange(16)), (168, 156, 138, 255))
    return img


def heat_shield() -> Image.Image:
    """A dished shield of black tiles in a triad rim."""
    img = gt.new_image()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d > 7.6:
                continue
            if d > 6.4:
                colour = (112, 106, 128, 255) if x + y < 15 else (78, 74, 92, 255)
            elif (x + (y // 3 % 2) * 2) % 4 == 0 or y % 3 == 0:
                colour = (24, 24, 28, 255)
            else:
                shade = 62 - int(d * 3) + (8 if x + y < 14 else 0)
                colour = (shade, shade, shade + 5, 255)
            img.putpixel((x, y), colour)
    return img


def nuclear_engine() -> Image.Image:
    """The tier 1 engine icon in triad colours, its core glowing uranium green."""
    img = triad(Image.open(ITEMS / "rocket_engine.png").convert("RGBA"))
    solid = [(x, y) for y in range(16) for x in range(16) if img.getpixel((x, y))[3]]
    cx = sum(x for x, _ in solid) // len(solid)
    cy = sum(y for _, y in solid) // len(solid)
    for dy in range(-2, 2):
        for dx in range(-1, 2):
            if (cx + dx, cy + dy) in solid:
                img.putpixel((cx + dx, cy + dy), (156, 240, 110, 255) if dx == 0 else (80, 168, 60, 255))
    return img


def main() -> None:
    wolframite = ore(sentinel_rock(), rng("wolframite"), (46, 42, 48, 255), (26, 24, 30, 255), (136, 128, 150, 255),
                     gt.ORE_CENTRES)
    for name, img in {"sentinel_rock": sentinel_rock(), "sentinel_dust": sentinel_dust(), "wolframite_ore": wolframite}.items():
        img.save(BLOCKS / f"{name}.png", optimize=True)
        print("wrote block/" + name + ".png")

    ingot = Image.open(ITEMS / "titanium_ingot.png").convert("RGBA")
    raw = Image.open(ITEMS / "raw_titanium.png").convert("RGBA")
    items = {
        "raw_tungsten": tint(raw, (26, 24, 30), (126, 120, 138)),
        "tungsten_ingot": tint(ingot, (34, 36, 42), (148, 152, 164)),
        "triad_alloy_ingot": tint(ingot, (52, 44, 72), (190, 178, 222)),
        "heat_shield": heat_shield(),
        "nuclear_methane_engine": nuclear_engine(),
    }
    for part, name in (("nose_cone", "triad_nose_cone"), ("rocket_fuel_tank", "triad_fuel_tank"),
                       ("rocket_fins", "triad_fins"), ("flight_computer", "interplanetary_flight_computer"),
                       ("rocket", "tier_3_rocket")):
        items[name] = triad(Image.open(ITEMS / f"{part}.png").convert("RGBA"))
    for name, img in items.items():
        img.save(ITEMS / f"{name}.png", optimize=True)
        print("wrote item/" + name + ".png")


if __name__ == "__main__":
    main()

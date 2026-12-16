#!/usr/bin/env python3
"""The rockets' entity textures: tiers 1 and 2 on one layout, the tier 3 ship on its own.

    py -3.11 tools/gen_rocket.py

Needs Pillow. The box list must match the texture offsets and sizes in
src/main/java/com/redplanet/client/RocketModel.java: each box is painted by face, where vanilla's cube
unwrap puts it. White hull with red bands, a red stepped nose, red fins, a gunmetal engine bell, and a
plume that is drawn translucent and full bright.
"""
from __future__ import annotations

import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/entity/rocket.png"

HULL = (232, 234, 236, 255)
HULL_LIGHT = (246, 247, 248, 255)
HULL_DARK = (204, 208, 212, 255)
SEAM = (176, 181, 186, 255)
RIVET = (150, 156, 162, 255)
RED = (196, 44, 36, 255)
RED_LIGHT = (222, 70, 56, 255)
RED_DARK = (150, 30, 26, 255)
GLASS = (22, 30, 40, 255)
GLASS_GLINT = (120, 180, 220, 255)
FRAME = (90, 96, 104, 255)
METAL = (78, 82, 88, 255)
METAL_LIGHT = (110, 116, 124, 255)
METAL_DARK = (48, 51, 56, 255)
SOOT = (36, 34, 34, 255)
HOT = (255, 150, 60, 255)
HAZARD = (230, 180, 40, 255)

rng = random.Random(5051)


def faces(u, v, w, h, d):
    return {
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
        "side_a": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "side_b": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
    }


SIDES = ("side_a", "north", "side_b", "south")


def fill(im, x, y, w, h, c):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            im.putpixel((xx, yy), c)


def speckle(im, x, y, w, h, colours, chance):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            if rng.random() < chance:
                im.putpixel((xx, yy), rng.choice(colours))


def shaded(im, x, y, w, h, base, light, dark, chance=0.08):
    fill(im, x, y, w, h, base)
    speckle(im, x, y, w, h, [light, dark], chance)


def body(im):
    f = faces(0, 0, 20, 48, 20)
    for name, (x, y, w, h) in f.items():
        shaded(im, x, y, w, h, HULL, HULL_LIGHT, HULL_DARK)
    for name in SIDES:
        x, y, w, h = f[name]
        # Panel seams every 12 rows, rivets along them, and a shadow line down the right edge.
        for row in (12, 24, 36):
            for xx in range(w):
                im.putpixel((x + xx, y + row), SEAM)
                if xx % 4 == 1:
                    im.putpixel((x + xx, y + row + 1), RIVET)
        for yy in range(h):
            im.putpixel((x + w - 1, y + yy), HULL_DARK)
        # Red bands near the top and the bottom.
        for top, size in ((2, 4), (42, 3)):
            fill(im, x, y + top, w, size, RED)
            for xx in range(w):
                im.putpixel((x + xx, y + top), RED_LIGHT)
                im.putpixel((x + xx, y + top + size - 1), RED_DARK)
        # A soot line just above the bottom edge.
        for xx in range(w):
            if rng.random() < 0.6:
                im.putpixel((x + xx, y + h - 1), SEAM)
    # The window and the hatch, on the face toward -z.
    x, y, w, h = f["north"]
    fill(im, x + 5, y + 8, 10, 9, FRAME)
    fill(im, x + 6, y + 9, 8, 7, GLASS)
    for i in range(3):
        im.putpixel((x + 7 + i, y + 10 + i), GLASS_GLINT)
    im.putpixel((x + 12, y + 10), GLASS_GLINT)
    # Hatch outline below the window.
    for yy in range(19, 34):
        im.putpixel((x + 5, y + yy), SEAM)
        im.putpixel((x + 14, y + yy), SEAM)
    for xx in range(5, 15):
        im.putpixel((x + xx, y + 19), SEAM)
        im.putpixel((x + xx, y + 33), SEAM)
    im.putpixel((x + 13, y + 26), FRAME)
    # A small hazard stripe on the opposite side, over the fuel port.
    x, y, w, h = f["south"]
    for xx in range(6, 14):
        for yy in range(30, 33):
            im.putpixel((x + xx, y + yy), HAZARD if (xx + yy) % 4 < 2 else METAL_DARK)
    fill(im, x + 8, y + 26, 4, 3, METAL)


def nose(im, u, v, w, h, d, base, light, dark):
    for x, y, fw, fh in faces(u, v, w, h, d).values():
        shaded(im, x, y, fw, fh, base, light, dark, 0.1)
    for name in SIDES:
        x, y, fw, fh = faces(u, v, w, h, d)[name]
        for xx in range(fw):
            im.putpixel((x + xx, y + fh - 1), dark)
        for yy in range(fh):
            im.putpixel((x + fw - 1, y + yy), dark)


def fin(im, u, v, w, h, d):
    f = faces(u, v, w, h, d)
    for x, y, fw, fh in f.values():
        shaded(im, x, y, fw, fh, RED, RED_LIGHT, RED_DARK, 0.1)
    for name in SIDES:
        x, y, fw, fh = f[name]
        for xx in range(fw):
            im.putpixel((x + xx, y), RED_LIGHT)
            im.putpixel((x + xx, y + fh - 1), SOOT)
            if fh > 3:
                im.putpixel((x + xx, y + fh - 2), RED_DARK)


def engine(im):
    f = faces(40, 92, 10, 4, 10)
    for x, y, w, h in f.values():
        shaded(im, x, y, w, h, METAL, METAL_LIGHT, METAL_DARK, 0.15)
    f = faces(0, 106, 14, 2, 14)
    for name, (x, y, w, h) in f.items():
        shaded(im, x, y, w, h, METAL_DARK, METAL, SOOT, 0.2)
    # The nozzle's mouth, glowing faintly.
    x, y, w, h = f["down"]
    fill(im, x + 2, y + 2, w - 4, h - 4, SOOT)
    fill(im, x + 4, y + 4, w - 8, h - 8, (120, 50, 24, 255))
    fill(im, x + 5, y + 5, w - 10, h - 10, HOT)


def flame(im):
    f = faces(80, 34, 10, 22, 10)
    for name in SIDES:
        x, y, w, h = f[name]
        for yy in range(h):
            t = yy / (h - 1)
            # White-yellow at the nozzle, through orange, to clear at the tail.
            r = 255
            g = int(240 - 150 * t)
            b = int(180 * (1 - t) ** 2)
            a = int(235 * (1 - t) ** 1.4)
            for xx in range(w):
                edge = min(xx, w - 1 - xx)
                fade = 1.0 if edge >= 2 else 0.55 + 0.2 * edge
                jitter = rng.uniform(0.85, 1.0)
                im.putpixel((x + xx, y + yy), (r, max(0, int(g * jitter)), b, int(a * fade)))
    for name in ("up", "down"):
        x, y, w, h = f[name]
        fill(im, x, y, w, h, (255, 200, 120, 160 if name == "up" else 0))


def draw() -> Image.Image:
    im = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    body(im)
    nose(im, 0, 68, 16, 8, 16, RED, RED_LIGHT, RED_DARK)
    nose(im, 64, 68, 12, 7, 12, HULL, HULL_LIGHT, HULL_DARK)
    nose(im, 0, 92, 8, 6, 8, RED, RED_LIGHT, RED_DARK)
    nose(im, 32, 92, 2, 5, 2, METAL, METAL_LIGHT, METAL_DARK)
    fin(im, 80, 0, 2, 24, 10)
    fin(im, 104, 0, 10, 24, 2)
    engine(im)
    flame(im)
    return im


# Tier 2 (R5): the same rocket in nitinol, a pale gold-grey, with blue bands where tier 1 has red.
TIER_2 = {
    "HULL": (214, 206, 184, 255), "HULL_LIGHT": (230, 224, 206, 255), "HULL_DARK": (184, 176, 156, 255),
    "SEAM": (156, 150, 132, 255), "RIVET": (132, 126, 110, 255),
    "RED": (44, 92, 176, 255), "RED_LIGHT": (70, 122, 206, 255), "RED_DARK": (28, 62, 128, 255),
}


# Tier 3 (R6), the ship: dark triad alloy with orange bands, over a black tungsten heat shield.
TIER_3 = {
    "HULL": (98, 94, 112, 255), "HULL_LIGHT": (116, 112, 132, 255), "HULL_DARK": (78, 74, 92, 255),
    "SEAM": (58, 55, 70, 255), "RIVET": (138, 132, 154, 255),
    "RED": (222, 116, 34, 255), "RED_LIGHT": (244, 148, 62, 255), "RED_DARK": (164, 78, 20, 255),
}
TILE = (34, 34, 38, 255)
TILE_LIGHT = (50, 50, 56, 255)
GLOW = (120, 232, 96, 255)


def ship() -> Image.Image:
    """The ship's own sheet, 256x256. Boxes as in RocketModel.createShipLayer."""
    im = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    f = faces(0, 0, 32, 64, 32)
    for x, y, w, h in f.values():
        shaded(im, x, y, w, h, HULL, HULL_LIGHT, HULL_DARK, 0.06)
    for name in SIDES:
        x, y, w, h = f[name]
        for row in (16, 32, 48):
            for xx in range(w):
                im.putpixel((x + xx, y + row), SEAM)
                if xx % 4 == 1:
                    im.putpixel((x + xx, y + row + 1), RIVET)
        for col in (0, w // 2, w - 1):
            for yy in range(h):
                im.putpixel((x + col, y + yy), SEAM)
        for top, size in ((3, 4), (56, 3)):
            fill(im, x, y + top, w, size, RED)
            for xx in range(w):
                im.putpixel((x + xx, y + top), RED_LIGHT)
                im.putpixel((x + xx, y + top + size - 1), RED_DARK)
    # Two windows and the hatch, on the face toward -z.
    x, y, w, h = f["north"]
    for left in (6, 18):
        fill(im, x + left, y + 10, 8, 10, FRAME)
        fill(im, x + left + 1, y + 11, 6, 8, GLASS)
        for i in range(3):
            im.putpixel((x + left + 2 + i, y + 12 + i), GLASS_GLINT)
    fill(im, x + 10, y + 26, 12, 22, HULL_DARK)
    for yy in range(26, 48):
        im.putpixel((x + 10, y + yy), SEAM)
        im.putpixel((x + 21, y + yy), SEAM)
    for xx in range(10, 22):
        im.putpixel((x + xx, y + 26), SEAM)
        im.putpixel((x + xx, y + 47), SEAM)
    fill(im, x + 18, y + 36, 2, 3, HAZARD)
    # The methane port, on the far side.
    x, y, w, h = f["south"]
    for xx in range(9, 23):
        for yy in range(38, 42):
            im.putpixel((x + xx, y + yy), HAZARD if (xx + yy) % 4 < 2 else METAL_DARK)
    fill(im, x + 13, y + 32, 6, 5, METAL)

    nose(im, 128, 0, 26, 12, 26, HULL, HULL_LIGHT, HULL_DARK)
    nose(im, 128, 40, 18, 12, 18, RED, RED_LIGHT, RED_DARK)
    nose(im, 128, 72, 10, 10, 10, HULL, HULL_LIGHT, HULL_DARK)
    nose(im, 168, 72, 2, 12, 2, METAL, METAL_LIGHT, METAL_DARK)

    # The heat shield: staggered black tiles.
    for x, y, w, h in faces(0, 98, 36, 4, 36).values():
        for yy in range(h):
            for xx in range(w):
                gap = yy % 4 == 3 or (xx + (yy // 4 % 2) * 3) % 6 == 5
                im.putpixel((x + xx, y + yy), SOOT if gap else TILE if rng.random() < 0.8 else TILE_LIGHT)
    # The reactor under it, its core showing green through the ribs.
    f = faces(0, 140, 16, 8, 16)
    for name, (x, y, w, h) in f.items():
        shaded(im, x, y, w, h, METAL, METAL_LIGHT, METAL_DARK, 0.15)
        if name in SIDES:
            for xx in range(1, w - 1, 3):
                for yy in range(2, h - 2):
                    im.putpixel((x + xx, y + yy), GLOW)
    f = faces(64, 140, 22, 6, 22)
    for name, (x, y, w, h) in f.items():
        shaded(im, x, y, w, h, METAL_DARK, METAL, SOOT, 0.2)
    x, y, w, h = f["down"]
    fill(im, x + 2, y + 2, w - 4, h - 4, SOOT)
    fill(im, x + 5, y + 5, w - 10, h - 10, (40, 90, 110, 255))
    fill(im, x + 8, y + 8, w - 16, h - 16, (180, 240, 255, 255))

    fin(im, 160, 100, 3, 40, 16)
    fin(im, 200, 100, 16, 40, 3)

    # The plume: blue-white, from heated methane rather than a fire.
    f = faces(0, 176, 16, 40, 16)
    for name in SIDES:
        x, y, w, h = f[name]
        for yy in range(h):
            t = yy / (h - 1)
            for xx in range(w):
                fade = min(1.0, 0.45 + 0.18 * min(xx, w - 1 - xx))
                jitter = rng.uniform(0.85, 1.0)
                im.putpixel((x + xx, y + yy), (int(200 * (1 - t) * jitter) + 40, int((240 - 90 * t) * jitter), 255,
                                               int(225 * (1 - t) ** 1.4 * fade)))
    x, y, w, h = f["up"]
    fill(im, x, y, w, h, (180, 230, 255, 160))

    # Re-entry: fire wrapped round the heat shield, orange-hot below and fading out up the hull.
    f = faces(64, 176, 38, 33, 38)
    for name in SIDES:
        x, y, w, h = f[name]
        tongues = [rng.uniform(0.55, 1.0) for _ in range(w // 2 + 1)]
        for yy in range(h):
            for xx in range(w):
                heat = max(0.0, 1 - (h - 1 - yy) / (h * tongues[xx // 2]))
                im.putpixel((x + xx, y + yy), (255, int(70 + 110 * heat), int(10 + 50 * heat ** 3), int(235 * heat)))
    x, y, w, h = f["down"]
    fill(im, x, y, w, h, (255, 140, 30, 235))
    fill(im, x + 6, y + 6, w - 12, h - 12, (255, 190, 70, 240))
    return im


def main() -> None:
    im = draw()
    OUT.parent.mkdir(parents=True, exist_ok=True)
    im.save(OUT)
    print("wrote", OUT)
    tier_1 = {name: globals()[name] for name in TIER_2}
    globals().update(TIER_2)
    tier_2 = draw()
    globals().update(tier_1)
    out_2 = OUT.with_name("rocket_tier_2.png")
    tier_2.save(out_2)
    print("wrote", out_2)
    globals().update(TIER_3)
    tier_3 = ship()
    globals().update(tier_1)
    out_3 = OUT.with_name("rocket_tier_3.png")
    tier_3.save(out_3)
    print("wrote", out_3)
    # A 4x preview for checking by eye.
    im.resize((512, 512), Image.NEAREST).save(Path(__file__).resolve().parent.parent / "build" / "rocket_texture_preview.png")


if __name__ == "__main__":
    main()

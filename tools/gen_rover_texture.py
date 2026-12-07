#!/usr/bin/env python3
"""Textures for the rover (docs/rover.md): the entity texture, the item icon and the charging pad.

    py -3.11 tools/gen_rover_texture.py

Needs Pillow. The box list below must match the texture offsets and sizes in
src/main/java/com/redplanet/client/RoverModel.java: each box is painted by face, where vanilla's
cube unwrap puts it. The rover is drawn as a dune buggy: orange body, gunmetal tube cage, knobbly
tyres.
"""
from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures"
ENTITY = ROOT / "entity"
ITEM = ROOT / "item"
BLOCK = ROOT / "block"

METAL_LIGHT = (206, 211, 215, 255)
METAL_DARK = (122, 129, 136, 255)
DECK = (70, 74, 79, 255)
DECK_LIGHT = (92, 97, 103, 255)
DECK_DARK = (52, 55, 59, 255)
TYRE = (38, 39, 42, 255)
TYRE_LIGHT = (72, 74, 78, 255)
HUB = (168, 174, 180, 255)
HUB_DARK = (100, 106, 112, 255)
GOLD = (214, 170, 64, 255)
GOLD_DARK = (168, 126, 40, 255)
HAZARD = (222, 176, 40, 255)
HAZARD_DARK = (34, 34, 36, 255)
CASING = (58, 62, 68, 255)
CASING_LIGHT = (86, 92, 100, 255)
TANK = (226, 230, 234, 255)
TANK_SHADE = (188, 194, 200, 255)
TANK_BAND = (70, 150, 210, 255)
SCREEN = (14, 20, 18, 255)
SCREEN_GREEN = (110, 230, 140, 255)
SCREEN_AMBER = (240, 170, 60, 255)
LENS = (255, 246, 200, 255)
AMBER = (255, 190, 70, 255)
BODY = (226, 110, 36, 255)
BODY_LIGHT = (246, 142, 62, 255)
BODY_DARK = (176, 78, 24, 255)
STRIPE = (32, 32, 35, 255)
TUBE = (70, 76, 84, 255)
TUBE_LIGHT = (112, 120, 130, 255)
TUBE_DARK = (44, 48, 53, 255)
BUCKET = (40, 42, 46, 255)
BUCKET_LIGHT = (62, 65, 70, 255)
CLEAR = (0, 0, 0, 0)

rng = random.Random(7741)


def fill(im, x, y, w, h, c):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            im.putpixel((xx, yy), c)


def speckle(im, x, y, w, h, colours, chance):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            if rng.random() < chance:
                im.putpixel((xx, yy), rng.choice(colours))


def faces(u, v, w, h, d):
    """Where vanilla's cube unwrap puts each face: (x, y, width, height)."""
    return {
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
        "side_a": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "side_b": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
    }


def plain_box(im, u, v, w, h, d, base, light, dark, chance=0.12):
    for x, y, fw, fh in faces(u, v, w, h, d).values():
        fill(im, x, y, fw, fh, base)
        speckle(im, x, y, fw, fh, [light, dark], chance)


def edge(im, x, y, w, h, light, dark):
    for xx in range(x, x + w):
        im.putpixel((xx, y), light)
        im.putpixel((xx, y + h - 1), dark)


def tube_box(im, u, v, w, h, d):
    """A painted tube: light down one edge, dark down the other, on every face."""
    for x, y, fw, fh in faces(u, v, w, h, d).values():
        fill(im, x, y, fw, fh, TUBE)
        if fw < 2 or fh < 2:
            continue
        if fh >= fw:
            for i in range(fh):
                im.putpixel((x, y + i), TUBE_LIGHT)
                im.putpixel((x + fw - 1, y + i), TUBE_DARK)
        else:
            for i in range(fw):
                im.putpixel((x + i, y), TUBE_LIGHT)
                im.putpixel((x + i, y + fh - 1), TUBE_DARK)


def knobbly_tyre(im, u, v, w, h, d):
    """Black rubber with staggered knobs on the tread, and a five-bolt hub on each side."""
    f = faces(u, v, w, h, d)
    for name in ("up", "down", "north", "south"):
        x, y, fw, fh = f[name]
        fill(im, x, y, fw, fh, TYRE)
        along, across = (fh, fw) if fh >= fw else (fw, fh)
        for i in range(0, along, 2):
            # Each band of knobs is offset from the last, as on an off-road tyre.
            start = 0 if (i // 2) % 2 == 0 else 1
            for j in range(start, across, 2):
                px, py = (x + j, y + i) if fh >= fw else (x + i, y + j)
                im.putpixel((px, py), TYRE_LIGHT)
    for name in ("side_a", "side_b"):
        x, y, fw, fh = f[name]
        fill(im, x, y, fw, fh, TYRE)
        c = (fw - 1) / 2.0
        for yy in range(fh):
            for xx in range(fw):
                r = math.hypot(xx - c, yy - c)
                if r < c - 1.4:
                    im.putpixel((x + xx, y + yy), HUB if r > 1.2 else HUB_DARK)
                elif r < c - 0.6:
                    im.putpixel((x + xx, y + yy), TYRE_LIGHT)
        for k in range(5):
            angle = k * 2 * math.pi / 5
            bx = round(c + math.cos(angle) * (c - 3.4))
            by = round(c + math.sin(angle) * (c - 3.4))
            im.putpixel((x + bx, y + by), HUB_DARK)
        # One spoke mark, so the wheel can be seen turning.
        for k in range(2, int(c)):
            im.putpixel((x + round(c) + k - 1, y + round(c)), TUBE_DARK)


def entity_texture():
    im = Image.new("RGBA", (256, 128), CLEAR)

    # Tub 20x6x36 at (0, 0): orange sides with a black stripe, a dark deck, a darker floor.
    f = faces(0, 0, 20, 6, 36)
    plain_box(im, 0, 0, 20, 6, 36, BODY, BODY_LIGHT, BODY_DARK, 0.06)
    x, y, w, h = f["up"]
    fill(im, x, y, w, h, DECK)
    speckle(im, x, y, w, h, [DECK_LIGHT, DECK_DARK], 0.15)
    x, y, w, h = f["down"]
    fill(im, x, y, w, h, DECK_DARK)
    for name in ("side_a", "side_b", "north", "south"):
        x, y, w, h = f[name]
        edge(im, x, y, w, h, BODY_LIGHT, BODY_DARK)
    for name in ("side_a", "side_b"):
        x, y, w, h = f[name]
        for xx in range(x, x + w):
            im.putpixel((xx, y + 2), STRIPE)
            im.putpixel((xx, y + 3), STRIPE)

    # Fenders: rear 9x1x15 at (0, 80) with its side plate 1x3x15 at (100, 80), front 8x1x13 at
    # (50, 80). Orange, a dark lip.
    for box in ((0, 80, 9, 1, 15), (50, 80, 8, 1, 13), (100, 80, 1, 3, 15)):
        plain_box(im, *box, BODY, BODY_LIGHT, BODY_DARK, 0.08)
        x, y, w, h = faces(*box)["up"]
        edge(im, x, y, w, h, BODY_LIGHT, BODY_DARK)

    # Nose 16x2x10 at (182, 0): orange bonnet with twin racing stripes, a grille along the front.
    f = faces(182, 0, 16, 2, 10)
    plain_box(im, 182, 0, 16, 2, 10, BODY, BODY_LIGHT, BODY_DARK, 0.06)
    x, y, w, h = f["up"]
    for yy in range(y, y + h):
        for xx in (x + 5, x + 6, x + 9, x + 10):
            im.putpixel((xx, yy), STRIPE)
    x, y, w, h = f["north"]
    for xx in range(x, x + w):
        im.putpixel((xx, y), BODY_LIGHT)
        im.putpixel((xx, y + 1), STRIPE if xx % 2 else BODY_DARK)

    # Tyres: rear 5x14x14 at (112, 0), front 4x12x12 at (150, 0).
    knobbly_tyre(im, 112, 0, 5, 14, 14)
    knobbly_tyre(im, 150, 0, 4, 12, 12)

    # Bucket seats: base 8x3x8 at (182, 12), back 8x10x2 at (214, 12). Black, orange piping.
    for box in ((182, 12, 8, 3, 8), (214, 12, 8, 10, 2)):
        plain_box(im, *box, BUCKET, BUCKET_LIGHT, DECK_DARK, 0.12)
        for name in ("up", "north", "south"):
            x, y, fw, fh = faces(*box)[name]
            for xx in range(x, x + fw):
                im.putpixel((xx, y), BODY)
            for yy in range(y, y + fh):
                im.putpixel((x, yy), BODY)
                im.putpixel((x + fw - 1, yy), BODY)
    x, y, w, h = faces(214, 12, 8, 10, 2)["south"]
    for yy in range(y + 2, y + h - 1, 3):
        for xx in range(x + 2, x + w - 2):
            im.putpixel((xx, yy), BUCKET_LIGHT)

    # Cage and bars: hoop and braces 2x26x2 at (234, 0), pillars 2x25x2 at (242, 0), roof bars
    # 2x2x14 at (0, 44), cross bars 22x2x2 at (40, 44), bull bar posts 2x8x2 at (206, 40), bull bar
    # 20x2x2 at (44, 64), light bar 16x2x2 at (0, 64).
    for box in ((234, 0, 2, 26, 2), (242, 0, 2, 25, 2), (0, 44, 2, 2, 14), (40, 44, 22, 2, 2),
                (206, 40, 2, 8, 2), (44, 64, 20, 2, 2), (0, 64, 16, 2, 2)):
        tube_box(im, *box)
    # Antenna 1x24x1 at (160, 64).
    plain_box(im, 160, 64, 1, 24, 1, TUBE_DARK, TUBE_LIGHT, TUBE_DARK, 0.2)

    # Lamps 3x2x1 at (90, 64): a bright lens on the front, amber corners.
    plain_box(im, 90, 64, 3, 2, 1, TUBE_DARK, TUBE, TUBE_DARK, 0.0)
    x, y, w, h = faces(90, 64, 3, 2, 1)["north"]
    fill(im, x, y, w, h, LENS)
    im.putpixel((x, y + h - 1), AMBER)
    im.putpixel((x + w - 1, y + h - 1), AMBER)

    # Steering wheel 6x6x1 at (100, 64): a black rim round a grey boss, open between.
    plain_box(im, 100, 64, 6, 6, 1, BUCKET, BUCKET_LIGHT, BUCKET, 0.0)
    for name in ("north", "south"):
        x, y, w, h = faces(100, 64, 6, 6, 1)[name]
        fill(im, x + 1, y + 1, w - 2, h - 2, CLEAR)
        fill(im, x + 2, y + 2, 2, 2, HUB)
        im.putpixel((x + 1, y + 3), BUCKET)
        im.putpixel((x + 4, y + 3), BUCKET)

    # Dash 18x4x3 at (116, 64): screen and dials facing the riders (south), orange to the front.
    f = faces(116, 64, 18, 4, 3)
    plain_box(im, 116, 64, 18, 4, 3, CASING, CASING_LIGHT, DECK_DARK, 0.1)
    x, y, w, h = f["south"]
    fill(im, x + 1, y + 1, 7, 2, SCREEN)
    for xx in range(x + 2, x + 7):
        im.putpixel((xx, y + 1 + (xx % 2)), SCREEN_GREEN)
    fill(im, x + 10, y + 1, 2, 2, SCREEN_AMBER)
    fill(im, x + 13, y + 1, 2, 2, SCREEN_GREEN)
    x, y, w, h = f["north"]
    fill(im, x, y, w, h, BODY)
    edge(im, x, y, w, h, BODY_LIGHT, BODY_DARK)

    # Battery 16x6x8 at (120, 40): dark casing with cooling fins, gold foil top, charge pips.
    f = faces(120, 40, 16, 6, 8)
    plain_box(im, 120, 40, 16, 6, 8, CASING, CASING_LIGHT, DECK_DARK, 0.08)
    for name in ("side_a", "side_b", "south", "north"):
        x, y, w, h = f[name]
        for xx in range(x, x + w, 2):
            for yy in range(y + 1, y + h - 1):
                im.putpixel((xx, yy), DECK_DARK)
    x, y, w, h = f["south"]
    for i in range(4):
        fill(im, x + 3 + i * 3, y + h - 2, 2, 1, SCREEN_GREEN)
    x, y, w, h = f["up"]
    fill(im, x + 1, y + 1, w - 2, h - 2, GOLD)
    speckle(im, x + 1, y + 1, w - 2, h - 2, [GOLD_DARK], 0.25)

    # Air tank 14x5x5 at (168, 40): white with blue bands, end caps.
    f = faces(168, 40, 14, 5, 5)
    plain_box(im, 168, 40, 14, 5, 5, TANK, TANK, TANK_SHADE, 0.05)
    for name in ("north", "south", "up", "down"):
        x, y, w, h = f[name]
        for yy in range(y, y + h):
            im.putpixel((x + 2, yy), TANK_BAND)
            im.putpixel((x + w - 3, yy), TANK_BAND)
    for name in ("side_a", "side_b"):
        x, y, w, h = f[name]
        fill(im, x + 1, y + 1, w - 2, h - 2, METAL_DARK)
        im.putpixel((x + 2, y + 2), METAL_LIGHT)

    # Flag 5x3x1 at (166, 64): orange and black chequers.
    for x, y, w, h in faces(166, 64, 5, 3, 1).values():
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                im.putpixel((xx, yy), STRIPE if (xx + yy) % 2 == 0 else BODY)

    ENTITY.mkdir(parents=True, exist_ok=True)
    im.save(ENTITY / "rover.png")


def item_icon():
    """A side view of the buggy facing left: small front wheel, big back wheel, cage, orange body."""
    im = Image.new("RGBA", (16, 16), CLEAR)
    # Cage: hoop at the back, pillar leaning back from the front, roof bar, whip and flag.
    for yy in range(3, 9):
        im.putpixel((10, yy), TUBE)
    for xx, yy in ((5, 4), (5, 5), (6, 6), (6, 7), (6, 8)):
        im.putpixel((xx, yy), TUBE)
    for xx in range(5, 11):
        im.putpixel((xx, 3), TUBE_LIGHT)
    for yy in range(0, 3):
        im.putpixel((11, yy), TUBE_DARK)
    im.putpixel((12, 0), BODY)
    im.putpixel((12, 1), STRIPE)
    # Seat.
    fill(im, 8, 7, 2, 2, BUCKET)
    im.putpixel((9, 5), BUCKET)
    im.putpixel((9, 6), BUCKET)
    # Body: tub, sloped nose, headlight, rear deck.
    fill(im, 3, 9, 11, 2, BODY)
    for xx in range(3, 14):
        im.putpixel((xx, 9), BODY_LIGHT)
    im.putpixel((2, 10), BODY)
    im.putpixel((1, 10), LENS)
    fill(im, 11, 8, 3, 1, CASING)
    for xx in range(4, 13):
        if xx % 3 == 0:
            im.putpixel((xx, 10), STRIPE)
    # Wheels: small front, big back.
    for cx, cy, r in ((4.0, 12.5, 2.6), (12.0, 12.0, 3.2)):
        for yy in range(16):
            for xx in range(16):
                d = math.hypot(xx - cx + 0.5, yy - cy + 0.5)
                if d < 1.1:
                    im.putpixel((xx, yy), HUB)
                elif d < r:
                    im.putpixel((xx, yy), TYRE if (xx + yy) % 2 else TYRE_LIGHT)
    ITEM.mkdir(parents=True, exist_ok=True)
    im.save(ITEM / "rover.png")


def pad_textures():
    def top(lit: bool) -> Image.Image:
        im = Image.new("RGBA", (16, 16), DECK)
        speckle(im, 0, 0, 16, 16, [DECK_LIGHT, DECK_DARK], 0.12)
        for i in range(16):
            for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
                im.putpixel((x, y), HAZARD if (i // 2) % 2 == 0 else HAZARD_DARK)
        strip = (120, 230, 250, 255) if lit else (150, 90, 50, 255)
        strip_dark = (70, 170, 210, 255) if lit else (110, 62, 34, 255)
        for x in (4, 11):
            for y in range(3, 13):
                im.putpixel((x, y), strip)
                im.putpixel((x + 1, y), strip_dark)
        for x in range(7, 9):
            for y in range(6, 10):
                im.putpixel((x, y), (90, 220, 140, 255) if lit else CASING_LIGHT)
        return im

    side = Image.new("RGBA", (16, 16), CASING)
    speckle(side, 0, 0, 16, 16, [CASING_LIGHT, DECK_DARK], 0.12)
    for x in range(16):
        side.putpixel((x, 13), CASING_LIGHT)
        side.putpixel((x, 15), DECK_DARK)
        if x % 4 == 1:
            side.putpixel((x, 14), HAZARD)
    top(False).save(BLOCK / "charging_pad_top.png")
    top(True).save(BLOCK / "charging_pad_top_on.png")
    side.save(BLOCK / "charging_pad_side.png")

    # The placed pad is 2x2; each block draws its north-west quarter, turned to its corner. Hazard edge
    # on the outer (top and left) edges, a contact ring across the four quarters, and a quarter of the
    # plug in the middle of the pad (bottom right of this quarter).
    def corner(lit: bool) -> Image.Image:
        im = Image.new("RGBA", (16, 16), DECK)
        speckle(im, 0, 0, 16, 16, [DECK_LIGHT, DECK_DARK], 0.12)
        for i in range(16):
            stripe = HAZARD if (i // 2) % 2 == 0 else HAZARD_DARK
            im.putpixel((i, 0), stripe)
            im.putpixel((0, i), stripe)
        strip = (120, 230, 250, 255) if lit else (150, 90, 50, 255)
        strip_dark = (70, 170, 210, 255) if lit else (110, 62, 34, 255)
        for i in range(4, 16):
            im.putpixel((4, i), strip)
            im.putpixel((5, i), strip_dark)
            im.putpixel((i, 4), strip)
            im.putpixel((i, 5), strip_dark)
        im.putpixel((5, 5), strip)
        for x in range(12, 16):
            for y in range(12, 16):
                edge = x == 12 or y == 12
                im.putpixel((x, y), CASING if edge else ((90, 220, 140, 255) if lit else CASING_LIGHT))
        return im

    corner(False).save(BLOCK / "charging_pad_corner_top.png")
    corner(True).save(BLOCK / "charging_pad_corner_top_on.png")


if __name__ == "__main__":
    entity_texture()
    item_icon()
    pad_textures()
    print("rover textures written")

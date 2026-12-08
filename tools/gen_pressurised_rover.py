#!/usr/bin/env python3
"""Textures for the pressurised rover: the entity texture and the item icon.

    py -3.11 tools/gen_pressurised_rover.py

Needs Pillow. The box table below must match the texture offsets and sizes in
src/main/java/com/redplanet/client/PressurisedRoverModel.java: each box is painted by face, where
vanilla's cube unwrap puts it. The rover is a white hull with the open rover's orange trim, a glass
band all round, and a hatch at the back. The glass is translucent: the renderer draws it in its own
pass.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_rover_texture as r  # noqa: E402

WIDTH, HEIGHT = 256, 320

# name, u, v, width, height, depth (pixels) -- as in PressurisedRoverModel.
BOXES = [
    ("chassis", 0, 69, 40, 4, 64),
    ("roof", 0, 204, 42, 3, 58),
    ("wall_side", 0, 137, 1, 12, 55),
    ("window_side", 0, 0, 1, 14, 55),
    ("wall_back", 0, 265, 38, 26, 1),
    ("wall_front", 78, 283, 38, 12, 1),
    ("windshield", 170, 265, 38, 14, 1),
    ("dash", 156, 295, 36, 6, 5),
    ("bunk", 78, 265, 36, 8, 10),
    ("seat", 170, 280, 10, 5, 10),
    ("seat_back", 200, 207, 10, 14, 2),
    ("wheel", 208, 0, 6, 16, 16),
    ("fender", 200, 188, 8, 1, 18),
    ("post", 224, 207, 2, 14, 2),
    ("steering_wheel", 238, 280, 6, 6, 1),
    ("bumper", 0, 292, 36, 3, 2),
    ("headlight", 238, 294, 4, 2, 1),
    ("light_bar", 76, 296, 16, 2, 2),
    ("lamp", 248, 294, 3, 2, 1),
    ("hatch", 200, 165, 12, 22, 1),
    ("tank", 200, 137, 3, 4, 24),
    ("mast", 252, 165, 1, 6, 1),
    ("dish", 238, 287, 6, 6, 1),
]

HULL = (222, 226, 230, 255)
HULL_LIGHT = (240, 243, 246, 255)
HULL_DARK = (176, 182, 190, 255)
SEAM = (150, 156, 164, 255)
GLASS = (150, 190, 215, 70)
GLASS_LIGHT = (210, 235, 248, 120)
GLASS_FRAME = (70, 76, 84, 255)
MATTRESS = (78, 104, 140, 255)
MATTRESS_LIGHT = (104, 132, 170, 255)
PILLOW = (214, 220, 228, 255)


def box(name):
    for b in BOXES:
        if b[0] == name:
            return b[1:]
    raise KeyError(name)


def hull_box(im, name, stripe_row=None):
    """White hull panels with seams every 8 pixels, and an orange stripe on the sides if asked."""
    u, v, w, h, d = box(name)
    for x, y, fw, fh in r.faces(u, v, w, h, d).values():
        r.fill(im, x, y, fw, fh, HULL)
        r.speckle(im, x, y, fw, fh, [HULL_LIGHT, HULL_DARK], 0.08)
        for xx in range(x, x + fw):
            if (xx - x) % 8 == 7:
                for yy in range(y, y + fh):
                    im.putpixel((xx, yy), SEAM)
        if stripe_row is not None and fh > stripe_row + 1:
            for xx in range(x, x + fw):
                im.putpixel((xx, y + stripe_row), r.BODY)
                im.putpixel((xx, y + stripe_row + 1), r.BODY_DARK)


def glass_box(im, name):
    """Tinted glass with a dark frame round each face and a diagonal glint."""
    u, v, w, h, d = box(name)
    for x, y, fw, fh in r.faces(u, v, w, h, d).values():
        r.fill(im, x, y, fw, fh, GLASS)
        if fw > 2 and fh > 2:
            for xx in range(x, x + fw):
                im.putpixel((xx, y), GLASS_FRAME)
                im.putpixel((xx, y + fh - 1), GLASS_FRAME)
            for yy in range(y, y + fh):
                im.putpixel((x, yy), GLASS_FRAME)
                im.putpixel((x + fw - 1, yy), GLASS_FRAME)
            for k in range(0, fw, 11):
                for i in range(min(fh - 2, 6)):
                    px, py = x + 2 + k + i, y + fh - 2 - i
                    if x < px < x + fw - 1 and y < py < y + fh - 1:
                        im.putpixel((px, py), GLASS_LIGHT)


def chassis(im):
    u, v, w, h, d = box("chassis")
    f = r.faces(u, v, w, h, d)
    for name, (x, y, fw, fh) in f.items():
        if name in ("up", "down"):
            # The cabin floor on top: grip plate. Underneath: the dark undercarriage.
            r.fill(im, x, y, fw, fh, r.DECK)
            for yy in range(y, y + fh):
                for xx in range(x, x + fw):
                    if name == "up" and (xx + 2 * yy) % 5 == 0:
                        im.putpixel((xx, yy), r.DECK_LIGHT)
                    elif name == "down" and (xx + yy) % 7 == 0:
                        im.putpixel((xx, yy), r.DECK_DARK)
        else:
            r.fill(im, x, y, fw, fh, r.BODY)
            for xx in range(x, x + fw):
                im.putpixel((xx, y), r.BODY_LIGHT)
                im.putpixel((xx, y + fh - 1), r.BODY_DARK)


def roof(im):
    hull_box(im, "roof")
    u, v, w, h, d = box("roof")
    x, y, fw, fh = r.faces(u, v, w, h, d)["down"]
    # The ceiling: pale panels with a light strip down the middle.
    r.fill(im, x, y, fw, fh, HULL_DARK)
    for yy in range(y + 4, y + fh - 4):
        for xx in range(x + fw // 2 - 2, x + fw // 2 + 2):
            im.putpixel((xx, yy), r.LENS)


def seats(im):
    r.plain_box(im, *box("seat"), r.BUCKET, r.BUCKET_LIGHT, r.STRIPE)
    r.plain_box(im, *box("seat_back"), r.BUCKET, r.BUCKET_LIGHT, r.STRIPE)


def dash(im):
    u, v, w, h, d = box("dash")
    r.plain_box(im, u, v, w, h, d, r.CASING, r.CASING_LIGHT, r.DECK_DARK, 0.1)
    for name in ("north", "south", "up"):
        x, y, fw, fh = r.faces(u, v, w, h, d)[name]
        # Three screens across the face.
        for k in range(3):
            sx = x + 2 + k * (fw - 4) // 3
            sw = (fw - 4) // 3 - 2
            r.fill(im, sx, y + 1, sw, fh - 2, r.SCREEN)
            colour = r.SCREEN_GREEN if k != 1 else r.SCREEN_AMBER
            for i in range(sw):
                im.putpixel((sx + i, y + 1 + (fh - 3) - (i * 7 // 3) % max(1, fh - 2)), colour)


def bunk(im):
    u, v, w, h, d = box("bunk")
    r.plain_box(im, u, v, w, h, d, r.CASING, r.CASING_LIGHT, r.DECK_DARK, 0.1)
    x, y, fw, fh = r.faces(u, v, w, h, d)["up"]
    r.fill(im, x, y, fw, fh, MATTRESS)
    for yy in range(y, y + fh):
        for xx in range(x, x + fw):
            if (xx - x) % 6 == 0:
                im.putpixel((xx, yy), MATTRESS_LIGHT)
    # The pillow at the passenger-side end.
    r.fill(im, x + 1, y + 1, 6, fh - 2, PILLOW)


def hatch(im):
    """The airlock hatch on the back wall: a hazard frame, a porthole and a wheel."""
    u, v, w, h, d = box("hatch")
    r.plain_box(im, u, v, w, h, d, HULL_DARK, HULL, SEAM, 0.1)
    for name in ("north", "south"):
        x, y, fw, fh = r.faces(u, v, w, h, d)[name]
        for xx in range(x, x + fw):
            for yy in (y, y + fh - 1):
                im.putpixel((xx, yy), r.HAZARD if (xx // 2) % 2 else r.HAZARD_DARK)
        for yy in range(y, y + fh):
            for xx in (x, x + fw - 1):
                im.putpixel((xx, yy), r.HAZARD if (yy // 2) % 2 else r.HAZARD_DARK)
        cx, cy = x + fw / 2 - 0.5, y + 5.5
        for yy in range(y + 2, y + 10):
            for xx in range(x + 2, x + fw - 2):
                dd = math.hypot(xx - cx, yy - cy)
                if dd < 2.6:
                    im.putpixel((xx, yy), GLASS_LIGHT[:3] + (255,))
                elif dd < 3.4:
                    im.putpixel((xx, yy), GLASS_FRAME)
        wy = y + 14
        for xx in range(x + 3, x + fw - 3):
            im.putpixel((xx, wy), r.GOLD)
        for yy in range(wy - 3, wy + 4):
            im.putpixel((x + fw // 2, yy), r.GOLD_DARK)


def tank(im):
    u, v, w, h, d = box("tank")
    r.plain_box(im, u, v, w, h, d, r.TANK, r.TANK_SHADE, r.TANK_SHADE, 0.1)
    for x, y, fw, fh in r.faces(u, v, w, h, d).values():
        if fw >= 8:
            for yy in range(y, y + fh):
                im.putpixel((x + fw // 3, yy), r.TANK_BAND)
                im.putpixel((x + 2 * fw // 3, yy), r.TANK_BAND)


def entity_texture():
    im = Image.new("RGBA", (WIDTH, HEIGHT), r.CLEAR)
    chassis(im)
    roof(im)
    hull_box(im, "wall_side", stripe_row=None)
    u, v, w, h, d = box("wall_side")
    for x, y, fw, fh in r.faces(u, v, w, h, d).values():
        if fh >= 12:
            for xx in range(x, x + fw):
                im.putpixel((xx, y + 3), r.BODY)
                im.putpixel((xx, y + 4), r.BODY_DARK)
    hull_box(im, "wall_back")
    hull_box(im, "wall_front", stripe_row=3)
    for name in ("window_side", "windshield"):
        glass_box(im, name)
    dash(im)
    bunk(im)
    seats(im)
    r.knobbly_tyre(im, *box("wheel"))
    r.plain_box(im, *box("fender"), r.BODY, r.BODY_LIGHT, r.BODY_DARK)
    r.tube_box(im, *box("post"))
    r.tube_box(im, *box("steering_wheel"))
    r.tube_box(im, *box("mast"))
    u, v, w, h, d = box("bumper")
    for x, y, fw, fh in r.faces(u, v, w, h, d).values():
        for xx in range(x, x + fw):
            for yy in range(y, y + fh):
                im.putpixel((xx, yy), r.HAZARD if ((xx + yy) // 2) % 2 else r.HAZARD_DARK)
    r.plain_box(im, *box("headlight"), r.LENS, r.LENS, r.AMBER, 0.0)
    r.plain_box(im, *box("lamp"), r.LENS, r.LENS, r.AMBER, 0.0)
    r.plain_box(im, *box("light_bar"), r.CASING, r.CASING_LIGHT, r.DECK_DARK)
    r.plain_box(im, *box("dish"), r.METAL_LIGHT, r.HUB, r.METAL_DARK, 0.1)
    hatch(im)
    tank(im)
    r.ENTITY.mkdir(parents=True, exist_ok=True)
    im.save(r.ENTITY / "pressurised_rover.png")


def item_icon():
    """A side view facing left: a boxy white cabin with a glass band, orange trim, two big wheels."""
    im = Image.new("RGBA", (16, 16), r.CLEAR)
    r.fill(im, 2, 3, 12, 1, HULL_DARK)          # roof
    r.fill(im, 2, 4, 12, 3, (150, 196, 222, 255))  # glass band
    for xx in (2, 7, 13):
        for yy in range(4, 7):
            im.putpixel((xx, yy), GLASS_FRAME)
    r.fill(im, 2, 7, 12, 3, HULL)               # lower hull
    for xx in range(2, 14):
        im.putpixel((xx, 8), r.BODY)
    r.fill(im, 1, 10, 14, 1, r.BODY_DARK)       # chassis
    im.putpixel((1, 9), r.LENS)
    im.putpixel((9, 1), r.TUBE)                 # mast and dish
    im.putpixel((9, 2), r.TUBE)
    im.putpixel((10, 1), r.METAL_LIGHT)
    for cx, cy, rad in ((4.5, 12.5, 2.8), (11.5, 12.5, 2.8)):
        for yy in range(16):
            for xx in range(16):
                dd = math.hypot(xx - cx + 0.5, yy - cy + 0.5)
                if dd < 1.1:
                    im.putpixel((xx, yy), r.HUB)
                elif dd < rad:
                    im.putpixel((xx, yy), r.TYRE if (xx + yy) % 2 else r.TYRE_LIGHT)
    r.ITEM.mkdir(parents=True, exist_ok=True)
    im.save(r.ITEM / "pressurised_rover.png")


def cabin_icon():
    """The rover cabin part: the white cabin alone, glass band and hatch, no wheels."""
    im = Image.new("RGBA", (16, 16), r.CLEAR)
    r.fill(im, 1, 3, 14, 1, HULL_DARK)
    r.fill(im, 1, 4, 14, 4, (150, 196, 222, 255))
    for xx in (1, 8, 14):
        for yy in range(4, 8):
            im.putpixel((xx, yy), GLASS_FRAME)
    r.fill(im, 1, 8, 14, 5, HULL)
    for xx in range(1, 15):
        im.putpixel((xx, 10), r.BODY)
        im.putpixel((xx, 12), HULL_DARK)
    r.fill(im, 11, 8, 3, 4, r.HAZARD_DARK)
    im.putpixel((12, 9), r.HAZARD)
    im.save(r.ITEM / "rover_cabin.png")


if __name__ == "__main__":
    entity_texture()
    item_icon()
    cabin_icon()
    print("pressurised rover textures written")

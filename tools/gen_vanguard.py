#!/usr/bin/env python3
"""Textures for R5 (Vanguard): its ground and ores, hydrated clay and dry ice, the uranium RTG, nickel, uranium
and nitinol, and the tier 2 rocket parts.

Built on gen_textures.py's own drawings, recoloured, so the moon's blocks match the planet's in style. The
tier 2 parts are the tier 1 part icons with their red turned blue and their white turned nitinol's gold-grey,
as the tier 2 rocket's entity texture is (gen_rocket.py). Fixed seeds, so re-running gives the same files.

    py -3.11 tools/gen_vanguard.py
"""

from __future__ import annotations

import colorsys
import random
from pathlib import Path

from PIL import Image

import gen_textures as gt

ROOT = Path(__file__).resolve().parent.parent
BLOCKS = ROOT / "src/main/resources/assets/redplanet/textures/block"
ITEMS = ROOT / "src/main/resources/assets/redplanet/textures/item"


def rng(name: str) -> random.Random:
    return random.Random(f"redplanet:vanguard:{name}")


def tint(img: Image.Image, dark, light) -> Image.Image:
    """Recolours by brightness: each pixel's luminance picks a colour between dark and light."""
    out = img.copy()
    px = out.load()
    lums = [0.299 * r + 0.587 * g + 0.114 * b for (r, g, b, a) in out.getdata() if a]
    lo, hi = min(lums), max(lums)
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            t = (0.299 * r + 0.587 * g + 0.114 * b - lo) / max(1.0, hi - lo)
            px[x, y] = tuple(int(dark[i] + (light[i] - dark[i]) * t) for i in range(3)) + (a,)
    return out


def nitinol(img: Image.Image) -> Image.Image:
    """Tier 1 to tier 2: reds turn blue, near-whites and light greys turn nitinol's pale gold-grey."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.35 and (h < 0.06 or h > 0.94):
                nr, ng, nb = colorsys.hsv_to_rgb(0.6, min(1.0, s * 0.9), v * 0.95)
                px[x, y] = (int(nr * 255), int(ng * 255), int(nb * 255), a)
            elif s < 0.15 and v > 0.55:
                px[x, y] = (int(r * 0.95), int(g * 0.91), int(b * 0.78), a)
    return out


def ore(base: Image.Image, r: random.Random, body, shade, light, centres) -> Image.Image:
    """Mineral nodules set into a base rock, as gen_textures._ore does on rust stone."""
    img = base.copy()
    for cx, cy in centres:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if dx != 0 and dy != 0 and r.random() < 0.6:
                    continue
                img.putpixel((cx + dx, cy + dy), shade if dy == 1 or dx == 1 else body)
        img.putpixel((cx - 1 if r.random() < 0.5 else cx, cy - 1), light)
    return img


def vanguard_rock() -> Image.Image:
    return tint(gt.rust_stone(random.Random("redplanet:rust_stone")), (56, 56, 60), (116, 116, 122))


def vanguard_regolith() -> Image.Image:
    return tint(gt.regolith(random.Random("redplanet:regolith")), (80, 80, 84), (132, 132, 138))


def hydrated_clay() -> Image.Image:
    img = tint(gt.regolith(rng("clay")), (86, 84, 82), (168, 160, 148))
    r = rng("clay_wet")
    for _ in range(18):
        x, y = r.randrange(16), r.randrange(16)
        img.putpixel((x, y), (74, 86, 96, 255))
    return img


def dry_ice() -> Image.Image:
    img = gt.new_image((226, 234, 242, 255))
    r = rng("dry_ice")
    gt.noise(img, r, [(210, 222, 234, 255), (244, 248, 252, 255), (196, 210, 226, 255)], 0.45)
    # A few frost cracks.
    for _ in range(3):
        x, y = r.randrange(16), r.randrange(16)
        for _ in range(r.randint(4, 7)):
            img.putpixel((x % 16, y % 16), (176, 194, 214, 255))
            x += r.choice((-1, 0, 1))
            y += r.choice((0, 1))
    return img


def uranium_rtg(name: str) -> Image.Image:
    """The salvaged RTG's faces, re-cased in pale nickel with its warm glow turned uranium green."""
    draw = gt.rtg_side if name == "side" else gt.rtg_top
    img = draw(random.Random("redplanet:rtg"))
    px = img.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.4 and 0.0 <= h < 0.16 and v > 0.45:
                px[x, y] = (int(90 * v + 40), int(230 * v + 20), int(80 * v), a)
            elif s < 0.2:
                px[x, y] = (min(255, int(r * 1.12)), min(255, int(g * 1.1)), min(255, int(b * 0.98)), a)
    return img


def uranium_pellet() -> Image.Image:
    img = gt.new_image()
    for y in range(4, 13):
        for x in range(5, 11):
            edge = x in (5, 10) or y in (4, 12)
            colour = (46, 70, 34, 255) if edge else (96, 156, 58, 255)
            if not edge and x == 7:
                colour = (156, 222, 96, 255)
            img.putpixel((x, y), colour)
    for x in range(6, 10):
        img.putpixel((x, 4), (128, 190, 80, 255))
    return img


def rtg_casing() -> Image.Image:
    """A ribbed shell: a nickel cylinder with cooling fins."""
    img = gt.new_image()
    for y in range(2, 15):
        for x in range(4, 12):
            shade = 200 - abs(x - 7) * 14
            colour = (shade, shade - 4, shade - 22, 255)
            if y in (2, 14):
                colour = (120, 118, 104, 255)
            img.putpixel((x, y), colour)
    for y in range(4, 13, 2):
        for x in (2, 3, 12, 13):
            img.putpixel((x, y), (150, 148, 132, 255))
    for y in range(6, 11):
        img.putpixel((7, y), (60, 60, 56, 255))
    return img


def main() -> None:
    blocks = {
        "vanguard_rock": vanguard_rock(),
        "vanguard_regolith": vanguard_regolith(),
        "hydrated_clay": hydrated_clay(),
        "dry_ice": dry_ice(),
        "pentlandite_ore": ore(vanguard_rock(), rng("pentlandite"), (176, 150, 82, 255), (118, 96, 50, 255),
                               (232, 214, 146, 255), gt.ORE_CENTRES),
        "uraninite_ore": ore(vanguard_rock(), rng("uraninite"), (34, 38, 30, 255), (18, 20, 16, 255),
                             (132, 232, 92, 255), gt.ORE_CENTRES[1:5] + ((5, 12),)),
        "vanguard_hematite_ore": ore(vanguard_rock(), rng("hematite"), (92, 80, 84, 255), (58, 48, 52, 255),
                                     (214, 74, 52, 255), gt.ORE_CENTRES),
        "uranium_rtg_side": uranium_rtg("side"),
        "uranium_rtg_top": uranium_rtg("top"),
    }
    for name, img in blocks.items():
        img.save(BLOCKS / f"{name}.png", optimize=True)
        print("wrote block/" + name + ".png")

    ingot = Image.open(ITEMS / "titanium_ingot.png").convert("RGBA")
    raw = Image.open(ITEMS / "raw_titanium.png").convert("RGBA")
    items = {
        "raw_nickel": tint(raw, (64, 70, 56), (204, 208, 180)),
        "nickel_ingot": tint(ingot, (96, 96, 84), (232, 230, 212)),
        "raw_uranium": tint(raw, (24, 28, 20), (118, 156, 70)),
        "uranium_pellet": uranium_pellet(),
        "nitinol_ingot": tint(ingot, (110, 100, 78), (238, 228, 198)),
        "rtg_casing": rtg_casing(),
    }
    for part, tier_2 in (("nose_cone", "nitinol_nose_cone"), ("rocket_fuel_tank", "nitinol_fuel_tank"),
                         ("rocket_engine", "nitinol_rocket_engine"), ("rocket_fins", "nitinol_fins"),
                         ("flight_computer", "advanced_flight_computer"), ("rocket", "tier_2_rocket")):
        items[tier_2] = nitinol(Image.open(ITEMS / f"{part}.png").convert("RGBA"))
    for name, img in items.items():
        img.save(ITEMS / f"{name}.png", optimize=True)
        print("wrote item/" + name + ".png")


if __name__ == "__main__":
    main()

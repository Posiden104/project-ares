#!/usr/bin/env python3
"""Generates Red Planet's 16x16 block textures.

Art in code rather than an image editor: the whole set stays consistent, a palette change is one
edit, and nothing needs to be redrawn by hand when a block's look changes. Everything is drawn from
a fixed seed so re-running produces byte-identical files and does not show up as a spurious diff.

    python tools/gen_textures.py

Writes to src/main/resources/assets/redplanet/textures/block/.
"""

from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image

SIZE = 16
OUT_DIR = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/block"

# The ship is cold grey steel so it reads as wreckage against warm red ground, never as part of it.
HULL = (138, 146, 153, 255)
HULL_SHADOW = (94, 102, 108, 255)
HULL_DARK = (68, 75, 80, 255)
HULL_LIGHT = (169, 177, 184, 255)
RIVET = (74, 82, 87, 255)
SOOT = (43, 38, 34, 255)
SOOT_LIGHT = (66, 58, 52, 255)
TEAR_EDGE = (198, 203, 207, 255)
VOID = (18, 16, 15, 255)
HAZARD = (201, 162, 39, 255)
GLASS = (187, 216, 232, 110)
GLASS_CRACK = (245, 250, 252, 220)
REGOLITH = (74, 42, 32, 255)
REGOLITH_DARK = (58, 32, 26, 255)
REGOLITH_LIGHT = (94, 58, 44, 255)
SLAG_CRUST = (42, 26, 22, 255)
SLAG_GLOW = (255, 106, 42, 255)
SLAG_HOT = (255, 180, 90, 255)
CLEAR = (0, 0, 0, 0)


def new_image(fill=CLEAR) -> Image.Image:
    return Image.new("RGBA", (SIZE, SIZE), fill)


def noise(img: Image.Image, rng: random.Random, colours, chance: float) -> None:
    """Speckles the image, for granular surfaces."""
    for y in range(SIZE):
        for x in range(SIZE):
            if rng.random() < chance:
                img.putpixel((x, y), rng.choice(colours))


def panel_base(rng: random.Random) -> Image.Image:
    """A riveted hull panel: seam cross, lit top-left, four rivets."""
    img = new_image(HULL)

    # Light from the top-left, so the set shades consistently.
    for i in range(SIZE):
        img.putpixel((i, 0), HULL_LIGHT)
        img.putpixel((0, i), HULL_LIGHT)
        img.putpixel((i, SIZE - 1), HULL_SHADOW)
        img.putpixel((SIZE - 1, i), HULL_SHADOW)

    # Seam cross splits the face into four plates.
    for i in range(SIZE):
        img.putpixel((i, 7), HULL_SHADOW)
        img.putpixel((i, 8), HULL_DARK)
        img.putpixel((7, i), HULL_SHADOW)
        img.putpixel((8, i), HULL_DARK)

    for cx, cy in ((3, 3), (12, 3), (3, 12), (12, 12)):
        img.putpixel((cx, cy), RIVET)
        img.putpixel((cx, cy - 1), HULL_LIGHT)

    # A little wear so a wall of these is not perfectly uniform.
    noise(img, rng, [HULL_SHADOW, HULL_LIGHT], 0.05)
    return img


def hull_plating(rng: random.Random) -> Image.Image:
    return panel_base(rng)


def scorched_hull_plating(rng: random.Random) -> Image.Image:
    """The same panel with soot licking up it, so the pair reads as one material."""
    img = panel_base(rng)
    for x in range(SIZE):
        # Streaks climb to different heights, heavier toward the bottom.
        height = rng.randint(3, 11)
        for y in range(SIZE - height, SIZE):
            if rng.random() < 0.72:
                img.putpixel((x, y), SOOT if rng.random() < 0.6 else SOOT_LIGHT)
    for _ in range(14):
        img.putpixel((rng.randrange(SIZE), rng.randrange(SIZE)), SOOT)
    return img


# A gash torn across the plate, as (row, first, last) spans. Authored rather than generated: a
# symmetrical hole reads as a drilled circle or, worse, as an insect silhouette. This one runs
# diagonally and tapers, which is what actually says "ripped".
TEAR_SPANS = (
    (2, 9, 10),
    (3, 8, 11),
    (4, 7, 11),
    (5, 6, 10),
    (6, 5, 10),
    (7, 4, 9),
    (8, 4, 9),
    (9, 3, 8),
    (10, 3, 7),
    (11, 4, 6),
    (12, 5, 5),
)


def torn_hull_plating(rng: random.Random) -> Image.Image:
    """A gash torn clean through, with bright peeled metal around the rim.

    The hole is genuinely transparent, not painted black: you are meant to see the outside through
    a breach, and nothing says "this is a hole in your wall" like being able to see through it.
    """
    img = panel_base(rng)

    for y, first, last in TEAR_SPANS:
        # Jitter each end by a pixel so no edge is a straight line.
        start = max(0, first + rng.choice((0, 0, -1, 1)))
        end = min(SIZE - 1, last + rng.choice((0, 0, -1, 1)))
        for x in range(start, end + 1):
            img.putpixel((x, y), CLEAR)

    # A couple of smaller punctures, to look like shrapnel rather than one neat cut.
    for _ in range(2):
        px, py = rng.randrange(2, 14), rng.randrange(2, 14)
        if img.getpixel((px, py))[3] != 0:
            img.putpixel((px, py), CLEAR)

    # Peeled metal catches the light along the rim.
    rim = []
    for y in range(SIZE):
        for x in range(SIZE):
            if img.getpixel((x, y))[3] != 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < SIZE and 0 <= ny < SIZE and img.getpixel((nx, ny))[3] != 0:
                    rim.append((nx, ny))
    for x, y in rim:
        img.putpixel((x, y), TEAR_EDGE if rng.random() < 0.6 else HULL_DARK)
    return img


def hull_frame(rng: random.Random) -> Image.Image:
    """Exposed structural ribs: open enough to be obviously not a wall, with a solid centre.

    The centre column at x=7,8 is deliberately solid. A pane's "post" model — what you get from a
    single block with nothing to connect to — samples only the middle two columns of this texture,
    so leaving the centre open makes a lone frame block all but invisible.
    """
    img = new_image()

    # Three vertical ribs, including one dead centre for the post model to find.
    for x in (2, 3, 7, 8, 12, 13):
        shade = HULL if x in (3, 8, 13) else HULL_SHADOW
        for y in range(SIZE):
            img.putpixel((x, y), shade)

    # Two horizontal ties, away from the middle so the centre column stays readable.
    for y in (3, 4, 11, 12):
        shade = HULL if y in (4, 12) else HULL_SHADOW
        for x in range(SIZE):
            img.putpixel((x, y), shade)

    for cx, cy in ((2, 3), (7, 3), (12, 3), (2, 11), (7, 11), (12, 11)):
        img.putpixel((cx, cy), RIVET)

    for y in range(SIZE):
        for x in range(SIZE):
            if img.getpixel((x, y))[3] > 0 and rng.random() < 0.08:
                img.putpixel((x, y), HULL_LIGHT)
    return img


def hull_frame_edge(rng: random.Random) -> Image.Image:
    """The strip shown along a pane's cut edge. Solid metal, or the frame looks paper-thin."""
    img = new_image(HULL_SHADOW)
    for y in range(SIZE):
        img.putpixel((0, y), HULL)
        img.putpixel((1, y), HULL)
        img.putpixel((SIZE - 1, y), HULL_DARK)
    for y in range(0, SIZE, 5):
        for x in range(SIZE):
            img.putpixel((x, y), HULL_DARK)
    noise(img, rng, [HULL, HULL_DARK], 0.06)
    return img


ALL_EDGES = ("top", "bottom", "left", "right")


def _edge_pixels(edge: str):
    """The one-pixel-inset run along a named edge."""
    if edge == "top":
        return [(i, 1) for i in range(SIZE)]
    if edge == "bottom":
        return [(i, SIZE - 2) for i in range(SIZE)]
    if edge == "left":
        return [(1, i) for i in range(SIZE)]
    return [(SIZE - 2, i) for i in range(SIZE)]


def reinforced_bulkhead(rng: random.Random, edges=ALL_EDGES, corners_only: bool = False) -> Image.Image:
    """Heavier plate, with the hazard marks framing the face rather than crossing it.

    A band through the middle turned a wall of these into stripes. A border reads as "this panel is
    the structural grade" on a single block.

    ``edges`` and ``corners_only`` exist for the connected-texture tiles: the library picks a tile
    per quadrant from how the block's neighbours sit, so the hazard marks end up tracing only the
    outside of a group rather than boxing in every block.
    """
    img = new_image(HULL_DARK)

    # Recessed centre panel, so the frame has something to frame.
    for y in range(3, SIZE - 3):
        for x in range(3, SIZE - 3):
            img.putpixel((x, y), HULL_SHADOW)

    if corners_only:
        # The inner-corner case: just a nick where three neighbours meet.
        for cx, cy in ((1, 1), (SIZE - 2, 1), (1, SIZE - 2), (SIZE - 2, SIZE - 2)):
            img.putpixel((cx, cy), HAZARD)
    else:
        for edge in edges:
            for i, (x, y) in enumerate(_edge_pixels(edge)):
                # Dashes rather than a solid line: two on, two off along the run.
                if (i // 2) % 2 == 0:
                    img.putpixel((x, y), HAZARD)

    # Outer lip, lit from the top-left like the rest of the set.
    for i in range(SIZE):
        img.putpixel((i, 0), HULL)
        img.putpixel((0, i), HULL)
        img.putpixel((i, SIZE - 1), VOID if i % 7 == 0 else HULL_DARK)
        img.putpixel((SIZE - 1, i), HULL_DARK)

    for cx, cy in ((3, 3), (12, 3), (3, 12), (12, 12)):
        img.putpixel((cx, cy), RIVET)

    noise(img, rng, [HULL_DARK, HULL_SHADOW], 0.04)
    return img


def cracked_viewport(rng: random.Random, edges=ALL_EDGES, corners_only: bool = False) -> Image.Image:
    """Translucent, with cracks that spider out from one impact point.

    Like the bulkhead, the frame is parameterised so the connected-texture tiles can leave it off
    where another pane continues — a wall of glass should read as one window, not a grid of them.
    """
    img = new_image(GLASS)

    if corners_only:
        for cx, cy in ((0, 0), (SIZE - 1, 0), (0, SIZE - 1), (SIZE - 1, SIZE - 1)):
            img.putpixel((cx, cy), GLASS_CRACK)
    else:
        if "top" in edges:
            for i in range(SIZE):
                img.putpixel((i, 0), GLASS_CRACK)
        if "bottom" in edges:
            for i in range(SIZE):
                img.putpixel((i, SIZE - 1), GLASS_CRACK)
        if "left" in edges:
            for i in range(SIZE):
                img.putpixel((0, i), GLASS_CRACK)
        if "right" in edges:
            for i in range(SIZE):
                img.putpixel((SIZE - 1, i), GLASS_CRACK)

    # Cracks radiate from one impact point at spread angles, rather than wandering randomly —
    # a random walk gives you a scratch, and what this needs to look like is a hit.
    origin_x, origin_y = 7, 8
    spokes = 7
    for i in range(spokes):
        angle = (i / spokes) * math.tau + rng.uniform(-0.25, 0.25)
        length = rng.randint(5, 9)
        x, y = float(origin_x), float(origin_y)
        for _ in range(length):
            x += math.cos(angle)
            y += math.sin(angle)
            px, py = int(round(x)), int(round(y))
            if not (0 <= px < SIZE and 0 <= py < SIZE):
                break
            img.putpixel((px, py), GLASS_CRACK)
            # Slight drift, so the spokes are not ruler-straight.
            angle += rng.uniform(-0.18, 0.18)

    # The impact itself: a small shattered cluster.
    for dx, dy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1), (1, 1)):
        px, py = origin_x + dx, origin_y + dy
        if 0 <= px < SIZE and 0 <= py < SIZE:
            img.putpixel((px, py), GLASS_CRACK)
    return img


def scorched_regolith(rng: random.Random) -> Image.Image:
    """Burnt ground around the crash: granular, no structure, reads as loose."""
    img = new_image(REGOLITH)
    noise(img, rng, [REGOLITH_DARK, REGOLITH_LIGHT, REGOLITH_DARK], 0.55)
    for _ in range(10):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        img.putpixel((x, y), REGOLITH_DARK)
        if x + 1 < SIZE:
            img.putpixel((x + 1, y), REGOLITH_DARK)
    return img


def impact_slag(rng: random.Random) -> Image.Image:
    """Cooling crust with heat still showing through the cracks."""
    img = new_image(SLAG_CRUST)
    noise(img, rng, [(32, 20, 17, 255), (54, 34, 28, 255)], 0.45)

    # Glow runs along a few meandering seams rather than scattered dots.
    for _ in range(4):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        for _ in range(rng.randint(6, 12)):
            if not (0 <= x < SIZE and 0 <= y < SIZE):
                break
            img.putpixel((x, y), SLAG_GLOW if rng.random() < 0.7 else SLAG_HOT)
            x += rng.choice((-1, 0, 1))
            y += rng.choice((-1, 0, 1))
    return img


def connected_tiles(name: str, draw):
    """The four tiles CTMLib's "standard" kind needs, alongside the plain texture.

    The plain texture is the ``standard_none`` case — a block with nothing to connect to, fully
    framed. The rest strip the frame off the edges that continue into a neighbour:

    - ``cornerless`` no frame at all, for the inside of a group;
    - ``vertical`` frame top and bottom, where the run continues left and right;
    - ``horizontal`` frame left and right, where it continues up and down;
    - ``corner`` just the inner-corner nicks.

    Every tile is seeded from the base name, not its own, so the metal grain underneath is
    identical across all five. The library picks tiles per quadrant of a face, so differing noise
    would show up as a seam down the middle of a block.
    """
    return {
        f"{name}_ctm_cornerless": (lambda rng: draw(rng, edges=()), name),
        f"{name}_ctm_vertical": (lambda rng: draw(rng, edges=("top", "bottom")), name),
        f"{name}_ctm_horizontal": (lambda rng: draw(rng, edges=("left", "right")), name),
        f"{name}_ctm_corner": (lambda rng: draw(rng, corners_only=True), name),
    }


# name -> (draw function, seed key). The seed key defaults to the name; a connected-texture family
# shares one so its tiles line up.
TEXTURES = {
    "hull_plating": (hull_plating, "hull_plating"),
    "scorched_hull_plating": (scorched_hull_plating, "scorched_hull_plating"),
    "torn_hull_plating": (torn_hull_plating, "torn_hull_plating"),
    "hull_frame": (hull_frame, "hull_frame"),
    "hull_frame_edge": (hull_frame_edge, "hull_frame_edge"),
    "reinforced_bulkhead": (reinforced_bulkhead, "reinforced_bulkhead"),
    "cracked_viewport": (cracked_viewport, "cracked_viewport"),
    "scorched_regolith": (scorched_regolith, "scorched_regolith"),
    "impact_slag": (impact_slag, "impact_slag"),
}
TEXTURES.update(connected_tiles("reinforced_bulkhead", reinforced_bulkhead))
TEXTURES.update(connected_tiles("cracked_viewport", cracked_viewport))


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, (draw, seed_key) in TEXTURES.items():
        rng = random.Random(f"redplanet:{seed_key}")
        path = OUT_DIR / f"{name}.png"
        draw(rng).save(path, optimize=True)
        print(f"wrote {path.name}")
    print(f"\n{len(TEXTURES)} textures -> {OUT_DIR}")


if __name__ == "__main__":
    main()

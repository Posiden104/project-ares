#!/usr/bin/env python3
"""Generates Project Ares's 16x16 block textures.

Art in code rather than an image editor: the whole set stays consistent, a palette change is one
edit, and nothing needs to be redrawn by hand when a block's look changes. Everything is drawn from
a fixed seed so re-running produces byte-identical files and does not show up as a spurious diff.

    python tools/gen_textures.py

Writes to src/main/resources/assets/redplanet/textures/block/.
"""

from __future__ import annotations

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


def _edge_run(edge: str, depth: int):
    """The pixels along a named edge, ``depth`` pixels in from it."""
    if edge == "top":
        return [(i, depth) for i in range(SIZE)]
    if edge == "bottom":
        return [(i, SIZE - 1 - depth) for i in range(SIZE)]
    if edge == "left":
        return [(depth, i) for i in range(SIZE)]
    return [(SIZE - 1 - depth, i) for i in range(SIZE)]


# Lit from the top-left like the rest of the set, so the lip is bright on two sides, dark on two.
_LIP = {"top": HULL, "left": HULL, "bottom": HULL_DARK, "right": HULL_DARK}


def reinforced_bulkhead(rng: random.Random, edges=ALL_EDGES, corners_only: bool = False) -> Image.Image:
    """The structural grade: a plain recessed plate with a hazard band around its outside edge.

    Everything that marks a block boundary lives in the edge band — the lip, the hazard dashes, the
    groove and the rivets. The plate inside has no structure at all, only grain. That split is what
    lets connected textures work: a tile drops the band on any side that continues into a
    neighbour, and with nothing in the plate to repeat, a wall of these reads as one panel framed
    once around its outside instead of a grid of separate blocks.

    ``edges`` and ``corners_only`` select the band for the connected-texture tiles.
    """
    img = new_image(HULL_SHADOW)

    # Grain first, so every tile consumes the random stream identically whatever its edges.
    # The library mixes quadrants from different tiles on one face; identical grain hides the joins.
    noise(img, rng, [HULL_DARK, HULL_SHADOW, HULL_SHADOW], 0.10)

    if corners_only:
        # Inner corner: the end of a band that turns a corner just outside this face.
        for cx, cy, dx, dy in ((0, 0, 1, 1), (SIZE - 1, 0, -1, 1), (0, SIZE - 1, 1, -1), (SIZE - 1, SIZE - 1, -1, -1)):
            img.putpixel((cx, cy), HULL_DARK)
            img.putpixel((cx + dx, cy + dy), HAZARD)
        return img

    for edge in edges:
        for i, (x, y) in enumerate(_edge_run(edge, 2)):
            img.putpixel((x, y), HULL_DARK)
            # Rivets sit in the groove, at the same spots on every block so a long edge stays even.
            if i in (4, 11):
                img.putpixel((x, y), RIVET)
        for i, (x, y) in enumerate(_edge_run(edge, 1)):
            # Two on, two off. 16 is a multiple of the period, so the dashes run on unbroken from
            # one block into the next along an edge.
            img.putpixel((x, y), HAZARD if (i // 2) % 2 == 0 else HULL_DARK)
        for x, y in _edge_run(edge, 0):
            img.putpixel((x, y), _LIP[edge])
    return img


GLASS_FRAME = (94, 102, 108, 255)
GLASS_FRAME_LIGHT = (138, 146, 153, 255)


def cracked_viewport(rng: random.Random, edges=ALL_EDGES, corners_only: bool = False) -> Image.Image:
    """Translucent glass with a network of cracks, in a metal frame.

    The cracks wrap around the tile edges — a crack leaving the right edge comes back in at the
    same height on the left — so the texture tiles seamlessly. An impact web centred on each block
    turned a wall of these into a grid of separately broken windows; a wrapping network makes the
    wall one cracked pane. The frame is the only thing at a block edge, and the connected-texture
    tiles drop it wherever the glass continues.
    """
    img = new_image(GLASS)

    # Cracks first, so every tile consumes the random stream identically whatever its edges.
    #
    # Two long, sparse fractures rather than a cluster. A distinctive shape repeated on every block
    # reads as a stamp; a thin line that leaves one edge and wraps in at the other joins up with the
    # same line in the next block, so across a wall it becomes a few long cracks running the length
    # of the window.
    for heading in ((1, 1), (1, -1)):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        for _ in range(SIZE + rng.randint(4, 10)):
            img.putpixel((x % SIZE, y % SIZE), GLASS_CRACK)
            # Mostly along the heading, sometimes straight across, so the line jags.
            dx, dy = heading
            roll = rng.random()
            if roll < 0.25:
                dy = 0
            elif roll < 0.45:
                dx = 0
            x += dx
            y += dy

    if corners_only:
        for cx, cy in ((0, 0), (SIZE - 1, 0), (0, SIZE - 1), (SIZE - 1, SIZE - 1)):
            img.putpixel((cx, cy), GLASS_FRAME)
        return img

    for edge in edges:
        for x, y in _edge_run(edge, 0):
            img.putpixel((x, y), GLASS_FRAME_LIGHT if edge in ("top", "left") else GLASS_FRAME)
    return img


DUST = (176, 92, 58, 255)
DUST_DARK = (150, 76, 48, 255)
DUST_LIGHT = (196, 112, 72, 255)
ROCK = (122, 62, 46, 255)
ROCK_DARK = (96, 46, 36, 255)
ROCK_LIGHT = (146, 78, 56, 255)
ROCK_MORTAR = (72, 36, 30, 255)


def regolith(rng: random.Random) -> Image.Image:
    """The planet's surface dust: fine-grained and even, so a whole plain of it does not tile loudly."""
    img = new_image(DUST)
    noise(img, rng, [DUST_DARK, DUST_LIGHT, DUST_DARK], 0.45)
    return img


SOIL = (92, 58, 42, 255)
SOIL_DARK = (66, 40, 30, 255)
SOIL_LIGHT = (124, 82, 58, 255)
SOIL_ROOT = (150, 140, 96, 255)


def habitat_soil(rng: random.Random) -> Image.Image:
    """Dark, damp loam: browner and wetter than the red regolith it was made from."""
    img = new_image(SOIL)
    noise(img, rng, [SOIL_DARK, SOIL_DARK, SOIL_LIGHT], 0.45)
    # A few flecks of the red it came from, and pale root threads.
    noise(img, rng, [(150, 78, 50, 255)], 0.03)
    for _ in range(3):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        for _ in range(3):
            img.putpixel((x % SIZE, y % SIZE), SOIL_ROOT)
            x += rng.choice((-1, 1))
            y += rng.choice((0, 1))
    return img


def rust_stone(rng: random.Random) -> Image.Image:
    """Bedrock-grade rock in horizontal strata — what the cliff faces of a mesa are made of."""
    img = new_image(ROCK)
    noise(img, rng, [ROCK_DARK, ROCK_LIGHT], 0.30)
    # Strata: level darker bands with gaps, so cliffs read as layered rather than as noise. Kept
    # level rather than wavering: a band that wanders ends at a different height than it started,
    # and that step repeats at every block edge down a cliff face.
    for y in (3, 9, 14):
        for x in range(SIZE):
            if rng.random() < 0.8:
                img.putpixel((x, y), ROCK_DARK)
    return img


def rust_cobblestone(rng: random.Random) -> Image.Image:
    """Broken rust stone: irregular chunks with dark joints, like vanilla cobble in this palette."""
    img = new_image(ROCK_MORTAR)
    # Seed a handful of stones and grow each by distance, so the chunks are rounded and irregular.
    seeds = [(rng.randrange(SIZE), rng.randrange(SIZE), rng.choice((ROCK, ROCK_LIGHT, ROCK_DARK))) for _ in range(9)]
    for y in range(SIZE):
        for x in range(SIZE):
            # Distance with wrap-around, so the stones continue across tile edges without a seam.
            def dist(s):
                dx = min(abs(x - s[0]), SIZE - abs(x - s[0]))
                dy = min(abs(y - s[1]), SIZE - abs(y - s[1]))
                return dx * dx + dy * dy
            ranked = sorted(seeds, key=dist)
            nearest, second = ranked[0], ranked[1]
            # Close to the boundary between two stones: mortar.
            if dist(second) - dist(nearest) <= 2:
                continue
            img.putpixel((x, y), nearest[2])
    noise(img, rng, [ROCK_DARK, ROCK_LIGHT], 0.08)
    return img


PAD = (152, 168, 178, 255)
PAD_DARK = (124, 140, 152, 255)
PAD_LIGHT = (178, 192, 200, 255)
SCREEN = (22, 34, 40, 255)
LIGHT_GREEN = (90, 220, 140, 255)
LIGHT_AMBER = (240, 170, 60, 255)
LIGHT_BLUE = (90, 190, 240, 255)


def cryo_padding(rng: random.Random) -> Image.Image:
    """Quilted cryo-bunk padding: soft rows, so it reads as somewhere to lie rather than more metal."""
    img = new_image(PAD)
    for y in range(SIZE):
        for x in range(SIZE):
            # Quilting: a dimple every 4 pixels each way, lit from above.
            if y % 4 == 0:
                img.putpixel((x, y), PAD_DARK)
            elif y % 4 == 1:
                img.putpixel((x, y), PAD_LIGHT)
    noise(img, rng, [PAD_DARK, PAD_LIGHT], 0.06)
    return img


def cryo_panel(rng: random.Random) -> Image.Image:
    """The bunk's console headboard: a dark readout with a few status lights."""
    img = new_image(HULL_SHADOW)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL)
        img.putpixel((0, i), HULL)
        img.putpixel((i, SIZE - 1), HULL_DARK)
        img.putpixel((SIZE - 1, i), HULL_DARK)
    for y in range(3, 9):
        for x in range(3, 13):
            img.putpixel((x, y), SCREEN)
    # A vitals trace across the readout.
    for x, y in ((3, 6), (4, 6), (5, 6), (6, 4), (7, 7), (8, 6), (9, 6), (10, 6), (11, 6), (12, 6)):
        img.putpixel((x, y), LIGHT_GREEN)
    for x, colour in ((4, LIGHT_GREEN), (7, LIGHT_AMBER), (10, LIGHT_BLUE)):
        img.putpixel((x, 11), colour)
        img.putpixel((x + 1, 11), colour)
    noise(img, rng, [HULL_DARK], 0.03)
    return img


def supply_locker_side(rng: random.Random) -> Image.Image:
    """Locker body: hull plate with reinforcing ribs."""
    img = new_image(HULL_SHADOW)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL)
        img.putpixel((0, i), HULL)
        img.putpixel((i, SIZE - 1), HULL_DARK)
        img.putpixel((SIZE - 1, i), HULL_DARK)
    for y in (5, 10):
        for x in range(1, SIZE - 1):
            img.putpixel((x, y), HULL_DARK)
            img.putpixel((x, y - 1), HULL)
    noise(img, rng, [HULL_DARK, HULL], 0.04)
    return img


def supply_locker_front(rng: random.Random) -> Image.Image:
    """Locker door: a hatch with a handle and a hazard-yellow supply stripe, so it reads as 'open me'."""
    img = supply_locker_side(rng)
    for y in range(2, SIZE - 2):
        img.putpixel((2, y), HULL_DARK)
        img.putpixel((SIZE - 3, y), HULL_DARK)
    for x in range(2, SIZE - 2):
        img.putpixel((x, 2), HULL_DARK)
        img.putpixel((x, SIZE - 3), HULL_DARK)
    for x in range(4, 12):
        img.putpixel((x, 3), HAZARD)
    for y in range(7, 10):
        img.putpixel((11, y), HULL_LIGHT)
        img.putpixel((12, y), RIVET)
    return img


def supply_locker_top(rng: random.Random) -> Image.Image:
    """Locker lid: plain plate with corner rivets."""
    img = new_image(HULL_SHADOW)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL)
        img.putpixel((0, i), HULL)
        img.putpixel((i, SIZE - 1), HULL_DARK)
        img.putpixel((SIZE - 1, i), HULL_DARK)
    for cx, cy in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((cx, cy), RIVET)
    noise(img, rng, [HULL_DARK, HULL], 0.04)
    return img


RTG_FIN = (70, 74, 78, 255)
RTG_CORE = (255, 150, 60, 255)
VENT_OFF = (30, 38, 44, 255)
VENT_ON = (110, 210, 255, 255)
VENT_ON_HOT = (200, 245, 255, 255)


def rtg_side(rng: random.Random) -> Image.Image:
    """A finned canister, so it reads as something that sheds heat rather than as a crate."""
    img = new_image(HULL_SHADOW)
    for x in range(SIZE):
        shade = RTG_FIN if x % 3 == 0 else (HULL_DARK if x % 3 == 1 else HULL_SHADOW)
        for y in range(2, SIZE - 2):
            img.putpixel((x, y), shade)
    for x in range(SIZE):
        for y in (0, 1):
            img.putpixel((x, y), HULL)
        for y in (SIZE - 2, SIZE - 1):
            img.putpixel((x, y), HULL_DARK)
    # Hazard band: this is the radioactive one.
    for x in range(SIZE):
        if (x // 2) % 2 == 0:
            img.putpixel((x, 7), HAZARD)
            img.putpixel((x, 8), HAZARD)
    return img


def rtg_top(rng: random.Random) -> Image.Image:
    """The cap, with the warm core showing through."""
    img = new_image(HULL_SHADOW)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL)
        img.putpixel((0, i), HULL)
        img.putpixel((i, SIZE - 1), HULL_DARK)
        img.putpixel((SIZE - 1, i), HULL_DARK)
    for y in range(5, 11):
        for x in range(5, 11):
            img.putpixel((x, y), HULL_DARK)
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), RTG_CORE)
    return img


def oxygen_generator_side(rng: random.Random) -> Image.Image:
    """Machine casing with a pipe run along it."""
    img = supply_locker_top(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, 11), HULL)
        img.putpixel((x, 12), HULL_DARK)
    return img


def _generator_front(rng: random.Random, vent, hot) -> Image.Image:
    img = supply_locker_top(rng)
    # The vent grille: what lights up when the machine is running.
    for y in range(3, 11):
        for x in range(3, 13):
            img.putpixel((x, y), vent if y % 2 == 1 else HULL_DARK)
    for x in range(6, 10):
        img.putpixel((x, 7), hot)
    # A label plate.
    for x in range(4, 12):
        img.putpixel((x, 13), LIGHT_BLUE if vent is VENT_ON else HULL)
    return img


def oxygen_generator_front(rng: random.Random) -> Image.Image:
    """Idle: dark vents."""
    return _generator_front(rng, VENT_OFF, VENT_OFF)


def oxygen_generator_front_on(rng: random.Random) -> Image.Image:
    """Running: lit vents, so you can see at a glance which rooms are being fed."""
    return _generator_front(rng, VENT_ON, VENT_ON_HOT)


VENT_LEAK = (235, 190, 50, 255)
VENT_LEAK_HOT = (255, 240, 150, 255)


def oxygen_generator_front_leaking(rng: random.Random) -> Image.Image:
    """Running into nowhere: amber vents, the same warning colour as the hazard stripes."""
    img = _generator_front(rng, VENT_LEAK, VENT_LEAK_HOT)
    for x in range(4, 12):
        img.putpixel((x, 13), HAZARD)
    return img


VENT_NO_POWER = (200, 44, 36, 255)
VENT_NO_POWER_HOT = (255, 110, 90, 255)


def oxygen_generator_front_unpowered(rng: random.Random) -> Image.Image:
    """Switched on but starved of power: red vents, so a dead generator reads apart from one that is off."""
    img = _generator_front(rng, VENT_NO_POWER, VENT_NO_POWER_HOT)
    for x in range(4, 12):
        img.putpixel((x, 13), VENT_NO_POWER)
    return img


def oxygen_generator_top(rng: random.Random) -> Image.Image:
    return supply_locker_top(rng)


FAB_WINDOW = (22, 24, 28, 255)
FAB_GLOW = (255, 140, 40, 255)
FAB_GLOW_HOT = (255, 220, 140, 255)


def fabricator_side(rng: random.Random) -> Image.Image:
    """Casing with an amber stripe low down, so it reads apart from the blue-trimmed generator."""
    img = supply_locker_top(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, 12), HAZARD if (x // 2) % 2 == 0 else HULL_DARK)
    for y in range(3, 9):
        img.putpixel((4, y), HULL_DARK)
        img.putpixel((11, y), HULL_DARK)
    return img


def _fabricator_front(rng: random.Random, glow, hot) -> Image.Image:
    img = supply_locker_top(rng)
    # The work chamber: a dark window with the press head across its top.
    for y in range(3, 11):
        for x in range(3, 13):
            img.putpixel((x, y), FAB_WINDOW)
    for x in range(3, 13):
        img.putpixel((x, 3), HULL)
        img.putpixel((x, 4), HULL_DARK)
    for x in range(6, 10):
        img.putpixel((x, 5), HULL)
    # Whatever is being worked on: glowing when the machine runs.
    for x in range(5, 11):
        img.putpixel((x, 9), glow)
    for x in range(7, 9):
        img.putpixel((x, 8), hot)
    for x in range(3, 13):
        img.putpixel((x, 10), HULL_DARK)
    # Status lamp.
    img.putpixel((12, 13), glow if glow is FAB_GLOW else HULL_DARK)
    img.putpixel((3, 13), HAZARD)
    return img


def fabricator_front(rng: random.Random) -> Image.Image:
    """Idle: an empty, dark chamber."""
    return _fabricator_front(rng, HULL_SHADOW, HULL_SHADOW)


def fabricator_front_on(rng: random.Random) -> Image.Image:
    """Working: something hot on the bed."""
    return _fabricator_front(rng, FAB_GLOW, FAB_GLOW_HOT)


def fabricator_top(rng: random.Random) -> Image.Image:
    """A gridded work surface."""
    img = supply_locker_top(rng)
    for y in range(3, 13):
        for x in range(3, 13):
            img.putpixel((x, y), HULL_DARK if (x % 3 == 0 or y % 3 == 0) else HULL)
    return img


RECYCLER_DUST = (150, 74, 46, 255)
RECYCLER_GLOW = (232, 112, 52, 255)
RECYCLER_GLOW_HOT = (255, 186, 120, 255)


def recycler_side(rng: random.Random) -> Image.Image:
    """Casing with a rust-dust stripe, so it reads apart from the fabricator's amber hazard band."""
    img = supply_locker_top(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, 12), RECYCLER_DUST if (x // 2) % 2 == 0 else HULL_DARK)
    for x in range(3, 13):
        img.putpixel((x, 4), HULL_DARK)
    return img


def _recycler_front(rng: random.Random, glow, hot) -> Image.Image:
    img = supply_locker_top(rng)
    # The grinding chamber: two toothed rollers meeting in the middle.
    for y in range(3, 11):
        for x in range(3, 13):
            img.putpixel((x, y), FAB_WINDOW)
    for y in range(4, 10):
        for x in (5, 6, 9, 10):
            img.putpixel((x, y), HULL if (y + x) % 2 == 0 else HULL_SHADOW)
    # The nip between the rollers: hot dust when it runs.
    for y in range(4, 10):
        img.putpixel((7, y), glow)
        img.putpixel((8, y), hot if y in (6, 7) else glow)
    for x in range(3, 13):
        img.putpixel((x, 10), HULL_DARK)
    # Output chute and status lamp.
    for x in range(6, 10):
        img.putpixel((x, 12), HULL_DARK)
    img.putpixel((12, 13), glow if glow is RECYCLER_GLOW else HULL_DARK)
    return img


def recycler_front(rng: random.Random) -> Image.Image:
    """Idle: still rollers."""
    return _recycler_front(rng, HULL_SHADOW, HULL_SHADOW)


def recycler_front_on(rng: random.Random) -> Image.Image:
    """Grinding: glowing dust in the nip."""
    return _recycler_front(rng, RECYCLER_GLOW, RECYCLER_GLOW_HOT)


def recycler_top(rng: random.Random) -> Image.Image:
    """An intake hopper: a dark funnel with a grate."""
    img = supply_locker_top(rng)
    for y in range(2, 14):
        for x in range(2, 14):
            ring = min(x - 2, y - 2, 13 - x, 13 - y)
            img.putpixel((x, y), (HULL_SHADOW, HULL_DARK, VOID)[min(ring, 2)])
    for i in range(4, 12, 2):
        for j in range(4, 12):
            img.putpixel((i, j), HULL_DARK)
    return img


SOLAR_CELL = (34, 58, 112, 255)
SOLAR_CELL_LIGHT = (70, 110, 180, 255)
SOLAR_GRID = (150, 160, 170, 255)


def solar_panel_top(rng: random.Random) -> Image.Image:
    """Four cells in a silver frame, with a highlight so it reads as glass over silicon."""
    img = new_image(SOLAR_GRID)
    for y in range(SIZE):
        for x in range(SIZE):
            on_grid = x in (0, 7, 8, 15) or y in (0, 7, 8, 15)
            if not on_grid:
                img.putpixel((x, y), SOLAR_CELL)
    # Bus lines across each cell.
    for y in (3, 4, 11, 12):
        for x in range(1, SIZE - 1):
            if x not in (7, 8):
                img.putpixel((x, y), (48, 76, 132, 255) if y in (4, 12) else SOLAR_CELL)
    # Sky reflection: a short diagonal glint per cell.
    for ox, oy in ((1, 1), (9, 1), (1, 9), (9, 9)):
        for i in range(3):
            img.putpixel((ox + i + 1, oy + 3 - i), SOLAR_CELL_LIGHT)
    noise(img, rng, [SOLAR_CELL], 0.02)
    return img


def solar_panel_side(rng: random.Random) -> Image.Image:
    """The panel's rim; only the bottom four rows are used."""
    img = supply_locker_top(rng)
    for x in range(SIZE):
        img.putpixel((x, 12), SOLAR_GRID)
        img.putpixel((x, 13), SOLAR_CELL)
        img.putpixel((x, 15), HULL_DARK)
    return img


def _solar_dusty(level: int):
    """The clean panel with red dust settled on it; each level keeps the last one's dust and adds more.

    Every level ranks the pixels by the same random key and dusts the top share, so dust only ever
    accumulates — a level-2 panel shows all of level 1's specks plus more, never a different pattern.
    """
    def draw(rng: random.Random) -> Image.Image:
        img = solar_panel_top(random.Random("redplanet:solar_panel"))
        order = random.Random("redplanet:solar_dust")
        keyed = sorted(((order.random(), x, y) for y in range(SIZE) for x in range(SIZE)))
        share = (0.0, 0.18, 0.38, 0.62)[level]
        tone = random.Random(f"redplanet:solar_dust_tone")
        tones = [tone.choice((DUST, DUST_DARK, DUST_LIGHT, (160, 84, 54, 255))) for _ in keyed]
        for i, (_, x, y) in enumerate(keyed[: int(len(keyed) * share)]):
            img.putpixel((x, y), tones[i])
        return img
    return draw


CABLE = (54, 58, 62, 255)
CABLE_LIGHT = (84, 90, 96, 255)
CABLE_DARK = (34, 36, 40, 255)
CABLE_STRIPE = (214, 150, 46, 255)


def cable(rng: random.Random) -> Image.Image:
    """Insulated cable: dark sheath with an amber power stripe.

    The cable model samples the middle of this texture (pixels 6-9) on every face of the core and the
    arms, so the stripe runs through rows and columns 7-8 and shows down the length of each run.
    """
    img = new_image(CABLE)
    noise(img, rng, [CABLE_DARK, CABLE_LIGHT], 0.08)
    for i in range(SIZE):
        for j in (7, 8):
            img.putpixel((i, j), CABLE_STRIPE)
            img.putpixel((j, i), CABLE_STRIPE)
        img.putpixel((i, 6), CABLE_LIGHT)
        img.putpixel((i, 9), CABLE_DARK)
    return img


BATTERY_CELL = (62, 70, 78, 255)
BATTERY_TERM_POS = (196, 58, 46, 255)
BATTERY_TERM_NEG = (40, 40, 44, 255)
LIGHT_RED = (232, 60, 48, 255)
LIGHT_DEAD = (40, 34, 32, 255)


def battery_side(rng: random.Random) -> Image.Image:
    """Casing with ribbed cells behind a yellow charge stripe."""
    img = supply_locker_top(rng)
    for x in range(2, 14):
        for y in range(3, 13):
            img.putpixel((x, y), BATTERY_CELL if x % 3 else HULL_DARK)
    for x in range(2, 14):
        img.putpixel((x, 7), HAZARD)
    return img


def battery_top(rng: random.Random) -> Image.Image:
    """The lid, with a red positive and a black negative terminal."""
    img = supply_locker_top(rng)
    for cx, colour in ((4, BATTERY_TERM_POS), (11, BATTERY_TERM_NEG)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                img.putpixel((cx + dx, 7 + dy), colour)
        img.putpixel((cx - 1, 6), HULL_LIGHT)
    return img


def _battery_front(light, segments: int, hazard: bool = False):
    """The output face: a big socket and a row of condition lights."""
    def draw(rng: random.Random) -> Image.Image:
        img = supply_locker_top(rng)
        # The output socket, where power leaves.
        for y in range(3, 9):
            for x in range(5, 11):
                img.putpixel((x, y), VOID if 6 <= x <= 9 and 4 <= y <= 7 else HULL_DARK)
        img.putpixel((7, 5), CABLE_STRIPE)
        img.putpixel((8, 6), CABLE_STRIPE)
        # Four lamps: how many are lit says how healthy the battery is.
        for i in range(4):
            x = 3 + i * 3
            colour = light if i < segments else LIGHT_DEAD
            for dx in (0, 1):
                img.putpixel((x + dx, 11), colour)
                img.putpixel((x + dx, 12), colour)
        if hazard:
            for x in range(1, SIZE - 1):
                img.putpixel((x, 14), HAZARD if (x // 2) % 2 == 0 else LIGHT_RED)
        return img
    return draw


CONTROLLER_SCREEN = (20, 34, 30, 255)
CONTROLLER_TRACE = (80, 210, 120, 255)


def charge_controller_side(rng: random.Random) -> Image.Image:
    """Casing with a row of cooling fins."""
    img = supply_locker_top(rng)
    for y in range(4, 12, 2):
        for x in range(3, 13):
            img.putpixel((x, y), HULL_DARK)
    return img


def charge_controller_top(rng: random.Random) -> Image.Image:
    img = supply_locker_top(rng)
    for x in range(3, 13):
        img.putpixel((x, 8), CABLE_STRIPE if x % 2 else HULL_DARK)
    return img


def _controller_front(lit: bool):
    def draw(rng: random.Random) -> Image.Image:
        img = supply_locker_top(rng)
        for y in range(3, 9):
            for x in range(3, 13):
                img.putpixel((x, y), CONTROLLER_SCREEN)
        # A charge curve on the readout, rising then flattening: "regulated".
        if lit:
            for x, y in ((4, 7), (5, 6), (6, 5), (7, 5), (8, 4), (9, 4), (10, 4), (11, 4)):
                img.putpixel((x, y), CONTROLLER_TRACE)
        # An arrow pointing out of the front, toward the battery.
        for x, y in ((6, 11), (7, 11), (8, 11), (9, 11), (8, 10), (8, 12)):
            img.putpixel((x, y), CABLE_STRIPE if lit else HULL_DARK)
        img.putpixel((12, 12), CONTROLLER_TRACE if lit else HULL_DARK)
        return img
    return draw


LAMP_GLASS_OFF = (150, 156, 160, 255)
LAMP_GLASS_OFF_DARK = (122, 128, 132, 255)
LAMP_GLASS_ON = (236, 246, 255, 255)
LAMP_GLASS_ON_EDGE = (176, 220, 246, 255)


def _lamp(on: bool):
    """A frosted panel in a metal frame: grey and dull off, near-white with a cool rim when lit."""
    def draw(rng: random.Random) -> Image.Image:
        img = supply_locker_top(rng)
        for y in range(2, 14):
            for x in range(2, 14):
                edge = x in (2, 13) or y in (2, 13)
                if on:
                    img.putpixel((x, y), LAMP_GLASS_ON_EDGE if edge else LAMP_GLASS_ON)
                else:
                    img.putpixel((x, y), LAMP_GLASS_OFF_DARK if edge else LAMP_GLASS_OFF)
        # Frosting.
        tone = random.Random("redplanet:lamp_frost")
        for y in range(3, 13):
            for x in range(3, 13):
                if tone.random() < 0.12:
                    img.putpixel((x, y), (212, 232, 248, 255) if on else LAMP_GLASS_OFF_DARK)
        return img
    return draw


VENT_FRAME = (112, 120, 126, 255)
VENT_SLOT = (16, 18, 20, 255)
VENT_SLAT = (150, 158, 164, 255)
VENT_SLAT_SHADE = (88, 96, 102, 255)


def _vent(open_: bool):
    """A louvred grille in a heavy frame. Open, the slats are tilted and dark gaps show between them;
    shut, they lie flat and overlap into one closed face."""
    def draw(rng: random.Random) -> Image.Image:
        img = new_image(VENT_FRAME)
        for i in range(SIZE):
            img.putpixel((i, 0), HULL_LIGHT)
            img.putpixel((0, i), HULL_LIGHT)
            img.putpixel((i, SIZE - 1), HULL_DARK)
            img.putpixel((SIZE - 1, i), HULL_DARK)
        for y in range(2, 14):
            for x in range(2, 14):
                row = (y - 2) % 3
                if open_:
                    colour = VENT_SLAT if row == 0 else VENT_SLAT_SHADE if row == 1 else VENT_SLOT
                else:
                    colour = VENT_SLAT if row == 0 else VENT_SLAT_SHADE if row == 2 else HULL_SHADOW
                img.putpixel((x, y), colour)
        # Corner bolts.
        for cx, cy in ((1, 1), (14, 1), (1, 14), (14, 14)):
            img.putpixel((cx, cy), RIVET)
        noise(img, rng, [HULL_SHADOW], 0.02)
        return img
    return draw


LCD = (16, 30, 24, 255)
LCD_EDGE = (28, 44, 36, 255)


def air_monitor_front(rng: random.Random) -> Image.Image:
    """The wall monitor's face: a steel bezel round a dark LCD. The readings are drawn over the
    screen live; the art only has the glass."""
    img = new_image(HULL)
    for i in range(SIZE):
        img.putpixel((i, 1), HULL_LIGHT)
        img.putpixel((1, i), HULL_LIGHT)
        img.putpixel((i, 14), HULL_DARK)
        img.putpixel((14, i), HULL_DARK)
    for y in range(3, 13):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (3, 12)
            img.putpixel((x, y), LCD_EDGE if edge else LCD)
    for cx, cy in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((cx, cy), RIVET)
    noise(img, rng, [HULL_SHADOW], 0.02)
    for y in range(3, 13):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (3, 12)
            img.putpixel((x, y), LCD_EDGE if edge else LCD)
    return img


def air_monitor_side(rng: random.Random) -> Image.Image:
    img = new_image(HULL_SHADOW)
    noise(img, rng, [HULL_DARK], 0.05)
    return img


VENT_LIGHT = (255, 48, 40, 255)
VENT_LIGHT_RIM = (120, 20, 18, 255)


def vent_light(rng: random.Random) -> Image.Image:
    """The tripped vent's warning light: a small red dot in the top-right corner, drawn as an overlay
    over the shut vent and lit at full brightness so it shows in the dark."""
    img = new_image()
    for x, y in ((12, 2), (13, 2), (12, 3), (13, 3)):
        img.putpixel((x, y), VENT_LIGHT)
    for x, y in ((11, 2), (11, 3), (14, 2), (14, 3), (12, 1), (13, 1), (12, 4), (13, 4)):
        img.putpixel((x, y), VENT_LIGHT_RIM)
    return img


RTG_DEAD = (60, 44, 34, 255)
SPARK = (255, 214, 120, 255)


def broken_rtg_side(rng: random.Random) -> Image.Image:
    """The RTG's finned canister, scorched, a fin bent out and the hazard band half burnt away."""
    img = rtg_side(random.Random("redplanet:rtg"))
    for _ in range(40):
        x, y = rng.randrange(SIZE), rng.randrange(2, SIZE - 2)
        img.putpixel((x, y), SOOT if rng.random() < 0.6 else SOOT_LIGHT)
    # A sheared coupling: a dark gash across the band.
    for x in range(4, 12):
        y = 7 + (x - 4) // 3
        img.putpixel((x, y), VOID)
        img.putpixel((x, y + 1), SOOT)
    img.putpixel((9, 8), SPARK)
    return img


def broken_rtg_top(rng: random.Random) -> Image.Image:
    """The cap with its core gone cold and dark."""
    img = rtg_top(random.Random("redplanet:rtg"))
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), RTG_DEAD)
    img.putpixel((7, 7), SOOT)
    noise(img, rng, [SOOT, SOOT_LIGHT], 0.08)
    return img


CABLE_COPPER = (196, 116, 64, 255)
CABLE_COPPER_DARK = (132, 72, 40, 255)
CABLE_CAP = (70, 76, 82, 255)


def sealed_cable(rng: random.Random) -> Image.Image:
    """A sealed conduit block: heavy casing with a hazard edge and a capped port in the middle of
    each face. The cap is what shows on a disconnected face."""
    img = supply_locker_top(random.Random("redplanet:supply_locker_top"))
    for i in range(SIZE):
        if (i // 2) % 2 == 0:
            for edge in (1, SIZE - 2):
                img.putpixel((i, edge), HAZARD)
                img.putpixel((edge, i), HAZARD)
    for y in range(5, 11):
        for x in range(5, 11):
            ring = x in (5, 10) or y in (5, 10)
            img.putpixel((x, y), HULL_DARK if ring else CABLE_CAP)
    img.putpixel((7, 7), HULL_SHADOW)
    img.putpixel((8, 8), HULL_SHADOW)
    return img


def sealed_access_panel(rng: random.Random) -> Image.Image:
    """The empty sealed access panel: the sealed casing with its hazard edge, and an open square
    socket in the middle of each face, bolted at the corners, waiting for a cable, duct, pipe or wire."""
    img = supply_locker_top(random.Random("redplanet:supply_locker_top"))
    for i in range(SIZE):
        if (i // 2) % 2 == 0:
            for edge in (1, SIZE - 2):
                img.putpixel((i, edge), HAZARD)
                img.putpixel((edge, i), HAZARD)
    for y in range(4, 12):
        for x in range(4, 12):
            ring = x in (4, 11) or y in (4, 11)
            img.putpixel((x, y), HULL_LIGHT if ring else HULL_DARK)
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), HULL_SHADOW if (x + y) % 3 else HULL_DARK)
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        img.putpixel((x, y), HULL_SHADOW)
    return img


def sealed_cable_port(rng: random.Random) -> Image.Image:
    """Drawn over a connected face: the cap gone, copper contacts showing. Transparent elsewhere."""
    img = new_image()
    for y in range(5, 11):
        for x in range(5, 11):
            ring = x in (5, 10) or y in (5, 10)
            img.putpixel((x, y), CABLE_COPPER_DARK if ring else CABLE_COPPER)
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        img.putpixel((x, y), (240, 170, 100, 255))
    return img


COIL_COLD = (96, 62, 40, 255)
COIL_COLD_SHADE = (66, 42, 28, 255)
COIL_HOT = (255, 120, 40, 255)
COIL_HOT_SHADE = (210, 70, 24, 255)


def _resistor_side(hot: bool):
    """A ventilated load bank: a cage of coiled elements behind bars, glowing orange while it burns."""
    def draw(rng: random.Random) -> Image.Image:
        img = supply_locker_top(random.Random("redplanet:supply_locker_top"))
        for y in range(3, 13):
            for x in range(2, 14):
                if x % 3 == 2:
                    img.putpixel((x, y), HULL_LIGHT)  # bars
                else:
                    loop = (y + x // 3) % 2 == 0
                    if hot:
                        img.putpixel((x, y), COIL_HOT if loop else COIL_HOT_SHADE)
                    else:
                        img.putpixel((x, y), COIL_COLD if loop else COIL_COLD_SHADE)
        for x in range(4, 12):
            img.putpixel((x, 14), HAZARD if (x // 2) % 2 == 0 else HULL_DARK)
        return img
    return draw


def resistor_top(rng: random.Random) -> Image.Image:
    """Its top: a fan grille."""
    img = supply_locker_top(random.Random("redplanet:supply_locker_top"))
    for y in range(3, 13):
        for x in range(3, 13):
            dx, dy = x - 7.5, y - 7.5
            if dx * dx + dy * dy <= 25:
                img.putpixel((x, y), VENT_SLOT if (x + y) % 2 == 0 else HULL_DARK)
    img.putpixel((7, 7), HULL)
    img.putpixel((8, 8), HULL)
    return img


GLOW = (90, 200, 255, 255)
GLOW_BRIGHT = (200, 240, 255, 255)
GLOW_DEEP = (52, 140, 214, 255)
GLOW_CAP = (120, 128, 136, 255)


def glow_stick(rng: random.Random) -> Image.Image:
    """A chemical light stick, drawn where vanilla's torch model samples it: columns 7-8, rows 6-15."""
    img = new_image()
    for y in range(6, 16):
        for x in (7, 8):
            if y >= 14:
                colour = GLOW_CAP
            elif y <= 7:
                colour = GLOW_BRIGHT
            else:
                colour = GLOW if x == 7 else GLOW_DEEP
            img.putpixel((x, y), colour)
    return img


def _ore(rng: random.Random, body, shade, light, centres) -> Image.Image:
    """Rust stone with rounded mineral nodules set into it, like vanilla's ores.

    Nodules sit at fixed, spread-out centres rather than random ones: random placement let them
    overlap or crowd an edge, and a block that shows only a couple of pixels of ore does not read as
    ore at all.
    """
    img = rust_stone(random.Random("redplanet:rust_stone"))
    for cx, cy in centres:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                corner = dx != 0 and dy != 0
                if corner and rng.random() < 0.6:
                    continue
                img.putpixel((cx + dx, cy + dy), shade if dy == 1 or dx == 1 else body)
        img.putpixel((cx - 1 if rng.random() < 0.5 else cx, cy - 1), light)
    return img


ORE_CENTRES = ((3, 3), (11, 2), (7, 7), (2, 11), (12, 11), (8, 13))


def hematite_ore(rng: random.Random) -> Image.Image:
    """Hematite as it really looks: steel-grey nodules with a red streak — distinct from the red rock."""
    return _ore(rng, (92, 80, 84, 255), (58, 48, 52, 255), (214, 74, 52, 255), ORE_CENTRES)


def ilmenite_ore(rng: random.Random) -> Image.Image:
    """Titanium ore: near-black nodules with silver glints, so it reads as the rarer, harder metal."""
    return _ore(rng, (34, 34, 40, 255), (20, 20, 24, 255), (205, 208, 222, 255), ORE_CENTRES[1:5] + ((5, 12),))


def permafrost(rng: random.Random) -> Image.Image:
    """Ice veins through the rock: pale blue seams, so water is easy to spot underground."""
    img = rust_stone(random.Random("redplanet:rust_stone"))
    for _ in range(3):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        for _ in range(rng.randint(8, 14)):
            img.putpixel((x % SIZE, y % SIZE), (180, 215, 235, 255))
            if rng.random() < 0.3:
                img.putpixel(((x + 1) % SIZE, y % SIZE), (235, 245, 250, 255))
            x += rng.choice((-1, 0, 1))
            y += rng.choice((0, 1))
    return img


def raw_titanium(rng: random.Random) -> Image.Image:
    """A lump of raw ore, shaped like vanilla's raw metals so it reads as the same kind of item."""
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = (x - 7.5) / 6.0, (y - 8.5) / 5.0
            if dx * dx + dy * dy + rng.uniform(-0.15, 0.15) <= 1.0:
                img.putpixel((x, y), (118, 120, 128, 255))
    for y in range(SIZE):
        for x in range(SIZE):
            if img.getpixel((x, y))[3] == 0:
                continue
            roll = rng.random()
            if roll < 0.2:
                img.putpixel((x, y), (70, 72, 80, 255))
            elif roll < 0.3:
                img.putpixel((x, y), (176, 180, 190, 255))
    return img


def titanium_ingot(rng: random.Random) -> Image.Image:
    """A bar in vanilla's ingot shape, cool silver-blue so it is not mistaken for iron."""
    img = new_image()
    body = (168, 176, 190, 255)
    top = (214, 222, 232, 255)
    shade = (110, 118, 132, 255)
    for y in range(6, 12):
        inset = (11 - y) // 2
        for x in range(2 + inset, 14 - inset):
            img.putpixel((x, y), body)
    for x in range(5, 11):
        img.putpixel((x, 6), top)
        img.putpixel((x, 7), top)
    for x in range(2, 14):
        img.putpixel((x, 11), shade)
    for y in range(6, 12):
        inset = (11 - y) // 2
        img.putpixel((13 - inset, y), shade)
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


# --- CO2 scrubber ---
SCRUB_GREEN = (88, 200, 110, 255)
SCRUB_GREEN_DIM = (44, 92, 56, 255)
SCRUB_GREEN_HOT = (180, 255, 190, 255)
FILTER_PLEAT = (214, 206, 178, 255)
FILTER_PLEAT_SHADE = (160, 152, 128, 255)


def co2_scrubber_side(rng: random.Random) -> Image.Image:
    """Casing with a green stripe, so it reads apart from the blue generator and amber fabricator."""
    img = supply_locker_top(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, 11), SCRUB_GREEN_DIM)
        img.putpixel((x, 12), HULL_DARK)
    return img


def co2_scrubber_top(rng: random.Random) -> Image.Image:
    """A round fan grille: where the room's air is drawn through."""
    img = supply_locker_top(rng)
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 6.2:
                img.putpixel((x, y), VENT_OFF if (x + y) % 3 else HULL_DARK)
            elif d <= 7.0:
                img.putpixel((x, y), HULL_DARK)
    for x in range(6, 10):
        for y in range(6, 10):
            img.putpixel((x, y), HULL)
    return img


def _scrubber_front(rng: random.Random, filtered: bool, light) -> Image.Image:
    img = supply_locker_top(rng)
    # The filter bay: a pleated cartridge when one is fitted, an empty dark slot when not.
    for y in range(2, 11):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (2, 10)
            if edge:
                img.putpixel((x, y), HULL_DARK)
            elif filtered:
                img.putpixel((x, y), FILTER_PLEAT if x % 2 == 0 else FILTER_PLEAT_SHADE)
            else:
                img.putpixel((x, y), VOID)
    # The status light, under the bay.
    for x in range(6, 10):
        img.putpixel((x, 13), light)
    return img


def co2_scrubber_front(rng: random.Random) -> Image.Image:
    """A filter in, nothing to scrub: a dim green light."""
    return _scrubber_front(rng, True, SCRUB_GREEN_DIM)


def co2_scrubber_front_on(rng: random.Random) -> Image.Image:
    """Scrubbing: a bright green light."""
    img = _scrubber_front(rng, True, SCRUB_GREEN)
    img.putpixel((7, 13), SCRUB_GREEN_HOT)
    img.putpixel((8, 13), SCRUB_GREEN_HOT)
    return img


def co2_scrubber_front_empty(rng: random.Random) -> Image.Image:
    """No filter: an empty bay and a red light."""
    return _scrubber_front(rng, False, (200, 44, 36, 255))



# --- Ducts and supply vents ---
DUCT = (176, 186, 194, 255)
DUCT_SHADE = (128, 138, 146, 255)
DUCT_BAND = (90, 150, 190, 255)


def duct(rng: random.Random) -> Image.Image:
    """Pale steel ducting with a blue band every half block, so it reads apart from cable."""
    img = new_image(DUCT)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL_LIGHT)
        img.putpixel((i, SIZE - 1), DUCT_SHADE)
    for y in range(SIZE):
        for x in (3, 4, 11, 12):
            img.putpixel((x, y), DUCT_BAND if x in (4, 12) else DUCT_SHADE)
    noise(img, rng, [DUCT_SHADE, HULL_LIGHT], 0.04)
    return img


def sealed_duct(rng: random.Random) -> Image.Image:
    """A hull panel with a duct's round mouth through the middle."""
    img = hull_plating(rng)
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 3.2:
                img.putpixel((x, y), VENT_OFF)
            elif d <= 4.6:
                img.putpixel((x, y), DUCT)
            elif d <= 5.4:
                img.putpixel((x, y), DUCT_BAND)
    return img


def supply_vent_side(rng: random.Random) -> Image.Image:
    """Casing with a duct collar."""
    img = supply_locker_top(rng)
    for y in range(5, 11):
        for x in range(5, 11):
            edge = x in (5, 10) or y in (5, 10)
            img.putpixel((x, y), DUCT_BAND if edge else DUCT)
    return img


def _supply_vent_front(rng: random.Random, light) -> Image.Image:
    img = supply_locker_top(rng)
    # A round-cornered grille of slats.
    for y in range(2, 13):
        for x in range(2, 14):
            if (x in (2, 13)) and (y in (2, 12)):
                continue
            img.putpixel((x, y), HULL_DARK if y % 2 == 0 else VENT_OFF)
    for x in range(6, 10):
        img.putpixel((x, 14), light)
    return img


def supply_vent_front(rng: random.Random) -> Image.Image:
    return _supply_vent_front(rng, VENT_OFF)


def supply_vent_front_flowing(rng: random.Random) -> Image.Image:
    return _supply_vent_front(rng, VENT_ON)


def supply_vent_front_blocked(rng: random.Random) -> Image.Image:
    return _supply_vent_front(rng, (200, 44, 36, 255))


# --- Storage tank ---
TANK_SHELL = (196, 200, 204, 255)
TANK_SHELL_SHADE = (150, 156, 162, 255)
GAUGE_AIR = (110, 200, 240, 255)
GAUGE_AIR_HI = (190, 235, 255, 255)


def storage_tank_side(rng: random.Random) -> Image.Image:
    """The lower half of the two-block air tank: shell, blue duct band, and the end ring at its foot
    only, so it runs on into the upper half without a seam."""
    return _tank_shell(rng, top_ring=False, bottom_ring=True)


def storage_tank_upper_side(rng: random.Random) -> Image.Image:
    """The upper half of the air tank: shell and band, with the end ring at its top only."""
    return _tank_shell(random.Random("redplanet:storage_tank_upper"), top_ring=True, bottom_ring=False)


def _tank_shell(rng: random.Random, top_ring: bool = True, bottom_ring: bool = True) -> Image.Image:
    """A pale pressure vessel: a rounded shell between dark end rings, with a blue duct band."""
    img = new_image(TANK_SHELL)
    for y in range(SIZE):
        for x in range(SIZE):
            # Shade the left and right edges so the shell reads as curved.
            if x in (0, SIZE - 1):
                img.putpixel((x, y), HULL_DARK)
            elif x in (1, 2, SIZE - 3, SIZE - 2):
                img.putpixel((x, y), TANK_SHELL_SHADE)
    rows = ((0, 1) if top_ring else ()) + ((SIZE - 2, SIZE - 1) if bottom_ring else ())
    for x in range(SIZE):
        for y in rows:
            img.putpixel((x, y), HULL_DARK if y in (0, SIZE - 1) else TANK_SHELL_SHADE)
        img.putpixel((x, 7), DUCT_BAND)
        img.putpixel((x, 8), DUCT_SHADE)
    for x in (3, 12):
        for y in (3, 12):
            img.putpixel((x, y), HULL_LIGHT)
    noise(img, rng, [TANK_SHELL_SHADE, HULL_LIGHT], 0.03)
    return img


def _gas_tank_side(rng: random.Random, band: tuple, band_shade: tuple) -> Image.Image:
    """A squat pressure cylinder: the storage tank's shell, with two bands in the gas's colour."""
    img = _tank_shell(rng)
    for x in range(SIZE):
        for y, colour in ((4, band), (5, band_shade), (10, band), (11, band_shade)):
            img.putpixel((x, y), colour)
        # Over the storage tank's blue duct band: plain shell here.
        img.putpixel((x, 7), TANK_SHELL)
        img.putpixel((x, 8), TANK_SHELL_SHADE)
    return img


def hydrogen_tank_side(rng: random.Random) -> Image.Image:
    """Hydrogen: red bands, as hydrogen cylinders are marked."""
    return _gas_tank_side(rng, (196, 52, 46, 255), (140, 34, 30, 255))


def methane_tank_side(rng: random.Random) -> Image.Image:
    """Methane: yellow-orange bands."""
    return _gas_tank_side(rng, (226, 164, 40, 255), (168, 116, 24, 255))


def copper_cable(rng: random.Random) -> Image.Image:
    """Copper cable: a brown sheath with a bright copper stripe, sampled like the iron cable's."""
    img = new_image((92, 54, 40, 255))
    noise(img, rng, [(70, 40, 30, 255), (112, 70, 52, 255)], 0.08)
    for i in range(SIZE):
        for j in (7, 8):
            img.putpixel((i, j), (226, 130, 74, 255))
            img.putpixel((j, i), (226, 130, 74, 255))
        img.putpixel((i, 6), (112, 70, 52, 255))
        img.putpixel((i, 9), (70, 40, 30, 255))
    return img


def gas_tank_top(rng: random.Random) -> Image.Image:
    """The domed end: shell with a dark valve boss in the middle."""
    img = new_image(TANK_SHELL)
    for y in range(SIZE):
        for x in range(SIZE):
            if x in (0, SIZE - 1) or y in (0, SIZE - 1):
                img.putpixel((x, y), HULL_DARK)
            elif x in (1, SIZE - 2) or y in (1, SIZE - 2):
                img.putpixel((x, y), TANK_SHELL_SHADE)
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), HULL_DARK)
    img.putpixel((7, 7), HULL_LIGHT)
    noise(img, rng, [TANK_SHELL_SHADE, HULL_LIGHT], 0.03)
    return img


def _storage_tank_front(rng: random.Random, quarters: int) -> Image.Image:
    img = storage_tank_side(rng)
    # The gauge: a framed glass window filled from the bottom, a quarter per mark.
    for y in range(2, 14):
        for x in range(5, 11):
            img.putpixel((x, y), HULL_DARK)
    level = {0: 13, 1: 10, 2: 8, 3: 5, 4: 3}[quarters]
    for y in range(3, 13):
        for x in range(6, 10):
            if y >= level:
                img.putpixel((x, y), GAUGE_AIR_HI if y == level else GAUGE_AIR)
            else:
                img.putpixel((x, y), VOID)
    # Marks at each quarter.
    for y in (5, 8, 10):
        img.putpixel((10, y), HULL_LIGHT)
    return img


def storage_tank_front_0(rng: random.Random) -> Image.Image:
    return _storage_tank_front(rng, 0)


def storage_tank_front_1(rng: random.Random) -> Image.Image:
    return _storage_tank_front(rng, 1)


def storage_tank_front_2(rng: random.Random) -> Image.Image:
    return _storage_tank_front(rng, 2)


def storage_tank_front_3(rng: random.Random) -> Image.Image:
    return _storage_tank_front(rng, 3)


def storage_tank_front_4(rng: random.Random) -> Image.Image:
    return _storage_tank_front(rng, 4)


def _storage_tank_top(rng: random.Random, light) -> Image.Image:
    img = storage_tank_side(rng)
    # A round valve cap with a ring light around it.
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 2.6:
                img.putpixel((x, y), HULL_LIGHT if (x + y) % 2 else TANK_SHELL_SHADE)
            elif d <= 3.6:
                img.putpixel((x, y), HULL_DARK)
            elif d <= 4.8:
                img.putpixel((x, y), light)
            elif d <= 5.6:
                img.putpixel((x, y), HULL_DARK)
    return img


def storage_tank_top(rng: random.Random) -> Image.Image:
    """Holding: the ring is dark."""
    return _storage_tank_top(rng, VENT_OFF)


def storage_tank_top_releasing(rng: random.Random) -> Image.Image:
    """Letting air out: a cyan ring."""
    return _storage_tank_top(rng, VENT_ON)


def storage_tank_top_pumping(rng: random.Random) -> Image.Image:
    """Pumping air in: an amber ring."""
    return _storage_tank_top(rng, LIGHT_AMBER)


# name -> (draw function, seed key). The seed key defaults to the name; a connected-texture family
# shares one so its tiles line up.
DOOR_LIGHT_OK = (88, 190, 96, 255)
DOOR_WINDOW = (36, 44, 52, 255)
DOOR_GLINT = (120, 150, 170, 255)


def _door_panel(rng: random.Random) -> Image.Image:
    """A pressure door's steel face: lit from the top-left, a heavy frame, no rivets to snag on."""
    img = new_image(HULL)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL_LIGHT)
        img.putpixel((0, i), HULL_LIGHT)
        img.putpixel((i, SIZE - 1), HULL_SHADOW)
        img.putpixel((SIZE - 1, i), HULL_SHADOW)
    # An inset panel, so the door has a frame and a face.
    for i in range(2, SIZE - 2):
        img.putpixel((i, 2), HULL_SHADOW)
        img.putpixel((2, i), HULL_SHADOW)
        img.putpixel((i, SIZE - 3), HULL_LIGHT)
        img.putpixel((SIZE - 3, i), HULL_LIGHT)
    noise(img, rng, [HULL_SHADOW, HULL_LIGHT], 0.04)
    return img


def ship_door_top(rng: random.Random) -> Image.Image:
    """The upper half: a small round-cornered porthole and a hazard band along the top edge."""
    img = _door_panel(rng)
    for x in range(1, SIZE - 1):
        if (x // 2) % 2 == 0:
            img.putpixel((x, 1), HAZARD)
    _fill(img, 4, 4, 12, 11, HULL_DARK)
    _fill(img, 5, 5, 11, 10, DOOR_WINDOW)
    for x, y in ((5, 5), (6, 5), (5, 6)):
        img.putpixel((x, y), DOOR_GLINT)
    return img


def ship_door_bottom(rng: random.Random) -> Image.Image:
    """The lower half: a handle plate with a green ready light, and a hazard kick plate."""
    img = _door_panel(rng)
    for x in range(1, SIZE - 1):
        if (x // 2) % 2 == 0:
            img.putpixel((x, SIZE - 2), HAZARD)
    _fill(img, 10, 3, 14, 8, HULL_DARK)
    _fill(img, 11, 4, 13, 5, DOOR_LIGHT_OK)
    _fill(img, 11, 6, 13, 7, HULL_SHADOW)
    # A seam where the two halves meet reads as one door.
    for x in range(1, SIZE - 1):
        img.putpixel((x, 0), HULL_DARK)
    return img


def ship_door_item(rng: random.Random) -> Image.Image:
    """The whole door, upright and seen from the front."""
    img = new_image()
    top = ship_door_top(random.Random("redplanet:ship_door_top"))
    bottom = ship_door_bottom(random.Random("redplanet:ship_door_bottom"))
    for y in range(16):
        for x in range(16):
            source = top if y < 8 else bottom
            sy = (y * 2) % 16
            sx = x
            # Squash each half to eight rows by taking every second row, and narrow to ten columns.
            if 3 <= x < 13:
                img.putpixel((x, y), source.getpixel((round((x - 3) * 15 / 9), sy)))
    for x in range(3, 13):
        img.putpixel((x, 0), HULL_LIGHT)
        img.putpixel((x, 15), HULL_DARK)
    for y in range(16):
        img.putpixel((3, y), HULL_LIGHT)
        img.putpixel((12, y), HULL_SHADOW)
    return img


TEXTURES = {
    "hull_plating": (hull_plating, "hull_plating"),
    "scorched_hull_plating": (scorched_hull_plating, "scorched_hull_plating"),
    "torn_hull_plating": (torn_hull_plating, "torn_hull_plating"),
    "hull_frame": (hull_frame, "hull_frame"),
    "hull_frame_edge": (hull_frame_edge, "hull_frame_edge"),
    "reinforced_bulkhead": (reinforced_bulkhead, "reinforced_bulkhead"),
    "cracked_viewport": (cracked_viewport, "cracked_viewport"),
    "cryo_padding": (cryo_padding, "cryo_padding"),
    "cryo_panel": (cryo_panel, "cryo_panel"),
    "supply_locker_side": (supply_locker_side, "supply_locker"),
    "supply_locker_front": (supply_locker_front, "supply_locker"),
    "supply_locker_top": (supply_locker_top, "supply_locker"),
    "rtg_side": (rtg_side, "rtg"),
    "rtg_top": (rtg_top, "rtg"),
    "oxygen_generator_side": (oxygen_generator_side, "oxygen_generator"),
    "oxygen_generator_front": (oxygen_generator_front, "oxygen_generator"),
    "oxygen_generator_front_on": (oxygen_generator_front_on, "oxygen_generator"),
    "oxygen_generator_top": (oxygen_generator_top, "oxygen_generator"),
    "oxygen_generator_front_leaking": (oxygen_generator_front_leaking, "oxygen_generator"),
    "oxygen_generator_front_unpowered": (oxygen_generator_front_unpowered, "oxygen_generator"),
    "fabricator_side": (fabricator_side, "fabricator"),
    "fabricator_front": (fabricator_front, "fabricator"),
    "fabricator_front_on": (fabricator_front_on, "fabricator"),
    "fabricator_top": (fabricator_top, "fabricator"),
    "recycler_side": (recycler_side, "recycler"),
    "recycler_front": (recycler_front, "recycler"),
    "recycler_front_on": (recycler_front_on, "recycler"),
    "recycler_top": (recycler_top, "recycler"),
    "solar_panel_top": (solar_panel_top, "solar_panel"),
    "habitat_soil": (habitat_soil, "habitat_soil"),
    "solar_panel_side": (solar_panel_side, "solar_panel"),
    "hematite_ore": (hematite_ore, "hematite_ore"),
    "ilmenite_ore": (ilmenite_ore, "ilmenite_ore"),
    "permafrost": (permafrost, "permafrost"),
    "regolith": (regolith, "regolith"),
    "rust_stone": (rust_stone, "rust_stone"),
    "rust_cobblestone": (rust_cobblestone, "rust_cobblestone"),
    "scorched_regolith": (scorched_regolith, "scorched_regolith"),
    "impact_slag": (impact_slag, "impact_slag"),
    "solar_panel_top_dust1": (_solar_dusty(1), "solar_panel"),
    "solar_panel_top_dust2": (_solar_dusty(2), "solar_panel"),
    "solar_panel_top_dust3": (_solar_dusty(3), "solar_panel"),
    "cable": (cable, "cable"),
    "battery_side": (battery_side, "battery"),
    "battery_top": (battery_top, "battery"),
    "battery_front_0": (_battery_front(LIGHT_GREEN, 4), "battery"),
    "battery_front_1": (_battery_front(LIGHT_AMBER, 3), "battery"),
    "battery_front_2": (_battery_front(LIGHT_RED, 1), "battery"),
    "battery_front_3": (_battery_front(LIGHT_DEAD, 0), "battery"),
    "battery_front_overcharging": (_battery_front(LIGHT_RED, 4, hazard=True), "battery"),
    "charge_controller_side": (charge_controller_side, "charge_controller"),
    "charge_controller_top": (charge_controller_top, "charge_controller"),
    "charge_controller_front": (_controller_front(False), "charge_controller"),
    "charge_controller_front_on": (_controller_front(True), "charge_controller"),
    "lamp": (_lamp(False), "lamp"),
    "lamp_on": (_lamp(True), "lamp"),
    "vent": (_vent(True), "vent"),
    "vent_closed": (_vent(False), "vent"),
    "vent_light": (vent_light, "vent"),
    "air_monitor_front": (air_monitor_front, "air_monitor"),
    "air_monitor_side": (air_monitor_side, "air_monitor"),
    "co2_scrubber_side": (co2_scrubber_side, "co2_scrubber"),
    "duct": (duct, "duct"),
    "sealed_duct": (sealed_duct, "sealed_duct"),
    "supply_vent_side": (supply_vent_side, "supply_vent"),
    "supply_vent_front": (supply_vent_front, "supply_vent"),
    "supply_vent_front_flowing": (supply_vent_front_flowing, "supply_vent"),
    "supply_vent_front_blocked": (supply_vent_front_blocked, "supply_vent"),
    "storage_tank_side": (storage_tank_side, "storage_tank"),
    "storage_tank_upper_side": (storage_tank_upper_side, "storage_tank"),
    "storage_tank_front_0": (storage_tank_front_0, "storage_tank"),
    "storage_tank_front_1": (storage_tank_front_1, "storage_tank"),
    "storage_tank_front_2": (storage_tank_front_2, "storage_tank"),
    "storage_tank_front_3": (storage_tank_front_3, "storage_tank"),
    "storage_tank_front_4": (storage_tank_front_4, "storage_tank"),
    "storage_tank_top": (storage_tank_top, "storage_tank"),
    "storage_tank_top_releasing": (storage_tank_top_releasing, "storage_tank"),
    "storage_tank_top_pumping": (storage_tank_top_pumping, "storage_tank"),
    "co2_scrubber_top": (co2_scrubber_top, "co2_scrubber"),
    "co2_scrubber_front": (co2_scrubber_front, "co2_scrubber"),
    "co2_scrubber_front_on": (co2_scrubber_front_on, "co2_scrubber"),
    "co2_scrubber_front_empty": (co2_scrubber_front_empty, "co2_scrubber"),
    "broken_rtg_side": (broken_rtg_side, "broken_rtg"),
    "broken_rtg_top": (broken_rtg_top, "broken_rtg"),
    "resistor_side": (_resistor_side(False), "resistor"),
    "resistor_side_on": (_resistor_side(True), "resistor"),
    "resistor_top": (resistor_top, "resistor"),
    "sealed_cable": (sealed_cable, "sealed_cable"),
    "ship_door_top": (ship_door_top, "ship_door_top"),
    "ship_door_bottom": (ship_door_bottom, "ship_door_bottom"),
    "sealed_cable_port": (sealed_cable_port, "sealed_cable"),
    "glow_stick": (glow_stick, "glow_stick"),
}
TEXTURES.update(connected_tiles("reinforced_bulkhead", reinforced_bulkhead))
TEXTURES.update(connected_tiles("cracked_viewport", cracked_viewport))


# --- Space suit -------------------------------------------------------------------------------

SUIT = (222, 224, 218, 255)
SUIT_SHADE = (176, 180, 178, 255)
SUIT_DARK = (120, 124, 126, 255)
SUIT_ACCENT = (214, 110, 44, 255)
VISOR = (58, 48, 30, 255)
VISOR_GLINT = (196, 164, 92, 255)
CRACK = (30, 28, 26, 255)
TANK = (150, 172, 186, 255)
TANK_SHADE = (98, 116, 128, 255)
KIT_RED = (190, 48, 40, 255)

# Letters in the masks below map to these colours; '.' is transparent.
SUIT_PALETTE = {
    "w": SUIT, "s": SUIT_SHADE, "d": SUIT_DARK, "o": SUIT_ACCENT, "v": VISOR, "g": VISOR_GLINT,
    "t": TANK, "u": TANK_SHADE, "k": HULL_DARK, "r": KIT_RED, "c": CRACK,
    "L": (16, 30, 24, 255), "B": (52, 58, 64, 255), "b": (86, 94, 101, 255), "G": (92, 255, 122, 255),
    "A": (255, 179, 0, 255),
}


def from_mask(rows) -> Image.Image:
    img = new_image()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), SUIT_PALETTE[ch])
    return img


HELMET_MASK = [
    "................",
    "................",
    ".....swwwws.....",
    "....swwwwwwws...",
    "...swwwwwwwwws..",
    "...wwvvvvvvvww..",
    "..swvvgvvvvvvws.",
    "..swvgvvvvvvvws.",
    "..swvvvvvvvvvws.",
    "..swwvvvvvvvwws.",
    "...swwwwwwwwws..",
    "...sddddddddds..",
    "....oooooooo....",
    "................",
    "................",
    "................",
]
CHEST_MASK = [
    "................",
    "...ss......ss...",
    "..swwss..sswws..",
    ".swwwwwwwwwwwws.",
    ".swwwwwwwwwwwws.",
    ".oww.wdkkdw.wwo.",
    ".sww.wkrokw.wws.",
    ".sww.wdkkdw.wws.",
    "..ss.wwwwww.ss..",
    ".....wwwwww.....",
    ".....wwwwww.....",
    ".....wwwwww.....",
    ".....oooooo.....",
    ".....ssssss.....",
    "................",
    "................",
]
LEGGINGS_MASK = [
    "................",
    "................",
    "....oooooooo....",
    "....wwwwwwww....",
    "....wwwwwwww....",
    "....wwws.www....",
    "....wwws.www....",
    "....wwws.www....",
    "....swws.sww....",
    "....oows.oow....",
    "....wwws.www....",
    "....wwws.www....",
    "....swws.sww....",
    "....ssss.sss....",
    "................",
    "................",
]
BOOTS_MASK = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..wwws....swww..",
    "..wwws....swww..",
    "..oows....swoo..",
    "..wwws....swww..",
    "..wwwws..swwww..",
    ".swwwwws.swwwwws",
    ".dddddds.sdddddd",
    "................",
    "................",
    "................",
]
TANK_MASK = [
    "................",
    "......kkkk......",
    ".......dd.......",
    "......tttt......",
    ".....ttttuu.....",
    ".....wttttu.....",
    ".....ttttuu.....",
    ".....ttttuu.....",
    ".....oooooo.....",
    ".....ttttuu.....",
    ".....tLLLLu.....",
    ".....tLLLLu.....",
    ".....ttttuu.....",
    "......uuuu......",
    "................",
    "................",
]
REPAIR_KIT_MASK = [
    "................",
    "................",
    "......kkkk......",
    "......k..k......",
    "..oooooooooooo..",
    "..owwwwwwwwwwo..",
    "..owwwwrrwwwwo..",
    "..owwwwrrwwwwo..",
    "..owwrrrrrrwwo..",
    "..owwrrrrrrwwo..",
    "..owwwwrrwwwwo..",
    "..owwwwrrwwwwo..",
    "..owwwwwwwwwwo..",
    "..oooooooooooo..",
    "................",
    "................",
]

# A jagged split, drawn over a piece's icon where it is opaque, to mark it broken.
CRACK_PATH = [(9, 2), (8, 3), (8, 4), (7, 5), (8, 6), (7, 7), (6, 8), (7, 9), (6, 10), (5, 11), (6, 12), (5, 13),
              (10, 4), (11, 5), (11, 6)]


def wrench(rng: random.Random) -> Image.Image:
    """An open-ended wrench, diagonal like vanilla's tools, with the hazard-orange grip of the kit.

    Drawn rather than masked: the jaw is a ring with a notch cut toward the top-right corner, the
    shaft a two-pixel diagonal, the grip the last stretch of it in orange.
    """
    img = new_image()
    metal, metal_light, metal_dark = (170, 178, 186, 255), (214, 220, 226, 255), (96, 104, 110, 255)
    # Jaw: a ring around (11, 4) with an opening toward the top-right.
    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = x - 11, y - 4
            d2 = dx * dx + dy * dy
            notch = dx >= 0 and dy <= 0 and abs(dx + dy) <= 1 + (dx - dy) // 2
            if 3 <= d2 <= 12 and not (dx > 0 and dy < 0 and dx - dy >= 2 and abs(dx + dy) <= 1):
                img.putpixel((x, y), metal_light if dx + dy < 0 else metal)
    # Shaft from the jaw down to the grip, two pixels wide.
    for i in range(7):
        x, y = 8 - i, 7 + i
        img.putpixel((x, y), metal_light)
        img.putpixel((x + 1, y), metal_dark)
    # Grip.
    for i in range(4):
        x, y = 2 - i + 3, 13 + i - 3
        img.putpixel((x - 3, y + 3) if False else (x, y), SUIT_ACCENT)
    for x, y in ((1, 14), (2, 13), (3, 12), (2, 14), (3, 13), (4, 12)):
        img.putpixel((x, y), SUIT_ACCENT if (x + y) % 2 else (176, 86, 32, 255))
    return img


# The band under the jaw shows the wrench's mode: blue items, yellow power, green gas.
WRENCH_MODE_COLOURS = {
    "items": ((84, 150, 236, 255), (44, 92, 170, 255)),
    "power": ((240, 206, 64, 255), (176, 140, 24, 255)),
    "gas": ((96, 206, 110, 255), (40, 134, 60, 255)),
    "fluids": ((90, 220, 230, 255), (30, 140, 160, 255)),
}


def wrench_mode(mode):
    light, dark = WRENCH_MODE_COLOURS[mode]

    def drawn(rng: random.Random) -> Image.Image:
        img = wrench(rng)
        for i in range(2):
            x, y = 8 - i, 7 + i
            img.putpixel((x, y), light)
            img.putpixel((x + 1, y), dark)
        return img
    return drawn


def broken(draw):
    def drawn(rng: random.Random) -> Image.Image:
        img = draw(rng)
        for x, y in CRACK_PATH:
            if img.getpixel((x, y))[3] > 0:
                img.putpixel((x, y), CRACK)
        return img
    return drawn


def space_suit_helmet(rng: random.Random) -> Image.Image:
    return from_mask(HELMET_MASK)


def space_suit_chestplate(rng: random.Random) -> Image.Image:
    return from_mask(CHEST_MASK)


def space_suit_leggings(rng: random.Random) -> Image.Image:
    return from_mask(LEGGINGS_MASK)


def space_suit_boots(rng: random.Random) -> Image.Image:
    return from_mask(BOOTS_MASK)


def oxygen_tank(rng: random.Random) -> Image.Image:
    return from_mask(TANK_MASK)


HANDHELD_MONITOR_MASK = [
    "...........k....",
    "...........k....",
    "...BBBBBBBBBB...",
    "...BLLLLLLLLb...",
    "...BLLLLLLLLb...",
    "...BLLLLLLLLb...",
    "...BLLLLLLLLb...",
    "...BLLLLLLLLb...",
    "...BLLLLLLLLb...",
    "...BLLLLLLLLb...",
    "...BbbbbbbbBb...",
    "...BbGbbAbrbb...",
    "...Bbbbbbbbbb...",
    "...BbkkkkkkBb...",
    "...BbbbbbbbBb...",
    "....bbbbbbbb....",
]


def handheld_air_monitor(rng: random.Random) -> Image.Image:
    """A pocket air monitor: a screen over three status lights and a grille. The screen is blank in
    the art; the readings are drawn over it live."""
    return from_mask(HANDHELD_MONITOR_MASK)


CO2_FILTER_MASK = [
    "................",
    "................",
    ".....bbbbbb.....",
    "....BkkkkkkB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BtututuB....",
    "....BkkkkkkB....",
    ".....bbbbbb.....",
    "................",
    "................",
]


def co2_filter(rng: random.Random) -> Image.Image:
    """A pleated filter cartridge with dark end caps."""
    img = from_mask(CO2_FILTER_MASK)
    pleat, shade = (214, 206, 178, 255), (160, 152, 128, 255)
    for y in range(SIZE):
        for x in range(SIZE):
            px = img.getpixel((x, y))
            if px == TANK:
                img.putpixel((x, y), pleat)
            elif px == TANK_SHADE:
                img.putpixel((x, y), shade)
    return img


def suit_repair_kit(rng: random.Random) -> Image.Image:
    return from_mask(REPAIR_KIT_MASK)


def _fill(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), colour)


def _suit_fabric(img, rng, x0, y0, x1, y1):
    """Off-white suit fabric with a little shading, so large faces are not flat."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), SUIT_SHADE if rng.random() < 0.12 else SUIT)


def space_suit_layer_1(rng: random.Random) -> Image.Image:
    """Worn helmet, chest piece (body and arms) and boots, on vanilla's 64x32 humanoid armor layout."""
    img = Image.new("RGBA", (64, 32), CLEAR)
    # Helmet: the head box at (0,0), 8x8x8. Fabric all round, a visor on the front face (8..16, 8..16).
    _suit_fabric(img, rng, 0, 0, 32, 16)
    _fill(img, 16, 0, 24, 8, SUIT_SHADE)
    _fill(img, 9, 10, 15, 14, VISOR)
    img.putpixel((10, 10), VISOR_GLINT)
    img.putpixel((10, 11), VISOR_GLINT)
    _fill(img, 0, 15, 32, 16, SUIT_ACCENT)
    # Body at (16,16), 8x12x4: a control panel on the front (20..28), the tank on the back (32..40).
    _suit_fabric(img, rng, 16, 16, 40, 32)
    _fill(img, 22, 22, 26, 25, HULL_DARK)
    img.putpixel((23, 23), SUIT_ACCENT)
    img.putpixel((24, 23), KIT_RED)
    _fill(img, 33, 21, 39, 30, TANK)
    _fill(img, 37, 21, 39, 30, TANK_SHADE)
    _fill(img, 33, 24, 39, 25, SUIT_ACCENT)
    _fill(img, 16, 30, 40, 31, SUIT_DARK)
    # Arms at (40,16), 4x12x4: an accent band and dark gloves.
    _suit_fabric(img, rng, 40, 16, 56, 32)
    _fill(img, 40, 23, 56, 24, SUIT_ACCENT)
    _fill(img, 40, 28, 56, 32, SUIT_DARK)
    _fill(img, 48, 16, 52, 20, SUIT_DARK)
    # Boots: the leg box at (0,16), 4x12x4, lower rows only, and the soles.
    _fill(img, 0, 26, 16, 32, SUIT_DARK)
    _fill(img, 0, 26, 16, 27, SUIT_ACCENT)
    _fill(img, 8, 16, 12, 20, SUIT_DARK)
    return img


def space_suit_layer_2(rng: random.Random) -> Image.Image:
    """Worn leggings: the legs and the lower body, on vanilla's 64x32 layout."""
    img = Image.new("RGBA", (64, 32), CLEAR)
    _suit_fabric(img, rng, 0, 16, 16, 32)
    _fill(img, 0, 22, 16, 23, SUIT_ACCENT)
    _suit_fabric(img, rng, 16, 16, 40, 32)
    _fill(img, 16, 20, 40, 22, SUIT_DARK)
    return img


ITEM_OUT_DIR = OUT_DIR.parent / "item"

# Item textures (not blocks), written to textures/item.
def battery_cell(rng: random.Random) -> Image.Image:
    """Two stubby cells side by side, steel cased with a gold contact and a green charge band."""
    img = new_image()
    body, shade, light = (150, 158, 164, 255), (96, 104, 110, 255), (196, 204, 210, 255)
    band, contact = (88, 190, 96, 255), (226, 186, 64, 255)
    for left in (3, 9):
        for y in range(4, 14):
            for x in range(left, left + 5):
                img.putpixel((x, y), light if x == left else shade if x == left + 4 else body)
        for x in range(left + 1, left + 4):
            img.putpixel((x, 3), contact)
            img.putpixel((x, 8), band)
            img.putpixel((x, 9), band)
        for x in range(left, left + 5):
            img.putpixel((x, 13), shade)
    return img


ITEM_TEXTURES = {
    "battery_cell": battery_cell,
    "ship_door": ship_door_item,
    "raw_titanium": raw_titanium,
    "titanium_ingot": titanium_ingot,
    "space_suit_helmet": space_suit_helmet,
    "space_suit_chestplate": space_suit_chestplate,
    "space_suit_leggings": space_suit_leggings,
    "space_suit_boots": space_suit_boots,
    "space_suit_helmet_broken": broken(space_suit_helmet),
    "space_suit_chestplate_broken": broken(space_suit_chestplate),
    "space_suit_leggings_broken": broken(space_suit_leggings),
    "space_suit_boots_broken": broken(space_suit_boots),
    "oxygen_tank": oxygen_tank,
    "handheld_air_monitor": handheld_air_monitor,
    "co2_filter": co2_filter,
    "suit_repair_kit": suit_repair_kit,
    # The plain wrench model is the power look, so a wrench with no mode set shows power.
    "wrench": wrench_mode("power"),
    "wrench_items": wrench_mode("items"),
    "wrench_power": wrench_mode("power"),
    "wrench_gas": wrench_mode("gas"),
    "wrench_fluids": wrench_mode("fluids"),
}

ARMOR_OUT_DIR = OUT_DIR.parent / "models/armor"

# Worn armor layers (64x32), written to textures/models/armor.
ARMOR_TEXTURES = {
    "space_suit_layer_1": space_suit_layer_1,
    "space_suit_layer_2": space_suit_layer_2,
}



# --- Leonidas's second playtest: new blocks and items -------------------------------------------

WINDOW_GLASS = (176, 214, 232, 96)
WINDOW_GLINT = (236, 248, 255, 170)


def _window(img, x0, y0, x1, y1):
    """A see-through pane in a door: dark frame, faint blue glass, a glint in the top-left corner."""
    for y in range(y0 - 1, y1 + 1):
        for x in range(x0 - 1, x1 + 1):
            img.putpixel((x, y), HULL_DARK)
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), WINDOW_GLASS)
    for x, y in ((x0, y0), (x0 + 1, y0), (x0, y0 + 1)):
        img.putpixel((x, y), WINDOW_GLINT)


def bulkhead_door_top(rng: random.Random) -> Image.Image:
    """The bulkhead door's upper half: solid, a hazard band along the top and two bracing bars."""
    img = _door_panel(rng)
    for x in range(1, SIZE - 1):
        if (x // 2) % 2 == 0:
            img.putpixel((x, 1), HAZARD)
    for y in (6, 10):
        for x in range(4, 12):
            img.putpixel((x, y), HULL_DARK)
            img.putpixel((x, y - 1), HULL_LIGHT)
    return img


def bulkhead_viewport_top(rng: random.Random) -> Image.Image:
    """The viewport's upper half: the door with a broad window you can see through."""
    img = _door_panel(rng)
    for x in range(1, SIZE - 1):
        if (x // 2) % 2 == 0:
            img.putpixel((x, 1), HAZARD)
    _window(img, 4, 4, 12, 13)
    return img


PNEU = (176, 184, 190, 255)
PNEU_SHADE = (138, 146, 152, 255)
PNEU_DARK = (96, 104, 110, 255)
PNEU_LIGHT = (208, 214, 220, 255)
PNEU_STRIP = (96, 214, 230, 255)


def _pneumatic_panel(rng: random.Random) -> Image.Image:
    """A smooth sliding panel: pale steel, one leading-edge seam and a lit strip down it."""
    img = new_image(PNEU)
    for i in range(SIZE):
        img.putpixel((0, i), PNEU_LIGHT)
        img.putpixel((SIZE - 1, i), PNEU_DARK)
    for y in range(SIZE):
        img.putpixel((12, y), PNEU_SHADE)
        img.putpixel((13, y), PNEU_STRIP if 3 <= y <= 12 else PNEU_SHADE)
    noise(img, rng, [PNEU_SHADE], 0.03)
    return img


def pneumatic_door_top(rng: random.Random) -> Image.Image:
    img = _pneumatic_panel(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, 0), PNEU_LIGHT)
    return img


def pneumatic_door_bottom(rng: random.Random) -> Image.Image:
    img = _pneumatic_panel(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, SIZE - 1), PNEU_DARK)
        if (x // 2) % 2 == 0:
            img.putpixel((x, SIZE - 2), HAZARD)
    # The seam where the two halves meet.
    for x in range(1, SIZE - 1):
        img.putpixel((x, 0), PNEU_SHADE)
    return img


def pneumatic_viewport_top(rng: random.Random) -> Image.Image:
    """The pneumatic door with a small window in the middle of its upper half."""
    img = pneumatic_door_top(rng)
    _window(img, 4, 4, 10, 10)
    return img


def pneumatic_door_edge(rng: random.Random) -> Image.Image:
    """The panel's thin edges: dark steel with the lit strip's end."""
    img = new_image(PNEU_DARK)
    noise(img, rng, [PNEU_SHADE], 0.06)
    return img


LIGHT_GREEN = (80, 220, 100, 255)
LIGHT_AMBER_ON = (255, 176, 48, 255)
LIGHT_RED_ON = (240, 64, 52, 255)
LIGHT_OFF = (44, 48, 52, 255)


GAUGE_GLASS = (20, 24, 28, 255)


def airlock_controller(rng: random.Random) -> Image.Image:
    """The airlock panel: a bezel round an upright pressure gauge, its scale ticked down the right.
    The column of light that fills the gauge is a separate element of the model."""
    img = new_image(HULL)
    noise(img, rng, [HULL_SHADOW], 0.03)
    for x in range(4, 12):
        img.putpixel((x, 3), HULL_LIGHT)
        img.putpixel((x, 12), HULL_DARK)
    for y in range(3, 13):
        img.putpixel((4, y), HULL_LIGHT)
        img.putpixel((11, y), HULL_DARK)
    # The gauge's glass, 3 wide; its scale on the right; and in the top-right corner the socket of the
    # status light, which the model lights red or green.
    for y in range(4, 12):
        for x in range(5, 8):
            img.putpixel((x, y), GAUGE_GLASS)
    for y in (4, 7, 11):
        img.putpixel((8, y), HULL_DARK)
    for y in (4, 5):
        for x in (9, 10):
            img.putpixel((x, y), HULL_DARK)
    return img


def _gauge_fill(colour):
    """The gauge's lit column: brighter down its middle."""
    def draw(rng: random.Random) -> Image.Image:
        img = new_image(colour)
        bright = tuple(min(255, c + 50) for c in colour[:3]) + (255,)
        for y in range(16):
            for x in (7, 8):
                img.putpixel((x, y), bright)
        return img
    return draw


PALM_GLASS = (24, 40, 48, 255)
PALM_RED = (236, 70, 58, 255)
PALM_GREEN = (80, 232, 110, 255)


def palm_reader_screen(rng: random.Random) -> Image.Image:
    """A touch scanner: dark glass in a steel bezel. The hand is a separate, glowing overlay."""
    img = new_image(HULL)
    for y in range(3, 13):
        for x in range(3, 13):
            img.putpixel((x, y), PALM_GLASS)
    return img


def _palm_hand(colour):
    """The hand outline alone, on clear: drawn lit over the screen, red waiting, green reading."""
    def draw(rng: random.Random) -> Image.Image:
        img = new_image()
        _draw_palm(img, colour)
        return img
    return draw


def palm_reader(rng: random.Random) -> Image.Image:
    """The whole scanner as it waits, red hand on the glass: the item and the break particles."""
    img = palm_reader_screen(rng)
    _draw_palm(img, PALM_RED)
    return img


def _draw_palm(img: Image.Image, colour) -> None:
    hand = [
        "..........",
        "...x.x....",
        "..xx.x.x..",
        "..x.x.x.x.",
        "..x.x.x.x.",
        "..x.....x.",
        "x.x.....x.",
        ".xx.....x.",
        "..x....x..",
        "...xxxx...",
    ]
    for y, row in enumerate(hand):
        for x, ch in enumerate(row):
            if ch == "x":
                img.putpixel((3 + x, 3 + y), colour)


SIGNAL = (190, 104, 58, 255)
SIGNAL_DARK = (122, 62, 34, 255)
SIGNAL_LIGHT = (226, 150, 96, 255)
SIGNAL_ON = (255, 96, 60, 255)
SIGNAL_ON_HOT = (255, 190, 140, 255)


def _signal_wire(on: bool):
    """Bare copper signal wire. The model samples the middle of this texture, like the cable's; lit, the
    wire glows red down its length."""
    def draw(rng: random.Random) -> Image.Image:
        img = new_image(SIGNAL)
        noise(img, rng, [SIGNAL_DARK, SIGNAL_LIGHT], 0.1)
        for i in range(SIZE):
            for j in (7, 8):
                img.putpixel((i, j), SIGNAL_ON if on else (SIGNAL_LIGHT if j == 7 else SIGNAL))
                img.putpixel((j, i), SIGNAL_ON_HOT if on and i % 3 == 0
                             else SIGNAL_ON if on else (SIGNAL_LIGHT if j == 7 else SIGNAL))
        return img
    return draw


def _sealed_signal_wire(on: bool):
    """A casing block like the sealed cable, with copper contacts on every face and a status dot."""
    def draw(rng: random.Random) -> Image.Image:
        img = supply_locker_top(random.Random("redplanet:supply_locker_top"))
        for y in range(5, 11):
            for x in range(5, 11):
                ring = x in (5, 10) or y in (5, 10)
                img.putpixel((x, y), SIGNAL_DARK if ring else SIGNAL)
        for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
            img.putpixel((x, y), SIGNAL_ON if on else SIGNAL_LIGHT)
        for x in range(2, 14):
            img.putpixel((x, 2), SIGNAL_DARK)
            img.putpixel((x, 13), SIGNAL_DARK)
        return img
    return draw


SCAFFOLD = (150, 158, 164, 255)
SCAFFOLD_DARK = (98, 106, 112, 255)


def solar_scaffold_side(rng: random.Random) -> Image.Image:
    """An open truss: a frame round the edge and a cross brace, see-through between the struts."""
    img = new_image()
    for i in range(SIZE):
        for edge in (0, 1):
            img.putpixel((edge, i), SCAFFOLD)
            img.putpixel((SIZE - 1 - edge, i), SCAFFOLD_DARK)
        img.putpixel((i, 0), SCAFFOLD)
        img.putpixel((i, 1), SCAFFOLD)
        img.putpixel((i, SIZE - 1), SCAFFOLD_DARK)
    for i in range(2, SIZE - 2):
        img.putpixel((i, i), SCAFFOLD)
        img.putpixel((i, i + 1 if i + 1 < SIZE - 1 else i), SCAFFOLD_DARK)
        img.putpixel((SIZE - 1 - i, i), SCAFFOLD)
    return img


def solar_scaffold_top(rng: random.Random) -> Image.Image:
    """The deck a panel sits on: steel grating."""
    img = new_image(SCAFFOLD)
    for y in range(SIZE):
        for x in range(SIZE):
            if x % 4 == 3 or y % 4 == 3:
                img.putpixel((x, y), SCAFFOLD_DARK)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL_LIGHT)
        img.putpixel((0, i), HULL_LIGHT)
    return img


def copper_ore(rng: random.Random) -> Image.Image:
    """Copper: orange-brown nodules with a green patina glint."""
    return _ore(rng, (186, 104, 58, 255), (126, 66, 36, 255), (104, 196, 150, 255),
                ((3, 4), (11, 3), (6, 8), (13, 10), (3, 12), (9, 13)))


def dense_rock(rng: random.Random) -> Image.Image:
    """Meteor rock: near-black and close-grained, fused by the heat of its fall, with rusty flecks."""
    img = new_image((44, 36, 36, 255))
    noise(img, rng, [(32, 26, 27, 255), (58, 48, 46, 255), (36, 30, 30, 255)], 0.5)
    noise(img, rng, [(112, 52, 36, 255), (138, 70, 44, 255)], 0.04)
    # A few hairline cracks catching the light.
    for _ in range(3):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        for _ in range(4):
            img.putpixel((x % SIZE, y % SIZE), (76, 64, 60, 255))
            x += rng.choice((-1, 0, 1))
            y += 1
    return img


def loose_regolith(rng: random.Random) -> Image.Image:
    """Wind-heaped dust: paler than packed regolith, and coarser, with little ripples in it."""
    base, dark, light = (112, 64, 46, 255), (90, 50, 38, 255), (140, 86, 62, 255)
    img = new_image(base)
    noise(img, rng, [dark, light, light, dark], 0.5)
    for y in (3, 8, 13):
        for x in range(SIZE):
            if (x + y) % 5 != 0:
                img.putpixel((x, y), light)
    return img


def _locker_front_light(colour):
    """The locker door with a small status light: what it does for a machine beside it."""
    def draw(rng: random.Random) -> Image.Image:
        img = supply_locker_front(random.Random("redplanet:supply_locker_front"))
        rim = tuple(max(0, c - 80) for c in colour[:3]) + (255,)
        for x, y in ((4, 11), (5, 11), (4, 12), (5, 12)):
            img.putpixel((x, y), colour)
        for x, y in ((3, 11), (3, 12), (6, 11), (6, 12), (4, 10), (5, 10), (4, 13), (5, 13)):
            img.putpixel((x, y), rim)
        return img
    return draw


TEXTURES.update({
    "bulkhead_door_top": (bulkhead_door_top, "ship_door_top"),
    "bulkhead_viewport_top": (bulkhead_viewport_top, "ship_door_top"),
    "pneumatic_door_top": (pneumatic_door_top, "pneumatic_door"),
    "pneumatic_door_bottom": (pneumatic_door_bottom, "pneumatic_door"),
    "pneumatic_viewport_top": (pneumatic_viewport_top, "pneumatic_door"),
    "pneumatic_door_edge": (pneumatic_door_edge, "pneumatic_door"),
    "airlock_controller": (airlock_controller, "airlock_controller"),
    "airlock_gauge_matched": (_gauge_fill(LIGHT_GREEN), "airlock_controller"),
    "airlock_gauge_o2": (_gauge_fill((70, 150, 235, 255)), "airlock_controller"),
    "airlock_gauge_unmatched": (_gauge_fill(LIGHT_RED_ON), "airlock_controller"),
    "palm_reader": (palm_reader, "palm_reader"),
    "palm_reader_screen": (palm_reader_screen, "palm_reader"),
    "palm_reader_hand": (_palm_hand(PALM_RED), "palm_reader"),
    "palm_reader_hand_on": (_palm_hand(PALM_GREEN), "palm_reader"),
    "signal_wire": (_signal_wire(False), "signal_wire"),
    "signal_wire_on": (_signal_wire(True), "signal_wire"),
    "sealed_signal_wire": (_sealed_signal_wire(False), "sealed_signal_wire"),
    "sealed_signal_wire_on": (_sealed_signal_wire(True), "sealed_signal_wire"),
    "solar_scaffold_side": (solar_scaffold_side, "solar_scaffold"),
    "solar_scaffold_top": (solar_scaffold_top, "solar_scaffold"),
    "copper_ore": (copper_ore, "copper_ore"),
    "dense_rock": (dense_rock, "dense_rock"),
    "loose_regolith": (loose_regolith, "loose_regolith"),
    "supply_locker_front_input": (_locker_front_light((80, 170, 255, 255)), "supply_locker_front"),
    "supply_locker_front_output": (_locker_front_light((255, 150, 50, 255)), "supply_locker_front"),
})


def _door_item(top, bottom, seed):
    """A door's item: the whole door, upright and seen from the front, squeezed into one square."""
    def draw(rng: random.Random) -> Image.Image:
        img = new_image()
        t = top(random.Random(f"redplanet:{seed}"))
        b = bottom(random.Random(f"redplanet:{seed}"))
        for y in range(16):
            for x in range(3, 13):
                source = t if y < 8 else b
                img.putpixel((x, y), source.getpixel((round((x - 3) * 15 / 9), (y * 2) % 16)))
        return img
    return draw


def _tool(mask, palette):
    def draw(rng: random.Random) -> Image.Image:
        img = new_image()
        for y, row in enumerate(mask):
            for x, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((x, y), palette[ch])
        return img
    return draw


IRON_TOOL = {"L": (214, 220, 226, 255), "M": (170, 178, 186, 255), "D": (96, 104, 110, 255),
             "H": SUIT_ACCENT, "h": (150, 70, 26, 255), "G": (60, 64, 70, 255)}
TITANIUM_TOOL = {"L": (236, 238, 246, 255), "M": (186, 192, 208, 255), "D": (112, 118, 134, 255),
                 "H": (60, 66, 74, 255), "h": (34, 38, 44, 255), "G": (214, 110, 44, 255)}

PICKAXE_MASK = [
    "................",
    "....LLLLLL......",
    "...LMMMMMMLD....",
    "....DDDDDMMMD...",
    "........DMMMD...",
    ".......Hh.DMMD..",
    "......Hh...DMD..",
    ".....Hh.....DMD.",
    "....Hh......DMD.",
    "...Hh........DD.",
    "..Hh............",
    ".Hh.............",
    "Hh..............",
    "................",
    "................",
    "................",
]
SHOVEL_MASK = [
    "................",
    "...........LMM..",
    "..........LMMMD.",
    ".........LMMMMD.",
    ".........MMMMD..",
    "........GDMDD...",
    ".......Hh.......",
    "......Hh........",
    ".....Hh.........",
    "....Hh..........",
    "...Hh...........",
    "..Hh............",
    ".Hh.............",
    "Hh..............",
    "................",
    "................",
]
KNIFE_MASK = [
    "................",
    "..............L.",
    ".............LM.",
    "............LMD.",
    "...........LMD..",
    "..........LMD...",
    ".........LMD....",
    "........LMD.....",
    ".......LMD......",
    "......GMD.......",
    ".....GGG........",
    "....Hh.G........",
    "...Hh...........",
    "..Hh............",
    ".Hh.............",
    "................",
]


def nutrient_bar(rng: random.Random) -> Image.Image:
    """A ration bar in a foil wrapper with an orange label band."""
    img = new_image()
    foil, foil_dark, foil_light = (176, 182, 190, 255), (120, 126, 134, 255), (222, 228, 234, 255)
    band, band_dark = SUIT_ACCENT, (150, 70, 26, 255)
    for i in range(11):
        x0, y = 2 + i, 11 - i // 2
        for dy in range(4):
            x = x0
            yy = y + dy - 1
            if 0 <= yy < SIZE:
                colour = foil_light if dy == 0 else foil_dark if dy == 3 else foil
                if 4 <= i <= 6:
                    colour = band if dy < 3 else band_dark
                img.putpixel((x, yy), colour)
    # Crimped ends.
    for dy in range(4):
        img.putpixel((1, 10 + dy - 1), foil_dark)
        img.putpixel((13, 6 + dy - 1), foil_dark)
    return img


def flashlight(rng: random.Random) -> Image.Image:
    """A torch-shaped light, diagonal like the tools: dark body, orange grip band, a bright lens."""
    img = new_image()
    body, body_light, body_dark = (70, 76, 84, 255), (110, 118, 126, 255), (40, 44, 50, 255)
    for i in range(9):
        x, y = 3 + i, 12 - i
        img.putpixel((x, y), body_light)
        img.putpixel((x + 1, y), body)
        img.putpixel((x + 1, y + 1), body_dark)
        if i in (2, 3):
            img.putpixel((x, y), SUIT_ACCENT)
            img.putpixel((x + 1, y), (176, 86, 32, 255))
    # The head and lens.
    for x, y in ((12, 3), (13, 3), (12, 2), (13, 4), (14, 3), (13, 2)):
        img.putpixel((x, y), body_light)
    for x, y in ((13, 1), (14, 1), (14, 2), (15, 2)):
        img.putpixel((x, y), (255, 236, 150, 255))
    return img


FLASHLIGHT_HELMET_LAMP = (255, 230, 140, 255)


def flashlight_helmet(rng: random.Random) -> Image.Image:
    """The suit helmet with a lamp on each side of the visor."""
    img = from_mask(HELMET_MASK)
    for x, y in ((1, 6), (1, 7), (14, 6), (14, 7)):
        img.putpixel((x, y), (70, 76, 84, 255))
    for x, y in ((0, 6), (0, 7), (15, 6), (15, 7)):
        img.putpixel((x, y), FLASHLIGHT_HELMET_LAMP)
    return img


ITEM_TEXTURES.update({
    "ship_door": _door_item(bulkhead_door_top, ship_door_bottom, "ship_door_top"),
    "bulkhead_viewport": _door_item(bulkhead_viewport_top, ship_door_bottom, "ship_door_top"),
    "pneumatic_door": _door_item(pneumatic_door_top, pneumatic_door_bottom, "pneumatic_door"),
    "pneumatic_viewport": _door_item(pneumatic_viewport_top, pneumatic_door_bottom, "pneumatic_door"),
    "titanium_pickaxe": _tool(PICKAXE_MASK, TITANIUM_TOOL),
    "titanium_shovel": _tool(SHOVEL_MASK, TITANIUM_TOOL),
    "knife": _tool(KNIFE_MASK, IRON_TOOL),
    "titanium_knife": _tool(KNIFE_MASK, TITANIUM_TOOL),
    "nutrient_bar": nutrient_bar,
    "flashlight": flashlight,
    "flashlight_helmet": flashlight_helmet,
    "flashlight_helmet_broken": broken(flashlight_helmet),
})



def dense_stone(rng: random.Random) -> Image.Image:
    """Deep rock: dark brown-grey, packed so tight it shows in thin pressure layers."""
    img = new_image((72, 54, 50, 255))
    noise(img, rng, [(58, 44, 41, 255), (84, 64, 58, 255), (66, 50, 46, 255)], 0.5)
    for y in (4, 9, 13):
        for x in range(SIZE):
            if rng.random() < 0.8:
                img.putpixel((x, y), (48, 36, 34, 255))
    return img


def dense_regolith(rng: random.Random) -> Image.Image:
    """Packed regolith: darker than the surface dust, with pale grit set in it."""
    img = new_image((62, 34, 26, 255))
    noise(img, rng, [(50, 28, 22, 255), (76, 44, 34, 255)], 0.5)
    noise(img, rng, [(128, 100, 84, 255)], 0.05)
    return img


def stained_rust_stone(rng: random.Random) -> Image.Image:
    """Rust stone with verdigris washed down it: green streaks running from the top edge, strongest
    at the top and thinning out, so a column of these down a cliff reads as one long stain."""
    img = rust_stone(random.Random("redplanet:rust_stone"))
    greens = [(84, 150, 118, 255), (104, 176, 138, 255), (66, 122, 98, 255)]
    for x in range(SIZE):
        if rng.random() < 0.45:
            continue
        # Each streak runs the full height (so stacked blocks join up) but breaks up as it goes.
        for y in range(SIZE):
            if rng.random() < 0.78:
                img.putpixel((x, y), rng.choice(greens))
    noise(img, rng, [(140, 206, 170, 255)], 0.03)
    return img


TEXTURES.update({
    "hydrogen_tank_side": (hydrogen_tank_side, "hydrogen_tank_side"),
    "methane_tank_side": (methane_tank_side, "methane_tank_side"),
    "gas_tank_top": (gas_tank_top, "gas_tank_top"),
    "copper_cable": (copper_cable, "copper_cable"),
    "stained_rust_stone": (stained_rust_stone, "stained_rust_stone"),
    "dense_stone": (dense_stone, "dense_stone"),
    "dense_regolith": (dense_regolith, "dense_regolith"),
})


# --- Electronics ---

SILICA_BODY = (226, 214, 188, 255)
SILICA_SHADE = (178, 160, 132, 255)
SILICA_GLINT = (250, 248, 238, 255)


def silica_deposit(rng: random.Random) -> Image.Image:
    """Pale cream seams through the rust stone, glassy where the light catches them."""
    img = rust_stone(random.Random("redplanet:rust_stone"))
    # Two banded seams running across the block, a little wavy.
    for start in (4, 10):
        y = start
        for x in range(SIZE):
            for dy in (0, 1):
                img.putpixel((x, (y + dy) % SIZE), SILICA_BODY if dy == 0 else SILICA_SHADE)
            if rng.random() < 0.25:
                img.putpixel((x, y % SIZE), SILICA_GLINT)
            if rng.random() < 0.3:
                y += rng.choice((-1, 1))
                y = max(start - 1, min(start + 1, y))
    return img


MACHINE_BODY = (88, 94, 100, 255)
MACHINE_LIGHT = (136, 144, 150, 255)
MACHINE_DARK = (48, 52, 56, 255)


def machine_block(rng: random.Random) -> Image.Image:
    """A bare iron casing: a lit frame, a recessed middle panel and a bolt in each corner."""
    img = new_image(MACHINE_BODY)
    noise(img, rng, [(82, 88, 94, 255), (94, 100, 106, 255)], 0.3)
    for i in range(SIZE):
        img.putpixel((i, 0), MACHINE_LIGHT)
        img.putpixel((0, i), MACHINE_LIGHT)
        img.putpixel((i, SIZE - 1), MACHINE_DARK)
        img.putpixel((SIZE - 1, i), MACHINE_DARK)
    # The recessed panel: shadow along its top and left, light along its bottom and right.
    for i in range(4, 12):
        img.putpixel((i, 4), MACHINE_DARK)
        img.putpixel((4, i), MACHINE_DARK)
        img.putpixel((i, 11), MACHINE_LIGHT)
        img.putpixel((11, i), MACHINE_LIGHT)
    _fill(img, 5, 5, 11, 11, (72, 78, 84, 255))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), MACHINE_LIGHT)
        img.putpixel((x + 1, y + 1), MACHINE_DARK)
    return img


TEXTURES.update({
    "silica_deposit": (silica_deposit, "silica_deposit"),
    "machine_block": (machine_block, "machine_block"),
})


COPPER = (214, 120, 70, 255)
COPPER_LIGHT = (246, 170, 110, 255)
COPPER_DARK = (140, 70, 40, 255)


def silica(rng: random.Random) -> Image.Image:
    """A small heap of pale, glassy grains."""
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = (x - 7.5) / 6.0, (y - 10.0) / 4.0
            if dy <= 1.0 and dx * dx + dy * dy + rng.uniform(-0.2, 0.2) <= 1.0:
                img.putpixel((x, y), rng.choice((SILICA_BODY, SILICA_BODY, SILICA_SHADE, SILICA_GLINT)))
    return img


def silicon_wafer(rng: random.Random) -> Image.Image:
    """A round grey-blue wafer with a sheen across it and a flat edge."""
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = x - 7.5, y - 7.5
            if dx * dx + dy * dy <= 42 and y < 14:
                sheen = abs((x - y) - 2) <= 1
                img.putpixel((x, y), (176, 190, 214, 255) if sheen else (96, 108, 132, 255))
    for x in range(3, 13):
        img.putpixel((x, 13), (64, 72, 90, 255))
    return img


def copper_wire(rng: random.Random) -> Image.Image:
    """A coil of copper wire, loops stacked diagonally."""
    img = new_image()
    for i in range(5):
        cx, cy = 4 + i * 2, 11 - i * 2
        for dx, dy in ((-2, 0), (-1, -1), (0, -2), (1, -1), (2, 0), (1, 1), (0, 2), (-1, 1)):
            x, y = cx + dx, cy + dy
            if 0 <= x < SIZE and 0 <= y < SIZE:
                img.putpixel((x, y), COPPER_LIGHT if dy < 0 else COPPER if dy == 0 else COPPER_DARK)
    return img


def circuit_board(rng: random.Random) -> Image.Image:
    """A green board with copper traces, a black chip and gold pins along one edge."""
    img = new_image()
    board, board_dark = (44, 120, 62, 255), (26, 78, 40, 255)
    _fill(img, 1, 3, 15, 14, board)
    for x in range(1, 15):
        img.putpixel((x, 13), board_dark)
    for y in range(3, 14):
        img.putpixel((14, y), board_dark)
    for x, y in ((3, 5), (4, 5), (5, 5), (5, 6), (5, 7), (3, 10), (4, 10), (5, 10), (6, 10), (11, 6),
                 (12, 6), (12, 7), (12, 8), (12, 9), (11, 9)):
        img.putpixel((x, y), COPPER)
    _fill(img, 7, 5, 11, 9, (30, 30, 34, 255))
    for x in range(8, 11):
        img.putpixel((x, 5), (70, 70, 76, 255))
    for x in range(2, 14, 2):
        img.putpixel((x, 14), (230, 190, 70, 255))
    return img


def motor(rng: random.Random) -> Image.Image:
    """A small electric motor: a steel can with copper windings showing and a shaft out the front."""
    img = new_image()
    _fill(img, 3, 4, 12, 13, MACHINE_BODY)
    for y in range(4, 13):
        img.putpixel((3, y), MACHINE_LIGHT)
        img.putpixel((11, y), MACHINE_DARK)
    for x in range(3, 12):
        img.putpixel((x, 4), MACHINE_LIGHT)
        img.putpixel((x, 12), MACHINE_DARK)
    # Windings through a window in the can.
    for y in range(6, 11):
        for x in range(5, 10):
            img.putpixel((x, y), COPPER if (x + y) % 2 else COPPER_DARK)
    # Shaft out to the right.
    for x in range(12, 15):
        img.putpixel((x, 8), (200, 206, 214, 255))
        img.putpixel((x, 9), (120, 126, 134, 255))
    return img


# --- Building pack (content-ideas.md D2, D4, D7, D13) ---


def _bricks(img, rng, rows, body, light, dark, mortar, brick_w=8):
    """Running-bond bricks: mortar joints, each brick lit along its top and shaded along its bottom."""
    h = SIZE // rows
    for row in range(rows):
        y0 = row * h
        offset = (brick_w // 2) * (row % 2)
        for x in range(SIZE):
            img.putpixel((x, y0), mortar)
            img.putpixel((x, y0 + 1), light)
            img.putpixel((x, y0 + h - 1), dark)
        for x in range(offset, SIZE + offset, brick_w):
            for y in range(y0, y0 + h):
                img.putpixel((x % SIZE, y), mortar)
            for y in range(y0 + 1, y0 + h):
                img.putpixel(((x + 1) % SIZE, y), light)
    noise(img, rng, [body, dark], 0.06)


def rust_stone_bricks(rng: random.Random) -> Image.Image:
    """Dressed rust stone in running bond, four courses to a block."""
    img = new_image(ROCK)
    noise(img, rng, [ROCK_DARK, ROCK_LIGHT], 0.18)
    _bricks(img, rng, 4, ROCK, ROCK_LIGHT, ROCK_DARK, ROCK_MORTAR)
    return img


def rust_stone_tiles(rng: random.Random) -> Image.Image:
    """Four square floor tiles with dark grout, each a slightly different shade."""
    img = new_image(ROCK)
    for tx, ty in ((0, 0), (8, 0), (0, 8), (8, 8)):
        shade = rng.choice((ROCK, ROCK, ROCK_LIGHT))
        _fill(img, tx, ty, tx + 8, ty + 8, shade)
        for i in range(8):
            img.putpixel((tx + i, ty), ROCK_MORTAR)
            img.putpixel((tx, ty + i), ROCK_MORTAR)
            img.putpixel((tx + i, ty + 1), ROCK_LIGHT)
            img.putpixel((tx + 7, ty + i), ROCK_DARK)
    noise(img, rng, [ROCK_DARK], 0.05)
    return img


def rust_stone_pillar_side(rng: random.Random) -> Image.Image:
    """A fluted column: vertical grooves between a cap band at each end."""
    img = new_image(ROCK)
    noise(img, rng, [ROCK_DARK, ROCK_LIGHT], 0.15)
    for x in range(1, SIZE, 4):
        for y in range(2, SIZE - 2):
            img.putpixel((x, y), ROCK_DARK)
            img.putpixel((x + 1, y), ROCK_LIGHT)
    for y in (0, SIZE - 2):
        for x in range(SIZE):
            img.putpixel((x, y), ROCK_LIGHT)
            img.putpixel((x, y + 1), ROCK_MORTAR)
    return img


def rust_stone_pillar_top(rng: random.Random) -> Image.Image:
    """The column's end: square rings cut into it."""
    img = new_image(ROCK)
    noise(img, rng, [ROCK_DARK, ROCK_LIGHT], 0.15)
    for ring, colour in ((0, ROCK_MORTAR), (2, ROCK_DARK), (5, ROCK_DARK)):
        for i in range(ring, SIZE - ring):
            for x, y in ((i, ring), (ring, i), (i, SIZE - 1 - ring), (SIZE - 1 - ring, i)):
                img.putpixel((x, y), colour)
    return img


def chiseled_rust_stone(rng: random.Random) -> Image.Image:
    """A carved panel: a raised frame around a ringed planet."""
    img = new_image(ROCK)
    noise(img, rng, [ROCK_DARK, ROCK_LIGHT], 0.12)
    for i in range(SIZE):
        img.putpixel((i, 0), ROCK_MORTAR)
        img.putpixel((0, i), ROCK_MORTAR)
        img.putpixel((i, 1), ROCK_LIGHT)
        img.putpixel((1, i), ROCK_LIGHT)
        img.putpixel((i, SIZE - 1), ROCK_DARK)
        img.putpixel((SIZE - 1, i), ROCK_DARK)
    for i in range(3, SIZE - 3):
        for x, y in ((i, 3), (3, i)):
            img.putpixel((x, y), ROCK_DARK)
        for x, y in ((i, SIZE - 4), (SIZE - 4, i)):
            img.putpixel((x, y), ROCK_LIGHT)
    # The planet, lit from the top-left, and its ring.
    for y in range(5, 11):
        for x in range(5, 11):
            dx, dy = x - 7.5, y - 7.5
            if dx * dx + dy * dy <= 7.5:
                img.putpixel((x, y), ROCK_LIGHT if dx + dy < -1 else ROCK)
    for x in range(4, 12):
        img.putpixel((x, 9 - (x - 4) // 3), ROCK_DARK)
    return img


SINTER = (150, 74, 46, 255)
SINTER_DARK = (110, 52, 34, 255)
SINTER_LIGHT = (180, 96, 60, 255)
SINTER_JOINT = (70, 38, 30, 255)
SINTER_GLAZE = (214, 150, 96, 255)


def sintered_regolith_bricks(rng: random.Random) -> Image.Image:
    """Small, baked bricks of the red dust, with glassy flecks where it fused."""
    img = new_image(SINTER)
    noise(img, rng, [SINTER_DARK, SINTER_LIGHT], 0.22)
    _bricks(img, rng, 4, SINTER, SINTER_LIGHT, SINTER_DARK, SINTER_JOINT)
    noise(img, rng, [SINTER_GLAZE], 0.03)
    return img


def ribbed_hull_plating(rng: random.Random) -> Image.Image:
    """Hull steel pressed into vertical ribs, a rivet line across top and bottom."""
    img = new_image(HULL)
    for x in range(SIZE):
        phase = x % 4
        colour = (HULL_LIGHT, HULL, HULL_SHADOW, HULL_DARK)[phase]
        for y in range(SIZE):
            img.putpixel((x, y), colour)
    for x in range(SIZE):
        img.putpixel((x, 0), HULL_LIGHT)
        img.putpixel((x, SIZE - 1), HULL_DARK)
    for x in range(2, SIZE, 4):
        img.putpixel((x, 2), RIVET)
        img.putpixel((x, SIZE - 3), RIVET)
    noise(img, rng, [HULL_SHADOW, HULL_LIGHT], 0.03)
    return img


def riveted_hull_plating(rng: random.Random) -> Image.Image:
    """One whole plate, held by a ring of rivets."""
    img = new_image(HULL)
    for i in range(SIZE):
        img.putpixel((i, 0), HULL_LIGHT)
        img.putpixel((0, i), HULL_LIGHT)
        img.putpixel((i, SIZE - 1), HULL_DARK)
        img.putpixel((SIZE - 1, i), HULL_DARK)
    for i in range(2, SIZE - 2, 3):
        for x, y in ((i, 2), (2, i), (i, SIZE - 3), (SIZE - 3, i)):
            img.putpixel((x, y), RIVET)
            if y > 0:
                img.putpixel((x, y - 1), HULL_LIGHT)
    noise(img, rng, [HULL_SHADOW, HULL_LIGHT], 0.05)
    return img


PANEL_WHITE = (222, 224, 220, 255)
PANEL_SHADE = (196, 199, 196, 255)
PANEL_LIGHT = (240, 241, 238, 255)
PANEL_EDGE = (160, 164, 164, 255)
PANEL_TRIM = (70, 110, 150, 255)
PANEL_TRIM_DARK = (48, 80, 112, 255)


def habitat_wall_panel(rng: random.Random) -> Image.Image:
    """A clean white interior panel with a soft bevel."""
    img = new_image(PANEL_WHITE)
    noise(img, rng, [PANEL_SHADE, PANEL_LIGHT], 0.08)
    for i in range(SIZE):
        img.putpixel((i, 0), PANEL_LIGHT)
        img.putpixel((0, i), PANEL_LIGHT)
        img.putpixel((i, SIZE - 1), PANEL_EDGE)
        img.putpixel((SIZE - 1, i), PANEL_EDGE)
    return img


def habitat_wall_panel_seam(rng: random.Random) -> Image.Image:
    """The panel split down the middle by a seam, with two flush screws."""
    img = habitat_wall_panel(rng)
    for y in range(SIZE):
        img.putpixel((7, y), PANEL_EDGE)
        img.putpixel((8, y), PANEL_LIGHT)
    for x, y in ((4, 3), (11, 12)):
        img.putpixel((x, y), PANEL_EDGE)
    return img


def habitat_wall_panel_trim(rng: random.Random) -> Image.Image:
    """The panel with a blue band along the bottom: a skirting line for a corridor."""
    img = habitat_wall_panel(rng)
    _fill(img, 0, 11, SIZE, 15, PANEL_TRIM)
    for x in range(SIZE):
        img.putpixel((x, 11), PANEL_LIGHT)
        img.putpixel((x, 14), PANEL_TRIM_DARK)
    return img


TEXTURES.update({
    "sealed_access_panel": (sealed_access_panel, "sealed_access_panel"),
})

TEXTURES.update({
    "rust_stone_bricks": (rust_stone_bricks, "rust_stone_bricks"),
    "rust_stone_tiles": (rust_stone_tiles, "rust_stone_tiles"),
    "rust_stone_pillar_side": (rust_stone_pillar_side, "rust_stone_pillar_side"),
    "rust_stone_pillar_top": (rust_stone_pillar_top, "rust_stone_pillar_top"),
    "chiseled_rust_stone": (chiseled_rust_stone, "chiseled_rust_stone"),
    "sintered_regolith_bricks": (sintered_regolith_bricks, "sintered_regolith_bricks"),
    "ribbed_hull_plating": (ribbed_hull_plating, "ribbed_hull_plating"),
    "riveted_hull_plating": (riveted_hull_plating, "riveted_hull_plating"),
    "habitat_wall_panel": (habitat_wall_panel, "habitat_wall_panel"),
    "habitat_wall_panel_seam": (habitat_wall_panel_seam, "habitat_wall_panel_seam"),
    "habitat_wall_panel_trim": (habitat_wall_panel_trim, "habitat_wall_panel_trim"),
})


ITEM_TEXTURES.update({
    "silica": silica,
    "silicon_wafer": silicon_wafer,
    "copper_wire": copper_wire,
    "circuit_board": circuit_board,
    "motor": motor,
})

# --- Water: pipes, the ice melter, the electrolyzer, the algae bioreactor ---
PIPE = (150, 120, 96, 255)
PIPE_SHADE = (104, 82, 64, 255)
PIPE_LIGHT = (196, 168, 140, 255)
WATER_BLUE = (60, 150, 230, 255)
WATER_BLUE_HOT = (150, 214, 255, 255)
ALGAE_GREEN = (70, 180, 70, 255)
ALGAE_DARK = (34, 98, 40, 255)
ALGAE_GLOW = (150, 255, 120, 255)
H2_ORANGE = (236, 140, 50, 255)


def fluid_pipe(rng: random.Random) -> Image.Image:
    """Bronze-brown pipe with an aqua band, so it reads apart from steel ducts."""
    img = new_image(PIPE)
    for i in range(SIZE):
        img.putpixel((i, 0), PIPE_LIGHT)
        img.putpixel((i, SIZE - 1), PIPE_SHADE)
    for y in range(SIZE):
        for x in (6, 7):
            img.putpixel((x, y), WATER_BLUE if x == 7 else PIPE_SHADE)
    noise(img, rng, [PIPE_SHADE, PIPE_LIGHT], 0.05)
    return img


def sealed_fluid_pipe(rng: random.Random) -> Image.Image:
    """A hull panel with a lagged pipe's mouth: smaller than a duct's, ringed in aqua."""
    img = hull_plating(rng)
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 2.2:
                img.putpixel((x, y), VOID)
            elif d <= 3.4:
                img.putpixel((x, y), PIPE)
            elif d <= 4.3:
                img.putpixel((x, y), WATER_BLUE)
    return img


def _water_side(rng: random.Random, stripe) -> Image.Image:
    img = supply_locker_top(rng)
    for x in range(1, SIZE - 1):
        img.putpixel((x, 11), stripe)
        img.putpixel((x, 12), HULL_DARK)
    return img


def _window_front(rng: random.Random, inside, light) -> Image.Image:
    """A machine front with a window onto what is inside and a status light under it."""
    img = supply_locker_top(rng)
    for y in range(2, 11):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (2, 10)
            img.putpixel((x, y), HULL_DARK if edge else inside(x, y))
    for x in range(6, 10):
        img.putpixel((x, 13), light)
    return img


def ice_melter_side(rng):
    return _water_side(rng, WATER_BLUE)


def ice_melter_top(rng):
    """A hopper mouth for ice."""
    img = supply_locker_top(rng)
    for y in range(3, 13):
        for x in range(3, 13):
            img.putpixel((x, y), HULL_DARK if x in (3, 12) or y in (3, 12) else VOID)
    return img


def ice_melter_front(rng):
    ice = (200, 230, 250, 255)
    return _window_front(rng, lambda x, y: ice if (x + y) % 4 else (160, 200, 230, 255), VENT_OFF)


def ice_melter_front_on(rng):
    """Melting: water pooling under the ice, a warm coil glowing below it."""
    ice = (200, 230, 250, 255)

    def inside(x, y):
        if y >= 8:
            return (255, 120, 50, 255) if y == 9 else WATER_BLUE
        return ice if (x + y) % 4 else WATER_BLUE_HOT
    return _window_front(rng, inside, WATER_BLUE_HOT)


def electrolyzer_side(rng):
    return _water_side(rng, LIGHT_BLUE)


def electrolyzer_top(rng):
    """Two outlets: blue for oxygen, orange for hydrogen."""
    img = supply_locker_top(rng)
    for cx, colour in ((5, LIGHT_BLUE), (11, H2_ORANGE)):
        for y in range(SIZE):
            for x in range(SIZE):
                d = ((x - cx + 0.5) ** 2 + (y - 7.5) ** 2) ** 0.5
                if d <= 1.6:
                    img.putpixel((x, y), VOID)
                elif d <= 2.6:
                    img.putpixel((x, y), colour)
    return img


def electrolyzer_front(rng):
    return _window_front(rng, lambda x, y: WATER_BLUE if y >= 4 else VOID, VENT_OFF)


def electrolyzer_front_on(rng):
    """Splitting: bubbles rising off two electrodes."""
    def inside(x, y):
        if x in (5, 10) and y >= 4:
            return HULL_LIGHT
        if y >= 4 and (x * 7 + y * 3) % 5 == 0:
            return (230, 245, 255, 255)
        return WATER_BLUE if y >= 4 else VOID
    return _window_front(rng, inside, LIGHT_BLUE)


def algae_bioreactor_side(rng):
    """Mostly glass onto the algae, so it glows from every side."""
    img = supply_locker_top(rng)
    for y in range(2, 14):
        for x in range(2, 14):
            edge = x in (2, 13) or y in (2, 13)
            img.putpixel((x, y), HULL_DARK if edge else ALGAE_GREEN if (x * 5 + y * 3) % 7 else ALGAE_DARK)
    return img


def algae_bioreactor_top(rng):
    return supply_locker_top(rng)


def algae_bioreactor_front(rng):
    return _window_front(rng, lambda x, y: ALGAE_DARK if (x + y) % 3 else ALGAE_GREEN, VENT_OFF)


def algae_bioreactor_front_on(rng):
    """Growing: bright algae and rising bubbles."""
    def inside(x, y):
        if (x * 7 + y * 3) % 9 == 0:
            return (230, 255, 220, 255)
        return ALGAE_GLOW if (x + y) % 3 else ALGAE_GREEN
    return _window_front(rng, inside, SCRUB_GREEN)


def algae(rng: random.Random) -> Image.Image:
    """A dripping green clump."""
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x - 7.5) ** 2 + ((y - 8.0) * 1.2) ** 2) ** 0.5 + rng.random() * 1.2
            if d <= 5.2:
                img.putpixel((x, y), ALGAE_GREEN if rng.random() < 0.6 else ALGAE_DARK)
            elif d <= 6.0:
                img.putpixel((x, y), ALGAE_DARK)
    for x, y in ((6, 6), (9, 7), (7, 9)):
        img.putpixel((x, y), ALGAE_GLOW)
    return img


TEXTURES.update({
    "fluid_pipe": (fluid_pipe, "fluid_pipe"),
    "sealed_fluid_pipe": (sealed_fluid_pipe, "sealed_fluid_pipe"),
    "ice_melter_side": (ice_melter_side, "ice_melter"),
    "ice_melter_top": (ice_melter_top, "ice_melter"),
    "ice_melter_front": (ice_melter_front, "ice_melter"),
    "ice_melter_front_on": (ice_melter_front_on, "ice_melter"),
    "electrolyzer_side": (electrolyzer_side, "electrolyzer"),
    "electrolyzer_top": (electrolyzer_top, "electrolyzer"),
    "electrolyzer_front": (electrolyzer_front, "electrolyzer"),
    "electrolyzer_front_on": (electrolyzer_front_on, "electrolyzer"),
    "algae_bioreactor_side": (algae_bioreactor_side, "algae_bioreactor"),
    "algae_bioreactor_top": (algae_bioreactor_top, "algae_bioreactor"),
    "algae_bioreactor_front": (algae_bioreactor_front, "algae_bioreactor"),
    "algae_bioreactor_front_on": (algae_bioreactor_front_on, "algae_bioreactor"),
})


ITEM_TEXTURES.update({
    "algae": algae,
})

def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, (draw, seed_key) in TEXTURES.items():
        rng = random.Random(f"redplanet:{seed_key}")
        path = OUT_DIR / f"{name}.png"
        draw(rng).save(path, optimize=True)
        print(f"wrote block/{path.name}")

    ITEM_OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, draw in ITEM_TEXTURES.items():
        path = ITEM_OUT_DIR / f"{name}.png"
        draw(random.Random(f"redplanet:item:{name}")).save(path, optimize=True)
        print(f"wrote item/{path.name}")
    ARMOR_OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, draw in ARMOR_TEXTURES.items():
        path = ARMOR_OUT_DIR / f"{name}.png"
        draw(random.Random(f"redplanet:armor:{name}")).save(path, optimize=True)
        print(f"wrote models/armor/{path.name}")
    print(f"\n{len(TEXTURES)} block + {len(ITEM_TEXTURES)} item + {len(ARMOR_TEXTURES)} armor textures")


if __name__ == "__main__":
    main()

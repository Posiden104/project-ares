#!/usr/bin/env python3
"""Generates Red Planet's 16x16 block textures.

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
    "fabricator_side": (fabricator_side, "fabricator"),
    "fabricator_front": (fabricator_front, "fabricator"),
    "fabricator_front_on": (fabricator_front_on, "fabricator"),
    "fabricator_top": (fabricator_top, "fabricator"),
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
}
TEXTURES.update(connected_tiles("reinforced_bulkhead", reinforced_bulkhead))
TEXTURES.update(connected_tiles("cracked_viewport", cracked_viewport))


ITEM_OUT_DIR = OUT_DIR.parent / "item"

# Item textures (not blocks), written to textures/item.
ITEM_TEXTURES = {
    "raw_titanium": raw_titanium,
    "titanium_ingot": titanium_ingot,
}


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
    print(f"\n{len(TEXTURES)} block + {len(ITEM_TEXTURES)} item textures")


if __name__ == "__main__":
    main()

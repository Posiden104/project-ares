#!/usr/bin/env python3
"""Models and textures for the tier 2 machines.

    py -3.11 tools/gen_tier2.py

Needs Pillow. Writes:

- textures/block/t2_*.png: 16x16 textures shared by both machines;
- models/block/<machine>_head.json and <machine>_tail.json: the static halves, facing north. The head
  is the east end (the tail goes to the right of someone facing the front, which is west when the
  front faces north);
- models/block/<part>.json: the moving parts the block entity renderer draws (gantry, beam, roller,
  flywheel), built around the origin it turns them about;
- models/item/<machine>.json: both halves and the moving parts at rest, side by side, shrunk to fit.

Every face gets explicit UVs, worked out from its position and wrapped into the texture, so elements
past the block's edge (the item models, the moving parts) do not run off into the atlas.
"""
from __future__ import annotations

import json
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet"
TEX = ROOT / "textures/block"
MODELS = ROOT / "models/block"
ITEMS = ROOT / "models/item"

rng = random.Random(2207)

# --- Palette -------------------------------------------------------------------------------------

GUN = (64, 69, 76, 255)
GUN_LIGHT = (92, 99, 108, 255)
GUN_DARK = (40, 43, 48, 255)
PANEL = (178, 184, 190, 255)
PANEL_LIGHT = (204, 209, 214, 255)
PANEL_DARK = (132, 138, 146, 255)
SCREEN = (12, 18, 20, 255)
GREEN = (100, 230, 140, 255)
CYAN = (90, 220, 240, 255)
AMBER = (245, 170, 50, 255)
RED = (230, 60, 50, 255)
HAZ_Y = (232, 184, 40, 255)
HAZ_K = (32, 32, 35, 255)
PIPE = (54, 120, 196, 255)
PIPE_LIGHT = (96, 162, 232, 255)
PIPE_DARK = (34, 78, 138, 255)
FROST = (214, 232, 244, 255)
FROST_DARK = (168, 196, 216, 255)
RUST = (198, 92, 36, 255)
RUST_LIGHT = (224, 124, 58, 255)
RUST_DARK = (150, 64, 24, 255)
STEEL = (150, 156, 164, 255)
STEEL_DARK = (96, 102, 110, 255)
GLOW = (170, 245, 255, 255)
GLOW_CORE = (245, 255, 255, 255)


def jitter(c, amount=6):
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (c[3],)


def image(fill, noise=5):
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), jitter(fill, noise))
    return img


def rect(img, x0, y0, x1, y1, colour, noise=0):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), jitter(colour, noise) if noise else colour)


def bevel(img, light, dark):
    for i in range(16):
        img.putpixel((i, 0), light)
        img.putpixel((0, i), light)
        img.putpixel((i, 15), dark)
        img.putpixel((15, i), dark)


def rivets(img, colour, at=((2, 2), (13, 2), (2, 13), (13, 13))):
    for x, y in at:
        img.putpixel((x, y), colour)


def textures():
    TEX.mkdir(parents=True, exist_ok=True)

    # Gunmetal frame: the legs, chassis, gantry.
    frame = image(GUN, 4)
    bevel(frame, GUN_LIGHT, GUN_DARK)
    rivets(frame, GUN_LIGHT)
    for x in range(3, 13):
        frame.putpixel((x, 8), GUN_DARK)
    frame.save(TEX / "t2_frame.png")

    # Light body panels with a seam and a vent.
    panel = image(PANEL, 4)
    bevel(panel, PANEL_LIGHT, PANEL_DARK)
    for y in range(1, 15):
        panel.putpixel((8, y), PANEL_DARK)
    for y in (4, 6, 8, 10):
        rect(panel, 10, y, 13, y, GUN_DARK)
    rivets(panel, PANEL_DARK, ((2, 2), (2, 13), (13, 2), (13, 13)))
    panel.save(TEX / "t2_panel.png")

    # Console: two little screens and a row of buttons.
    console = image(GUN_DARK, 3)
    bevel(console, GUN, GUN_DARK)
    rect(console, 2, 2, 7, 7, SCREEN)
    rect(console, 9, 2, 13, 7, SCREEN)
    for y in (3, 5):
        rect(console, 3, y, 3 + rng.randint(2, 3), y, GREEN)
    rect(console, 10, 6, 12, 6, CYAN)
    for x in (11,):
        rect(console, x, 3, x, 5, CYAN)
    for i, c in enumerate((GREEN, AMBER, RED, CYAN)):
        rect(console, 2 + i * 3, 10, 3 + i * 3, 11, c)
    rect(console, 2, 13, 13, 13, GUN)
    console.save(TEX / "t2_console.png")

    # Work bed: a dark grid.
    bed = image((46, 50, 56, 255), 3)
    for i in range(0, 16, 4):
        for j in range(16):
            bed.putpixel((i, j), (70, 76, 84, 255))
            bed.putpixel((j, i), (70, 76, 84, 255))
    bed.save(TEX / "t2_bed.png")

    # Hazard stripes.
    haz = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            haz.putpixel((x, y), HAZ_Y if ((x + y) // 4) % 2 == 0 else HAZ_K)
    haz.save(TEX / "t2_hazard.png")

    # Coolant pipe: blue with darker bands.
    pipe = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = PIPE_LIGHT if y in (5, 6) else PIPE_DARK if y in (0, 1, 14, 15) else PIPE
            if x % 8 in (0, 1):
                c = STEEL_DARK if y not in (5, 6) else STEEL
            pipe.putpixel((x, y), jitter(c, 3))
    pipe.save(TEX / "t2_pipe.png")

    # Coolant tank: frosted with a level window.
    tank = image(FROST, 4)
    for y in range(16):
        tank.putpixel((0, y), FROST_DARK)
        tank.putpixel((15, y), FROST_DARK)
    rect(tank, 6, 3, 9, 12, PIPE_DARK)
    rect(tank, 6, 7, 9, 12, PIPE_LIGHT)
    for x in range(16):
        tank.putpixel((x, 1), STEEL_DARK)
        tank.putpixel((x, 14), STEEL_DARK)
    tank.save(TEX / "t2_tank.png")

    # Glow: the laser and print head's emitter.
    glow = image(GLOW, 4)
    rect(glow, 5, 0, 10, 15, GLOW_CORE)
    glow.save(TEX / "t2_glow.png")

    # Mill body: orange paint, worn at the edges.
    rust = image(RUST, 6)
    bevel(rust, RUST_LIGHT, RUST_DARK)
    for _ in range(10):
        x, y = rng.randint(1, 14), rng.randint(1, 14)
        rust.putpixel((x, y), STEEL_DARK)
    for y in range(1, 15):
        rust.putpixel((7, y), RUST_DARK)
    rivets(rust, RUST_LIGHT)
    rust.save(TEX / "t2_rust.png")

    # Crusher roller: toothed steel.
    roller = image(STEEL, 5)
    for x in range(16):
        for y in range(0, 16, 4):
            roller.putpixel((x, y), STEEL_DARK)
            roller.putpixel((x, y + 1), GUN_DARK)
    roller.save(TEX / "t2_roller.png")

    # Flywheel face: a dark disc with spokes, a bright rim.
    fly = image(GUN, 3)
    for i in range(16):
        fly.putpixel((i, 0), STEEL)
        fly.putpixel((i, 15), STEEL)
        fly.putpixel((0, i), STEEL)
        fly.putpixel((15, i), STEEL)
        fly.putpixel((i, i), GUN_LIGHT)
        fly.putpixel((i, 15 - i), GUN_LIGHT)
    rect(fly, 6, 6, 9, 9, HAZ_Y)
    rect(fly, 7, 7, 8, 8, GUN_DARK)
    fly.save(TEX / "t2_flywheel.png")


# --- Models --------------------------------------------------------------------------------------

AXES = {"x": 0, "y": 1, "z": 2}


def wrap(a, b):
    """A span on one axis, as UVs within 0..16: shifted in by whole blocks, and cut to 16 if longer."""
    if b - a >= 16:
        return 0.0, 16.0
    shift = (a // 16) * 16
    a, b = a - shift, b - shift
    if b > 16:
        a, b = 16 - (b - a), 16
    return round(a, 3), round(b, 3)


def uv(face, f, t):
    x0, y0, z0 = f
    x1, y1, z1 = t
    # The vanilla face projections: u along the face's horizontal, v down from the top.
    if face in ("north", "south"):
        u0, u1 = wrap(x0, x1)
        if face == "north":
            u0, u1 = 16 - u1, 16 - u0
        v0, v1 = wrap(16 - y1, 16 - y0)
    elif face in ("east", "west"):
        u0, u1 = wrap(z0, z1)
        if face == "east":
            u0, u1 = 16 - u1, 16 - u0
        v0, v1 = wrap(16 - y1, 16 - y0)
    else:
        u0, u1 = wrap(x0, x1)
        v0, v1 = wrap(z0, z1)
    return [u0, v0, u1, v1]


def box(f, t, tex, rot=None, faces=None, glow=False, skip=()):
    """An element. {@code tex} is a texture variable, or a dict by face with "*" as the default."""
    if isinstance(tex, str):
        tex = {"*": tex}
    out = {"from": list(f), "to": list(t), "faces": {}}
    for face in ("north", "south", "east", "west", "up", "down"):
        if face in skip:
            continue
        entry = {"uv": uv(face, f, t), "texture": "#" + tex.get(face, tex["*"])}
        if glow:
            entry["neoforge_data"] = {"block_light": 15, "sky_light": 15}
        out["faces"][face] = entry
    if rot:
        axis, angle, origin = rot
        out["rotation"] = {"origin": list(origin), "axis": axis, "angle": angle}
    return out


def octagon(axis, centre, half_len, radius, tex, end_tex=None):
    """A prism along {@code axis}: a box and the same box turned 45 degrees."""
    cx, cy, cz = centre
    lo = [cx - radius, cy - radius, cz - radius]
    hi = [cx + radius, cy + radius, cz + radius]
    i = AXES[axis]
    lo[i] = centre[i] - half_len
    hi[i] = centre[i] + half_len
    faces = {"*": tex}
    if end_tex:
        ends = {"x": ("east", "west"), "y": ("up", "down"), "z": ("north", "south")}[axis]
        for e in ends:
            faces[e] = end_tex
    # The turned box's ends sit a hair inside the straight one's, so their faces are never in one
    # plane: coplanar ends flicker (z-fighting), worst on a spinning flywheel.
    lo2, hi2 = list(lo), list(hi)
    lo2[i] += 0.02
    hi2[i] -= 0.02
    return [box(lo, hi, faces), box(lo2, hi2, faces, rot=(axis, 45, centre))]


def model(name, textures_, elements, parent="block/block", ao=True):
    data = {"parent": parent, "textures": textures_, "elements": elements}
    if not ao:
        data["ambientocclusion"] = False
    MODELS.mkdir(parents=True, exist_ok=True)
    (MODELS / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


T = {
    "frame": "redplanet:block/t2_frame",
    "panel": "redplanet:block/t2_panel",
    "console": "redplanet:block/t2_console",
    "bed": "redplanet:block/t2_bed",
    "hazard": "redplanet:block/t2_hazard",
    "pipe": "redplanet:block/t2_pipe",
    "tank": "redplanet:block/t2_tank",
    "glow": "redplanet:block/t2_glow",
    "rust": "redplanet:block/t2_rust",
    "roller": "redplanet:block/t2_roller",
    "flywheel": "redplanet:block/t2_flywheel",
}


def tex(*names, particle):
    d = {n: T[n] for n in names}
    d["particle"] = T[particle]
    return d


# The precision assembler, facing north. The head is x 0..16 (east end), the tail x 0..16 (west end).
# A long work bed on legs, a console spine along the back with the gantry rail on top, coolant lines
# underneath; the head end carries the power unit, the tail end the coolant tank.

def assembler_half(head):
    outer_lo, outer_hi = (13, 15) if head else (1, 3)
    cap = (14, 16) if head else (0, 2)
    chassis = (0, 14) if head else (2, 16)
    e = []
    for z0 in (1, 10):
        e.append(box((outer_lo, 0, z0), (outer_hi, 6, z0 + 2), "frame"))
    # Stretchers between the legs, front and back.
    e.append(box((0, 2, 1.5), (16, 3, 2.5), "frame"))
    e.append(box((0, 2, 10.5), (16, 3, 11.5), "frame"))
    # The bed's chassis, its work surface on top, and a hazard lip along the front.
    e.append(box((chassis[0], 6, 0), (chassis[1], 9, 13), {"*": "panel", "up": "bed"}))
    e.append(box((chassis[0], 8, -0.01), (chassis[1], 9, 0), "hazard", skip=("south",)))
    # Raised end cap.
    e.append(box((cap[0], 6, 0), (cap[1], 12, 13), {"*": "frame", "north": "hazard"}))
    # The console spine and its rail.
    e.append(box((0, 6, 13), (16, 15, 16), {"*": "panel", "north": "console", "up": "frame"}))
    e.append(box((0, 15, 12), (16, 16, 14.5), "frame"))
    # Coolant line along the back, under the spine.
    e.append(box((0, 3, 13), (16, 5, 15), "pipe"))
    if head:
        # Power unit under the bed, with an inlet stub out the back.
        e.append(box((4, 2, 3), (12, 6, 10), {"*": "frame", "north": "console"}))
        e.append(box((6, 3, 15), (8, 5, 16), "pipe"))
    else:
        # Coolant tank slung under the bed.
        e.extend(octagon("x", (8, 4, 6.5), 6, 2.5, "tank", end_tex="frame"))
        e.append(box((7, 5, 9), (9, 6, 13), "pipe"))
    return e


def assembler_gantry():
    # Around x = 0: the renderer slides it along the rail.
    return [
        box((-2, 13.5, 11), (2, 16.5, 15), {"*": "frame", "up": "hazard"}),
        box((-1, 14, 4), (1, 15.5, 11), "frame"),
        box((-1.5, 11.5, 4), (1.5, 14, 8), {"*": "frame", "north": "console"}),
        box((-0.5, 10.5, 5.5), (0.5, 11.5, 6.5), "glow", glow=True),
    ]


def assembler_beam():
    return [box((-0.25, 9.5, 5.75), (0.25, 10.5, 6.25), "glow", glow=True)]


# The reclamation mill, facing north. Head (east end): the crusher, a hopper on top, the output chute
# out front. Tail (west end): the drive motor and the flywheel on its pedestal.

def mill_half(head):
    e = []
    skid = (0, 15) if head else (1, 16)
    e.append(box((skid[0], 0, 1), (skid[1], 2, 15), "frame"))
    e.append(box((0, 2.5, 14), (16, 4.5, 16), "pipe"))
    if head:
        e.append(box((1, 2, 2), (15, 10, 14), {"*": "rust", "up": "frame"}))
        e.append(box((5, 2, 0), (11, 7, 2), {"*": "frame", "north": "hazard"}))
        e.append(box((4, 6.5, -1), (12, 7.5, 2), "frame"))
        # The hopper: four walls standing on the crusher.
        e.append(box((1, 10, 1), (15, 16, 2.5), "rust"))
        # A thin hazard band along the hopper's front lip.
        e.append(box((1, 14, 0.99), (15, 15, 1), "hazard", skip=("south",)))
        e.append(box((1, 10, 13.5), (15, 16, 15), "rust"))
        e.append(box((1, 10, 2.5), (2.5, 16, 13.5), "rust"))
        e.append(box((13.5, 10, 2.5), (15, 16, 13.5), "rust"))
        # Bearing blocks for the rollers.
        for z in (6, 10):
            e.append(box((2.5, 10.5, z - 1.5), (3.5, 13.5, z + 1.5), "frame"))
            e.append(box((12.5, 10.5, z - 1.5), (13.5, 13.5, z + 1.5), "frame"))
        # The drive shaft coming in from the tail.
        e.append(box((0, 8, 7), (1, 10, 9), "frame"))
    else:
        # Motor, with a cooling jacket.
        e.extend(octagon("x", (12.5, 6, 8), 3.5, 3.5, "frame", end_tex="console"))
        e.append(box((10, 9, 6), (15, 10.5, 10), "pipe"))
        # The flywheel's pedestal and axle out to the crusher.
        e.append(box((2, 2, 5), (8, 4, 11), "frame"))
        e.append(box((4, 4, 7), (6, 9, 9), "frame"))
        e.append(box((1, 8, 7), (16, 10, 9), "frame"))
        # A small control panel at the front.
        e.append(box((10, 2, 1), (15, 8, 3.5), {"*": "frame", "north": "console"}))
    return e


def mill_roller():
    # Along x, around the origin: the renderer puts it in the hopper and spins it.
    e = octagon("x", (8, 0, 0), 5, 1.8, "roller", end_tex="frame")
    e.append(box((3, -1.95, -0.5), (13, 1.95, 0.5), "frame"))
    e.append(box((3, -0.5, -1.95), (13, 0.5, 1.95), "frame"))
    return e


def mill_flywheel():
    # Along x, around (5, 0, 0): the renderer puts it on its axle and spins it.
    e = octagon("x", (5, 0, 0), 1.5, 6.5, "frame", end_tex="flywheel")
    e.extend(octagon("x", (5, 0, 0), 2.5, 1.8, "hazard"))
    return e


def shifted(elements, dx, dy=0.0, dz=0.0):
    out = []
    for el in elements:
        el = json.loads(json.dumps(el))
        el["from"] = [el["from"][0] + dx, el["from"][1] + dy, el["from"][2] + dz]
        el["to"] = [el["to"][0] + dx, el["to"][1] + dy, el["to"][2] + dz]
        if "rotation" in el:
            o = el["rotation"]["origin"]
            el["rotation"]["origin"] = [o[0] + dx, o[1] + dy, o[2] + dz]
        out.append(el)
    return out


ITEM_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.25, 0.25, 0.25]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.28, 0.28, 0.28]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.28, 0.28, 0.28]},
}


def item_model(name, textures_, elements):
    ITEMS.mkdir(parents=True, exist_ok=True)
    data = {"parent": "block/block", "textures": textures_, "elements": elements, "display": ITEM_DISPLAY}
    (ITEMS / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def models():
    at = tex("frame", "panel", "console", "bed", "hazard", "pipe", "tank", "glow", particle="panel")
    model("assembler_head", at, assembler_half(True))
    model("assembler_tail", at, assembler_half(False))
    model("assembler_gantry", at, assembler_gantry())
    model("assembler_beam", at, assembler_beam(), ao=False)

    mt = tex("frame", "rust", "hazard", "pipe", "console", "roller", "flywheel", particle="rust")
    model("reclamation_mill_head", mt, mill_half(True))
    model("reclamation_mill_tail", mt, mill_half(False))
    model("reclamation_mill_roller", mt, mill_roller())
    model("reclamation_mill_flywheel", mt, mill_flywheel())

    # Items: tail at x -8..8 and head at 8..24, so the pair is centred on the block. The moving parts
    # are where they rest: gantry parked over the head end, rollers in the hopper, flywheel on its axle.
    item_model("assembler", at,
               shifted(assembler_half(False), -8) + shifted(assembler_half(True), 8)
               + shifted(assembler_gantry(), 18))
    item_model("reclamation_mill", mt,
               shifted(mill_half(False), -8) + shifted(mill_half(True), 8)
               + shifted(mill_roller(), 8, 11.5, 6) + shifted(mill_roller(), 8, 11.5, 10)
               + shifted(mill_flywheel(), -8, 9, 8))


if __name__ == "__main__":
    textures()
    models()
    print("tier 2 textures and models written")

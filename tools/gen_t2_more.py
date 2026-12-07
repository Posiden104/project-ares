#!/usr/bin/env python3
"""Models and textures for the suit workbench, the drill rig, the multi-junction solar panel and the
suit upgrades.

    py -3.11 tools/gen_t2_more.py

Needs Pillow. Uses the shapes and the t2_* textures of tools/gen_tier2.py. Writes:

- models/block/suit_workbench_head.json, suit_workbench_tail.json and models/item/suit_workbench.json;
- models/block/drill_rig.json (the derrick), drill_rig_head.json, drill_rig_pipe.json, drill_rig_bit.json
  (the parts DrillRigRenderer turns), and models/item/drill_rig.json;
- textures/block/t2_mat.png, t2_pegboard.png, t2_drill.png;
- textures/block/advanced_solar_panel_top[_dustN].png and advanced_solar_panel_side.png: the dust is
  the basic panel's, laid over the new cells;
- textures/item/suit_upgrade_*.png: one icon per upgrade.
"""
from __future__ import annotations

import json
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_tier2 as t2  # noqa: E402
from gen_tier2 import box, octagon, shifted, image, rect, bevel, rivets, jitter  # noqa: E402

ROOT = t2.ROOT
TEX = t2.TEX
ITEM_TEX = ROOT / "textures/item"
MODELS = t2.MODELS
ITEMS = t2.ITEMS

rng = random.Random(5150)
t2.rng = rng  # jitter() draws from the module's generator

T = dict(t2.T)
T.update({
    "mat": "redplanet:block/t2_mat",
    "pegboard": "redplanet:block/t2_pegboard",
    "drill": "redplanet:block/t2_drill",
})


def tex(*names, particle):
    d = {n: T[n] for n in names}
    d["particle"] = T[particle]
    return d


# --- Textures ------------------------------------------------------------------------------------

def textures():
    # A green rubber work mat with a faint grid.
    mat = image((52, 92, 70, 255), 4)
    for i in range(0, 16, 5):
        for j in range(16):
            mat.putpixel((i, j), (66, 110, 84, 255))
            mat.putpixel((j, i), (66, 110, 84, 255))
    mat.save(TEX / "t2_mat.png")

    # Pegboard: dark panel with holes.
    peg = image((58, 62, 68, 255), 3)
    for y in range(2, 16, 3):
        for x in range(2, 16, 3):
            peg.putpixel((x, y), (24, 26, 30, 255))
    bevel(peg, (80, 86, 94, 255), (36, 38, 42, 255))
    peg.save(TEX / "t2_pegboard.png")

    # Drill steel: hardened, banded.
    drill = image(t2.STEEL, 5)
    for y in range(16):
        for x in range(16):
            if (x + y) % 6 in (0, 1):
                drill.putpixel((x, y), jitter(t2.STEEL_DARK, 3))
    for x in range(16):
        drill.putpixel((x, 0), t2.HAZ_Y)
        drill.putpixel((x, 15), t2.HAZ_Y)
    drill.save(TEX / "t2_drill.png")

    advanced_solar()


def advanced_solar():
    gold, gold_dark = (196, 154, 62, 255), (140, 104, 36, 255)
    cell, cell_light, sheen = (22, 20, 44, 255), (40, 36, 78, 255), (88, 70, 140, 255)
    top = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            seam = x in (7, 8) or y in (7, 8)
            if edge:
                c = gold_dark
            elif seam:
                c = gold
            elif y % 3 == 0:
                c = (64, 58, 96, 255)  # the fine busbars across each cell
            else:
                c = jitter(cell, 3)
            top.putpixel((x, y), c)
    # A sheen across each quarter.
    for qx, qy in ((1, 1), (9, 1), (1, 9), (9, 9)):
        for i in range(4):
            top.putpixel((qx + 1 + i, qy + 4 - i), sheen if i % 2 == 0 else cell_light)
    top.save(TEX / "advanced_solar_panel_top.png")

    base = Image.open(TEX / "solar_panel_top.png").convert("RGBA")
    for n in (1, 2, 3):
        dusty = Image.open(TEX / f"solar_panel_top_dust{n}.png").convert("RGBA")
        out = top.copy()
        for y in range(16):
            for x in range(16):
                if dusty.getpixel((x, y)) != base.getpixel((x, y)):
                    out.putpixel((x, y), dusty.getpixel((x, y)))
        out.save(TEX / f"advanced_solar_panel_top_dust{n}.png")


# --- Upgrade icons -------------------------------------------------------------------------------

PALETTE = {
    "K": (24, 24, 28, 255),     # outline
    "a": (196, 202, 208, 255),  # steel, light
    "s": (150, 156, 164, 255),  # steel
    "d": (104, 110, 118, 255),  # steel, dark
    "W": (255, 250, 200, 255),  # lamp, hot
    "y": (250, 220, 90, 255),   # lamp
    "b": (140, 200, 245, 255),  # tank, light
    "B": (70, 150, 220, 255),   # tank
    "n": (40, 96, 160, 255),    # tank, dark
    "g": (90, 220, 120, 255),   # readout, filter
    "e": (40, 120, 70, 255),    # filter, dark
    "c": (14, 22, 24, 255),     # screen
    "o": (232, 132, 40, 255),   # orange
    "r": (160, 80, 24, 255),    # orange, dark
    "p": (190, 90, 240, 255),   # magnetic glow
    "q": (110, 50, 150, 255),
    "t": (176, 184, 196, 255),  # titanium
    "u": (120, 128, 140, 255),
}

ICONS = {
    # Two lamps on a strap bracket.
    "helmet_lights": """
................
................
..KKKKK..KKKKK..
.KadddK..KadddK.
.KWyyyK..KWyyyK.
.KyyyyK..KyyyyK.
.KyyyyK..KyyyyK.
.KdddsKKKKdddsK.
..KKKKKsssKKKK..
......KsssK.....
.....KsdddsK....
....KsssssssK...
....KKKKKKKKK...
................
................
................""",
    # A small screen reading out, with an antenna.
    "air_analyzer": """
...........K....
...........K....
..........KaK...
..KKKKKKKKKKKK..
..KssssssssssK..
..KccccccccccK..
..KcggccggcccK..
..KcccccccbccK..
..KcgggggccccK..
..KccccccccccK..
..KddddddddydK..
..KKKKKKKKKKKK..
................
................
................
................""",
    # Two cylinders on a frame.
    "twin_tanks": """
................
....KK....KK....
...KaaK..KaaK...
..KbBBnKKbBBnK..
..KbBBnKKbBBnK..
..KbBBnKKbBBnK..
.KKKKKKKKKKKKKK.
.KdssssssssssdK.
.KKKKKKKKKKKKKK.
..KbBBnKKbBBnK..
..KbBBnKKbBBnK..
..KBBnnKKBBnnK..
...KKKK..KKKK...
................
................
................""",
    # A filter canister with a hose loop.
    "rebreather": """
................
......KKKK......
.....KaaasK.....
....KggggeeK....
....KggeegeK....
....KggggeeK....
....KeeeeeeK....
....KddddddK....
.....KKKKKK.....
...KK.K..K.KK...
..KnK......KnK..
..KnK......KnK..
...KnK....KnK...
....KKnnnnKK....
......KKKK......
................""",
    # Two limb bars and an actuator joint.
    "servo_joints": """
................
..KKK...........
..KasK..........
..KassK.........
...KassK........
....KassKKK.....
.....KKoooK.....
.....KooyooK....
.....KoorrK.....
......KKrrKK....
.........KssK...
..........KssK..
...........KsdK.
............KdK.
.............K..
................""",
    # A boot sole module with a magnetic glow.
    "gravity_boots": """
................
................
....KKKKK.......
....KsssK.......
....KssdK.......
....KssdK.......
....KsssKKKKK...
...KsssssssssK..
...KddddddddddK.
..KKKKKKKKKKKKK.
..KpqpqpqpqpqpK.
..KKKKKKKKKKKKK.
...q..q..q..q...
....p..p..p..p..
................
................""",
    # A coil spring between two plates.
    "shock_absorbers": """
................
...KKKKKKKKKK...
...KaaaaaaaaK...
...KKKKKKKKKK...
.....KooK.......
......KooK......
.....KooK.......
......KooK......
.....KooK.......
......KooK......
.....KooK.......
...KKKKKKKKKK...
...KddddddddK...
...KKKKKKKKKK...
................
................""",
    # A titanium plate with rivets.
    "armor_plating": """
................
..KKKKKKKKKKKK..
..KttttttttttK..
..KtKttttttKtK..
..KttttttttttK..
..KuttttttttuK..
..KuuttttttuuK..
..KtuuttttuutK..
..KttuuttuuttK..
..KtttuuuutttK..
..KtKttttttKtK..
..KuuuuuuuuuuK..
...KKKKKKKKKK...
................
................
................""",
    # A gasket ring.
    "grit_seals": """
................
................
.....KKKKKK.....
....KooooooK....
...KooKKKKooK...
..KooK....KorK..
..KoK......KrK..
..KoK......KrK..
..KoK......KrK..
..KorK....KrrK..
...KorKKKKrrK...
....KorrrrrK....
.....KKKKKK.....
................
................
................""",
}


def icons():
    ITEM_TEX.mkdir(parents=True, exist_ok=True)
    for name, art in ICONS.items():
        rows = art.strip("\n").split("\n")
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((x, y), PALETTE[ch])
        img.save(ITEM_TEX / f"suit_upgrade_{name}.png")


# --- Models --------------------------------------------------------------------------------------

def model(name, textures_, elements, ao=True):
    t2.model(name, textures_, elements, ao=ao)


def item_model(name, textures_, elements, display=None):
    ITEMS.mkdir(parents=True, exist_ok=True)
    data = {"parent": "block/block", "textures": textures_, "elements": elements,
            "display": display or t2.ITEM_DISPLAY}
    (ITEMS / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


# The suit workbench, facing north: a bench with a green work mat, a pegboard along the back. The head
# (east end) has a console and an overhead tool arm; the tail (west end) a drawer cabinet and a lamp.

def workbench_half(head):
    e = []
    outer = (13, 15) if head else (1, 3)
    for z0 in (1, 11):
        e.append(box((outer[0], 0, z0), (outer[1], 10, z0 + 2), "frame"))
    e.append(box((0, 3, 1.5), (16, 4, 2.5), "frame"))
    # The top, and the mat on it.
    e.append(box((0, 10, 0), (16, 12, 14), {"*": "panel", "up": "mat"}))
    e.append(box((0, 11, -0.01), (16, 12, 0), "hazard", skip=("south",)))
    # The pegboard along the back.
    e.append(box((0, 10, 14), (16, 16, 16), {"*": "frame", "north": "pegboard"}))
    # A cable trunk across the floor, to each side: a cable on the ground plugs straight into it.
    e.append(box((0, 0, 6), (16, 4, 10), {"*": "frame", "up": "hazard"}))
    e.append(box((6, 0, 0), (10, 4, 6), {"*": "frame", "up": "hazard"}))
    e.append(box((6, 0, 10), (10, 4, 16), {"*": "frame", "up": "hazard"}))
    if head:
        # A console standing on the bench at the end, and a tool arm over the mat.
        e.append(box((10, 12, 9), (15, 16, 13.5), {"*": "frame", "north": "console"}))
        e.append(box((3, 15, 12), (5, 16, 14), "frame"))
        e.append(box((3.5, 14.5, 6), (4.5, 15.5, 12), "frame"))
        e.append(box((3, 13, 5), (5, 15, 7), {"*": "frame", "down": "glow"}))
        # The power inlet under the bench.
        e.append(box((5, 1, 4), (11, 6, 12), {"*": "frame", "north": "console"}))
    else:
        # A drawer cabinet under the bench and a lamp on the board.
        e.append(box((3, 0, 2), (12, 10, 13), {"*": "panel", "north": "console"}))
        e.append(box((6, 14, 12.5), (10, 15, 14), {"*": "frame", "down": "glow"}))
        # Tools hanging on the board.
        e.append(box((2, 12.5, 13.5), (3, 15, 14), "hazard"))
        e.append(box((12, 13, 13.5), (14, 14, 14), "frame"))
    return e


# The drill rig, facing north: a deck, a tapering derrick of four posts with braces, a cap, and a
# motor box on the deck. The drive head, pipe and bit are separate: the renderer turns them.

def drill_rig():
    e = []
    e.append(box((0, 0, 0), (16, 4, 16), {"*": "rust", "up": "frame"}))
    e.append(box((0, 3, -0.01), (16, 4, 0), "hazard", skip=("south",)))
    for x0 in (3, 11):
        for z0 in (3, 11):
            e.append(box((x0, 4, z0), (x0 + 2, 22, z0 + 2), "frame"))
    for y in (9, 15):
        e.append(box((5, y, 3.5), (11, y + 1, 4.5), "frame"))
        e.append(box((5, y, 11.5), (11, y + 1, 12.5), "frame"))
        e.append(box((3.5, y, 5), (4.5, y + 1, 11), "frame"))
        e.append(box((11.5, y, 5), (12.5, y + 1, 11), "frame"))
    e.append(box((2.5, 22, 2.5), (13.5, 24, 13.5), {"*": "frame", "up": "hazard"}))
    # A collar round the hole in the deck.
    e.append(box((5.5, 4, 5.5), (10.5, 5, 10.5), "pipe"))
    # The motor box out on the deck's corner, and its cable up to the cap.
    e.append(box((0.5, 4, 0.5), (3, 9, 5), {"*": "rust", "north": "console"}))
    e.append(box((13, 4, 12), (15.5, 7, 15.5), {"*": "frame", "north": "console"}))
    return e


def drill_head():
    # Turns about the block's middle: a gearbox and a coupling down the tower.
    e = octagon("y", (8, 19, 8), 2.5, 2.6, "frame", end_tex="hazard")
    e += octagon("y", (8, 12, 8), 7, 1.2, "drill")
    return e


def drill_pipe():
    return octagon("y", (8, 8, 8), 8, 1.3, "drill")


def drill_bit():
    e = octagon("y", (8, 12, 8), 4, 1.3, "drill")
    e += octagon("y", (8, 7, 8), 1.5, 2.6, "frame")
    e += octagon("y", (8, 4, 8), 1.5, 2.0, "drill")
    e += octagon("y", (8, 1.5, 8), 1.5, 1.2, "drill")
    return e


def models():
    wt = tex("frame", "panel", "console", "hazard", "glow", "mat", "pegboard", particle="panel")
    model("suit_workbench_head", wt, workbench_half(True))
    model("suit_workbench_tail", wt, workbench_half(False))
    item_model("suit_workbench", wt, shifted(workbench_half(False), -8) + shifted(workbench_half(True), 8))

    dt = tex("frame", "rust", "hazard", "pipe", "console", "drill", particle="rust")
    model("drill_rig", dt, drill_rig())
    model("drill_rig_head", dt, drill_head())
    model("drill_rig_pipe", dt, drill_pipe())
    model("drill_rig_bit", dt, drill_bit())
    display = dict(t2.ITEM_DISPLAY)
    display["gui"] = {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.5, 0.5, 0.5]}
    display["fixed"] = {"rotation": [0, 0, 0], "translation": [0, -2, 0], "scale": [0.5, 0.5, 0.5]}
    item_model("drill_rig", dt, drill_rig() + drill_head(), display)


if __name__ == "__main__":
    textures()
    icons()
    models()
    print("workbench, drill rig, multi-junction panel and suit upgrade art written")

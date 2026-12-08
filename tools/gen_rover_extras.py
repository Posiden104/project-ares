"""Textures for the rover extras: upgrades, trailer, wrecks, aluminium, bauxite, alloy plating, hangar door.

Most are derived from textures already in the mod (recoloured), so they sit with the rest; the new shapes
(roof panel, fuel cell, trailer, hangar door, trailer entity) are drawn here. Run with py -3.11.
"""
import colorsys
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'redplanet', 'textures')
ITEM = os.path.join(ROOT, 'item')
BLOCK = os.path.join(ROOT, 'block')
ENTITY = os.path.join(ROOT, 'entity')
rng = random.Random(1907)


def load(folder, name):
    return Image.open(os.path.join(folder, name + '.png')).convert('RGBA')


def save(img, folder, name):
    img.save(os.path.join(folder, name + '.png'))


def recolour(img, hue=None, sat=None, light=0.0, sat_scale=1.0, mask=None):
    """Moves each pixel to a hue (0-1) and saturation, keeping its lightness, plus a lightness shift."""
    out = img.copy()
    px = out.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            if a == 0 or (mask is not None and not mask(x, y)):
                continue
            h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            if hue is not None:
                h = hue
            s = (sat if sat is not None else s) * sat_scale
            l = min(1.0, max(0.0, l + light))
            nr, ng, nb = colorsys.hls_to_rgb(h, l, min(1.0, s))
            px[x, y] = (int(nr * 255), int(ng * 255), int(nb * 255), a)
    return out


def blank(w=16, h=16):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3] if len(c) > 3 else 255,)


def noisy(c, amount=10):
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (255,)


# --- Aluminium and bauxite -------------------------------------------------------------------------

save(recolour(load(ITEM, 'raw_titanium'), hue=0.05, sat=0.55, light=0.08), ITEM, 'raw_bauxite')
save(recolour(load(ITEM, 'titanium_ingot'), sat=0.04, light=0.18), ITEM, 'aluminium_ingot')
save(recolour(load(ITEM, 'titanium_ingot'), hue=0.58, sat=0.22, light=0.12), ITEM, 'alloy_ingot')

# Bauxite ore: the rust stone with ilmenite's ore spots, the spots turned pale pinkish-cream.
stone = load(BLOCK, 'rust_stone')
ilm = load(BLOCK, 'ilmenite_ore')
spx, ipx = stone.load(), ilm.load()


def spot(x, y):
    a, b = spx[x, y], ipx[x, y]
    return sum(abs(a[i] - b[i]) for i in range(3)) > 40


# Pale pinkish-cream nodules of bauxite, clustered, on the rust stone.
ore = stone.copy()
opx = ore.load()
NODULE = [(232, 204, 178, 255), (214, 166, 132, 255), (190, 128, 96, 255)]
for cx, cy in ((3, 3), (11, 2), (7, 7), (2, 11), (12, 10), (8, 13)):
    for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1), (-1, 0), (0, -1)):
        x, y = cx + dx, cy + dy
        if 0 <= x < 16 and 0 <= y < 16 and rng.random() < 0.85:
            shade_i = 0 if (dx, dy) in ((0, 0), (0, -1)) else (1 if (dx, dy) != (1, 1) else 2)
            opx[x, y] = NODULE[shade_i]
save(ore, BLOCK, 'bauxite_ore')

# Alloy plating: hull plating, lighter and a touch blue.
save(recolour(load(BLOCK, 'hull_plating'), hue=0.58, sat=0.12, light=0.1), BLOCK, 'alloy_plating')

# --- Rover parts and wrecks ------------------------------------------------------------------------

save(recolour(load(ITEM, 'rover_chassis'), hue=0.58, sat=0.18, light=0.12,
              mask=lambda x, y: True), ITEM, 'alloy_rover_chassis')


def wreck(name, out):
    img = recolour(load(ITEM, name), sat_scale=0.35, light=-0.12)
    px = img.load()
    # Scorch and rust blotches, and a crack or two.
    for _ in range(26):
        x, y = rng.randrange(16), rng.randrange(16)
        if px[x, y][3] == 0:
            continue
        px[x, y] = (rng.randint(60, 90), rng.randint(30, 45), rng.randint(20, 30), 255) if rng.random() < 0.5 \
            else (rng.randint(150, 175), rng.randint(70, 90), rng.randint(35, 50), 255)
    for start in ((5, 4), (10, 7)):
        x, y = start
        for _ in range(5):
            if 0 <= x < 16 and 0 <= y < 16 and px[x, y][3]:
                px[x, y] = (25, 20, 20, 255)
            x += rng.choice((-1, 0, 1))
            y += 1
    save(img, ITEM, out)


wreck('rover', 'wrecked_rover')
wreck('pressurised_rover', 'wrecked_pressurised_rover')

# Roof solar panel: a dark blue cell grid in a grey frame, seen at a slant.
img = blank()
px = img.load()
FRAME, CELL, LINE = (150, 155, 160, 255), (34, 52, 112, 255), (70, 98, 170, 255)
for y in range(4, 13):
    for x in range(1, 15):
        edge = y in (4, 12) or x in (1, 14)
        if edge:
            px[x, y] = noisy(FRAME, 6)
        else:
            px[x, y] = LINE if (x - 2) % 4 == 3 or (y - 5) % 3 == 2 else noisy(CELL, 6)
for x in (3, 12):
    px[x, 13] = (90, 92, 96, 255)
    px[x, 14] = (70, 72, 76, 255)
px[4, 5] = px[5, 5] = (200, 220, 255, 255)  # glint
save(img, ITEM, 'rover_solar_roof')

# Fuel cell: a white gas bottle with a blue band, on a dark stack box.
img = blank()
px = img.load()
for y in range(2, 12):
    for x in range(4, 10):
        c = (226, 228, 232, 255) if y not in (6, 7) else (60, 120, 220, 255)
        if x == 4 or (y == 2 and x in (4, 9)):
            c = shade(c, 0.8)
        if x == 9:
            c = shade(c, 0.7)
        px[x, y] = c
for x in (6, 7):
    px[x, 1] = (120, 124, 130, 255)
for y in range(8, 15):
    for x in range(8, 15):
        c = (70, 74, 80, 255)
        if y == 8 or x == 8:
            c = (110, 114, 120, 255)
        if x in (14,) or y == 14:
            c = (45, 48, 52, 255)
        px[x, y] = c
for x in (10, 12):
    px[x, 11] = (110, 230, 120, 255)
save(img, ITEM, 'rover_fuel_cell')

# Trailer: a side view, an orange tub on one wheel with its tow bar out front.
img = blank()
px = img.load()
BODY, DARK, TYRE, HUB = (196, 98, 44, 255), (130, 62, 30, 255), (40, 40, 44, 255), (150, 150, 156, 255)
for y in range(5, 10):
    for x in range(4, 15):
        px[x, y] = noisy(BODY, 8) if y > 5 else (230, 140, 80, 255)
for x in range(4, 15):
    px[x, 9] = DARK
for x in range(0, 4):
    px[x, 8] = (120, 120, 126, 255)
px[0, 7] = px[0, 9] = (120, 120, 126, 255)
for y in range(9, 15):
    for x in range(7, 13):
        if (x - 9.5) ** 2 + (y - 11.5) ** 2 <= 9:
            px[x, y] = TYRE
for x, y in ((9, 11), (10, 11), (9, 12), (10, 12)):
    px[x, y] = HUB
for x in range(5, 14, 3):
    px[x, 4] = (160, 120, 70, 255)  # crate tops showing over the side
    px[x + 1, 4] = (160, 120, 70, 255)
save(img, ITEM, 'trailer')

# --- Hangar door -------------------------------------------------------------------------------------

img = blank()
px = img.load()
SLAT = (176, 180, 186, 255)
for y in range(16):
    for x in range(16):
        row = y % 4
        if row == 0:
            c = (110, 114, 120, 255)      # the groove between slats
        elif row == 1:
            c = (205, 208, 214, 255)      # the slat's lit top edge
        else:
            c = noisy(SLAT, 5)
        if x in (0, 15):
            c = shade(c, 0.85)
        px[x, y] = c
# A hazard stripe low on every panel, so a run of them reads as one door.
for x in range(16):
    px[x, 14] = (230, 180, 40, 255) if (x // 2) % 2 == 0 else (40, 40, 40, 255)
save(img, BLOCK, 'hangar_door')

img = blank()
px = img.load()
for y in range(16):
    for x in range(16):
        c = noisy((150, 154, 160, 255), 5)
        if y in (0, 15) or x in (0, 15):
            c = (110, 114, 120, 255)
        px[x, y] = c
save(img, BLOCK, 'hangar_door_end')

# --- The trailer entity: boxes as TrailerModel lays them out (160 x 80) ------------------------------

W, H = 160, 80
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px = img.load()


def box_region(u, v, w, h, d, top, side, bottom=None, front=None):
    """Paints a model box's texture region at (u, v): its size in pixels (w across, h tall, d deep)."""
    bottom = bottom or shade(side, 0.6)
    front = front or side
    regions = [
        ((u + d, v), (w, d), top),                 # top
        ((u + d + w, v), (w, d), bottom),          # bottom
        ((u, v + d), (d, h), shade(side, 0.85)),   # right
        ((u + d, v + d), (w, h), front),           # front
        ((u + d + w, v + d), (d, h), shade(side, 0.85)),  # left
        ((u + d + w + d, v + d), (w, h), side),    # back
    ]
    for (x0, y0), (rw, rh), c in regions:
        for y in range(y0, y0 + rh):
            for x in range(x0, x0 + rw):
                if 0 <= x < W and 0 <= y < H:
                    px[x, y] = noisy(c, 7)


ORANGE = (196, 98, 44, 255)
STEEL = (140, 144, 150, 255)
RUBBER = (44, 44, 48, 255)
box_region(0, 0, 24, 4, 28, (120, 110, 100, 255), ORANGE)       # bed
box_region(0, 32, 2, 6, 28, ORANGE, ORANGE)                       # side walls
box_region(60, 32, 24, 6, 2, ORANGE, ORANGE)                      # front and back walls
box_region(104, 0, 2, 2, 22, STEEL, STEEL)                        # tow bar
box_region(112, 32, 4, 12, 12, RUBBER, RUBBER, front=RUBBER)      # wheels
box_region(112, 56, 6, 2, 14, ORANGE, ORANGE)                     # fenders
box_region(60, 42, 3, 3, 3, (60, 60, 64, 255), (60, 60, 64, 255))   # hitch eye
box_region(0, 66, 24, 1, 2, (230, 180, 40, 255), (230, 180, 40, 255))  # tail bar
# The wheel faces: a hub in the middle of each side.
for (u, v) in ((112, 32),):
    for side_u in (u, u + 12 + 4):
        for y in range(v + 12 + 4, v + 12 + 8):
            for x in range(side_u + 4, side_u + 8):
                if 0 <= x < W and 0 <= y < H:
                    px[x, y] = (150, 150, 156, 255)
save(img, ENTITY, 'trailer')
print('rover extras textures written')

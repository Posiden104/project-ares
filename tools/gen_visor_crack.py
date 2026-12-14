"""Draws textures/gui/visor_crack.png: the crack across a broken helmet's visor, drawn over the screen.

A transparent 512x288 (16:9) image, stretched to the screen by VisorCrackHud. A small impact star up
and to the left of the middle, with cracks running out from it, forking as they go, a pale glint on
one side of each line and a dark edge on the other. Seeded, so it comes out the same every run.

Run with Python 3.11 (needs PIL):  py -3.11 tools/gen_visor_crack.py
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

W, H = 512, 288
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/gui/visor_crack.png"

rng = random.Random(1969)
img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
draw = ImageDraw.Draw(img)

IMPACT = (168, 92)


def crack(x, y, angle, length, width, depth):
    """One crack from (x, y), wandering as it goes and forking now and then."""
    points = [(x, y)]
    step = 10.0
    travelled = 0.0
    while travelled < length:
        angle += rng.uniform(-0.13, 0.13)
        x += math.cos(angle) * step
        y += math.sin(angle) * step
        points.append((x, y))
        travelled += step
        if depth < 3 and rng.random() < 0.08:
            crack(x, y, angle + rng.choice((-1, 1)) * rng.uniform(0.5, 1.1),
                  (length - travelled) * rng.uniform(0.35, 0.6), max(1, width - 1), depth + 1)
        if x < -10 or x > W + 10 or y < -10 or y > H + 10:
            break
    w = max(1, width)
    # Dark edge, a step down and right, then the pale glass line, then a bright glint on top.
    draw.line([(px + 1, py + 1) for px, py in points], fill=(20, 22, 26, 150), width=w + 1, joint="curve")
    draw.line(points, fill=(210, 225, 235, 170), width=w, joint="curve")
    draw.line([(px - 0.5, py - 0.5) for px, py in points], fill=(255, 255, 255, 120), width=1)


# The long cracks out from the impact.
for i in range(7):
    a = i * (2 * math.pi / 7) + rng.uniform(-0.3, 0.3)
    crack(IMPACT[0], IMPACT[1], a, rng.uniform(120, 340), 2, 0)

# The impact itself: a frosted star with short splinters.
for r, alpha in ((14, 50), (9, 80), (5, 120)):
    draw.ellipse([IMPACT[0] - r, IMPACT[1] - r, IMPACT[0] + r, IMPACT[1] + r], fill=(225, 235, 240, alpha))
for i in range(16):
    a = rng.uniform(0, 2 * math.pi)
    length = rng.uniform(8, 22)
    draw.line([IMPACT, (IMPACT[0] + math.cos(a) * length, IMPACT[1] + math.sin(a) * length)],
              fill=(240, 245, 250, 160), width=1)
# A ring crack round the impact, broken in places.
for i in range(10):
    start = i * 36 + rng.uniform(0, 12)
    draw.arc([IMPACT[0] - 26, IMPACT[1] - 22, IMPACT[0] + 26, IMPACT[1] + 22], start, start + rng.uniform(14, 28),
             fill=(220, 230, 240, 140), width=1)

OUT.parent.mkdir(parents=True, exist_ok=True)
img.save(OUT)
print("wrote", OUT)

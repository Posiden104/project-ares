"""The display panel's screen texture: dark green-black glass with faint scanlines, the same on every
panel so a big screen of many panels reads as one sheet of glass. Run with py -3.11."""
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'redplanet', 'textures')
rng = random.Random(4417)

img = Image.new('RGBA', (16, 16))
px = img.load()
for y in range(16):
    for x in range(16):
        base = 18 if y % 2 == 0 else 14
        n = rng.randint(-2, 2)
        px[x, y] = (max(0, base - 6 + n), base + 6 + n, base + n, 255)
img.save(os.path.join(ROOT, 'block', 'display_screen.png'))
print('display_screen.png written')

"""Draws textures/block/bottle_filler_front.png: the bottle filler's face, six O2 tanks racked in two rows
of three behind the oxygen generator's frame. The sides and top reuse the generator's textures.

The frame is copied from oxygen_generator_front.png (its outer two pixels), so the two machines match.

Run with Python 3.11 (needs PIL):  py -3.11 tools/gen_bottle_filler.py
"""
from pathlib import Path

from PIL import Image

BLOCK = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/block"

generator = Image.open(BLOCK / "oxygen_generator_front.png").convert("RGBA")
img = generator.copy()
px = img.load()

PANEL = (46, 50, 56, 255)        # the dark recess behind the rack
CRADLE = (88, 94, 102, 255)      # the bar each row of tanks sits on
TANK = (200, 206, 212, 255)      # tank body
TANK_SHADE = (150, 156, 164, 255)
STRIPE = (64, 160, 220, 255)     # the blue oxygen band
VALVE = (232, 196, 64, 255)      # brass valve on top
LIGHT = (90, 220, 120, 255)      # the ready light

# The recess inside the frame.
for x in range(2, 14):
    for y in range(2, 14):
        px[x, y] = PANEL

# Two rows of three tanks: each 2 wide, 4 tall, with a valve pixel on top and a cradle bar under.
for row_top in (3, 9):
    for x in range(3, 13):
        px[x, row_top + 4] = CRADLE
    for col in range(3):
        x0 = 4 + col * 3
        px[x0, row_top - 1 if row_top > 3 else row_top] = VALVE if row_top > 3 else VALVE
        for dy in range(4):
            y = row_top + dy
            if row_top == 3 and dy == 0:
                continue  # the valve sits in the tank's top pixel on the upper row
            px[x0, y] = TANK
            px[x0 + 1, y] = TANK_SHADE
        px[x0, row_top + 2] = STRIPE
        px[x0 + 1, row_top + 2] = STRIPE

# The ready light, bottom right of the frame.
px[13, 14] = LIGHT

img.save(BLOCK / "bottle_filler_front.png")
print("wrote", BLOCK / "bottle_filler_front.png")

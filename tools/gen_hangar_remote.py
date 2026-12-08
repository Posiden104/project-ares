"""Textures for the hangar remote (item) and the hangar remote panel (block face). Run with py -3.11.

Both are drawn pixel by pixel: a grey case with two buttons, a green one (open) over an amber one
(close), and a small aerial on the hand-held remote.
"""
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'redplanet', 'textures')

OUTLINE = (40, 42, 48, 255)
CASE = (150, 154, 162, 255)
CASE_LIGHT = (190, 194, 202, 255)
CASE_DARK = (110, 114, 122, 255)
GREEN = (80, 200, 110, 255)
GREEN_LIGHT = (150, 240, 170, 255)
AMBER = (230, 160, 50, 255)
AMBER_LIGHT = (255, 210, 120, 255)
SCREEN = (40, 70, 90, 255)
SCREEN_LIGHT = (90, 170, 210, 255)


def rect(px, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = colour


def button(px, x, y, colour, light):
    rect(px, x, y, x + 2, y + 1, colour)
    px[x, y] = light


def remote():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    # Aerial.
    rect(px, 10, 0, 10, 3, OUTLINE)
    px[10, 0] = (220, 60, 50, 255)
    # Case, outlined.
    rect(px, 4, 3, 11, 15, OUTLINE)
    rect(px, 5, 4, 10, 14, CASE)
    rect(px, 5, 4, 10, 4, CASE_LIGHT)
    rect(px, 5, 4, 5, 14, CASE_LIGHT)
    rect(px, 10, 5, 10, 14, CASE_DARK)
    rect(px, 5, 14, 10, 14, CASE_DARK)
    # Little screen.
    rect(px, 6, 5, 9, 6, SCREEN)
    px[6, 5] = SCREEN_LIGHT
    # Buttons.
    button(px, 6, 8, GREEN, GREEN_LIGHT)
    button(px, 6, 11, AMBER, AMBER_LIGHT)
    return img


def panel():
    """The front of the wall panel: only pixels 4-11 across and down show (the model's face)."""
    img = Image.new('RGBA', (16, 16), CASE)
    px = img.load()
    rect(px, 4, 4, 11, 11, OUTLINE)
    rect(px, 5, 5, 10, 10, CASE)
    rect(px, 5, 5, 10, 5, CASE_LIGHT)
    rect(px, 5, 5, 5, 10, CASE_LIGHT)
    rect(px, 6, 6, 9, 6, SCREEN)
    px[6, 6] = SCREEN_LIGHT
    rect(px, 6, 7, 8, 8, GREEN)
    px[6, 7] = GREEN_LIGHT
    rect(px, 6, 9, 8, 10, AMBER)
    px[6, 9] = AMBER_LIGHT
    rect(px, 9, 8, 9, 9, CASE_DARK)
    return img


remote().save(os.path.join(ROOT, 'item', 'hangar_remote.png'))
panel().save(os.path.join(ROOT, 'block', 'hangar_remote_panel.png'))
print('textures written')

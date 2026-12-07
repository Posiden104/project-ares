"""Item art for the suit's later additions (tech fabric, the two higher tiers of armor plating) and the
quarter textures of the 2x2 multi-junction solar panel, and the hangar controller's face.

Run from the repository root: py -3.11 tools/gen_suit_extras.py
"""
from pathlib import Path

from PIL import Image

ITEM_TEX = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/item"

PALETTE = {
    "K": (24, 24, 28, 255),     # outline
    "w": (226, 230, 236, 255),  # fabric, light
    "v": (176, 186, 200, 255),  # fabric
    "z": (120, 132, 150, 255),  # fabric, shade
    "c": (90, 200, 230, 255),   # conductive thread
    "C": (40, 120, 160, 255),
    "h": (64, 60, 66, 255),     # ceramic tile
    "H": (92, 88, 96, 255),     # ceramic tile, light
    "j": (40, 38, 44, 255),     # ceramic tile, dark
    "o": (232, 132, 40, 255),   # heat-scorched edge
    "r": (160, 80, 24, 255),
    "l": (30, 34, 40, 255),     # lattice body
    "L": (52, 60, 70, 255),
    "g": (120, 240, 230, 255),  # lattice glow
    "G": (60, 170, 170, 255),
}

ICONS = {
    # A folded bolt of woven cloth, a blue conductive thread through the weave.
    "tech_fabric": """
................
................
..KKKKKKKKKKKK..
..KwvwvwvwvwvK..
..KvwvwvwvwvwK..
..KccccccccccK..
..KwvwvwvwvwvK..
..KvwvwvwvwvwK..
..KzzzzzzzzzzK..
..KwvwvwvwvwvK..
..KvwvwvwvwvwK..
..KCCCCCCCCCCK..
..KwvwvwvwvwvK..
..KKKKKKKKKKKK..
................
................""",
    # Ablative plating: dark ceramic tiles in a frame, their edges scorched orange.
    "suit_upgrade_ablative_plating": """
................
..KKKKKKKKKKKK..
..KHhhjKHhhjoK..
..KhhhjKhhhjrK..
..KjjjjKjjjjoK..
..KKKKKKKKKKKK..
..KHhhjKHhhjoK..
..KhhhjKhhhjrK..
..KjjjjKjjjjoK..
..KKKKKKKKKKKK..
..KHhhjKHhhjoK..
..KhhhjKhhhjrK..
..KjjjjKjjjjoK..
...KKKKKKKKKK...
................
................""",
    # Lattice plating: a dark hexagonal lattice, its seams glowing cyan.
    "suit_upgrade_lattice_plating": """
................
..KKKKKKKKKKKK..
..KlLlgllLlglK..
..KLlgLglLgLlK..
..KlgllLgglLgK..
..KgLlllLgLllK..
..KlgLlgllgLlK..
..KLlggLlLlggK..
..KlLlLglgLllK..
..KlgLlgLglLgK..
..KgllLlgLlLlK..
..KLgLlLlgLlgK..
..KlGGGGGGGGlK..
...KKKKKKKKKK...
................
................""",
}


def main():
    ITEM_TEX.mkdir(parents=True, exist_ok=True)
    for name, art in ICONS.items():
        rows = art.strip("\n").split("\n")
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((x, y), PALETTE[ch])
        img.save(ITEM_TEX / f"{name}.png")
        print(f"wrote item/{name}.png")


# --- The 2x2 multi-junction panel ------------------------------------------------------------------

BLOCK_TEX = ITEM_TEX.parent / "block"
CORNERS = {"north_west": (0, 0), "north_east": (1, 0), "south_west": (0, 1), "south_east": (1, 1)}


def solar_quarters():
    """Each corner of the 2x2 panel: the one-block panel's cells, its dark border kept only on the
    panel's outer edges and turned into a gold seam where it meets the next block. Dust levels too."""
    for suffix in ("", "_dust1", "_dust2", "_dust3"):
        src = Image.open(BLOCK_TEX / f"advanced_solar_panel_top{suffix}.png").convert("RGBA")
        seam = src.getpixel((7, 3))  # the gold seam between cells
        for name, (dx, dz) in CORNERS.items():
            out = src.copy()
            inner_x = 15 if dx == 0 else 0
            inner_y = 15 if dz == 0 else 0
            for i in range(16):
                out.putpixel((inner_x, i), seam)
                out.putpixel((i, inner_y), seam)
            # Where the outer border meets the seam, keep the border.
            outer_x = 0 if dx == 0 else 15
            outer_y = 0 if dz == 0 else 15
            for i in range(16):
                out.putpixel((outer_x, i), src.getpixel((outer_x, i)))
                out.putpixel((i, outer_y), src.getpixel((i, outer_y)))
            out.save(BLOCK_TEX / f"advanced_solar_panel_top_{name}{suffix}.png")
            print(f"wrote block/advanced_solar_panel_top_{name}{suffix}.png")


# --- The hangar controller's face ------------------------------------------------------------------

def hangar_front():
    """A screen in a hull panel, a rover's side view on it, and a hazard band along the bottom."""
    hull = Image.open(BLOCK_TEX / "hull_plating.png").convert("RGBA")
    img = hull.copy()
    edge, screen, glow, dim = (30, 34, 40, 255), (16, 34, 44, 255), (110, 230, 255, 255), (50, 120, 150, 255)
    for x in range(2, 14):
        for y in range(2, 10):
            img.putpixel((x, y), edge if x in (2, 13) or y in (2, 9) else screen)
    # The rover: a body, a roll bar and two wheels.
    for x in range(4, 12):
        img.putpixel((x, 6), glow)
    for x in (5, 6, 7):
        img.putpixel((x, 4), dim)
    img.putpixel((5, 5), dim)
    img.putpixel((7, 5), dim)
    for x in (5, 10):
        img.putpixel((x, 7), glow)
        img.putpixel((x, 8), dim)
    # Hazard band.
    for x in range(16):
        for y in (12, 13):
            img.putpixel((x, y), (230, 180, 40, 255) if (x + y) // 2 % 2 == 0 else (24, 24, 28, 255))
    img.save(BLOCK_TEX / "hangar_controller_front.png")
    print("wrote block/hangar_controller_front.png")


if __name__ == "__main__":
    main()
    solar_quarters()
    hangar_front()

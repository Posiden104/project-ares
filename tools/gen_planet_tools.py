"""Art for the weather station, the panel sweeper, the ore scanner and the second set of suit upgrades
(jump jet, HUD compass, magnetic pickup).

Block faces are built from gen_textures.py's casing pieces so they sit with the other machines; the item
icons are drawn on a 16x16 grid like gen_suit_extras.py's.

Run from the repository root: py -3.11 tools/gen_planet_tools.py
"""
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

ITEM_TEX = Path(__file__).resolve().parent.parent / "src/main/resources/assets/redplanet/textures/item"

SCREEN = (16, 26, 32, 255)
SCREEN_DIM = (30, 44, 52, 255)
CLEAR_GREEN = (90, 220, 140, 255)
WARN_AMBER = (240, 170, 60, 255)
ALERT_RED = (232, 60, 48, 255)
CUP = (210, 214, 220, 255)
BRISTLE = (196, 112, 72, 255)
BRISTLE_DARK = (150, 76, 48, 255)


# --- Weather station ---

def station_side(rng):
    return g.charge_controller_side(rng)


def station_top(rng):
    """An anemometer hub: a cross of arms with a cup on each end."""
    img = g.supply_locker_top(rng)
    for i in range(3, 13):
        img.putpixel((i, 8), g.HULL_DARK)
        img.putpixel((8, i), g.HULL_DARK)
    for x, y in ((3, 8), (12, 8), (8, 3), (8, 12)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                img.putpixel((x + dx, y + dy), CUP)
    img.putpixel((8, 8), g.RIVET)
    return img


def _station_front(colour, icon):
    """A screen; a coloured band along its foot shows the alert, with a small picture on it."""
    def draw(rng):
        img = g.supply_locker_top(rng)
        for y in range(3, 12):
            for x in range(3, 13):
                img.putpixel((x, y), SCREEN)
        if colour is None:
            for x in range(3, 13):
                img.putpixel((x, 11), SCREEN_DIM)
            return img
        for x in range(3, 13):
            img.putpixel((x, 11), colour)
        for x, y in icon:
            img.putpixel((x, y), colour)
        # A pressure trace across the top of the screen.
        for x, y in ((4, 5), (5, 5), (6, 4), (7, 4), (8, 5), (9, 6), (10, 5), (11, 5)):
            img.putpixel((x, y), SCREEN_DIM if colour == CLEAR_GREEN else colour)
        return img
    return draw


SUN = [(7, 8), (8, 8), (7, 9), (8, 9), (6, 7), (9, 7), (6, 10), (9, 10)]
# A swirl of dust: the storm's mark.
SWIRL = [(5, 8), (6, 7), (7, 7), (8, 7), (9, 8), (9, 9), (8, 9), (7, 9), (10, 7), (11, 8)]
# A falling streak: storm or meteors, both bad.
STREAK = [(10, 7), (9, 8), (8, 8), (7, 9), (6, 9), (5, 10), (11, 6)]


# --- Panel sweeper ---

def sweeper_side(lit):
    def draw(rng):
        img = g.supply_locker_side(rng)
        # A motor housing with a status lamp.
        for y in range(6, 10):
            for x in range(5, 11):
                img.putpixel((x, y), g.HULL_DARK)
        img.putpixel((12, 3), CLEAR_GREEN if lit else g.LIGHT_DEAD)
        return img
    return draw


def sweeper_top(rng):
    """The brush arm across the top: a bar of bristles on a pivot."""
    img = g.supply_locker_top(rng)
    for x in range(1, 15):
        img.putpixel((x, 7), g.HULL_DARK)
        img.putpixel((x, 8), BRISTLE if x % 2 else BRISTLE_DARK)
        img.putpixel((x, 9), BRISTLE_DARK if x % 2 else BRISTLE)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            img.putpixel((8 + dx, 8 + dy), g.RIVET)
    img.putpixel((8, 8), g.HULL_LIGHT)
    return img


BLOCKS = {
    "weather_station_side": station_side,
    "weather_station_top": station_top,
    "weather_station_front": _station_front(None, []),
    "weather_station_front_clear": _station_front(CLEAR_GREEN, SUN),
    "weather_station_front_warning": _station_front(WARN_AMBER, SWIRL),
    "weather_station_front_active": _station_front(ALERT_RED, STREAK),
    "panel_sweeper_side": sweeper_side(False),
    "panel_sweeper_side_on": sweeper_side(True),
    "panel_sweeper_top": sweeper_top,
}

# --- Item icons ---

PALETTE = {
    "K": (24, 24, 28, 255),     # outline
    "m": (150, 158, 166, 255),  # metal
    "M": (190, 198, 206, 255),  # metal, light
    "d": (94, 102, 108, 255),   # metal, dark
    "s": (16, 26, 32, 255),     # screen
    "c": (90, 220, 220, 255),   # screen glow
    "C": (40, 140, 150, 255),
    "o": (232, 132, 40, 255),   # flame / ore
    "y": (255, 210, 110, 255),
    "r": (200, 50, 40, 255),    # magnet red
    "b": (60, 100, 200, 255),   # magnet blue
    "w": (226, 230, 236, 255),
    "g": (120, 240, 160, 255),
}

ICONS = {
    # A handheld with a radar screen, a blip on it, and an antenna.
    "ore_scanner": """
............KK..
............Km..
.....KKKKKKKKm..
....KmmmmmmmmK..
....KmssssssmK..
....KmsCcCssmK..
....KmscsCoomK..
....KmsCcCoomK..
....KmssssssmK..
....KmmmmmmmmK..
....KmdKdKdmmK..
....KmmmmmmmmK..
....KmdKdKdmmK..
....KmmmmmmmmK..
.....KKKKKKKK...
................""",
    # Twin nozzles on a boot heel plate, a flame under each.
    "suit_upgrade_jump_jet": """
................
...KKKKKKKKKK...
...KMMMMMMMMK...
...KmmmmmmmmK...
...KddKKKKddK...
...KmmK..KmmK...
...KmmK..KmmK...
...KddK..KddK...
..KmmmmKKmmmmK..
..KddddKKddddK..
...KyyK..KyyK...
...KooK..KooK...
....Ko....oK....
....o......o....
................
................""",
    # A visor lens with a compass rose on it.
    "suit_upgrade_hud_compass": """
................
....KKKKKKKK....
...KMMMMMMMMK...
..KmsssssssmmK..
..KssssrssssmK..
..KsssscsssssK..
..KsssscssssmK..
..KscccswcccsK..
..KssssbsssssK..
..KssssbssssmK..
..KsssssssssmK..
..KmsssssssmmK..
...KmmmmmmmmK...
....KKKKKKKK....
................
................""",
    # A horseshoe magnet, its poles red and blue.
    "suit_upgrade_magnetic_pickup": """
................
....KKKKKKKK....
...KmmmmmmmmK...
..KmMMMMMMMMmK..
..KmMKKKKKKMmK..
..KmmK....KmmK..
..KmmK....KmmK..
..KmmK....KmmK..
..KmmK....KmmK..
..KrrK....KbbK..
..KrrK....KbbK..
..KrrK....KbbK..
..KKKK....KKKK..
................
................
................""",
}


def icon(rows: str):
    img = g.new_image()
    lines = [line for line in rows.strip("\n").split("\n")]
    for y, line in enumerate(lines):
        for x, ch in enumerate(line):
            if ch in PALETTE:
                img.putpixel((x, y), PALETTE[ch])
    return img


def main() -> None:
    for name, draw in BLOCKS.items():
        rng = random.Random(f"redplanet:{name}")
        draw(rng).save(g.OUT_DIR / f"{name}.png")
        print("wrote block", name)
    for name, rows in ICONS.items():
        icon(rows).save(ITEM_TEX / f"{name}.png")
        print("wrote item", name)


if __name__ == "__main__":
    main()

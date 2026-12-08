"""Block art for the gas chain's machines: the Sabatier reactor and the methane generator.

Built from gen_textures.py's own pieces (the water machines' side and window front), so they sit with
the electrolyzer. Writes only these eight files.

Run from the repository root: py -3.11 tools/gen_gas_machines.py
"""
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

H2_ORANGE = g.H2_ORANGE
CH4_GREEN = (120, 200, 90, 255)
FLAME_BLUE = (90, 150, 255, 255)
FLAME_CORE = (210, 230, 255, 255)
CATALYST = (150, 110, 70, 255)
CATALYST_HOT = (240, 150, 60, 255)


def _ring(img, cx, cy, colour):
    for y in range(g.SIZE):
        for x in range(g.SIZE):
            d = ((x - cx + 0.5) ** 2 + (y - cy + 0.5) ** 2) ** 0.5
            if d <= 1.6:
                img.putpixel((x, y), g.VOID)
            elif d <= 2.6:
                img.putpixel((x, y), colour)
    return img


def sabatier_side(rng):
    return g._water_side(rng, CH4_GREEN)


def sabatier_top(rng):
    """The methane outlet, ringed green."""
    return _ring(g.supply_locker_top(rng), 8, 8, CH4_GREEN)


def sabatier_front(rng):
    """A catalyst bed behind the window: a grid of pellets."""
    return g._window_front(rng, lambda x, y: CATALYST if (x + y) % 2 else g.HULL_DARK, g.VENT_OFF)


def sabatier_front_on(rng):
    """Reacting: the bed glows."""
    return g._window_front(rng, lambda x, y: CATALYST_HOT if (x + y) % 2 else CATALYST, CH4_GREEN)


def generator_side(rng):
    return g._water_side(rng, CH4_GREEN)


def generator_top(rng):
    """An exhaust grille."""
    img = g.supply_locker_top(rng)
    for y in range(4, 12):
        for x in range(4, 12):
            img.putpixel((x, y), g.VOID if y % 2 == 0 else g.HULL_DARK)
    return img


def generator_front(rng):
    return g._window_front(rng, lambda x, y: g.VOID, g.VENT_OFF)


def generator_front_on(rng):
    """Burning: a row of blue burner flames."""
    def inside(x, y):
        if y >= 8 and x % 3 != 0:
            return FLAME_BLUE
        if y >= 6 and x % 3 == 1:
            return FLAME_CORE if y >= 7 else FLAME_BLUE
        return g.VOID
    return g._window_front(rng, inside, CH4_GREEN)


TEXTURES = {
    "sabatier_reactor_side": sabatier_side,
    "sabatier_reactor_top": sabatier_top,
    "sabatier_reactor_front": sabatier_front,
    "sabatier_reactor_front_on": sabatier_front_on,
    "methane_generator_side": generator_side,
    "methane_generator_top": generator_top,
    "methane_generator_front": generator_front,
    "methane_generator_front_on": generator_front_on,
}


def main() -> None:
    for name, draw in TEXTURES.items():
        rng = random.Random(f"redplanet:{name.rsplit('_', 1)[0]}")
        draw(rng).save(g.OUT_DIR / f"{name}.png")
        print("wrote", name)


if __name__ == "__main__":
    main()

"""Block art for rocket fuel (R2): the two propellant tanks, their shared cap, the fuel loader, and the
creative propellant test stand.

Built from gen_textures.py's pieces (the gas tanks' shell and cap, the water machines' side and window
front), so they sit with the tanks and the Sabatier reactor. Writes only these nine files.

Run from the repository root: py -3.11 tools/gen_rocket_fuel.py
"""
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_textures as g  # noqa: E402

# The methane tank's yellow-orange bands, and the bottle filler's oxygen blue.
CH4_BAND = (226, 164, 40, 255)
CH4_SHADE = (168, 116, 24, 255)
O2_BAND = (64, 160, 220, 255)
O2_SHADE = (40, 112, 162, 255)
FROST = (226, 238, 246, 255)
SEAM = (120, 128, 136, 255)
HAZARD = (230, 190, 40, 255)
NOZZLE_RING = (150, 156, 164, 255)
LOADING_GREEN = (90, 220, 120, 255)


def _propellant_side(rng, band, shade):
    """A big insulated cylinder: the gas tank's shell, one wide band in the gas's colour, two vertical
    insulation seams, and a little frost from the cold inside."""
    img = g._tank_shell(rng)
    for x in range(g.SIZE):
        # No duct band: the band in the gas's colour sits over it, three pixels wide.
        for y, colour in ((6, band), (7, band), (8, band), (9, shade)):
            img.putpixel((x, y), colour)
    for y in range(2, g.SIZE - 2):
        if y in (6, 7, 8, 9):
            continue
        for x in (5, 10):
            img.putpixel((x, y), SEAM)
    for _ in range(10):
        x, y = rng.randrange(3, 13), rng.choice((2, 3, 11, 12, 13))
        img.putpixel((x, y), FROST)
    return img


def methane_propellant_side(rng):
    return _propellant_side(rng, CH4_BAND, CH4_SHADE)


def oxygen_propellant_side(rng):
    return _propellant_side(rng, O2_BAND, O2_SHADE)


def propellant_top(rng):
    """The cap: the gas tank's dome, with a wider ring around its valve boss."""
    img = g.gas_tank_top(rng)
    for y in range(4, 12):
        for x in range(4, 12):
            if x in (4, 11) or y in (4, 11):
                img.putpixel((x, y), g.HULL_LIGHT)
    return img


def loader_side(rng):
    return g._water_side(rng, HAZARD)


def loader_top(rng):
    """Two intake ports, one for each gas."""
    img = g.supply_locker_top(rng)
    for cx, colour in ((5, CH4_BAND), (10, O2_BAND)):
        for y in range(6, 10):
            for x in range(cx - 2, cx + 2):
                edge = x in (cx - 2, cx + 1) or y in (6, 9)
                img.putpixel((x, y), colour if edge else g.VOID)
    return img


def _nozzle(light):
    def inside(x, y):
        d = ((x - 7.5) ** 2 + (y - 6.0) ** 2) ** 0.5
        if d <= 1.5:
            return g.VOID
        if d <= 2.5:
            return NOZZLE_RING
        if d <= 3.4:
            return light
        return g.HULL_DARK
    return inside


def loader_front(rng):
    """The nozzle, idle."""
    return g._window_front(rng, _nozzle(g.HULL_SHADOW), g.VENT_OFF)


def loader_front_on(rng):
    """Loading: the nozzle's ring lights green."""
    return g._window_front(rng, _nozzle(LOADING_GREEN), LOADING_GREEN)


def test_stand_side(rng):
    """The test stand: a tank shell with yellow-and-black test stripes, so nobody mistakes it for a tank."""
    img = g._tank_shell(rng)
    for x in range(g.SIZE):
        for y in (6, 7, 8, 9):
            img.putpixel((x, y), HAZARD if (x + y) % 4 < 2 else g.VOID)
    return img


TEXTURES = {
    "methane_propellant_tank_side": methane_propellant_side,
    "oxygen_propellant_tank_side": oxygen_propellant_side,
    "propellant_tank_top": propellant_top,
    "fuel_loader_side": loader_side,
    "fuel_loader_top": loader_top,
    "fuel_loader_front": loader_front,
    "fuel_loader_front_on": loader_front_on,
    "propellant_test_stand_side": test_stand_side,
}


def main() -> None:
    for name, draw in TEXTURES.items():
        rng = random.Random(f"redplanet:{name}")
        draw(rng).save(g.OUT_DIR / f"{name}.png")
        print("wrote", name)


if __name__ == "__main__":
    main()

"""Block art for the landing beacon: its base, the landing mark on top, and its blinking lamp.

Built from gen_mainframe.py's launch pad palette, so it reads as part of the pad. Writes only these files.

Run from the repository root: py -3.11 tools/gen_landing_beacon.py
"""
import json
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_mainframe as m  # noqa: E402
import gen_textures as g  # noqa: E402

LAMP = (120, 235, 255, 255)
LAMP_CORE = (232, 252, 255, 255)
LAMP_DIM = (40, 104, 124, 255)
LAMP_DIM_CORE = (64, 140, 160, 255)
LAMP_OFF = (56, 64, 70, 255)
LAMP_OFF_CORE = (74, 84, 92, 255)


def base(rng):
    """Dark steel; its lowest four rows, which the squat base shows, carry a hazard stripe."""
    img = g.new_image(m.PAD_DARK)
    g.noise(img, rng, [m.FRAME_DARK, m.FRAME], 0.1)
    for x in range(16):
        img.putpixel((x, 12), m.PAD_LIGHT)
        for y in (13, 14):
            img.putpixel((x, y), m.HAZARD if (x + y) % 6 < 3 else g.VOID)
        img.putpixel((x, 15), m.FRAME_DARK)
    return img


def top(rng):
    """The landing mark: a white ring on the pad's grey."""
    img = g.new_image(m.PAD_DARK)
    g.noise(img, rng, [m.PAD, m.FRAME], 0.08)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 3.6 <= d < 5.0:
                img.putpixel((x, y), (226, 230, 234, 255))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), m.HAZARD)
    return img


def lamp(glass, core):
    """A ribbed lens under a steel cap."""
    img = g.new_image(glass)
    for y in range(16):
        for x in range(16):
            if 4 <= x <= 11 and 4 <= y <= 12:
                img.putpixel((x, y), core)
            if y < 2 or y > 14:
                img.putpixel((x, y), m.STEEL_DARK)
    return img


def main() -> None:
    for name, draw in {"landing_beacon_base": base, "landing_beacon_top": top}.items():
        draw(random.Random(f"redplanet:{name}")).save(g.OUT_DIR / f"{name}.png")
        print("wrote", name)
    lamp(LAMP_OFF, LAMP_OFF_CORE).save(g.OUT_DIR / "landing_beacon_lamp_off.png")
    strip = Image.new("RGBA", (16, 32))
    strip.paste(lamp(LAMP, LAMP_CORE), (0, 0))
    strip.paste(lamp(LAMP_DIM, LAMP_DIM_CORE), (0, 16))
    strip.save(g.OUT_DIR / "landing_beacon_lamp.png")
    # Two quick flashes, then a pause.
    meta = {"animation": {"frames": [{"index": 0, "time": 3}, {"index": 1, "time": 4}, {"index": 0, "time": 3},
                                     {"index": 1, "time": 24}]}}
    (g.OUT_DIR / "landing_beacon_lamp.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", newline="\n")
    print("wrote landing_beacon_lamp, landing_beacon_lamp_off")


if __name__ == "__main__":
    main()

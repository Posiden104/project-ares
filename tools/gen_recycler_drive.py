#!/usr/bin/env python3
"""Models for the recycler's hand crank and the motor drive that replaces it.

    py -3.11 tools/gen_recycler_drive.py

Uses the shapes and the t2_* textures of tools/gen_tier2.py. Writes:

- models/block/recycler_crank.json: the crank RecyclerCrankRenderer turns on top of a recycler, in the
  recycler's own block space (it stands above y 16), about the block's centre;
- models/block/motor_drive.json and motor_drive_on.json: an electric motor on a base plate, lying
  east-west, with a terminal box on top; the "on" model lights the terminal's lamp.
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_tier2 as t2  # noqa: E402
from gen_tier2 import box, octagon  # noqa: E402


def tex(*names, particle):
    out = {n: t2.T[n] for n in names}
    out["particle"] = t2.T[particle]
    return out


def crank():
    e = []
    # The hub, on a short collar through the recycler's top.
    e += octagon("y", (8, 17, 8), 1.0, 1.8, "frame")
    # The arm, out to the east.
    e.append(box((7.5, 17.4, 7.3), (13.6, 18.6, 8.7), "frame"))
    # The handle, standing up at the arm's end.
    e += octagon("y", (12.8, 20.2, 8), 1.8, 0.8, "rust")
    return e


def motor(on):
    e = []
    # Base plate and its bolt-down feet.
    e.append(box((2, 0, 3), (14, 1.5, 13), "frame"))
    e.append(box((4, 1.5, 5), (12, 3, 11), "frame"))
    # The body: a finned can lying east-west, with rust-orange end bells.
    e += octagon("x", (8, 7.5, 8), 5.0, 4.5, "panel", end_tex="rust")
    for x in (5.0, 8.0, 11.0):
        e += octagon("x", (x, 7.5, 8), 0.4, 4.9, "frame")
    # The shaft stub out of the east bell.
    e += octagon("x", (14.2, 7.5, 8), 1.2, 0.9, "frame")
    # Terminal box on top, and its lamp.
    e.append(box((6, 11.5, 6), (10, 13.5, 10), "console"))
    e.append(box((7.25, 13.5, 7.25), (8.75, 14, 8.75), "glow" if on else "frame", glow=on))
    return e


def main():
    t2.model("recycler_crank", tex("frame", "rust", particle="frame"), crank())
    mt = tex("frame", "panel", "rust", "console", "glow", particle="panel")
    t2.model("motor_drive", mt, motor(False))
    t2.model("motor_drive_on", mt, motor(True))
    print("recycler crank and motor drive models written")


if __name__ == "__main__":
    main()

"""Draws Vermillion's two moons, Vanguard and Sentinel, the blank texture that hides vanilla's moon, and
Vermillion itself as it hangs in Vanguard's sky.

Plain Python (zlib and struct only), so it runs without Pillow:

    python tools/gen_moons.py

Writes to src/main/resources/assets/redplanet/textures/environment/. The moons are drawn lit from the
upper left; a pixel's alpha is how much of it there is, since the sky draws them additively (dark rock
adds nothing to the sky behind it, as with vanilla's moon).
"""
import math
import os
import random
import struct
import zlib

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "redplanet",
                   "textures", "environment")


def write_png(path, width, height, pixels):
    """pixels: list of rows, each a list of (r, g, b, a)."""
    raw = b"".join(b"\x00" + b"".join(struct.pack("4B", *p) for p in row) for row in pixels)

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


LIGHT = (-0.62, -0.38, 0.69)  # x right, y down, z toward the viewer


def body(size, half_w, half_h, lumps, colour, craters, grooves, seed, rim_light=1.0):
    """A lumpy lit rock in a size x size texture."""
    rng = random.Random(seed)
    cx = cy = (size - 1) / 2.0
    rows = []
    for y in range(size):
        row = []
        for x in range(size):
            u = (x - cx) / half_w
            v = (y - cy) / half_h
            theta = math.atan2(v, u)
            radius = 1.0 + sum(a * math.sin(k * theta + p) for a, k, p in lumps)
            d = math.hypot(u, v) / radius
            if d >= 1.0:
                row.append((0, 0, 0, 0))
                continue
            # A sphere's normal, squashed to the outline.
            nx, ny = u / radius, v / radius
            nz = math.sqrt(max(0.0, 1.0 - nx * nx - ny * ny))
            # Craters: a dished floor, shadowed on the lit side and bright on the far rim.
            for (ccx, ccy, cr, depth) in craters:
                du, dv = (nx - ccx) / cr, (ny - ccy) / cr
                dd = math.hypot(du, dv)
                if dd < 1.0:
                    tilt = depth * dd
                    nx -= du / max(dd, 1e-6) * tilt * 0.9
                    ny -= dv / max(dd, 1e-6) * tilt * 0.9
                elif dd < 1.25:
                    tilt = depth * 0.5 * (1.25 - dd) / 0.25
                    nx += du / dd * tilt
                    ny += dv / dd * tilt
            length = math.sqrt(nx * nx + ny * ny + nz * nz)
            nx, ny, nz = nx / length, ny / length, nz / length
            lit = max(0.0, nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2])
            shade = 0.08 + 0.92 * lit
            # Grooves: faint parallel striations across the surface.
            for (gx, gy, spacing, strength) in grooves:
                along = (nx * gx + ny * gy) / spacing
                if abs(along - round(along)) < 0.12:
                    shade *= 1.0 - strength
            shade *= 0.9 + rng.random() * 0.16
            edge = min(1.0, (1.0 - d) * size * 0.6)  # soft limb, one pixel wide
            r, g, b = (min(255, int(c * shade * rim_light)) for c in colour)
            row.append((r, g, b, int(255 * edge)))
        rows.append(row)
    return rows


def vermillion(size=128, seed=21):
    """Vermillion as Vanguard sees it: a big rust-red disc, evenly lit (the sky dims it by phase), with dark
    mesas and pale dust basins, a white polar cap and a thin bright rim of air. Opaque, so it hides the sun
    and the stars behind it."""
    rng = random.Random(seed)
    c = (size - 1) / 2.0
    r0 = size / 2.0 - 2.0
    # Big soft patches: dark highlands and pale basins, placed on the disc.
    patches = [(rng.uniform(-0.8, 0.8), rng.uniform(-0.8, 0.8), rng.uniform(0.12, 0.35),
                rng.choice((-0.32, -0.22, 0.18))) for _ in range(16)]
    rows = []
    for y in range(size):
        row = []
        for x in range(size):
            u, v = (x - c) / r0, (y - c) / r0
            d = math.hypot(u, v)
            if d > 1.04:
                row.append((0, 0, 0, 0))
                continue
            if d > 1.0:
                # The thin air at the limb, glowing.
                a = int(200 * (1.04 - d) / 0.04)
                row.append((255, 170, 120, a))
                continue
            tone = 1.0
            for (px, py, pr, k) in patches:
                pd = math.hypot(u - px, v - py) / pr
                if pd < 1.0:
                    tone += k * (1.0 - pd * pd)
            tone *= 0.92 + rng.random() * 0.12
            limb = 0.55 + 0.45 * math.sqrt(max(0.0, 1.0 - d * d))
            r, g, b = 196 * tone * limb, 84 * tone * limb, 52 * tone * limb
            if v < -0.82 + 0.05 * math.sin(u * 9.0):
                r, g, b = 236 * limb, 226 * limb, 220 * limb
            row.append((min(255, int(r)), min(255, int(g)), min(255, int(b)), 255))
        rows.append(row)
    return rows


def blank():
    return [[(0, 0, 0, 0)] * 4 for _ in range(4)]


def main():
    os.makedirs(OUT, exist_ok=True)
    # Vanguard: a dark, elongated lump, with a great crater at one end and grooves across it.
    vanguard = body(32, 14.5, 11.5,
                  lumps=[(0.07, 3, 0.4), (0.05, 5, 1.9), (0.03, 7, 0.2)],
                  colour=(196, 172, 150),
                  craters=[(0.48, 0.05, 0.34, 0.5), (-0.35, -0.42, 0.14, 0.4), (-0.1, 0.45, 0.12, 0.4),
                           (-0.55, 0.15, 0.10, 0.35), (0.1, -0.2, 0.09, 0.35)],
                  grooves=[(0.92, -0.38, 0.16, 0.18)],
                  seed=4)
    write_png(os.path.join(OUT, "vanguard.png"), 32, 32, vanguard)
    # Sentinel: smaller, smoother and paler, its craters filled in with dust.
    sentinel = body(16, 6.8, 5.6,
                  lumps=[(0.06, 3, 1.1), (0.04, 4, 2.6)],
                  colour=(226, 206, 184),
                  craters=[(0.3, 0.25, 0.22, 0.25), (-0.35, -0.2, 0.18, 0.2)],
                  grooves=[],
                  seed=9)
    write_png(os.path.join(OUT, "sentinel.png"), 16, 16, sentinel)
    write_png(os.path.join(OUT, "no_moon.png"), 4, 4, blank())
    write_png(os.path.join(OUT, "vermillion.png"), 128, 128, vermillion())
    print("wrote vanguard.png, sentinel.png, no_moon.png, vermillion.png to", os.path.normpath(OUT))


if __name__ == "__main__":
    main()

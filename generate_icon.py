#!/usr/bin/env python3
"""Generate Powerstrike's mod menu icon: a face of stone with a vein of iron
ore, stone and deepslate kinds together, running through it corner to
corner, and a gold crack splitting along the vein from where the blow
landed, with one branch breaking off. The blocks the crack runs through are
lit, the rest fall into shadow, and an iron pickaxe swings in from the
corner.

Block faces are the vanilla textures at two screen pixels to a texture pixel,
the pickaxe at four, never smoothed. A dark rim keeps the crack and the
pickaxe readable at 32px.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow,
the same script generated art approach as the rest of the suite.
Deterministic: re-running produces identical bytes. Source pixels are read
straight out of the vanilla Minecraft jar.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

import glob
import math
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src/main/resources/assets/powerstrike-justfatlard/icon.png")

_JAR = None
def minecraft_version():
    """The version this mod targets, so the icon is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))


def shade(px, f):
    return (min(255, int(px[0] * f)), min(255, int(px[1] * f)),
            min(255, int(px[2] * f)), px[3])


SIZE = 128
TILE = 32  # a block face at two pixels to a texture pixel

# S stone, I iron ore, D deepslate iron ore: one vein, corner to corner.
GRID = [
    "ISSS",
    "SIDS",
    "SSIS",
    "SSSI",
]
TEXTURES = {
    "S": "block/stone.png",
    "I": "block/iron_ore.png",
    "D": "block/deepslate_iron_ore.png",
}
# The crack, as runs of points in icon pixels: from where the blow landed in
# the top left, jagged down the vein, and a branch breaking off to the right.
CRACK = [
    [(10, 8), (24, 26), (30, 30), (44, 46), (56, 52), (66, 68), (80, 76), (90, 92), (104, 102), (120, 122)],
    [(56, 52), (70, 46), (78, 34), (94, 28), (104, 14)],
]
CRACK_HALF = 2.5  # half the crack's width
LIGHT = 22.0      # how far either side of it the stone is lit
GOLD = (255, 200, 60, 255)
RIM = (40, 24, 8, 255)


def to_crack(x, y):
    """The distance from a point to the nearest part of the crack."""
    best = 1e9
    for run in CRACK:
        for (ax, ay), (bx, by) in zip(run, run[1:]):
            dx, dy = bx - ax, by - ay
            t = max(0.0, min(1.0, ((x - ax) * dx + (y - ay) * dy) / float(dx * dx + dy * dy)))
            best = min(best, math.hypot(x - ax - t * dx, y - ay - t * dy))
    return best


def main():
    pixels = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]
    faces = {k: vanilla(v) for k, v in TEXTURES.items()}

    # The face of the rock, lit along the crack and shadowed away from it, and
    # the crack itself in gold with a dark rim either side.
    for y in range(SIZE):
        for x in range(SIZE):
            kind = GRID[y // TILE][x // TILE]
            px = faces[kind][(y % TILE) // 2][(x % TILE) // 2]
            d = to_crack(x + 0.5, y + 0.5)
            if d <= CRACK_HALF:
                pixels[y][x] = GOLD
            elif d <= CRACK_HALF + 1.5:
                pixels[y][x] = RIM
            else:
                pixels[y][x] = shade(px, 1.1 if d < LIGHT else 0.5)

    # The pickaxe in the bottom left corner, its head toward the crack, four to
    # a pixel, with a rim.
    pick = vanilla("item/iron_pickaxe.png")
    scale, ox, oy = 4, 1, SIZE - 16 * 4 - 1
    solid = set()
    for v in range(16):
        for u in range(16):
            if pick[v][u][3] > 0:
                for dy in range(scale):
                    for dx in range(scale):
                        solid.add((ox + u * scale + dx, oy + v * scale + dy))
    for (x, y) in sorted(solid):
        for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1), (x + 1, y + 1), (x - 1, y - 1), (x + 1, y - 1), (x - 1, y + 1)):
            if (nx, ny) not in solid and 0 <= nx < SIZE and 0 <= ny < SIZE:
                pixels[ny][nx] = RIM
    for (x, y) in solid:
        px = pick[(y - oy) // scale][(x - ox) // scale]
        pixels[y][x] = (px[0], px[1], px[2], 255)

    write_png(OUT, pixels)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Render crisp top-down and 3D isometric PNG previews directly from hex_citadel_6.schem."""

from __future__ import annotations

import math
import struct
import zlib
from pathlib import Path
from typing import Dict, Tuple

import nbtlib
import numpy as np

# RGB colors for our 1.8.8-clean palette
COLOR_MAP: Dict[str, Tuple[int, int, int]] = {
    "stone": (125, 125, 125),
    "cobblestone": (110, 110, 110),
    "mossy_cobblestone": (95, 115, 92),
    "andesite": (136, 136, 138),
    "polished_andesite": (150, 152, 154),
    "polished_diorite": (205, 205, 208),
    "stone_bricks": (122, 122, 126),
    "cracked_stone_bricks": (108, 108, 112),
    "mossy_stone_bricks": (98, 118, 96),
    "chiseled_stone_bricks": (132, 132, 136),
    "stone_brick_slab": (140, 140, 146),
    "cobblestone_wall": (105, 105, 110),
    "sandstone": (218, 205, 155),
    "smooth_sandstone": (228, 215, 168),
    "quartz_block": (235, 232, 226),
    "chiseled_quartz_block": (228, 224, 216),
    "quartz_pillar": (230, 226, 220),
    "quartz_slab": (238, 235, 228),
    "coal_ore": (60, 60, 64),
    "iron_ore": (165, 142, 125),
    "iron_block": (222, 222, 224),
    "gold_block": (245, 208, 52),
    "diamond_block": (88, 232, 224),
    "emerald_block": (46, 208, 98),
    "sea_lantern": (175, 226, 220),
    "chest": (156, 110, 50),
    "ender_chest": (42, 58, 66),
    "red_bed": (210, 42, 42),
    "red_wool": (176, 46, 38),
    "red_terracotta": (142, 60, 46),
    "red_stained_glass": (180, 55, 55),
    "blue_wool": (60, 68, 170),
    "blue_terracotta": (76, 62, 140),
    "blue_stained_glass": (72, 85, 185),
    "lime_wool": (118, 188, 30),
    "lime_terracotta": (103, 117, 52),
    "lime_stained_glass": (122, 198, 42),
    "yellow_wool": (248, 212, 52),
    "yellow_terracotta": (186, 133, 35),
    "yellow_stained_glass": (235, 200, 58),
    "cyan_wool": (22, 156, 156),
    "cyan_terracotta": (86, 91, 91),
    "light_blue_stained_glass": (85, 182, 224),
    "white_wool": (235, 235, 238),
    "white_terracotta": (209, 178, 161),
    "white_stained_glass": (242, 244, 248),
}


def write_png(path: Path, rgb: np.ndarray) -> None:
    """Write an (H, W, 3) uint8 RGB array as a valid PNG file using stdlib zlib."""
    h, w, _ = rgb.shape
    raw_rows = b"".join(b"\x00" + rgb[y].tobytes() for y in range(h))

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(raw_rows, 6)) + chunk(b"IEND", b"")
    path.write_bytes(png)


def base_color(state: str) -> Tuple[int, int, int]:
    s = state.replace("minecraft:", "").split("[", 1)[0]
    return COLOR_MAP.get(s, (160, 160, 160))


def decode_varints(data: bytes) -> list[int]:
    out = []
    i = 0
    n = len(data)
    while i < n:
        val = 0
        shift = 0
        while True:
            b = data[i]
            i += 1
            val |= (b & 0x7F) << shift
            if not (b & 0x80):
                break
            shift += 7
        out.append(val)
    return out


def load_schem(schem_path: Path) -> Dict[Tuple[int, int, int], str]:
    nbt = nbtlib.load(str(schem_path))
    w = int(nbt["Width"])
    h = int(nbt["Height"])
    l = int(nbt["Length"])
    ox, oy, oz = [int(v) for v in nbt["Offset"]]
    inv_pal = {int(v): str(k) for k, v in nbt["Palette"].items()}
    raw = bytes([(int(b) & 0xFF) for b in nbt["BlockData"]])
    idxs = decode_varints(raw)
    blocks: Dict[Tuple[int, int, int], str] = {}
    i = 0
    for y in range(h):
        for z in range(l):
            for x in range(w):
                st = inv_pal[idxs[i]]
                i += 1
                if st != "minecraft:air":
                    blocks[(x + ox, y + oy + 120, z + oz)] = st
    return blocks


def render_topdown(blocks: Dict[Tuple[int, int, int], str], out_path: Path, scale: int = 6) -> None:
    # Hide prelobby (y >= 150) so Mid & all 6 islands are clearly visible
    filtered = {p: s for p, s in blocks.items() if p[1] < 150}
    xs = [p[0] for p in filtered]
    zs = [p[2] for p in filtered]
    min_x, max_x = min(xs) - 4, max(xs) + 4
    min_z, max_z = min(zs) - 4, max(zs) + 4
    w = (max_x - min_x + 1)
    h = (max_z - min_z + 1)

    top: Dict[Tuple[int, int], Tuple[int, str]] = {}
    for (x, y, z), st in filtered.items():
        k = (x, z)
        if k not in top or y > top[k][0]:
            top[k] = (y, st)

    # Sky/void background gradient
    img = np.zeros((h, w, 3), dtype=np.uint8)
    for zz in range(h):
        t = zz / max(1, h - 1)
        img[zz, :, 0] = int(18 + 14 * t)
        img[zz, :, 1] = int(28 + 20 * t)
        img[zz, :, 2] = int(52 + 26 * t)

    for (x, z), (y, st) in top.items():
        r, g, b = base_color(st)
        shade = 0.85 + 0.15 * max(0.0, min(1.0, (y - 110) / 15.0))
        img[z - min_z, x - min_x] = (int(min(255, r * shade)), int(min(255, g * shade)), int(min(255, b * shade)))

    # Nearest-neighbor upscale for crisp voxel look
    big = np.repeat(np.repeat(img, scale, axis=0), scale, axis=1)
    write_png(out_path, big)


def render_iso(
    blocks: Dict[Tuple[int, int, int], str],
    out_path: Path,
    bounds: Tuple[int, int, int, int, int, int] | None = None,
    yaw_deg: float = 35.0,
    pitch_deg: float = 30.0,
    width: int = 1280,
    height: int = 760,
    px_scale: float = 6.5,
    hide_prelobby: bool = True,
) -> None:
    if hide_prelobby:
        filtered = {p: s for p, s in blocks.items() if p[1] < 150}
    else:
        filtered = blocks
    if bounds:
        x0, x1, y0, y1, z0, z1 = bounds
        filtered = {p: s for p, s in filtered.items() if x0 <= p[0] <= x1 and y0 <= p[1] <= y1 and z0 <= p[2] <= z1}

    pts = list(filtered.items())
    if not pts:
        return
    xs = [p[0][0] for p in pts]
    ys = [p[0][1] for p in pts]
    zs = [p[0][2] for p in pts]
    cx, cy, cz = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2, (min(zs) + max(zs)) / 2

    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    cyw, syw = math.cos(yr), math.sin(yr)
    cph, sph = math.cos(pr), math.sin(pr)

    # Background sky gradient
    img = np.zeros((height, width, 3), dtype=np.uint8)
    for row in range(height):
        t = row / max(1, height - 1)
        img[row, :, 0] = int(22 + 30 * t)
        img[row, :, 1] = int(38 + 42 * t)
        img[row, :, 2] = int(72 + 54 * t)

        # Painter's algorithm sort (back to front, looking from ABOVE)
    def depth(item):
        (x, y, z), _ = item
        rx = (x - cx) * cyw - (z - cz) * syw
        rz = (x - cx) * syw + (z - cz) * cyw
        ry = (y - cy)
        return -rz * cph + ry * sph

    pts.sort(key=depth)
    half = max(2, int(round(px_scale * 0.58)))
    hw, hh = width // 2, height // 2

    for (x, y, z), st in pts:
        dx, dy, dz = x - cx, y - cy, z - cz
        rx = dx * cyw - dz * syw
        rz = dx * syw + dz * cyw
        sy = -dy * cph + rz * sph
        sx = int(round(hw + rx * px_scale))
        sy_i = int(round(hh + sy * px_scale))
        if sx < -half or sx >= width + half or sy_i < -half or sy_i >= height + half:
            continue
        r, g, b = base_color(st)
        # Subtle top/side shading based on height
        top_light = 0.72 + 0.28 * max(0.0, min(1.0, (y - 106) / 18.0))
        cr = int(min(255, r * top_light))
        cg = int(min(255, g * top_light))
        cb = int(min(255, b * top_light))
        x0 = max(0, sx - half)
        x1 = min(width, sx + half + 1)
        y0 = max(0, sy_i - half)
        y1 = min(height, sy_i + half + 1)
        img[y0:y1, x0:x1] = (cr, cg, cb)
        # Slight top highlight rim
        if y0 < y1:
            img[y0, x0:x1] = (min(255, cr + 18), min(255, cg + 18), min(255, cb + 18))

    write_png(out_path, img)


def main() -> None:
    root = Path(__file__).resolve().parent
    schem = root / "out" / "hex_citadel_6.schem"
    art_dir = Path(r"C:\Users\CONTABILIDAD_ASIS\.gemini\antigravity\brain\f2f1a747-a027-41b8-a992-8d49a8dc95ff")
    blocks = load_schem(schem)
    print(f"Loaded {len(blocks)} blocks from {schem}")

    top_path = art_dir / "hex_citadel_6_topdown.png"
    iso_path = art_dir / "hex_citadel_6_iso.png"
    team_path = art_dir / "hex_citadel_6_team_closeup.png"

    render_topdown(blocks, top_path, scale=6)
    render_iso(blocks, iso_path, yaw_deg=32.0, pitch_deg=30.0, width=1280, height=760, px_scale=7.8, hide_prelobby=True)
    render_iso(
        blocks,
        team_path,
        bounds=(42, 66, 106, 130, -12, 12),
        yaw_deg=140.0,
        pitch_deg=32.0,
        width=960,
        height=640,
        px_scale=22.0,
        hide_prelobby=True,
    )
    print("WROTE:", top_path, iso_path, team_path)


if __name__ == "__main__":
    main()

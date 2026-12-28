"""Reusable, decoupled 360-degree closed octagonal Observatory Prelobby builder.

Designed so any future map can supply 4 themed quadrant palettes and get a zero-gap,
dual-version-safe (1.8.8 / 1.21.4) panoramic observatory with:
- Stepped octagonal base (Y-1..Y) with transparent central glass skylight (r <= 3)
- 360° closed panoramic tinted-glass walls + 8 arched stone pillars + glass dome roof
- 4 miniature corner dioramas with stair benches and warm lighting
- Interior 6-jump perimeter mini-parkour ending on a gold pressure plate
"""
from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Dict, Tuple

from core.voxel import VoxelScene


@dataclass(frozen=True)
class QuadrantTheme:
    name: str
    floor_a: str
    floor_b: str
    glass: str
    bench_stair: str
    accent: str
    foliage: str


DEFAULT_SEASONS_THEMES: Dict[str, QuadrantTheme] = {
    "nw": QuadrantTheme("invierno", "snow_block", "packed_ice", "light_blue_stained_glass", "spruce_stairs", "packed_ice", "spruce_leaves"),
    "ne": QuadrantTheme("cerezo", "pink_terracotta", "white_terracotta", "pink_stained_glass", "dark_oak_stairs", "pink_wool", "cherry_leaves"),
    "sw": QuadrantTheme("otono", "orange_terracotta", "brown_terracotta", "orange_stained_glass", "oak_stairs", "orange_wool", "orange_wool"),
    "se": QuadrantTheme("bosque", "grass_block", "mossy_cobblestone", "lime_stained_glass", "oak_stairs", "mossy_cobblestone", "oak_leaves"),
}


def _quadrant_key(x: int, z: int) -> str:
    if x < 0 and z < 0:
        return "nw"
    if x >= 0 and z < 0:
        return "ne"
    if x < 0 and z >= 0:
        return "sw"
    return "se"


def _oct_dist(x: int, z: int) -> float:
    """Smooth octagonal distance metric (radius 9 fits nicely inside [-9,9])."""
    ax, az = abs(x), abs(z)
    return max(ax, az, (ax + az) * 0.72)


def build_observatory_prelobby(
    name: str = "observatory_prelobby",
    base_y: int = 95,
    radius: int = 9,
    height: int = 8,
    themes: Dict[str, QuadrantTheme] | None = None,
) -> VoxelScene:
    th = themes or DEFAULT_SEASONS_THEMES
    s = VoxelScene(name)
    r_max = float(radius)

    # 1. Stepped octagonal base (base_y - 1 .. base_y) with transparent skylight (r <= 3)
    for x in range(-radius, radius + 1):
        for z in range(-radius, radius + 1):
            od = _oct_dist(x, z)
            r = math.hypot(x, z)
            if od > r_max + 0.15:
                continue
            qk = _quadrant_key(x, z)
            qt = th[qk]

            # Lower stepped hull ring (Y = base_y - 1)
            if od <= r_max - 1.2 and r > 3.2:
                s.set(x, base_y - 1, z, "polished_andesite" if (x + z) % 2 == 0 else "stone_bricks")

            # Main floor (Y = base_y)
            if r <= 3.1:
                s.set(x, base_y, z, "glass")
            elif od >= r_max - 0.85:
                s.set(x, base_y, z, "stone_bricks")
            else:
                s.set(x, base_y, z, qt.floor_a if (x + z) % 2 == 0 else qt.floor_b)

    # 2. 360° closed panoramic walls (Y = base_y+1 .. base_y+4) — ZERO lateral gaps!
    for x in range(-radius, radius + 1):
        for z in range(-radius, radius + 1):
            od = _oct_dist(x, z)
            if r_max - 0.95 <= od <= r_max + 0.15:
                qk = _quadrant_key(x, z)
                qt = th[qk]
                # 8 structural stone pillars at cardinal + diagonal octagon vertices
                is_pillar = (abs(x) <= 0 and abs(z) >= radius - 1) or (abs(z) <= 0 and abs(x) >= radius - 1) or (abs(abs(x) - abs(z)) <= 0 and abs(x) >= 5)
                if is_pillar:
                    for dy in range(1, 6):
                        s.set(x, base_y + dy, z, "stone_bricks")
                else:
                    s.set(x, base_y + 1, z, "polished_andesite")
                    for dy in range(2, 5):
                        s.set(x, base_y + dy, z, qt.glass)
                    s.set(x, base_y + 5, z, "stone_bricks")

    # 3. Closed arched glass dome roof (Y = base_y+5 .. base_y+height)
    top_y = base_y + height
    for dy in range(5, height + 1):
        frac = (dy - 4) / max(1.0, (height - 4))
        ring_r = max(1.2, r_max * math.sqrt(max(0.0, 1.0 - frac * frac * 0.88)))
        for x in range(-radius, radius + 1):
            for z in range(-radius, radius + 1):
                od = _oct_dist(x, z)
                if dy == height:
                    if od <= ring_r + 0.6:
                        s.set(x, base_y + dy, z, "glass")
                elif ring_r - 1.15 <= od <= ring_r + 0.55:
                    # Stone ribs converging to the crown
                    on_rib = (x == 0 or z == 0 or abs(x) == abs(z))
                    s.set(x, base_y + dy, z, "stone_bricks" if on_rib else "glass")
    # Warm crown lantern ring
    s.set(0, top_y, 0, "glowstone")

    # 4. Subtle central pedestal for the live hologram (r=0, Y=base_y+1)
    s.set(0, base_y + 1, 0, "stone_brick_slab")
    s.add_marker("hologram", pos=(0, base_y + 2, 0))

    # 5. 4 Miniature Seasonal Dioramas (benches, accent, foliage, warm glowstone/lantern)
    dioramas = [
        ("nw", -5, -5, "east"),
        ("ne",  5, -5, "west"),
        ("sw", -5,  5, "east"),
        ("se",  5,  5, "west"),
    ]
    for qk, dx, dz, bench_dir in dioramas:
        qt = th[qk]
        s.set(dx, base_y + 1, dz, qt.accent)
        s.set(dx, base_y + 2, dz, qt.foliage)
        s.set(dx, base_y + 3, dz, "lantern")
        # Low bench facing center
        bx = dx + (1 if dx < 0 else -1)
        bz = dz + (1 if dz < 0 else -1)
        if math.hypot(bx, bz) > 3.5:
            s.set(bx, base_y + 1, bz, qt.bench_stair, {"facing": bench_dir})

    # 6. Interior 6-jump Mini-Parkour hugging the interior perimeter (100% inside the closed dome!)
    jumps: Tuple[Tuple[int, int, int], ...] = (
        (-6, base_y + 1, -1),
        (-6, base_y + 2,  1),
        (-4, base_y + 2,  3),
        (-2, base_y + 3,  6),
        ( 1, base_y + 3,  6),
        ( 4, base_y + 4,  5),
    )
    for i, (px, py, pz) in enumerate(jumps):
        s.set(px, py, pz, "stone_brick_slab" if i < len(jumps) - 1 else "gold_block")
    # Finish pressure plate on the final jump
    fx, fy, fz = jumps[-1]
    s.set(fx, fy + 1, fz, "light_weighted_pressure_plate")
    s.add_marker("parkour_finish", pos=(fx, fy + 1, fz))

    # Safe guaranteed interior spawn looking north toward central skylight/hologram
    s.add_marker("spawn", pos=(0, base_y + 1, 4), yaw=180.0, pitch=0.0)
    return s

"""Modular Backrooms Level 0 pieces for `backrooms_4t`."""
from __future__ import annotations

import math
import random
from typing import Tuple

from core.voxel import VoxelScene

FLOOR_Y = 64
MID_RADIUS = 18
BASE_DIST = 46
DIAMOND_OFFSET = 28

TEAM_SPECS = [
    # (team_idx, name, bed_color, wool_color, steps_cw, offset, yaw)
    (0, "rojo",     "red_bed",    "red_wool",    0, (0, 0, BASE_DIST),   180.0),
    (1, "azul",     "blue_bed",   "blue_wool",   3, (BASE_DIST, 0, 0),    90.0),
    (2, "verde",    "green_bed",  "green_wool",  2, (0, 0, -BASE_DIST),    0.0),
    (3, "amarillo", "yellow_bed", "yellow_wool", 1, (-BASE_DIST, 0, 0),  270.0),
]


def _wall_mat(rng: random.Random) -> str:
    """Uniform Level 0 yellow wallpaper — ZERO birch_log, ZERO stripped_bamboo_block (1.8.8 ViaRewind-safe)."""
    r = rng.random()
    if r < 0.55:
        return "cut_sandstone"
    if r < 0.85:
        return "sandstone"
    return "smooth_sandstone"


def _carpet_mat(rng: random.Random) -> str:
    """Calm beige-yellow Level 0 floor without harsh checkerboard contrast."""
    r = rng.random()
    if r < 0.55:
        return "smooth_sandstone"
    if r < 0.90:
        return "sandstone"
    return "birch_planks"


def _rim_dirt(rng: random.Random) -> str:
    r = rng.random()
    if r < 0.45:
        return "dirt"
    if r < 0.78:
        return "coarse_dirt"
    return "brown_terracotta"


def _cone_rock(rng: random.Random) -> str:
    r = rng.random()
    if r < 0.42:
        return "stone"
    if r < 0.72:
        return "cobblestone"
    if r < 0.92:
        return "andesite"
    return "mossy_cobblestone"


def _ceiling_tile(x: int, z: int) -> str:
    """Flat full-block office ceiling grid (no slabs, no battlements)."""
    return "polished_diorite" if (x + z) % 2 == 0 else "light_gray_concrete"


def _build_round_island(scene: VoxelScene, cx: int, cz: int, radius: int, depth: int, rng: random.Random) -> None:
    for dx in range(-radius, radius + 1):
        for dz in range(-radius, radius + 1):
            d = math.hypot(dx, dz)
            if d > radius + (rng.random() - 0.5) * 0.55:
                continue
            scene.set(cx + dx, FLOOR_Y, cz + dz, _carpet_mat(rng))
            scene.set(cx + dx, FLOOR_Y - 1, cz + dz, _rim_dirt(rng))
    for dy in range(2, depth + 1):
        frac = 1.0 - (dy - 1.0) / (depth + 0.5)
        layer_r = radius * (frac ** 0.76)
        lim = int(math.ceil(layer_r + 1))
        for dx in range(-lim, lim + 1):
            for dz in range(-lim, lim + 1):
                if math.hypot(dx, dz) <= layer_r + (rng.random() - 0.5) * 0.85:
                    scene.set(cx + dx, FLOOR_Y - dy, cz + dz, _cone_rock(rng))


def _place_vent_pad(scene: VoxelScene, gx: int, gz: int, center_mat: str) -> None:
    scene.set(gx, FLOOR_Y, gz, center_mat)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                continue
            scene.set(gx + dx, FLOOR_Y, gz + dz, "iron_trapdoor", {"facing": "north", "half": "top", "open": "false"})


def build_mid_quadrant(seed: int = 2026) -> VoxelScene:
    """One quadrant of Mid floor + 1 complete double portal (2 pillars 2x2 + 1 thin flat canopy).

    Rotate 0/90/180/270 around (0,0) to form the full symmetric 4-portal (8-pillar) Mid.
    """
    rng = random.Random(seed)
    s = VoxelScene("mod_mid_cuadrante")

    # Floor & cone slice covering dx in 0..MID_RADIUS, dz in 0..MID_RADIUS (with slight overlap avoided via half-open)
    for dx in range(-MID_RADIUS, MID_RADIUS + 1):
        for dz in range(-MID_RADIUS, MID_RADIUS + 1):
            # Strict quadrant assignment so 4 rotations tile perfectly around (0,0)
            if not (dx >= 0 and dz > 0):
                continue
            d = math.hypot(dx, dz)
            if d > MID_RADIUS + (rng.random() - 0.5) * 0.55:
                continue
            s.set(dx, FLOOR_Y, dz, _carpet_mat(rng))
            s.set(dx, FLOOR_Y - 1, dz, _rim_dirt(rng))
    depth = 12
    for dy in range(2, depth + 1):
        frac = 1.0 - (dy - 1.0) / (depth + 0.5)
        layer_r = MID_RADIUS * (frac ** 0.76)
        lim = int(math.ceil(layer_r + 1))
        for dx in range(0, lim + 1):
            for dz in range(1, lim + 1):
                if math.hypot(dx, dz) <= layer_r + (rng.random() - 0.5) * 0.85:
                    s.set(dx, FLOOR_Y - dy, dz, _cone_rock(rng))

    # Double portal facing +Z (2 yellow 2x2 pillars joined by 1 thin 1-block roof at Y=72)
    pillar_xs = [(-4, -3), (3, 4)]
    for x0, x1 in pillar_xs:
        for px in range(x0, x1 + 1):
            for pz in (9, 10):
                s.set(px, FLOOR_Y + 1, pz, "oak_planks")
                for y in range(FLOOR_Y + 2, FLOOR_Y + 8):  # Y=66..71
                    s.set(px, y, pz, _wall_mat(rng))

    # Thin 1-block flat canopy (Y=72): 11x4, polished_diorite / light_gray_concrete + recessed sea_lantern
    for px in range(-5, 6):
        for pz in range(8, 12):
            is_light = (px in (-4, 4) and pz == 9) or (px == 0 and pz == 10)
            s.set(px, FLOOR_Y + 8, pz, "sea_lantern" if is_light else _ceiling_tile(px, pz))

    # Hanging horizontal fluorescent tube in open air between the two pillars (never touching pillar sides!)
    s.set(-2, FLOOR_Y + 7, 9, "chain", {"axis": "y"})
    s.set(2, FLOOR_Y + 7, 9, "chain", {"axis": "y"})
    for lx in range(-2, 3):
        s.set(lx, FLOOR_Y + 6, 9, "end_rod", {"facing": "east"})

    return s


def build_mid_full(seed: int = 2026) -> VoxelScene:
    full = VoxelScene("mid_full")
    for step in range(4):
        q = build_mid_quadrant(seed + step * 17)
        full.merge(q, steps_cw=step)
    # Exact center (0, 64, 0) + cone center column
    rng = random.Random(seed + 999)
    full.set(0, FLOOR_Y - 1, 0, _rim_dirt(rng))
    for dy in range(2, 13):
        full.set(0, FLOOR_Y - dy, 0, _cone_rock(rng))
    _place_vent_pad(full, 0, 0, "emerald_block")
    full.add_marker("emerald", pos=(0, FLOOR_Y + 1, 0))
    return full


def build_team_base(team_color: str = "rojo", bed_mat: str = "red_bed", wool_mat: str = "red_wool", seed: int = 3030) -> VoxelScene:
    """11x11 cutaway base facing North (-Z = toward Mid).

    Rear wall at z=+5, right wall at x=+5, left cutaway at x=-5, open front at z=-5.
    Clear competitive BedWars interior: no crafting_table, no furnace, no oak_planks counter.
    """
    rng = random.Random(seed)
    s = VoxelScene(f"mod_base_{team_color}")

    # Floor 11x11 (Y=64) + dirt rim (Y=63)
    for x in range(-5, 6):
        for z in range(-5, 6):
            s.set(x, FLOOR_Y, z, _carpet_mat(rng))
            s.set(x, FLOOR_Y - 1, z, _rim_dirt(rng))

    # Flat rear-central 3x3 forge pad flush at Y=64 (NO L-shape, NO furnace, NO crafting table)
    for x in (-1, 0, 1):
        for z in (2, 3, 4):
            s.set(x, FLOOR_Y, z, "light_gray_terracotta" if (x == 0 and z == 3) else "smooth_sandstone")

    # Flush 2x2 front exit ledge facing Mid (-Z), same Y=64 (NO step down, NO bridge)
    for x in (-1, 0):
        for z in (-7, -6):
            s.set(x, FLOOR_Y, z, "smooth_sandstone")
            s.set(x, FLOOR_Y - 1, z, _rim_dirt(rng))

    # Rocky floating cone underneath
    for dy in range(2, 8):
        rad = 5.4 * (1.0 - (dy - 1.0) / 7.5)
        for x in range(-5, 6):
            for z in range(-5, 6):
                if math.hypot(x, z) <= rad + (rng.random() - 0.5) * 0.6:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    # Cutaway walls Y=65..70 (ceiling sits at Y=71 -> 6 full blocks air headroom, >=4 under lamps!)
    # Back wall (z=+5, full)
    for x in range(-5, 6):
        s.set(x, FLOOR_Y + 1, 5, "oak_planks")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):  # Y=66..70
            s.set(x, y, 5, _wall_mat(rng))

    # Right wall (x=+5, full)
    for z in range(-4, 5):
        s.set(5, FLOOR_Y + 1, z, "oak_planks")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            s.set(5, y, z, _wall_mat(rng))

    # Left wall (x=-5, cutaway: tall in rear z=1..4, low parapet z=-2..0)
    for z in range(1, 5):
        s.set(-5, FLOOR_Y + 1, z, "oak_planks")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            s.set(-5, y, z, _wall_mat(rng))
    for z in range(-2, 1):
        s.set(-5, FLOOR_Y + 1, z, "oak_planks")
        s.set(-5, FLOOR_Y + 2, z, _wall_mat(rng))

    # Thin 1-block flat ceiling at Y=71 (no battlements, no slabs)
    for x in range(-4, 5):
        for z in range(-1, 5):
            is_light = x in (-2, 2) and z in (1, 3)
            s.set(x, FLOOR_Y + 7, z, "sea_lantern" if is_light else _ceiling_tile(x, z))

    # 2 hanging horizontal end_rod tubes in L-shape at Y=69 (held by chains at Y=70 -> 4 blocks clear below!)
    s.set(-2, FLOOR_Y + 6, 0, "chain", {"axis": "y"})
    s.set(2, FLOOR_Y + 6, 0, "chain", {"axis": "y"})
    s.set(2, FLOOR_Y + 6, 2, "chain", {"axis": "y"})
    for lx in range(-2, 3):
        s.set(lx, FLOOR_Y + 5, 0, "end_rod", {"facing": "east"})
    for lz in range(1, 3):
        s.set(2, FLOOR_Y + 5, lz, "end_rod", {"facing": "south"})

    # Team wool flag on rear-right upper corner (x=+5, z=+5): 6-block mast + solid 4x3 banner (face-connected)
    for y in range(FLOOR_Y + 7, FLOOR_Y + 13):  # Y=71..76
        s.set(5, y, 5, "oak_fence")
    for fx in (4, 3, 2, 1):
        for y in range(FLOOR_Y + 10, FLOOR_Y + 13):  # Y=74..76
            s.set(fx, y, 5, wool_mat)

    # Rear-corner storage (out of Spawn -> Bed -> Mid line)
    s.set(-4, FLOOR_Y + 1, 4, "chest", {"facing": "north", "type": "single"})
    s.set(4, FLOOR_Y + 1, 4, "ender_chest", {"facing": "north"})

    # Team bed centered front-mid with >=2 blocks free on every side
    # foot at (0, 65, -2), head at (0, 65, -3), facing=north
    s.set(0, FLOOR_Y + 1, -2, bed_mat, {"facing": "north", "part": "foot"})
    s.set(0, FLOOR_Y + 1, -3, bed_mat, {"facing": "north", "part": "head"})

    # Semantic markers (rotated automatically with the base)
    s.add_marker("spawn", pos=(0, FLOOR_Y + 1, 1), team=team_color, facing="north")
    s.add_marker("forge", pos=(0, FLOOR_Y + 1, 3), team=team_color)
    s.add_marker("bed_foot", pos=(0, FLOOR_Y + 1, -2), team=team_color, mat=bed_mat, facing="north")
    s.add_marker("npc_shop", pos=(4, FLOOR_Y + 1, 1), team=team_color, facing="west")
    s.add_marker("npc_upg", pos=(-4, FLOOR_Y + 1, 1), team=team_color, facing="east")
    return s


def build_diamond_island(seed: int = 4040) -> VoxelScene:
    """7x7 separate satellite island with diamond vent and small broken yellow corner."""
    rng = random.Random(seed)
    s = VoxelScene("mod_diamante")
    _build_round_island(s, 0, 0, 3, 5, rng)
    _place_vent_pad(s, 0, 0, "diamond_block")
    # Small broken corner (3 yellow blocks + 1 iron_bars; zero floating blue glass)
    s.set(2, FLOOR_Y + 1, 2, _wall_mat(rng))
    s.set(2, FLOOR_Y + 2, 2, _wall_mat(rng))
    s.set(1, FLOOR_Y + 1, 2, _wall_mat(rng))
    s.set(2, FLOOR_Y + 3, 2, "iron_bars")
    s.add_marker("diamond", pos=(0, FLOOR_Y + 1, 0))
    return s


def build_prelobby_backrooms(base_y: int = 125) -> VoxelScene:
    """11x11 Backrooms Level 0 floating prelobby at (0, 125, 0) with translucent floor & skylight."""
    s = VoxelScene("mod_prelobby_backrooms")
    for x in range(-5, 6):
        for z in range(-5, 6):
            border = abs(x) == 5 or abs(z) == 5
            is_inner = abs(x) <= 3 and abs(z) <= 3
            if is_inner:
                s.set(x, base_y, z, "light_gray_stained_glass")
            else:
                s.set(x, base_y, z, "smooth_sandstone" if (x + z) % 2 == 0 else "sandstone")
            # Perimeter safety: 1-block sandstone curb + glass + barrier up to Y=129
            if border:
                is_corner = abs(x) == 5 and abs(z) == 5
                if is_corner:
                    for y in range(base_y + 1, base_y + 5):  # Y=126..129
                        s.set(x, y, z, "cut_sandstone" if y % 2 == 0 else "sandstone")
                    s.set(x, base_y + 5, z, "sea_lantern")  # Y=130
                else:
                    s.set(x, base_y + 1, z, "sandstone")
                    s.set(x, base_y + 2, z, "glass")
                    s.set(x, base_y + 3, z, "glass")
                    s.set(x, base_y + 4, z, "barrier")
                    s.set(x, base_y + 5, z, "polished_diorite" if (x + z) % 2 == 0 else "light_gray_concrete")

    # 2 sleek hanging horizontal end_rod tubes along z=-3 and z=+3 (held by chains from connected cross-beams)
    for bx in (-2, 2):
        for bz in range(-4, 5):
            s.set(bx, base_y + 5, bz, "polished_diorite" if bz % 2 == 0 else "light_gray_concrete")
    for cz in (-3, 3):
        s.set(-2, base_y + 4, cz, "chain", {"axis": "y"})
        s.set(2, base_y + 4, cz, "chain", {"axis": "y"})
        for lx in range(-2, 3):
            s.set(lx, base_y + 3, cz, "end_rod", {"facing": "east"})
    s.add_marker("prelobby_spawn", pos=(0, base_y + 1, 0))
    return s

"""Canonical 100%-symmetric modular builders for `classic_seasons_8t` ("Estaciones").

Single rotated template per structure type guarantees ZERO geometric advantage (`delta == 0.0`):
- 1 canonical Team Island (15x15, facing +Z South toward (0,64,0)) rotated 0/90/180/270 deg
- 1 canonical Diamond Island (9x9, at (±30,64,±30), r=42.426) rotated 0/90/180/270 deg
- 1 canonical Ring Quadrant (90° arc r=17.5..22.5, emerald at (14,64,14)) rotated 0/90/180/270 deg
- 1 hollow Central Stone Dome (0,64,0, r=7) with 4 cardinal arched doorways + 4 short bridges
- 1 floating Prelobby (0,95,0, 13x13 circular, 4 seasonal corners)
"""
from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Dict, List, Tuple

from core.voxel import VoxelScene

FLOOR_Y = 64
VOID_Y = 38
PRELOBBY_Y = 95
MIN_HULL_Y = 54


@dataclass(frozen=True)
class SeasonPalette:
    key: str
    ground: str
    ground_alt: str
    ground_accent: str
    path_a: str
    path_b: str
    log: str
    leaves: str
    leaves_alt: str
    snow_cap: bool
    plank: str
    slab: str
    fence: str
    awning_accent: str
    underside_top: str


SEASONS: Dict[str, SeasonPalette] = {
    "invierno": SeasonPalette(
        key="invierno",
        ground="snow_block",
        ground_alt="white_terracotta",
        ground_accent="packed_ice",
        path_a="stone_bricks",
        path_b="cobblestone",
        log="spruce_log",
        leaves="spruce_leaves",
        leaves_alt="snow_block",
        snow_cap=True,
        plank="spruce_planks",
        slab="spruce_slab",
        fence="spruce_fence",
        awning_accent="light_blue_wool",
        underside_top="packed_ice",
    ),
    "cerezo": SeasonPalette(
        key="cerezo",
        ground="pink_terracotta",
        ground_alt="white_terracotta",
        ground_accent="pink_wool",
        path_a="stone_bricks",
        path_b="white_terracotta",
        log="birch_log",
        leaves="cherry_leaves",
        leaves_alt="pink_wool",
        snow_cap=False,
        plank="dark_oak_planks",
        slab="dark_oak_slab",
        fence="dark_oak_fence",
        awning_accent="pink_wool",
        underside_top="pink_terracotta",
    ),
    "otono": SeasonPalette(
        key="otono",
        ground="orange_terracotta",
        ground_alt="coarse_dirt",
        ground_accent="brown_terracotta",
        path_a="cobblestone",
        path_b="gravel",
        log="oak_log",
        leaves="orange_wool",
        leaves_alt="brown_wool",
        snow_cap=False,
        plank="oak_planks",
        slab="oak_slab",
        fence="oak_fence",
        awning_accent="orange_wool",
        underside_top="brown_terracotta",
    ),
    "bosque": SeasonPalette(
        key="bosque",
        ground="grass_block",
        ground_alt="mossy_cobblestone",
        ground_accent="coarse_dirt",
        path_a="cobblestone",
        path_b="mossy_cobblestone",
        log="oak_log",
        leaves="oak_leaves",
        leaves_alt="mossy_cobblestone",
        snow_cap=False,
        plank="oak_planks",
        slab="oak_slab",
        fence="oak_fence",
        awning_accent="lime_wool",
        underside_top="coarse_dirt",
    ),
}

# Exact 8-way symmetric team specs:
# (team_idx, name, season_key, bed_mat, wool_mat, steps_cw, offset_xyz, yaw_looking_at_center)
# Euclidean distance to (0,64,0) = sqrt(20^2 + 63^2) = 66.0984 for ALL 8 teams (delta = 0.0)
# Distance to nearest Diamond (±30,64,±30) = sqrt(10^2 + 33^2) = 34.4819 for ALL 8 teams (delta = 0.0)
TEAM_SPECS: List[Tuple[int, str, str, str, str, int, Tuple[int, int, int], float]] = [
    (0, "rojo",     "otono",    "red_bed",    "red_wool",    2, (-20, 0,  63), 180.0),  # SW, faces North
    (1, "azul",     "bosque",   "blue_bed",   "blue_wool",   1, ( 63, 0,  20),  90.0),  # SE, faces West
    (2, "verde",    "cerezo",   "green_bed",  "green_wool",  1, ( 63, 0, -20),  90.0),  # NE, faces West
    (3, "amarillo", "bosque",   "yellow_bed", "yellow_wool", 2, ( 20, 0,  63), 180.0),  # SE, faces North
    (4, "aqua",     "invierno", "cyan_bed",   "cyan_wool",   3, (-63, 0, -20), 270.0),  # NW, faces East
    (5, "blanco",   "invierno", "white_bed",  "white_wool",  0, (-20, 0, -63),   0.0),  # NW, faces South
    (6, "rosa",     "cerezo",   "pink_bed",   "pink_wool",   0, ( 20, 0, -63),   0.0),  # NE, faces South
    (7, "gris",     "otono",    "gray_bed",   "gray_wool",   3, (-63, 0,  20), 270.0),  # SW, faces East
]

# 4 Diamond islands at r = sqrt(30^2 + 30^2) = 42.4264 (rotated 0,1,2,3 from SE base)
# SE=0 (30,30) bosque | SW=1 (-30,30) otono | NW=2 (-30,-30) invierno | NE=3 (30,-30) cerezo
QUADRANT_SPECS: List[Tuple[int, str, Tuple[int, int, int]]] = [
    (0, "bosque",   ( 30, 0,  30)),
    (1, "otono",    (-30, 0,  30)),
    (2, "invierno", (-30, 0, -30)),
    (3, "cerezo",   ( 30, 0, -30)),
]

# Exact rotated emerald coordinates on the 4 ring quadrants from canonical (14, 64, 14)
EMERALD_COORDS: List[Tuple[int, int, int]] = [
    ( 14, FLOOR_Y,  14),  # SE Bosque
    (-14, FLOOR_Y,  14),  # SW Otoño
    (-14, FLOOR_Y, -14),  # NW Invierno
    ( 14, FLOOR_Y, -14),  # NE Cerezo
]


def _rock_mat(x: int, y: int, z: int) -> str:
    h = abs(x * 73856093 ^ y * 19349663 ^ z * 83492791) % 10
    if h < 5:
        return "stone"
    if h < 8:
        return "cobblestone"
    return "andesite"


def _dome_rock(x: int, y: int, z: int) -> str:
    h = abs(x * 92821 ^ y * 68917 ^ z * 49999) % 10
    if h < 4:
        return "stone_bricks"
    if h < 7:
        return "cobblestone"
    return "mossy_cobblestone"


def _place_tree(scene: VoxelScene, x: int, base_y: int, z: int, pal: SeasonPalette, tall: bool = True) -> None:
    """Organic seasonal tree (pine for invierno, rounded multi-layer canopy for others)."""
    if pal.key == "invierno":
        h = 6 if tall else 5
        for dy in range(h):
            scene.set(x, base_y + dy, z, pal.log, {"axis": "y"})
        layers = [(2, 2), (3, 1), (4, 2), (5, 1)] if tall else [(2, 1), (3, 1), (4, 0)]
        for ly, rad in layers:
            for dx in range(-rad, rad + 1):
                for dz in range(-rad, rad + 1):
                    if abs(dx) == rad and abs(dz) == rad and rad >= 2:
                        continue
                    if dx == 0 and dz == 0 and ly < h:
                        continue
                    scene.set(x + dx, base_y + ly, z + dz, pal.leaves)
                    if (abs(dx) + abs(dz)) == rad and rad >= 1 and (ly % 2 == 0):
                        scene.set(x + dx, base_y + ly + 1, z + dz, "snow_block")
        scene.set(x, base_y + h, z, pal.leaves)
        scene.set(x, base_y + h + 1, z, "snow_block")
        return

    trunk_h = 4 if tall else 3
    for dy in range(trunk_h):
        scene.set(x, base_y + dy, z, pal.log, {"axis": "y"})
    cy = base_y + trunk_h - 1
    # Rounded organic canopy layers (never a flat cube!)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) == 2 and abs(dz) == 2:
                continue
            mat = pal.leaves if (abs(dx) + abs(dz) + cy) % 3 != 0 else pal.leaves_alt
            if dx == 0 and dz == 0:
                continue
            scene.set(x + dx, cy, z + dz, mat)
            scene.set(x + dx, cy + 1, z + dz, pal.leaves if (dx + dz) % 2 == 0 else pal.leaves_alt)
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            if abs(dx) == 1 and abs(dz) == 1:
                continue
            scene.set(x + dx, cy + 2, z + dz, pal.leaves)
    scene.set(x, cy + 3, z, pal.leaves if tall else pal.leaves_alt)


def build_team_base(team_name: str, season_key: str, bed_mat: str, wool_mat: str) -> VoxelScene:
    """
    Canonical 15x15 Team Island (x,z in [-7,7]) facing +Z (South toward center).
    Every team uses this EXACT geometry with zero deviation; only palette & team wool/bed change.
    """
    pal = SEASONS[season_key]
    s = VoxelScene(f"base_{team_name}")

    # 1. Surface floor (Y=64) + deterministic organic rocky underside (Y=56..63)
    for x in range(-7, 8):
        for z in range(-7, 8):
            # Chamfer outer corners slightly for a sculpted look
            if abs(x) == 7 and abs(z) == 7:
                continue
            # Textured seasonal ground (not monocromatic!)
            pat = abs(x * 13 + z * 7) % 11
            if pat < 6:
                g = pal.ground
            elif pat < 9:
                g = pal.ground_alt
            else:
                g = pal.ground_accent
            s.set(x, FLOOR_Y, z, g)

            # Upper rim skirt (Y=63)
            s.set(x, FLOOR_Y - 1, z, pal.underside_top if (abs(x) >= 6 or abs(z) >= 6) else _rock_mat(x, 63, z))

            # Organic stepped rocky keel tapering down to Y=56 (max depth 8 blocks, NEVER flat!)
            dist_edge = min(7 - abs(x), 7 - abs(z))
            ridge = abs((x * 5 - z * 3)) % 3
            depth = min(8, max(1, dist_edge * 2 + ridge - 1))
            if abs(x) <= 2 and abs(z) <= 2:
                depth = max(depth, 7 + ((x + z) % 2))
            for dy in range(2, depth + 1):
                yy = FLOOR_Y - dy
                if yy >= 56:
                    s.set(x, yy, z, _rock_mat(x, yy, z))
            # Delicate hanging stalactite accents at fixed symmetric spots
            if (x, z) in ((-4, -3), (4, -3), (-3, 4), (3, 4)):
                s.set(x, 57, z, "cobblestone_wall")

    # 2. Crossroad stone path connecting Forge -> Center -> Stalls -> Bed
    for z in range(-4, 4):
        for x in range(-1, 2):
            s.set(x, FLOOR_Y, z, pal.path_a if (x + z) % 2 == 0 else pal.path_b)
    for x in range(-3, 4):
        s.set(x, FLOOR_Y, 0, pal.path_a if x % 2 == 0 else pal.path_b)

    # 3. Back Forge hearth (x in [-2,2], z in [-6,-3]) — flush glowing base so loot never snags!
    for x in range(-2, 3):
        s.set(x, FLOOR_Y, -4, "stone_bricks")
        s.set(x, FLOOR_Y, -5, "stone_bricks")
    # Glowing flush generator pad
    s.set(0, FLOOR_Y, -4, "glowstone")
    s.set(-1, FLOOR_Y, -4, "cobblestone")
    s.set(1, FLOOR_Y, -4, "cobblestone")
    s.set(0, FLOOR_Y, -5, "glowstone")
    # Stepped stone arch / pyramid wall behind the forge
    for x in range(-2, 3):
        s.set(x, FLOOR_Y + 1, -6, "cobblestone" if abs(x) == 2 else "stone_bricks")
        s.set(x, FLOOR_Y + 2, -6, "stone_bricks")
    for x in range(-1, 2):
        s.set(x, FLOOR_Y + 3, -6, "stone_bricks")
        s.set(x, FLOOR_Y + 4, -6, "cobblestone" if x != 0 else "stone_bricks")
    s.set(0, FLOOR_Y + 5, -6, "stone_bricks")
    # Side buttresses flanking the hearth
    for sx in (-2, 2):
        s.set(sx, FLOOR_Y + 1, -5, "cobblestone")
        s.set(sx, FLOOR_Y + 2, -5, "stone_brick_stairs", {"facing": "south"})
        s.set(sx, FLOOR_Y + 1, -4, "stone_brick_slab")
    # Forge spout accent on the back wall (above head height)
    s.set(0, FLOOR_Y + 2, -5, "hopper")
    s.set(0, FLOOR_Y + 3, -5, "stone_brick_slab")

    # 4. Left Stall: Tienda de Ítems (x in [-6,-3], z in [-1,2]) with striped awning
    for sz in (-1, 2):
        for dy in range(1, 3):
            s.set(-6, FLOOR_Y + dy, sz, pal.plank)
            s.set(-3, FLOOR_Y + dy, sz, pal.fence)
    # Wooden counter along front facing center (+X)
    for sz in (-1, 0, 1):
        s.set(-3, FLOOR_Y + 1, sz, pal.plank)
    # Integrated Team Chest at the front corner of left stall
    s.set(-3, FLOOR_Y + 1, 2, "chest", {"facing": "east"})
    # Striped awning roof (white + seasonal accent)
    for sx in range(-6, -2):
        for sz in range(-1, 3):
            stripe = "white_wool" if (sz % 2 == 0) else pal.awning_accent
            s.set(sx, FLOOR_Y + 3, sz, stripe)
    for sx in range(-5, -3):
        for sz in range(-1, 3):
            stripe = "white_wool" if (sz % 2 == 0) else pal.awning_accent
            s.set(sx, FLOOR_Y + 4, sz, stripe)

    # 5. Right Stall: Mejoras de Equipo (x in [3,6], z in [-1,2]) darker wood booth
    for sz in (-1, 2):
        for dy in range(1, 3):
            s.set(6, FLOOR_Y + dy, sz, "dark_oak_planks")
            s.set(3, FLOOR_Y + dy, sz, "dark_oak_fence")
    for sz in (-1, 0, 1):
        s.set(3, FLOOR_Y + 1, sz, "dark_oak_planks")
    # Integrated Ender Chest at the front corner of right stall
    s.set(3, FLOOR_Y + 1, 2, "ender_chest", {"facing": "west"})
    # Warm dark-oak tiered roof
    for sx in range(3, 7):
        for sz in range(-1, 3):
            s.set(sx, FLOOR_Y + 3, sz, "dark_oak_slab")
    for sx in range(4, 6):
        for sz in range(-1, 3):
            s.set(sx, FLOOR_Y + 4, sz, "dark_oak_planks")

    # 6. Front Bed Platform (5x5 clear zone x in [-2,2], z in [3,7]) — comfortable for defenses!
    for x in range(-2, 3):
        for z in range(3, 8):
            if z == 7 and abs(x) == 2:
                s.set(x, FLOOR_Y, z, pal.plank)
            elif abs(x) <= 1 and 3 <= z <= 6:
                s.set(x, FLOOR_Y, z, wool_mat)
            else:
                s.set(x, FLOOR_Y, z, pal.path_a if (x + z) % 2 == 0 else pal.ground)
    # 2-block team-colored bed facing +Z (foot at (0,65,4), head at (0,65,5))
    s.set(0, FLOOR_Y + 1, 4, bed_mat, {"facing": "south", "part": "foot"})
    s.set(0, FLOOR_Y + 1, 5, bed_mat, {"facing": "south", "part": "head"})

    # 7. Clean decorative details (out of PvP lanes!)
    # 2 organic seasonal trees in back corners
    _place_tree(s, -6, FLOOR_Y + 1, -6, pal, tall=True)
    _place_tree(s,  6, FLOOR_Y + 1, -6, pal, tall=True)
    # Low perimeter fences along rear and outer flanks
    for x in (-5, -4, -3, 3, 4, 5):
        s.set(x, FLOOR_Y + 1, -7, pal.fence)
    for z in (-4, -3, -2, 3, 4, 5):
        s.set(-7, FLOOR_Y + 1, z, pal.fence)
        s.set( 7, FLOOR_Y + 1, z, pal.fence)
    # Lantern post (rear-left)
    s.set(-4, FLOOR_Y + 1, -6, pal.fence)
    s.set(-4, FLOOR_Y + 2, -6, pal.fence)
    s.set(-4, FLOOR_Y + 3, -6, pal.fence)
    s.set(-3, FLOOR_Y + 3, -6, pal.fence)
    s.set(-3, FLOOR_Y + 2, -6, "lantern", {"hanging": "true"})
    # Tall flagstaff with team-color waving flag (rear-right, elevated clear above tree canopy)
    for dy in range(1, 10):
        s.set(3, FLOOR_Y + dy, -6, pal.fence)
    for fy in (7, 8, 9):
        s.set(4, FLOOR_Y + fy, -6, wool_mat)
        s.set(5, FLOOR_Y + fy, -6, pal.awning_accent if fy == 9 else wool_mat)

    # Exact functional markers (rotated identically with the blocks!)
    s.add_marker("spawn", team=team_name, pos=(0, FLOOR_Y + 1, 0))
    s.add_marker("forge", team=team_name, pos=(0, FLOOR_Y + 1, -4))
    s.add_marker("bed_foot", team=team_name, pos=(0, FLOOR_Y + 1, 4), facing="south")
    s.add_marker("shop_npc", team=team_name, pos=(-4, FLOOR_Y + 1, 0))
    s.add_marker("upgrade_npc", team=team_name, pos=(4, FLOOR_Y + 1, 0))
    return s


def build_diamond_island(season_key: str) -> VoxelScene:
    """Canonical 9x9 Diamond Island (x,z in [-4,4]) rotated identically for all 4 quadrants."""
    pal = SEASONS[season_key]
    s = VoxelScene(f"diamond_{season_key}")
    for x in range(-4, 5):
        for z in range(-4, 5):
            if abs(x) == 4 and abs(z) == 4:
                continue
            pat = abs(x * 11 + z * 5) % 9
            s.set(x, FLOOR_Y, z, pal.ground if pat < 5 else (pal.ground_alt if pat < 7 else pal.ground_accent))
            s.set(x, FLOOR_Y - 1, z, pal.underside_top if (abs(x) >= 3 or abs(z) >= 3) else _rock_mat(x, 63, z))
            dist_edge = min(4 - abs(x), 4 - abs(z))
            depth = min(7, max(1, dist_edge * 2 + 1))
            if abs(x) <= 1 and abs(z) <= 1:
                depth = 7
            for dy in range(2, depth + 1):
                yy = FLOOR_Y - dy
                if yy >= 57:
                    s.set(x, yy, z, _rock_mat(x, yy, z))
    # Centered 3x3 slab pedestal + diamond generator block
    for x in range(-1, 2):
        for z in range(-1, 2):
            s.set(x, FLOOR_Y, z, "stone_brick_slab" if (x, z) != (0, 0) else "diamond_block")
    # 2 compact trees on outer diagonal corners (away from PvP approach!)
    _place_tree(s,  3, FLOOR_Y + 1,  3, pal, tall=False)
    _place_tree(s,  3, FLOOR_Y + 1, -2, pal, tall=False)
    s.add_marker("diamond", season=season_key, pos=(0, FLOOR_Y + 1, 0))
    return s


def build_ring_quadrant(season_key: str) -> VoxelScene:
    """
    Canonical 90° Seasonal Ring Arc in SE quadrant (x >= 0, z >= 0, r in [17.5, 22.5]).
    Width = 5 blocks, organic rocky hull down to Y=58, emerald pedestal centered at (14,64,14),
    and 2 small seasonal trees flanking the ends without blocking PvP.
    """
    pal = SEASONS[season_key]
    s = VoxelScene(f"ring_{season_key}")
    for x in range(0, 25):
        for z in range(0, 25):
            r = math.hypot(x, z)
            if 17.5 <= r <= 22.5:
                pat = abs(x * 7 + z * 13) % 10
                # Inner walkway band
                if 19.2 <= r <= 20.8:
                    g = pal.path_a if (x + z) % 2 == 0 else pal.path_b
                elif pat < 6:
                    g = pal.ground
                elif pat < 9:
                    g = pal.ground_alt
                else:
                    g = pal.ground_accent
                s.set(x, FLOOR_Y, z, g)
                s.set(x, FLOOR_Y - 1, z, pal.underside_top if (r < 18.5 or r > 21.5) else _rock_mat(x, 63, z))
                # Organic underside keel down to Y=58
                mid_dist = abs(r - 20.0)
                depth = max(2, int(round(6 - mid_dist * 1.4)))
                for dy in range(2, depth + 1):
                    yy = FLOOR_Y - dy
                    if yy >= 58:
                        s.set(x, yy, z, _rock_mat(x, yy, z))

    # Centered emerald generator pedestal at (14, 64, 14) (exact r = 19.799)
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            s.set(14 + dx, FLOOR_Y, 14 + dz, "emerald_block" if (dx, dz) == (0, 0) else "stone_brick_slab")
            if dx != 0 or dz != 0:
                s.set(14 + dx, FLOOR_Y + 1, 14 + dz, "stone_brick_slab")
    s.set(14, FLOOR_Y + 1, 14, "emerald_block")
    # Clean corner fences on inner ring arc (between trees and bridge junctions)
    for fx, fz in ((10, 17), (11, 16), (16, 11), (17, 10)):
        if s.get(fx, FLOOR_Y, fz) is not None:
            s.set(fx, FLOOR_Y + 1, fz, pal.fence)
    # 2 small trees at opposite ends of the arc
    _place_tree(s,  6, FLOOR_Y + 1, 19, pal, tall=False)
    _place_tree(s, 19, FLOOR_Y + 1,  6, pal, tall=False)
    s.add_marker("emerald", season=season_key, pos=(14, FLOOR_Y + 1, 14))
    return s


def build_central_dome() -> VoxelScene:
    """Hollow walkable Central Stone Dome at (0,64,0) + 4 short cardinal bridges linking to the ring."""
    s = VoxelScene("central_dome")
    # Circular base (r <= 8.5) + organic rocky keel down to Y=55
    for x in range(-9, 10):
        for z in range(-9, 10):
            r = math.hypot(x, z)
            if r <= 8.5:
                s.set(x, FLOOR_Y, z, _dome_rock(x, FLOOR_Y, z))
                depth = max(2, int(round(9 - r * 0.75)))
                for dy in range(1, depth + 1):
                    yy = FLOOR_Y - dy
                    if yy >= 55:
                        s.set(x, yy, z, _rock_mat(x, yy, z))

    # Hollow stepped stone dome (r <= 7.0 rising Y=65..73) with 4 cardinal arched doorways
    for dy in range(1, 10):
        yy = FLOOR_Y + dy
        outer_r = 7.2 - (dy - 1) * 0.62
        if dy <= 2:
            outer_r = 7.0
        inner_r = max(0.0, outer_r - 1.35)
        for x in range(-8, 9):
            for z in range(-8, 9):
                r = math.hypot(x, z)
                if inner_r < r <= outer_r:
                    # Carve 4 wide cardinal arched entrances (width 3, height 4)
                    if dy <= 3 and (abs(x) <= 1 or abs(z) <= 1):
                        continue
                    if dy == 4 and (x == 0 or z == 0):
                        continue
                    s.set(x, yy, z, _dome_rock(x, yy, z))
    # Crown stone slab
    s.set(0, FLOOR_Y + 9, 0, "stone_bricks")
    # Warm interior lighting for crisp PvP visibility
    for lx, lz in ((-3, -3), (3, -3), (-3, 3), (3, 3), (0, 0)):
        s.set(lx, FLOOR_Y, lz, "glowstone")
    s.set(0, FLOOR_Y + 7, 0, "glowstone")
    # Interior hanging lanterns on the 4 corner pillars
    for lx, lz in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        s.set(lx, FLOOR_Y + 3, lz, "lantern", {"hanging": "true"})

    # 4 short cardinal bridges (width 3, r=8..17) connecting the dome cleanly to the ring arcs
    for d in range(8, 18):
        for w in (-1, 0, 1):
            for bx, bz in ((w, d), (w, -d), (d, w), (-d, w)):
                s.set(bx, FLOOR_Y, bz, "stone_bricks" if w == 0 else "cobblestone")
                s.set(bx, FLOOR_Y - 1, bz, _rock_mat(bx, 63, bz))
                if abs(w) == 1 and d % 2 == 0:
                    s.set(bx, FLOOR_Y + 1, bz, "stone_brick_slab")
    return s


def build_prelobby() -> VoxelScene:
    """Floating circular 15x15 'El Mirador de las 4 Estaciones' at (0,95,0) with glass center & 4 seasonal quadrants."""
    s = VoxelScene("prelobby_seasons")
    for x in range(-7, 8):
        for z in range(-7, 8):
            r = math.hypot(x, z)
            if r > 7.4:
                continue
            if r <= 3.8:
                s.set(x, PRELOBBY_Y, z, "glass")
            elif r <= 5.0:
                s.set(x, PRELOBBY_Y, z, "stone_bricks")
            else:
                # 4 miniature seasonal quadrants on the outer ring!
                if x < 0 and z < 0:
                    m = "snow_block" if (x + z) % 2 == 0 else "packed_ice"
                elif x >= 0 and z < 0:
                    m = "pink_terracotta" if (x + z) % 2 == 0 else "pink_wool"
                elif x < 0 and z >= 0:
                    m = "orange_terracotta" if (x + z) % 2 == 0 else "brown_terracotta"
                else:
                    m = "grass_block" if (x + z) % 2 == 0 else "mossy_cobblestone"
                s.set(x, PRELOBBY_Y, z, m)
            # Clean low perimeter glass railing so players have an open panoramic view
            if 6.3 < r <= 7.4:
                s.set(x, PRELOBBY_Y + 1, z, "glass")
                s.set(x, PRELOBBY_Y + 2, z, "oak_fence" if (x + z) % 3 == 0 else "glass")
    # 4 miniature seasonal corner accents + lanterns
    for cx, cz, base_m, cap_m in (
        (-5, -5, "packed_ice", "spruce_leaves"),
        ( 5, -5, "pink_terracotta", "cherry_leaves"),
        (-5,  5, "orange_terracotta", "orange_wool"),
        ( 5,  5, "mossy_cobblestone", "oak_leaves"),
    ):
        s.set(cx, PRELOBBY_Y + 1, cz, base_m)
        s.set(cx, PRELOBBY_Y + 2, cz, cap_m)
        s.set(cx, PRELOBBY_Y + 3, cz, "lantern")
    return s

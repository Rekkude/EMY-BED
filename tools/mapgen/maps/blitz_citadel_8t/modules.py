"""Canonical 100%-symmetric modular builders for `blitz_citadel_8t` ("Ciudadela").

Single rotated template per structure type guarantees ZERO geometric advantage (`delta == 0.0`):
- 1 canonical Team Island (15x15, facing +Z South toward (0,64,0)) rotated 0/90/180/270 deg
- 1 canonical Outpost Island (9x9, at (±30,64,±30), r=42.426) rotated 0/90/180/270 deg
- 1 canonical Citadel Quadrant (90° arc, Y=64 courtyard + Y=70 ramparts + corner brazier tower + wide stairs) rotated 0/90/180/270 deg
- 1 open Golden Central Pavilion at (0,64,0) housing `La Banca`
- 1 closed Golden Observatory Prelobby at (0,95,0) reusing `core.prelobby_observatory`
"""
from __future__ import annotations

import math
from typing import Dict, List, Tuple

from core.prelobby_observatory import QuadrantTheme, build_observatory_prelobby
from core.voxel import VoxelScene

FLOOR_Y = 64
RAMPART_Y = 70
VOID_Y = 38
PRELOBBY_Y = 95

# Exact 8-way symmetric team specs matching EMY-BED Team IDs (0..7)
# Euclidean distance to (0,64,0) = sqrt(20^2 + 63^2) = 66.098411 for ALL 8 teams (delta = 0.0)
# Distance to nearest Outpost (±30,64,±30) = sqrt(10^2 + 33^2) = 34.481879 for ALL 8 teams (delta = 0.0)
TEAM_SPECS: List[Tuple[int, str, str, str, int, Tuple[int, int, int], float]] = [
    (0, "rojo",     "red_bed",    "red_wool",    2, (-20, 0,  63), 180.0),
    (1, "azul",     "blue_bed",   "blue_wool",   1, ( 63, 0,  20),  90.0),
    (2, "verde",    "green_bed",  "green_wool",  1, ( 63, 0, -20),  90.0),
    (3, "amarillo", "yellow_bed", "yellow_wool", 2, ( 20, 0,  63), 180.0),
    (4, "aqua",     "cyan_bed",   "cyan_wool",   3, (-63, 0, -20), 270.0),
    (5, "blanco",   "white_bed",  "white_wool",  0, (-20, 0, -63),   0.0),
    (6, "rosa",     "pink_bed",   "pink_wool",   0, ( 20, 0, -63),   0.0),
    (7, "gris",     "gray_bed",   "gray_wool",   3, (-63, 0,  20), 270.0),
]

OUTPOST_SPECS: List[Tuple[int, Tuple[int, int, int]]] = [
    (0, ( 30, 0,  30)),
    (1, (-30, 0,  30)),
    (2, (-30, 0, -30)),
    (3, ( 30, 0, -30)),
]

GOLDEN_OBSERVATORY_THEMES: Dict[str, QuadrantTheme] = {
    "nw": QuadrantTheme("oro_nw", "smooth_sandstone", "sandstone", "yellow_stained_glass", "sandstone_stairs", "gold_block", "sandstone_slab"),
    "ne": QuadrantTheme("oro_ne", "sandstone", "orange_terracotta", "orange_stained_glass", "sandstone_stairs", "gold_block", "sandstone_slab"),
    "sw": QuadrantTheme("oro_sw", "orange_terracotta", "smooth_sandstone", "orange_stained_glass", "sandstone_stairs", "gold_block", "sandstone_slab"),
    "se": QuadrantTheme("oro_se", "smooth_sandstone", "red_sandstone", "yellow_stained_glass", "sandstone_stairs", "gold_block", "sandstone_slab"),
}


def _desert_rock(x: int, y: int, z: int) -> str:
    h = abs(x * 73856093 ^ y * 19349663 ^ z * 83492791) % 10
    if h < 5:
        return "sandstone"
    if h < 8:
        return "orange_terracotta"
    return "red_sandstone"


def _citadel_wall(x: int, y: int, z: int) -> str:
    if y == RAMPART_Y - 2:
        return "red_terracotta"
    return "chiseled_sandstone" if (x + z) % 4 == 0 else "smooth_sandstone"


def build_team_base(team_name: str, bed_mat: str, wool_mat: str) -> VoxelScene:
    """Canonical 15x15 desert Team Island facing +Z (South toward center)."""
    s = VoxelScene(f"citadel_base_{team_name}")

    # 1. Surface floor (Y=64) + stepped rocky terracotta underside (Y=56..63)
    for x in range(-7, 8):
        for z in range(-7, 8):
            if abs(x) == 7 and abs(z) == 7:
                continue
            pat = abs(x * 11 + z * 7) % 10
            g = "smooth_sandstone" if pat < 6 else ("sandstone" if pat < 9 else "orange_terracotta")
            s.set(x, FLOOR_Y, z, g)
            s.set(x, FLOOR_Y - 1, z, "sandstone" if (abs(x) >= 6 or abs(z) >= 6) else _desert_rock(x, 63, z))

            dist_edge = min(7 - abs(x), 7 - abs(z))
            ridge = abs(x * 5 - z * 3) % 3
            depth = min(8, max(1, dist_edge * 2 + ridge - 1))
            if abs(x) <= 2 and abs(z) <= 2:
                depth = max(depth, 7 + ((x + z) % 2))
            for dy in range(2, depth + 1):
                yy = FLOOR_Y - dy
                if yy >= 56:
                    s.set(x, yy, z, _desert_rock(x, yy, z))
            if (x, z) in ((-4, -3), (4, -3), (-3, 4), (3, 4)):
                s.set(x, 57, z, "sandstone_wall")

    # 2. Terracotta & gold crossroad path (Forge -> Center -> Stalls -> Bed)
    for z in range(-4, 4):
        for x in range(-1, 2):
            m = "orange_terracotta" if (x + z) % 2 == 0 else "red_terracotta"
            if x == 0 and z in (-1, 1):
                m = "gold_block"
            s.set(x, FLOOR_Y, z, m)
    for x in range(-3, 4):
        s.set(x, FLOOR_Y, 0, "orange_terracotta" if x % 2 == 0 else "sandstone")

    # 3. Grand carved sandstone Forge Arch (back, z=-6..-3, x=-2..2)
    for x in range(-2, 3):
        s.set(x, FLOOR_Y, -4, "smooth_sandstone")
        s.set(x, FLOOR_Y, -5, "sandstone")
    s.set(0, FLOOR_Y, -4, "glowstone")
    s.set(0, FLOOR_Y, -5, "glowstone")
    # Carved arch pillars & lintel
    for sx in (-2, 2):
        for dy in range(1, 5):
            s.set(sx, FLOOR_Y + dy, -5, "chiseled_sandstone" if dy % 2 == 0 else "sandstone")
            s.set(sx, FLOOR_Y + dy, -6, "smooth_sandstone")
        s.set(sx, FLOOR_Y + 1, -4, "sandstone_slab")
    for x in range(-2, 3):
        s.set(x, FLOOR_Y + 5, -5, "chiseled_sandstone" if x == 0 else "smooth_sandstone")
        s.set(x, FLOOR_Y + 5, -6, "sandstone")
    for x in range(-1, 2):
        s.set(x, FLOOR_Y + 6, -5, "sandstone_slab" if x != 0 else "sandstone")
    s.set(0, FLOOR_Y + 4, -5, "lantern", {"hanging": "true"})

    # 4. Left Stall: Tienda de Oro (striped white + team wool awning, chest)
    for sz in (-1, 2):
        for dy in range(1, 3):
            s.set(-6, FLOOR_Y + dy, sz, "spruce_planks")
            s.set(-3, FLOOR_Y + dy, sz, "spruce_fence")
    for sz in (-1, 0, 1):
        s.set(-3, FLOOR_Y + 1, sz, "spruce_planks")
    s.set(-3, FLOOR_Y + 1, 2, "chest", {"facing": "east"})
    for sx in range(-6, -2):
        for sz in range(-1, 3):
            s.set(sx, FLOOR_Y + 3, sz, "white_wool" if (sz % 2 == 0) else wool_mat)
    for sx in range(-5, -3):
        for sz in range(-1, 3):
            s.set(sx, FLOOR_Y + 4, sz, "white_wool" if (sz % 2 == 0) else wool_mat)

    # 5. Right Stall: Mejoras de Equipo (gold + dark oak awning, ender_chest + anvil)
    for sz in (-1, 2):
        for dy in range(1, 3):
            s.set(6, FLOOR_Y + dy, sz, "dark_oak_planks")
            s.set(3, FLOOR_Y + dy, sz, "dark_oak_fence")
    for sz in (-1, 0, 1):
        s.set(3, FLOOR_Y + 1, sz, "dark_oak_planks")
    s.set(3, FLOOR_Y + 1, 2, "ender_chest", {"facing": "west"})
    s.set(4, FLOOR_Y + 1, 2, "anvil")
    for sx in range(3, 7):
        for sz in range(-1, 3):
            s.set(sx, FLOOR_Y + 3, sz, "yellow_wool" if (sz % 2 == 0) else "dark_oak_planks")
    for sx in range(4, 6):
        for sz in range(-1, 3):
            s.set(sx, FLOOR_Y + 4, sz, "yellow_wool" if (sz % 2 == 0) else "dark_oak_planks")

    # 6. Front Bed Platform (5x5 clear, gold corners, team wool base, 3-charge BLITZ bed)
    for x in range(-2, 3):
        for z in range(3, 8):
            if abs(x) == 2 and z in (3, 7):
                s.set(x, FLOOR_Y, z, "gold_block")
            elif abs(x) <= 1 and 3 <= z <= 6:
                s.set(x, FLOOR_Y, z, wool_mat)
            else:
                s.set(x, FLOOR_Y, z, "smooth_sandstone")
    s.set(0, FLOOR_Y + 1, 4, bed_mat, {"facing": "south", "part": "foot"})
    s.set(0, FLOOR_Y + 1, 5, bed_mat, {"facing": "south", "part": "head"})

    # 7. Low sandstone parapet walls + tall waving flagstaff + warm lanterns
    for x in (-6, -5, -4, -3, 3, 4, 5, 6):
        s.set(x, FLOOR_Y + 1, -7, "sandstone_wall")
    for z in (-5, -4, -3, -2, 3, 4, 5):
        s.set(-7, FLOOR_Y + 1, z, "sandstone_wall")
        s.set( 7, FLOOR_Y + 1, z, "sandstone_wall")
    for cx, cz in ((-6, -6), (6, -6)):
        s.set(cx, FLOOR_Y + 1, cz, "sandstone")
        s.set(cx, FLOOR_Y + 2, cz, "lantern")
    # Tall team flagstaff (rear-left, completely clear of the forge arch)
    for dy in range(1, 10):
        s.set(-4, FLOOR_Y + dy, -5, "oak_fence")
    for fy in (7, 8, 9):
        s.set(-5, FLOOR_Y + fy, -5, wool_mat)
        s.set(-6, FLOOR_Y + fy, -5, "yellow_wool" if fy == 9 else wool_mat)

    s.add_marker("spawn", team=team_name, pos=(0, FLOOR_Y + 1, 0))
    s.add_marker("forge", team=team_name, pos=(0, FLOOR_Y + 1, -4))
    s.add_marker("bed_foot", team=team_name, pos=(0, FLOOR_Y + 1, 4), facing="south")
    s.add_marker("shop_npc", team=team_name, pos=(-4, FLOOR_Y + 1, 0))
    s.add_marker("upgrade_npc", team=team_name, pos=(4, FLOOR_Y + 1, 0))
    return s


def build_outpost_island() -> VoxelScene:
    """Canonical 9x9 Outer Outpost Island (x,z in [-4,4]) rotated identically at (±30,64,±30)."""
    s = VoxelScene("citadel_outpost")
    for x in range(-4, 5):
        for z in range(-4, 5):
            if abs(x) == 4 and abs(z) == 4:
                continue
            pat = abs(x * 9 + z * 5) % 8
            s.set(x, FLOOR_Y, z, "smooth_sandstone" if pat < 5 else ("sandstone" if pat < 7 else "orange_terracotta"))
            s.set(x, FLOOR_Y - 1, z, "sandstone" if (abs(x) >= 3 or abs(z) >= 3) else _desert_rock(x, 63, z))
            dist_edge = min(4 - abs(x), 4 - abs(z))
            depth = min(7, max(1, dist_edge * 2 + 1))
            if abs(x) <= 1 and abs(z) <= 1:
                depth = 7
            for dy in range(2, depth + 1):
                yy = FLOOR_Y - dy
                if yy >= 57:
                    s.set(x, yy, z, _desert_rock(x, yy, z))
    # Centered golden resource pedestal
    for x in range(-1, 2):
        for z in range(-1, 2):
            s.set(x, FLOOR_Y, z, "gold_block" if (x, z) == (0, 0) else "sandstone_slab")
    # Small outer watchtower corner (away from approach lane!)
    for tx in (2, 3):
        for tz in (2, 3):
            for dy in range(1, 5):
                s.set(tx, FLOOR_Y + dy, tz, "red_terracotta" if dy == 3 else "smooth_sandstone")
            s.set(tx, FLOOR_Y + 5, tz, "sandstone_slab")
    s.set(3, FLOOR_Y + 6, 3, "lantern")
    s.add_marker("outpost", pos=(0, FLOOR_Y + 1, 0))
    return s


def build_citadel_quadrant() -> VoxelScene:
    """
    Canonical 90° quadrant of the 2-level Central Citadel (SE: x >= 0, z >= 0, r <= 22):
    - Lower courtyard (Y=64) with sandstone/terracotta/gold mosaic
    - Upper crenelated rampart walkway (Y=70)
    - Wide staircase (Y=64 -> Y=70)
    - Corner brazier tower (17, 64, 17) with red terracotta band & glowing brazier
    - Cardinal arched entrance cut cleanly along axes
    """
    s = VoxelScene("citadel_quadrant")

    # 1. Courtyard floor (Y=64) + rocky stepped keel down to Y=54
    for x in range(0, 23):
        for z in range(0, 23):
            r = math.hypot(x, z)
            if r > 21.8:
                continue
            # Mosaic pattern in courtyard
            if (x % 4 == 0 and z % 4 == 0) and r < 14:
                g = "gold_block"
            elif ((x + z) % 5 == 0) and r < 16:
                g = "orange_terracotta"
            elif ((x - z) % 6 == 0) and r < 16:
                g = "red_terracotta"
            else:
                g = "smooth_sandstone" if (x + z) % 2 == 0 else "sandstone"
            s.set(x, FLOOR_Y, z, g)
            # Organic hull tapering down to Y=54
            depth = max(2, int(round(10 - r * 0.36)))
            for dy in range(1, depth + 1):
                yy = FLOOR_Y - dy
                if yy >= 54:
                    s.set(x, yy, z, _desert_rock(x, yy, z))

    # 2. Outer fortress wall & upper rampart walkway (Y=65..70, r in [16, 20.5])
    for x in range(0, 22):
        for z in range(0, 22):
            r = math.hypot(x, z)
            if 16.5 <= r <= 20.5:
                # Carve wide cardinal arched entrances (x <= 2 or z <= 2, height <= 4)
                is_gate = (x <= 2 or z <= 2)
                for dy in range(1, 6):
                    yy = FLOOR_Y + dy
                    if is_gate and dy <= 4:
                        continue
                    s.set(x, yy, z, _citadel_wall(x, yy, z))
                # Upper rampart floor (Y=70)
                s.set(x, RAMPART_Y, z, "smooth_sandstone")
                # Outer crenelated battlement parapet (Y=71)
                if r >= 19.3 and ((x + z) % 2 == 0):
                    s.set(x, RAMPART_Y + 1, z, "sandstone_slab")
                if r >= 19.6:
                    s.set(x, RAMPART_Y + 1, z, "sandstone_wall" if (x + z) % 2 == 0 else "sandstone")

    # 3. Wide staircase climbing Y=64 -> Y=70 along inner courtyard flank (z=10..15, x=11..12)
    for step in range(6):
        yy = FLOOR_Y + 1 + step
        sz = 10 + step
        for sx in (11, 12, 13):
            s.set(sx, yy, sz, "sandstone_stairs", {"facing": "south"})
            for fy in range(FLOOR_Y + 1, yy):
                s.set(sx, fy, sz, "sandstone")

    # 4. Corner Brazier Tower at (14, 14) -> octagonal crenelated turret rising Y=64..78
    tx, tz = 14, 14
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) == 2 and abs(dz) == 2:
                continue
            for yy in range(FLOOR_Y + 1, 77):
                # Hollow lower door space on inner corner
                if abs(dx) <= 1 and abs(dz) <= 1 and yy <= 75:
                    continue
                if yy in (73, 74):
                    m = "red_terracotta"
                elif yy == 76:
                    m = "chiseled_sandstone"
                else:
                    m = "smooth_sandstone"
                s.set(tx + dx, yy, tz + dz, m)
            # Crenelations
            if (abs(dx) == 2 or abs(dz) == 2) and ((dx + dz) % 2 == 0):
                s.set(tx + dx, 77, tz + dz, "sandstone")
    # Glowing brazier on top of tower!
    s.set(tx, 76, tz, "netherrack")
    s.set(tx, 77, tz, "fire")
    s.set(tx, 75, tz, "glowstone")

    return s


def build_golden_pavilion() -> VoxelScene:
    """Open 360° Golden Central Pavilion at (0,64,0) housing `La Banca` NPC."""
    s = VoxelScene("golden_pavilion")
    # Elevated mosaic floor pad (r <= 5)
    for x in range(-5, 6):
        for z in range(-5, 6):
            if abs(x) == 5 and abs(z) == 5:
                continue
            if abs(x) <= 1 and abs(z) <= 1:
                m = "gold_block"
            elif abs(x) == 4 or abs(z) == 4:
                m = "sandstone_slab"
            else:
                m = "smooth_sandstone"
            s.set(x, FLOOR_Y, z, m)
    s.set(0, FLOOR_Y, 0, "glowstone")

    # 8 open perimeter columns (completely clear PvP sightlines!)
    for px, pz in ((-4, -2), (-4, 2), (4, -2), (4, 2), (-2, -4), (2, -4), (-2, 4), (2, 4)):
        for dy in range(1, 6):
            s.set(px, FLOOR_Y + dy, pz, "chiseled_sandstone" if dy == 5 else "sandstone")

    # Stepped pyramidal sandstone + GOLD_BLOCK roof (Y=69..74)
    for layer, rad in ((0, 5), (1, 4), (2, 3), (3, 2), (4, 1), (5, 0)):
        yy = FLOOR_Y + 6 + layer
        for x in range(-rad, rad + 1):
            for z in range(-rad, rad + 1):
                if layer >= 3 or (abs(x) == 0 and abs(z) <= rad) or (abs(z) == 0 and abs(x) <= rad):
                    s.set(x, yy, z, "gold_block" if (layer >= 3 or (x == 0 and z == 0)) else "sandstone_slab")
                elif abs(x) == rad or abs(z) == rad:
                    s.set(x, yy, z, "smooth_sandstone")
    s.set(0, FLOOR_Y + 5, 0, "lantern", {"hanging": "true"})
    s.add_marker("la_banca", pos=(0, FLOOR_Y + 1, 0))
    return s


def build_prelobby() -> VoxelScene:
    """Closed 360° octagonal 'Observatorio Dorado' at (0,95,0) reusing core builder."""
    return build_observatory_prelobby(
        name="observatorio_dorado",
        base_y=PRELOBBY_Y,
        radius=9,
        height=8,
        themes=GOLDEN_OBSERVATORY_THEMES,
    )

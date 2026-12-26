"""Modular Maze Runner pieces for `laberinto_claro` v2 (2-level Mid + 3 emeralds + expansive stone forge)."""
from __future__ import annotations

import math
import random

from core.voxel import VoxelScene

FLOOR_Y = 64
SUB_Y = 55  # Underground tunnel & emerald vault floor
MID_RADIUS = 28
DIAMOND_OFFSET = 46
BASE_LONG = 53
BASE_SHORT = 22

# Exact EMY-BED team indices (ExperienceService.teamName):
# 0=Rojo, 1=Azul, 2=Verde, 3=Amarillo, 4=Aqua(cyan), 5=Blanco, 6=Rosa, 7=Gris
TEAM_SPECS = [
    (0, "rojo",     "red_bed",    "red_wool",    0, (-BASE_SHORT, 0, BASE_LONG),   180.0),
    (1, "azul",     "blue_bed",   "blue_wool",   3, (BASE_LONG, 0, BASE_SHORT),     90.0),
    (2, "verde",    "green_bed",  "green_wool",  2, (BASE_SHORT, 0, -BASE_LONG),     0.0),
    (3, "amarillo", "yellow_bed", "yellow_wool", 1, (-BASE_LONG, 0, -BASE_SHORT),  270.0),
    (4, "aqua",     "cyan_bed",   "cyan_wool",   3, (BASE_LONG, 0, -BASE_SHORT),    90.0),
    (5, "blanco",   "white_bed",  "white_wool",  1, (-BASE_LONG, 0, BASE_SHORT),   270.0),
    (6, "rosa",     "pink_bed",   "pink_wool",   0, (BASE_SHORT, 0, BASE_LONG),    180.0),
    (7, "gris",     "gray_bed",   "gray_wool",   2, (-BASE_SHORT, 0, -BASE_LONG),    0.0),
]

DIAMOND_OFFSETS = [
    (0, 0, -DIAMOND_OFFSET),   # Norte
    (DIAMOND_OFFSET, 0, 0),    # Este
    (0, 0, DIAMOND_OFFSET),    # Sur
    (-DIAMOND_OFFSET, 0, 0),   # Oeste
]

EMERALD_COORDS = [
    (0, FLOOR_Y, 0),     # #1 Superficie (La Caja)
    (0, SUB_Y, -14),     # #2 Bóveda subterránea Norte
    (0, SUB_Y, 14),      # #3 Bóveda subterránea Sur
]


def _maze_stone(rng: random.Random) -> str:
    r = rng.random()
    if r < 0.42:
        return "stone_bricks"
    if r < 0.72:
        return "mossy_stone_bricks"
    if r < 0.88:
        return "cracked_stone_bricks"
    if r < 0.95:
        return "cobblestone"
    return "mossy_cobblestone"


def _cone_rock(rng: random.Random) -> str:
    r = rng.random()
    if r < 0.36:
        return "stone"
    if r < 0.68:
        return "cobblestone"
    if r < 0.88:
        return "andesite"
    return "mossy_cobblestone"


def _glade_floor_grouped(x: int, z: int, rng: random.Random, radial_dist_to_path: float) -> str:
    """Cohesive grouped patches (grass lawns, worn radial dirt paths, stone near walls)."""
    if radial_dist_to_path < 1.9:
        return "dirt" if rng.random() < 0.55 else "coarse_dirt"
    wave = math.sin(x * 0.22 + 0.5) * math.cos(z * 0.22 - 0.3) + 0.45 * math.sin((x - z) * 0.16)
    if wave > 0.28:
        return "grass_block"
    if wave > -0.25:
        return "grass_block" if rng.random() < 0.72 else "dirt"
    if wave > -0.68:
        return "dirt" if rng.random() < 0.65 else "coarse_dirt"
    return "mossy_cobblestone" if rng.random() < 0.55 else "cobblestone"


def _place_vent_pad(scene: VoxelScene, gx: int, gy: int, gz: int, center_mat: str) -> None:
    scene.set(gx, gy, gz, center_mat)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                continue
            scene.set(gx + dx, gy, gz + dz, "iron_trapdoor", {"facing": "north", "half": "top", "open": "false"})


def build_mid_labyrinth(seed: int = 5050) -> VoxelScene:
    """R=28 2-level Maze Runner labyrinth: Surface (Y=64) + structured Underground (Y=55..59, 2 vaults)."""
    rng = random.Random(seed)
    s = VoxelScene("mod_mid_labyrinth")

    entry_angles = [math.atan2(off[2], off[0]) for _i, _n, _b, _w, _st, off, _y in TEAM_SPECS]
    cardinal_angles = [0.0, math.pi / 2, math.pi, -math.pi / 2]

    def angle_diff(a: float, b: float) -> float:
        return abs((a - b + math.pi) % (2 * math.pi) - math.pi)

    def min_path_dist(x: int, z: int) -> float:
        d = math.hypot(x, z)
        if d < 0.5:
            return 0.0
        ang = math.atan2(z, x)
        return min(d * angle_diff(ang, a) for a in (entry_angles + cardinal_angles))

    # 1. Solidified rocky cone extended down to Y=44 (depth=20, keeping void kill=38)
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if d > MID_RADIUS + (rng.random() - 0.5) * 0.55:
                continue
            s.set(x, FLOOR_Y, z, _glade_floor_grouped(x, z, rng, min_path_dist(x, z)))
            s.set(x, FLOOR_Y - 1, z, "coarse_dirt" if rng.random() < 0.5 else "dirt")

    depth = 20  # Y=62 down to Y=44
    for dy in range(2, depth + 1):
        frac = 1.0 - (dy - 1.0) / (depth + 1.5)
        layer_r = MID_RADIUS * (frac ** 0.58)  # wider sturdy belly for underground ring & vaults
        lim = int(math.ceil(layer_r + 1))
        for x in range(-lim, lim + 1):
            for z in range(-lim, lim + 1):
                if math.hypot(x, z) <= layer_r + (rng.random() - 0.5) * 0.75:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    # 2. Outer wall (R=25..26, Y=65..70) with 8 wide arched gates + 4 cardinal arches
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if not (24.5 <= d <= 26.5):
                continue
            ang = math.atan2(z, x)
            in_gate = any(d * angle_diff(ang, ea) < 2.2 for ea in entry_angles)
            in_card = any(d * angle_diff(ang, ca) < 1.9 for ca in cardinal_angles)
            for y in range(FLOOR_Y + 1, FLOOR_Y + 7):  # Y=65..70
                if (in_gate or in_card) and y <= FLOOR_Y + 4:
                    continue
                if (in_gate or in_card) and y == FLOOR_Y + 5:
                    if d * min(angle_diff(ang, a) for a in (entry_angles + cardinal_angles)) < 1.1:
                        s.set(x, y, z, "iron_bars")
                    else:
                        s.set(x, y, z, _maze_stone(rng))
                    continue
                s.set(x, y, z, _maze_stone(rng))

    # Hanging exterior vines on outer wall (high Y>=67 so PvP sightlines stay clean)
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if 26.5 < d <= 27.6 and rng.random() < 0.28:
                ang = math.atan2(z, x)
                if any(d * angle_diff(ang, a) < 2.6 for a in (entry_angles + cardinal_angles)):
                    continue
                vdir = "west" if x > abs(z) else ("east" if -x > abs(z) else ("north" if z > 0 else "south"))
                for y in range(FLOOR_Y + 6, FLOOR_Y + 6 - rng.randint(2, 4), -1):
                    if y >= FLOOR_Y + 3:
                        s.set(x, y, z, "vine", {vdir: "true"})
            if 26.8 <= d <= 28.2 and rng.random() < 0.08:
                vdir = "west" if x > 0 else "east"
                for dy in range(1, rng.randint(4, 9)):
                    s.set(x, FLOOR_Y - dy, z, "vine", {vdir: "true"})

    # 3. Surface continuous concentric Maze Runner rings (R=11..12 and R=18..19, Y=65..68)
    for x in range(-14, 15):
        for z in range(-14, 15):
            d = math.hypot(x, z)
            if not (10.75 <= d <= 12.15):
                continue
            ang = math.atan2(z, x)
            if any(d * angle_diff(ang, ca) < 2.15 for ca in cardinal_angles):
                continue
            s.set(x, FLOOR_Y, z, "cobblestone" if rng.random() < 0.55 else "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
                s.set(x, y, z, _maze_stone(rng))

    for x in range(-21, 22):
        for z in range(-21, 22):
            d = math.hypot(x, z)
            if not (17.75 <= d <= 19.15):
                continue
            ang = math.atan2(z, x)
            if any(d * angle_diff(ang, ea) < 2.25 for ea in entry_angles):
                continue
            s.set(x, FLOOR_Y, z, "cobblestone" if rng.random() < 0.55 else "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
                s.set(x, y, z, _maze_stone(rng))

    for ang_deg in (45, 135, 225, 315):
        rad = math.radians(ang_deg)
        for rr in (12.0, 13.0, 14.0, 15.0):
            rx = int(round(math.cos(rad) * rr))
            rz = int(round(math.sin(rad) * rr))
            s.set(rx, FLOOR_Y, rz, "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
                s.set(rx, y, rz, _maze_stone(rng))

    # 4. Enhanced Central Courtyard "La Caja" (7x7, flat Y=64, spruce pillars, beams @ Y=69, iron_bars grates)
    for x in range(-3, 4):
        for z in range(-3, 4):
            on_rim = abs(x) == 3 or abs(z) == 3
            s.set(x, FLOOR_Y, z, "oak_planks" if on_rim else "gravel")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 8):
                s.clear(x, y, z)
    # 4 corner spruce_log pillars + high overhead perimeter beams at Y=69 (>=4 blocks clear air Y=65..68!)
    for px, pz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        for y in range(FLOOR_Y + 1, FLOOR_Y + 6):  # Y=65..69
            s.set(px, y, pz, "spruce_log", {"axis": "y"})
    for i in range(-2, 3):
        s.set(i, FLOOR_Y + 5, -3, "spruce_planks")
        s.set(i, FLOOR_Y + 5, 3, "spruce_planks")
        s.set(-3, FLOOR_Y + 5, i, "spruce_planks")
        s.set(3, FLOOR_Y + 5, i, "spruce_planks")
    # 4 hanging lanterns in La Caja corners
    for lx, lz in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        s.set(lx, FLOOR_Y + 4, lz, "lantern", {"hanging": "true"})
    # Iron bars viewing grates in La Caja corners looking down into underground shaft
    for gx, gz in ((-2, -3), (2, -3), (-2, 3), (2, 3)):
        s.set(gx, FLOOR_Y, gz, "iron_bars")
        for y in range(SUB_Y + 1, FLOOR_Y):
            s.clear(gx, y, gz)

    # =========================================================================
    # 5. STRUCTURED UNDERGROUND LEVEL (Y = 55..59, inside cone extended to Y=44)
    # =========================================================================
    # Carve clean 3x4 circular tunnel ring (r in 12.2..15.8 -> ~3.6 wide, floor Y=55, ceiling Y=59)
    for x in range(-18, 19):
        for z in range(-18, 19):
            d = math.hypot(x, z)
            if 12.2 <= d <= 15.8:
                s.set(x, SUB_Y, z, _maze_stone(rng))
                for y in range(SUB_Y + 1, SUB_Y + 5):  # Y=56..59 air
                    s.clear(x, y, z)
                s.set(x, SUB_Y + 5, z, _maze_stone(rng))  # Y=60 solid ceiling
            elif 11.2 <= d < 12.2 or 15.8 < d <= 16.8:
                for y in range(SUB_Y, SUB_Y + 6):
                    s.set(x, y, z, _maze_stone(rng))

    # Carve 2 opposite underground emerald vaults: North (0,55,-14) & South (0,55,+14)
    for vx, vz in ((0, -14), (0, 14)):
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                s.set(vx + dx, SUB_Y, vz + dz, _maze_stone(rng))
                for y in range(SUB_Y + 1, SUB_Y + 6):  # Y=56..60 tall vault ceiling
                    s.clear(vx + dx, y, vz + dz)
                s.set(vx + dx, SUB_Y + 6, vz + dz, _maze_stone(rng))
        # Reinforcing spruce_log corner pillars + lanterns inside vault
        for cx, cz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
            for y in range(SUB_Y + 1, SUB_Y + 6):
                s.set(vx + cx, y, vz + cz, "spruce_log", {"axis": "y"})
        s.set(vx, SUB_Y + 5, vz, "lantern", {"hanging": "true"})

    # 4 narrow 2-block walkways crossing open void pits cut straight down to Y=38 (East/West/NE/NW approaches)
    # Place 4 vertical void pits centered on the East/West ring arcs (+14,0) and (-14,0) + NE/NW diagonals
    for pit_cx, pit_cz in ((14, 0), (-14, 0)):
        # Cut open void shaft vertically down to Y=38 (leaves 2-block center stone walkway!)
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                wx, wz = pit_cx + dx, pit_cz + dz
                # Cut floor & everything below down to Y=38 EXCEPT the narrow 2-block walkway (dx in -1..0)
                if dx in (-1, 0):
                    s.set(wx, SUB_Y, wz, "oak_planks")
                    # Add spruce_fence side posts warning players before crossing
                    if abs(dz) == 2:
                        s.set(wx, SUB_Y + 1, wz, "spruce_fence")
                else:
                    for y in range(38, SUB_Y + 1):
                        s.clear(wx, y, wz)
        # Bright lantern markers warning before both void gaps
        s.set(pit_cx, SUB_Y + 4, pit_cz - 3, "lantern", {"hanging": "true"})
        s.set(pit_cx, SUB_Y + 4, pit_cz + 3, "lantern", {"hanging": "true"})

    # Also 2 smaller open void pits flanking the North/South ring (well lit, 2-block walkways)
    for pit_cx, pit_cz in ((10, -10), (-10, 10)):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx == 0 and dz == 0:
                    s.set(pit_cx, SUB_Y, pit_cz, "oak_planks")
                elif abs(dx) == 1 and dz == 0:
                    for y in range(38, SUB_Y + 1):
                        s.clear(pit_cx + dx, y, pit_cz + dz)
        s.set(pit_cx, SUB_Y + 4, pit_cz, "lantern", {"hanging": "true"})

    # 2 sunken pit traps (3 blocks deep, floor Y=52) with ladders climbing back up!
    for tx, tz in ((-10, -10), (10, 10)):
        for dx in (-1, 0):
            for dz in (-1, 0):
                for y in range(SUB_Y - 2, SUB_Y + 1):
                    s.clear(tx + dx, y, tz + dz)
                s.set(tx + dx, SUB_Y - 3, tz + dz, "mossy_cobblestone")
        # Ladder wall on +X side so players can ALWAYS climb out
        for y in range(SUB_Y - 2, SUB_Y + 1):
            s.set(tx, y, tz, "ladder", {"facing": "west"})

    # Subtle spruce_log support arches & lanterns along underground ring
    for ang_deg in (30, 60, 120, 150, 210, 240, 300, 330):
        rad = math.radians(ang_deg)
        lx = int(round(math.cos(rad) * 14.0))
        lz = int(round(math.sin(rad) * 14.0))
        if s.get(lx, SUB_Y + 4, lz) is None:
            s.set(lx, SUB_Y + 4, lz, "lantern", {"hanging": "true"})
        ix = int(round(math.cos(rad) * 12.2))
        iz = int(round(math.sin(rad) * 12.2))
        s.set(ix, SUB_Y + 1, iz, "spruce_fence")

    # 4 wide (2-block) stairways descending from outer surface corridors (R=20..22, NOT inside La Caja!) down to Y=55
    # Cardinal outer entries at (+20..21, 0), (-20..21, 0), (0, +20..21), (0, -20..21)
    stair_dirs = [
        (1, 0, "east"),
        (-1, 0, "west"),
        (0, 1, "south"),
        (0, -1, "north"),
    ]
    for dx, dz, facing in stair_dirs:
        rx, rz = -dz, dx
        for step in range(9):  # descends Y=63 -> Y=55
            sy = FLOOR_Y - 1 - step
            dist = 22 - step
            for w in (0, 1):
                sx = dx * dist + rx * w
                sz = dz * dist + rz * w
                s.set(sx, sy, sz, "cobblestone")
                for cy in range(sy + 1, sy + 5):
                    if cy <= FLOOR_Y:
                        s.clear(sx, cy, sz)
        # Keep stairwell opening clear on Y=64
        for w in (0, 1):
            for dist in (21, 22, 23):
                sx = dx * dist + rx * w
                sz = dz * dist + rz * w
                s.clear(sx, FLOOR_Y, sz)

    # Place ALL 3 emerald generators (#1 surface La Caja, #2 subsuelo Norte, #3 subsuelo Sur)
    for ex, ey, ez in EMERALD_COORDS:
        _place_vent_pad(s, ex, ey, ez, "emerald_block")
        s.add_marker("emerald", pos=(ex, ey + 1, ez))
    return s


def build_diamond_island(seed: int = 6060) -> VoxelScene:
    """7x7 satellite island with mossy ceremonial arch >=4 blocks high above diamond vent."""
    rng = random.Random(seed)
    s = VoxelScene("mod_diamante")

    for x in range(-3, 4):
        for z in range(-3, 4):
            if math.hypot(x, z) > 3.65:
                continue
            fl = "mossy_cobblestone" if rng.random() < 0.45 else ("stone_bricks" if rng.random() < 0.72 else "coarse_dirt")
            s.set(x, FLOOR_Y, z, fl)
            s.set(x, FLOOR_Y - 1, z, "dirt" if rng.random() < 0.5 else "coarse_dirt")

    for dy in range(2, 8):
        rad = 3.3 * (1.0 - (dy - 1.0) / 7.5)
        for x in range(-3, 4):
            for z in range(-3, 4):
                if math.hypot(x, z) <= rad + (rng.random() - 0.5) * 0.55:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    for vx, vz, vdir in ((3, 0, "west"), (-3, 0, "east"), (0, 3, "north"), (0, -3, "south")):
        if rng.random() < 0.8:
            for dy in range(1, rng.randint(3, 5)):
                s.set(vx, FLOOR_Y - dy, vz, "vine", {vdir: "true"})

    _place_vent_pad(s, 0, FLOOR_Y, 0, "diamond_block")

    for col_x in (-3, 3):
        for y in range(FLOOR_Y + 1, FLOOR_Y + 6):
            s.set(col_x, y, 2, _maze_stone(rng))
    s.set(-2, FLOOR_Y + 6, 2, _maze_stone(rng))
    s.set(2, FLOOR_Y + 6, 2, _maze_stone(rng))
    for ax in (-1, 0, 1):
        s.set(ax, FLOOR_Y + 7, 2, _maze_stone(rng))
    s.set(0, FLOOR_Y + 6, 2, "lantern", {"hanging": "true"})

    s.add_marker("diamond", pos=(0, FLOOR_Y + 1, 0))
    return s


def build_team_base(team_name: str = "rojo", bed_mat: str = "red_bed", wool_mat: str = "red_wool", seed: int = 7070) -> VoxelScene:
    """13x13 rustic Glade base facing North (-Z toward Mid), clear interior + expansive 3x3 stone forge pad."""
    rng = random.Random(seed)
    s = VoxelScene(f"mod_base_{team_name}")

    # 1. Floor 13x13 (x=-6..6, z=-6..6) at Y=64 + dirt rim (Y=63)
    for x in range(-6, 7):
        for z in range(-6, 7):
            fl = "oak_planks" if (abs(x) <= 4 and abs(z) <= 4) else "spruce_planks"
            s.set(x, FLOOR_Y, z, fl)
            s.set(x, FLOOR_Y - 1, z, "coarse_dirt" if rng.random() < 0.5 else "dirt")

    # Expansive flat 3x3 STONE forge pad flush at Y=64 (NO iron_block, NO furnace, NO relief!)
    forge_mats = [
        ("cobblestone", "cracked_stone_bricks", "andesite"),
        ("smooth_stone", "andesite", "cobblestone"),
        ("cracked_stone_bricks", "smooth_stone", "cobblestone"),
    ]
    for dz_i, z in enumerate((2, 3, 4)):
        for dx_i, x in enumerate((-1, 0, 1)):
            s.set(x, FLOOR_Y, z, forge_mats[dz_i][dx_i])

    # Flush 2x2 front exit ledge facing Mid (-Z), same Y=64 (NO step down, NO bridge)
    for x in (-1, 0):
        for z in (-8, -7):
            s.set(x, FLOOR_Y, z, "oak_planks")
            s.set(x, FLOOR_Y - 1, z, "dirt")

    for dy in range(2, 11):
        rad = 6.2 * (1.0 - (dy - 1.0) / 10.5)
        for x in range(-6, 7):
            for z in range(-6, 7):
                if math.hypot(x, z) <= rad + (rng.random() - 0.5) * 0.65:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    for vx, vz, vdir in ((-6, -5, "east"), (6, -5, "west"), (-5, 6, "north"), (5, 6, "north")):
        for dy in range(1, rng.randint(3, 6)):
            s.set(vx, FLOOR_Y - dy, vz, "vine", {vdir: "true"})

    # 2. Rustic walls (spruce_log corners, cobblestone/mossy foundation, cutaway plank walls)
    for px in (-6, 6):
        s.set(px, FLOOR_Y + 1, 6, "mossy_cobblestone")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            s.set(px, y, 6, "spruce_log", {"axis": "y"})
    for px in (-6, 6):
        s.set(px, FLOOR_Y + 1, -6, "cobblestone")
        s.set(px, FLOOR_Y + 2, -6, "spruce_log", {"axis": "y"})
        s.set(px, FLOOR_Y + 3, -6, "spruce_log", {"axis": "y"})

    for x in range(-5, 6):
        s.set(x, FLOOR_Y + 1, 6, "mossy_cobblestone" if x % 3 == 0 else "cobblestone")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            s.set(x, y, 6, "spruce_planks" if y == FLOOR_Y + 6 else "oak_planks")

    for z in range(-5, 6):
        s.set(6, FLOOR_Y + 1, z, "mossy_cobblestone" if z % 3 == 0 else "cobblestone")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            if z < -1 and y > FLOOR_Y + 3:
                continue
            s.set(6, y, z, "spruce_planks" if y == FLOOR_Y + 6 else "oak_planks")

    for z in range(-5, 6):
        s.set(-6, FLOOR_Y + 1, z, "mossy_cobblestone" if z % 3 == 0 else "cobblestone")
        if z >= 1:
            for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
                s.set(-6, y, z, "spruce_planks" if y == FLOOR_Y + 6 else "oak_planks")
        else:
            s.set(-6, FLOOR_Y + 2, z, "spruce_fence")

    # 3. Sloped rustic awning roof with mossy stone accents + 2 high hanging lanterns
    for x in range(-6, 7):
        s.set(x, FLOOR_Y + 6, 0, "spruce_slab", {"type": "top"})
        s.set(x, FLOOR_Y + 6, 1, "spruce_planks")
        s.set(x, FLOOR_Y + 7, 2, "spruce_stairs", {"facing": "south", "half": "bottom"})
        s.set(x, FLOOR_Y + 7, 3, "mossy_stone_bricks" if x in (-4, 4) else "spruce_planks")
        s.set(x, FLOOR_Y + 7, 4, "spruce_planks")
        s.set(x, FLOOR_Y + 7, 5, "mossy_stone_bricks" if x in (-2, 2) else "spruce_planks")
        s.set(x, FLOOR_Y + 7, 6, "spruce_planks")

    s.set(-3, FLOOR_Y + 5, 1, "lantern", {"hanging": "true"})
    s.set(3, FLOOR_Y + 5, 1, "lantern", {"hanging": "true"})

    # 4. Rear-right spruce_fence mast + solid 4x3 team wool banner
    for y in range(FLOOR_Y + 8, FLOOR_Y + 14):
        s.set(6, y, 6, "spruce_fence")
    for fx in (5, 4, 3, 2):
        for y in range(FLOOR_Y + 11, FLOOR_Y + 14):
            s.set(fx, y, 6, wool_mat)

    # 5. Clear competitive interior (0 crafting_table, 0 furnace, 0 counter, 0 crops)
    s.set(-5, FLOOR_Y + 1, 5, "chest", {"facing": "north", "type": "single"})
    s.set(5, FLOOR_Y + 1, 5, "ender_chest", {"facing": "north"})

    s.set(0, FLOOR_Y + 1, -3, bed_mat, {"facing": "north", "part": "foot"})
    s.set(0, FLOOR_Y + 1, -4, bed_mat, {"facing": "north", "part": "head"})

    s.add_marker("spawn", pos=(0, FLOOR_Y + 1, 1), team=team_name, facing="north")
    s.add_marker("forge", pos=(0, FLOOR_Y + 1, 3), team=team_name)
    s.add_marker("bed_foot", pos=(0, FLOOR_Y + 1, -3), team=team_name, mat=bed_mat, facing="north")
    s.add_marker("npc_shop", pos=(4, FLOOR_Y + 1, 1), team=team_name, facing="west")
    s.add_marker("npc_upg", pos=(-4, FLOOR_Y + 1, 1), team=team_name, facing="east")
    return s


def build_prelobby_cage(base_y: int = 125) -> VoxelScene:
    """Separate 'La Jaula de Ascenso' 11x11 module at Y=125 with transparent floor & lift cables."""
    s = VoxelScene("mod_prelobby_jaula")
    for x in range(-5, 6):
        for z in range(-5, 6):
            border = abs(x) == 5 or abs(z) == 5
            is_inner = abs(x) <= 3 and abs(z) <= 3
            if is_inner:
                s.set(x, base_y, z, "light_gray_stained_glass" if (x + z) % 2 == 0 else "glass")
            else:
                s.set(x, base_y, z, "smooth_stone" if (x + z) % 2 == 0 else "spruce_planks")
            if border:
                is_corner = abs(x) == 5 and abs(z) == 5
                if is_corner:
                    for y in range(base_y + 1, base_y + 6):
                        s.set(x, y, z, "spruce_log", {"axis": "y"})
                else:
                    for y in range(base_y + 1, base_y + 4):
                        s.set(x, y, z, "iron_bars")
                    s.set(x, base_y + 4, z, "barrier")
                    s.set(x, base_y + 5, z, "barrier")

    for lx, lz in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        s.set(lx, base_y + 1, lz, "lantern", {"hanging": "false"})
    for cx, cz in ((-5, -5), (5, -5), (-5, 5), (5, 5)):
        for y in range(base_y + 6, 153):
            s.set(cx, y, cz, "chain", {"axis": "y"})
    for y in range(base_y + 4, base_y - 2, -1):
        s.set(5, y, 6, "vine", {"north": "true"})
    s.add_marker("prelobby_spawn", pos=(0, base_y + 1, 0))
    return s

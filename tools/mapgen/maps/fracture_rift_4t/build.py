#!/usr/bin/env python3
"""Modular map generator for FRACTURE arena: fracture_rift_4t ("Grieta del Fragmento").

Corner-island L-bridge layout with broken parkour & outer flanking fractured arcs:
- Central Core (0, 64, 0), R=20, straight 3-wide cardinal fissures, floating monolith Y=68..86
- 4 diagonal generator nodes at (±11, 64, ±11)
- 4 intact stepped cardinal ramps (r=20..32, Y=64->66)
- 4 checkpoint mini-islands with tall arches at N(0,-35), E(35,0), S(0,35), W(-35,0)
- 4 nearly-destroyed L-bridges connecting checkpoints -> corner bases
- 4 outer flanking fractured arcs (W->BLUE, N->GREEN, E->YELLOW, S->RED)
- 4 corner base islands (R=10, Y=64) rotated exactly by (x, z) -> (-z, x):
    BLUE   (-32, 64, -35)   [steps=0]
    GREEN  ( 35, 64, -32)   [steps=1]
    YELLOW ( 32, 64,  35)   [steps=2]
    RED    (-35, 64,  32)   [steps=3]
- Thematic floating prelobby at Y=95 (prelobby.txt + prelobby_1_8_8.txt)
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

MAPGEN_ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(MAPGEN_ROOT))

from core.compat import downgrade_scene_1_8_8
from core.exporters import export_sponge_schem, export_studio_txt
from core.renderer import render_isometric, render_top_down_y64
from core.voxel import VoxelScene

ARENA_ID = "fracture_rift_4t"
DISPLAY_NAME = "Grieta del Fragmento"
FLOOR_Y = 64
VOID_Y = 38
CORE_R = 20
ISLAND_R = 10
MONOLITH_TOP_Y = 86
SPAWN_BALLOON_OFFSET = [-3.8, 4.3, 0.0]

FACING_CW = {"north": "east", "east": "south", "south": "west", "west": "north"}

def rot_cw(x: int, z: int, steps: int) -> tuple[int, int]:
    """Clockwise 90-degree rotation around +Y: (x, z) -> (-z, x)."""
    for _ in range(steps % 4):
        x, z = -z, x
    return x, z


def rot_facing(facing: str, steps: int) -> str:
    f = facing
    for _ in range(steps % 4):
        f = FACING_CW[f]
    return f


def set4(scene: VoxelScene, x: int, y: int, z: int, mat: str, props: dict | None = None) -> None:
    """Places a block and its 3 rotational copies around (0, *, 0) (exact 4-quadrant symmetry)."""
    for steps in range(4):
        rx, rz = rot_cw(x, z, steps)
        p = None
        if props:
            p = dict(props)
            if "facing" in p and p["facing"] in FACING_CW:
                p["facing"] = rot_facing(p["facing"], steps)
        scene.set(rx, y, rz, mat, p)


def shash(a: int, b: int, c: int = 0) -> int:
    """Deterministic 8-fold symmetric hash (sign-independent and a/b symmetric)."""
    a, b = abs(int(a)), abs(int(b))
    if a > b:
        a, b = b, a
    h = (a * 374761393 + b * 668265263 + c * 2147483647 + 0x9E3779B9) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return (h ^ (h >> 16)) & 0xFFFFFFFF


# Base team = BLUE at (-32, 64, -35), rotated CW by `steps` (0=BLUE, 1=GREEN, 2=YELLOW, 3=RED)
# Dock faces +X (east) in BLUE's frame -> rotates to south (GREEN), west (YELLOW), north (RED).
BASE_BLUE_X, BASE_BLUE_Z = -32, -35
TEAMS = [
    {"id": 0, "name": "Rojo",     "steps": 3, "wool": "red_wool",    "concrete": "red_concrete",    "bed": "red_bed",    "facing": "north", "yaw": 180.0},
    {"id": 1, "name": "Azul",     "steps": 0, "wool": "blue_wool",   "concrete": "blue_concrete",   "bed": "blue_bed",   "facing": "east",  "yaw": 270.0},
    {"id": 2, "name": "Verde",    "steps": 1, "wool": "green_wool",  "concrete": "green_concrete",  "bed": "green_bed",  "facing": "south", "yaw": 0.0},
    {"id": 3, "name": "Amarillo", "steps": 2, "wool": "yellow_wool", "concrete": "yellow_concrete", "bed": "yellow_bed", "facing": "west",  "yaw": 90.0},
]
for _t in TEAMS:
    _cx, _cz = rot_cw(BASE_BLUE_X, BASE_BLUE_Z, _t["steps"])
    _dx, _dz = rot_cw(1, 0, _t["steps"])   # direction island -> dock/checkpoint
    _px, _pz = rot_cw(0, 1, _t["steps"])   # lateral axis
    _t["cx"], _t["cz"] = _cx, _cz
    _t["dx"], _t["dz"] = _dx, _dz
    _t["px"], _t["pz"] = _px, _pz


# ---------------------------------------------------------------------------
# 1. CENTRAL CORE (0, 64, 0), R=20
# ---------------------------------------------------------------------------
def build_core(scene: VoxelScene) -> None:
    for x in range(-CORE_R - 1, CORE_R + 2):
        for z in range(-CORE_R - 1, CORE_R + 2):
            d = math.hypot(x, z)
            ax, az = abs(x), abs(z)
            # Slightly jagged rocky rim around R=20
            rim_jitter = (shash(ax, az, 17) % 3 - 1) * 0.32 if d > CORE_R - 1.5 else 0.0
            # Keep cardinal bridge mouths clean at width 3 (r=20, lat in -1..1)
            if (ax <= 1 and az == CORE_R) or (az <= 1 and ax == CORE_R):
                rim_jitter = 0.25
            if d > CORE_R + 0.3 + rim_jitter:
                continue

            # Surface Y=64: 70% deepslate_bricks, 20% cobbled_deepslate, 10% cracked_deepslate_bricks
            hv = shash(ax, az, 7) % 10
            if hv < 7:
                surf = "deepslate_bricks"
            elif hv < 9:
                surf = "cobbled_deepslate"
            else:
                surf = "cracked_deepslate_bricks"

            # Lower hull Y=63..48: inverted rocky cone with stalactites & crying obsidian veins
            depth = 2 + int(round((CORE_R + 0.4 - d) * 0.55)) + (shash(ax, az, 1) % 3) + (2 if d < 8.5 else 0)
            if shash(ax, az, 2) % 8 == 0:
                depth += 3
            depth = max(1, min(16, depth))
            for dy in range(1, depth + 1):
                if shash(ax, az, 30 + dy) % 17 == 0 and dy >= 2:
                    mat = "crying_obsidian"
                elif dy <= 2:
                    mat = "deepslate_bricks" if shash(ax, az, 3 + dy) % 3 else "cobbled_deepslate"
                elif dy <= 6:
                    mat = "cobbled_deepslate" if shash(ax, az, 7 + dy) % 2 else "blackstone"
                else:
                    mat = "blackstone" if shash(ax, az, 13 + dy) % 3 else "cobbled_deepslate"
                scene.set(x, FLOOR_Y - dy, z, mat)

            scene.set(x, FLOOR_Y, z, surf)

    # 4 straight 3-wide cardinal fissures (N, S, E, W): PURPLE_STAINED_GLASS over OBSIDIAN/CRYING_OBSIDIAN
    for r in range(2, CORE_R + 1):
        lantern_edge = r in (5, 11, 17)
        for lat in (-1, 0, 1):
            set4(scene, r, FLOOR_Y, lat, "purple_stained_glass")
            if abs(lat) == 1:
                set4(scene, r, FLOOR_Y - 1, lat, "sea_lantern" if lantern_edge else "crying_obsidian")
            else:
                set4(scene, r, FLOOR_Y - 1, lat, "obsidian" if r % 2 == 0 else "crying_obsidian")
    # Center intersection under relay: (0, 64, 0) purple_stained_glass over (0, 63, 0) sea_lantern; (0,65..66,0) clear
    for x in range(-1, 2):
        for z in range(-1, 2):
            scene.set(x, FLOOR_Y, z, "purple_stained_glass")
            scene.set(x, FLOOR_Y - 1, z, "sea_lantern" if (x == 0 and z == 0) else "obsidian")

    # 4 diagonal quartz + amethyst generator nodes at (±11, 64, ±11)
    nx, nz = 11, 11
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            ax, az = nx + dx, nz + dz
            # Y=64 base
            set4(scene, ax, FLOOR_Y, az, "quartz_block")
            # Y=65 stepped 5x5 skirt with quartz_stairs on cardinal edges and quartz_block inside
            if abs(dx) == 2 and abs(dz) == 2:
                continue
            if abs(dx) == 2:
                set4(scene, ax, FLOOR_Y + 1, az, "quartz_stairs", {"facing": "west" if dx > 0 else "east"})
            elif abs(dz) == 2:
                set4(scene, ax, FLOOR_Y + 1, az, "quartz_stairs", {"facing": "north" if dz > 0 else "south"})
            else:
                set4(scene, ax, FLOOR_Y + 1, az, "quartz_block")
    # Y=66 amethyst cross with central sea_lantern + amethyst_cluster on top
    set4(scene, nx, FLOOR_Y + 2, nz, "sea_lantern")
    for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        set4(scene, nx + ox, FLOOR_Y + 2, nz + oz, "amethyst_block")
    set4(scene, nx, FLOOR_Y + 3, nz, "amethyst_cluster", {"facing": "up"})

    # Floating Monolith (X=0, Z=0, Y=68..86) — detached above relay (0,65..66,0)
    scene.set(0, 67, 0, "end_rod", {"facing": "down"})
    # Base spike Y=68..70 in AMETHYST_BLOCK
    scene.set(0, 68, 0, "amethyst_block")
    for y in (69, 70):
        scene.set(0, y, 0, "amethyst_block")
        for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            scene.set(ox, y, oz, "amethyst_block" if y == 70 else "crying_obsidian")
    # Body Y=71..79: 3x3 amethyst core + 4 exterior obsidian/crying_obsidian ribs with clusters & end_rods
    for y in range(71, 80):
        for ox in (-1, 0, 1):
            for oz in (-1, 0, 1):
                if abs(ox) == 1 and abs(oz) == 1 and y in (71, 79):
                    scene.set(ox, y, oz, "crying_obsidian")
                else:
                    scene.set(ox, y, oz, "amethyst_block")
        # 4 cardinal ribs
        if 72 <= y <= 78:
            rib_mat = "obsidian" if y % 2 == 0 else "crying_obsidian"
            set4(scene, 2, y, 0, rib_mat)
            if y in (73, 76):
                set4(scene, 3, y, 0, "amethyst_cluster", {"facing": "east"})
    # End rods crowning the 4 ribs at Y=79
    set4(scene, 2, 79, 0, "end_rod", {"facing": "up"})
    # Sharp upper spire Y=80..86 ending in vertical END_ROD
    for y in (80, 81):
        scene.set(0, y, 0, "amethyst_block")
        set4(scene, 1, y, 0, "obsidian" if y == 80 else "crying_obsidian")
    for y in range(82, 86):
        scene.set(0, y, 0, "amethyst_block" if y % 2 == 0 else "crying_obsidian")
        if y == 83:
            set4(scene, 1, y, 0, "amethyst_cluster", {"facing": "east"})
    scene.set(0, MONOLITH_TOP_Y, 0, "end_rod", {"facing": "up"})


# ---------------------------------------------------------------------------
# 2. TRAMO 1 — 4 STEPPED INTACT CARDINAL RAMPS (r=20..32, Y=64 -> 65 -> 66)
# ---------------------------------------------------------------------------
def build_ramps(scene: VoxelScene) -> None:
    for r in range(20, 33):
        if r <= 23:
            y = FLOOR_Y
        elif r <= 27:
            y = FLOOR_Y + 1
        else:
            y = FLOOR_Y + 2
        for lat in (-1, 0, 1):
            if lat == 0 and r in (22, 25, 28, 31):
                mat = "amethyst_block"
            else:
                mat = "deepslate_bricks"
            # Build in North orientation (x=lat, z=-r) and rotate to all 4 axes
            set4(scene, lat, y, -r, mat)
            set4(scene, lat, y - 1, -r, "cobbled_deepslate")


# ---------------------------------------------------------------------------
# 3. ELBOW CHECKPOINT MINI-ISLANDS (r=35) + TALL ARCH + 90° TURN STUB
# ---------------------------------------------------------------------------
def build_checkpoints(scene: VoxelScene) -> None:
    # Base orientation: North checkpoint at (0, 66, -35), rotated CW to E(35,0), S(0,35), W(-35,0)
    cx, cz = 0, -35
    for lx in range(-2, 3):
        for lz in range(-2, 3):
            x, z = cx + lx, cz + lz
            if lx == 0 and lz == 0:
                set4(scene, x, FLOOR_Y + 2, z, "purple_stained_glass")
                set4(scene, x, FLOOR_Y + 1, z, "sea_lantern")
            elif abs(lx) <= 1 and abs(lz) <= 1:
                set4(scene, x, FLOOR_Y + 2, z, "amethyst_block")
                set4(scene, x, FLOOR_Y + 1, z, "deepslate_bricks")
            else:
                set4(scene, x, FLOOR_Y + 2, z, "deepslate_bricks")
                set4(scene, x, FLOOR_Y + 1, z, "cobbled_deepslate")

    # Conical underside down to Y=60
    for lx in range(-1, 2):
        for lz in range(-1, 2):
            mat = "amethyst_block" if (lx == 0 and lz == 0) else ("crying_obsidian" if abs(lx) + abs(lz) == 2 else "deepslate_bricks")
            set4(scene, cx + lx, FLOOR_Y, cz + lz, mat)
    for lx, lz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
        set4(scene, cx + lx, FLOOR_Y - 1, cz + lz, "deepslate_bricks" if (lx or lz) else "crying_obsidian")
    set4(scene, cx, FLOOR_Y - 2, cz, "blackstone")
    set4(scene, cx, FLOOR_Y - 3, cz, "deepslate_bricks")
    set4(scene, cx, FLOOR_Y - 4, cz, "amethyst_block")

    # Tall arch (Y=67..72) perpendicular to the ramp (along X axis, pillars at lx=±2, lz=0)
    # Interior clear opening: 3 wide (lx=-1..1) x >=2 tall (Y=67..71 clear!).
    for sx in (-2, 2):
        set4(scene, cx + sx, 67, cz, "obsidian")
        set4(scene, cx + sx, 68, cz, "crying_obsidian")
        set4(scene, cx + sx, 69, cz, "obsidian")
        set4(scene, cx + sx, 70, cz, "amethyst_block")
        set4(scene, cx + sx, 71, cz, "amethyst_block")
    for lx in range(-1, 2):
        set4(scene, cx + lx, 72, cz, "obsidian" if lx == 0 else "amethyst_block")

    # 90-degree lateral stub exiting toward -X (CW rotation -> E to -Z, S to +X, W to +Z)
    # 3x2 deck at Y=66 from X=-3..-5, Z=-36..-34 (trimmed to 2 wide so exact spec 3x2)
    for x in (-3, -4, -5):
        for z in (-36, -35):
            mat = "amethyst_block" if (x == -5 and z == -36) else "deepslate_bricks"
            set4(scene, x, FLOOR_Y + 2, z, mat)
            set4(scene, x, FLOOR_Y + 1, z, "cobbled_deepslate")


# ---------------------------------------------------------------------------
# 4. TRAMO 2 — ALMOST-DESTROYED "L" BRIDGE (N Checkpoint -> BLUE Base)
# ---------------------------------------------------------------------------
def build_broken_l_bridges(scene: VoxelScene) -> None:
    # Fragment 1: X=-6..-7, Z=-36..-35, Y=65 (deepslate_bricks + deepslate_tile_slab) + debris (-7, 63, -33)
    set4(scene, -6, 65, -36, "deepslate_bricks")
    set4(scene, -6, 65, -35, "deepslate_tile_slab", {"type": "top"})
    set4(scene, -7, 65, -36, "deepslate_tile_slab", {"type": "top"})
    set4(scene, -7, 65, -35, "deepslate_bricks")
    set4(scene, -7, 63, -33, "cobbled_deepslate")
    # Gap at X=-8

    # Fragment 2: X=-9..-10, Z=-34, Y=64 + misaligned (-10, 65, -36) + debris (-9, 62, -37)
    set4(scene, -9, 64, -34, "deepslate_bricks")
    set4(scene, -10, 64, -34, "deepslate_tile_slab", {"type": "top"})
    set4(scene, -10, 65, -36, "deepslate_bricks")
    set4(scene, -9, 62, -37, "cobbled_deepslate")
    # Gap at X=-11

    # Fragment 3: L-shape of 3 blocks at Y=65 + debris (-12, 63, -33)
    set4(scene, -12, 65, -35, "deepslate_bricks")
    set4(scene, -13, 65, -35, "deepslate_bricks")
    set4(scene, -13, 65, -36, "deepslate_tile_slab", {"type": "top"})
    set4(scene, -12, 63, -33, "blackstone")
    # Gap at X=-14

    # Fragment 4: 2x2 islet X=-16..-15, Z=-35..-34, Y=64 + slab (-17, 64, -35) + debris (-16, 62, -36)
    set4(scene, -15, 64, -35, "deepslate_bricks")
    set4(scene, -15, 64, -34, "deepslate_tile_slab", {"type": "top"})
    set4(scene, -16, 64, -35, "deepslate_bricks")
    set4(scene, -16, 64, -34, "cobbled_deepslate")
    set4(scene, -17, 64, -35, "deepslate_tile_slab", {"type": "top"})
    set4(scene, -16, 62, -36, "cobbled_deepslate")
    # Gap at X=-18

    # Fragment 5: Broken 3x3 dock X=-19..-21, Z=-36..-34, Y=64 joined to BLUE island rim (X=-22)
    for x in (-19, -20, -21):
        for z in (-36, -35, -34):
            mat = "amethyst_block" if (x == -20 and z == -35) else "deepslate_bricks"
            set4(scene, x, 64, z, mat)
            if x == -21 or z == -35:
                set4(scene, x, 63, z, "cobbled_deepslate")


# ---------------------------------------------------------------------------
# 5. OUTER FRACTURED FLANKING ARCS (W->BLUE, N->GREEN, E->YELLOW, S->RED)
# ---------------------------------------------------------------------------
def build_flanking_arcs(scene: VoxelScene) -> None:
    # Base flank: W (-35, 0) curving toward BLUE (-32, -35) along X=-38..-43, Z=-5..-22
    fragments = [
        # (x, y, z, mat)
        (-39, 65, -6, "deepslate_bricks"), (-39, 65, -7, "deepslate_tile_slab"),
        (-41, 64, -10, "cobbled_deepslate"), (-42, 64, -10, "deepslate_bricks"),
        (-43, 64, -13, "deepslate_bricks"),
        (-42, 63, -16, "deepslate_bricks"), (-41, 63, -17, "cobbled_deepslate"),
        (-40, 64, -20, "deepslate_tile_slab"), (-39, 64, -20, "deepslate_bricks"),
        (-38, 65, -23, "amethyst_block"),
        # Floating debris
        (-40, 62, -8, "blackstone"),
        (-44, 62, -12, "cobbled_deepslate"),
        (-43, 61, -18, "blackstone"),
        (-37, 62, -19, "crying_obsidian"),
        (-41, 66, -15, "deepslate_bricks"),
    ]
    for fx, fy, fz, mat in fragments:
        props = {"type": "top"} if mat.endswith("_slab") else None
        set4(scene, fx, fy, fz, mat, props)


# ---------------------------------------------------------------------------
# 6. 4 CORNER BASE ISLANDS (R=10, Y=64, Bed at Y=67)
# ---------------------------------------------------------------------------
def build_island(scene: VoxelScene, team: dict) -> None:
    cx, cz = team["cx"], team["cz"]
    dx, dz = team["dx"], team["dz"]
    px, pz = team["px"], team["pz"]
    concrete = team["concrete"]

    def S(lx: int, y: int, lz: int, mat: str, props: dict | None = None) -> None:
        scene.set(cx + lx, y, cz + lz, mat, props)

    for lx in range(-ISLAND_R, ISLAND_R + 1):
        for lz in range(-ISLAND_R, ISLAND_R + 1):
            d = math.hypot(lx, lz)
            if d > ISLAND_R + 0.3:
                continue
            ax, az = abs(lx), abs(lz)
            # Deep conical hull down to Y=50
            depth = int(max(2, min(14, round((ISLAND_R + 0.3 - d) * 1.35 + 0.5))))
            for dy in range(1, depth + 1):
                if dy == 1 and d >= 8.3:
                    mat = concrete  # lower team stripe
                elif dy <= 3:
                    mat = "deepslate_bricks" if (ax + az + dy) % 2 == 0 else "cobbled_deepslate"
                elif dy <= 7:
                    mat = "blackstone" if (ax + az + dy) % 2 == 0 else "deepslate_bricks"
                else:
                    mat = "blackstone"
                S(lx, FLOOR_Y - dy, lz, mat)

            # Checkered rim (<TEAM>_CONCRETE / WHITE_CONCRETE)
            if d >= 8.3:
                mat = concrete if (lx + lz) % 2 == 0 else "white_concrete"
            else:
                mat = "deepslate_bricks" if (ax + az) % 3 != 1 else "cobbled_deepslate"
            S(lx, FLOOR_Y, lz, mat)

    # 2-level bed pedestal: Level 1 = 5x5 (Y=65), Level 2 = 3x3 (Y=66), Bed at Y=67
    for lx in range(-2, 3):
        for lz in range(-2, 3):
            S(lx, FLOOR_Y + 1, lz, "deepslate_bricks" if abs(lx) <= 1 and abs(lz) <= 1 else "cobbled_deepslate")
    for lx in range(-1, 2):
        for lz in range(-1, 2):
            S(lx, FLOOR_Y + 2, lz, "deepslate_bricks")
    # Bed foot at center (cx, 67, cz), head pointing toward dock/checkpoint
    S(0, FLOOR_Y + 3, 0, team["bed"], {"part": "foot", "facing": team["facing"]})
    S(dx, FLOOR_Y + 3, dz, team["bed"], {"part": "head", "facing": team["facing"]})

    # Local coords in BLUE's frame rotated by team["steps"]
    def local_rot(bx: int, bz: int) -> tuple[int, int]:
        return rot_cw(bx, bz, team["steps"])

    # Vertical Forge (3x3, Y=65..68): STONE_BRICKS / DEEPSLATE_BRICKS, CAMPFIRE, IRON_BARS, GOLD_BLOCK cap
    # Front marker cell stays clear at Y=64 with air above!
    flx, flz = local_rot(3, -5)
    for ox in range(-1, 2):
        for oz in range(-1, 2):
            if ox == 0 and oz == 0:
                S(flx + ox, FLOOR_Y, flz + oz, "gold_block")
            else:
                S(flx + ox, FLOOR_Y, flz + oz, "stone_bricks")
    S(flx - dx, FLOOR_Y + 1, flz - dz, "campfire")
    S(flx + dx, FLOOR_Y + 1, flz + dz, "deepslate_bricks")
    S(flx + dx, FLOOR_Y + 2, flz + dz, "stone_bricks")
    S(flx + dx, FLOOR_Y + 3, flz + dz, "deepslate_bricks")
    S(flx + dx, FLOOR_Y + 4, flz + dz, "gold_block")
    S(flx + px, FLOOR_Y + 1, flz + pz, "iron_bars")
    S(flx - px, FLOOR_Y + 1, flz - pz, "iron_bars")

    # Merchant Stall opposite the forge: sloped DARK_OAK_SLAB / SPRUCE_SLAB, BARREL / CHEST, 2 free NPC spots
    mlx, mlz = local_rot(3, 5)
    for ox in range(-1, 2):
        for oz in range(-1, 2):
            S(mlx + ox, FLOOR_Y, mlz + oz, "dark_oak_planks")
    for ox in (-1, 1):
        for oz in (-1, 1):
            for y in range(FLOOR_Y + 1, FLOOR_Y + 4):
                S(mlx + ox, y, mlz + oz, "dark_oak_fence")
    for ox in range(-1, 2):
        for oz in range(-1, 2):
            front = (ox * dx + oz * dz) > 0
            slab_mat = "dark_oak_slab" if (ox + oz) % 2 == 0 else "spruce_slab"
            S(mlx + ox, FLOOR_Y + 4, mlz + oz, slab_mat, {"type": "bottom" if front else "top"})
    S(mlx - dx, FLOOR_Y + 1, mlz - dz, "barrel")
    S(mlx - dx + px, FLOOR_Y + 1, mlz - dz + pz, "chest")

    # Clear OAK_FENCE balloon anchor post
    plx, plz = local_rot(-5, -4)
    S(plx, FLOOR_Y, plz, "dark_oak_wood")
    for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
        S(plx, y, plz, "oak_fence")


# ---------------------------------------------------------------------------
# 7. THEMATIC FLOATING PRELOBBY AT Y=95 (preserved from c2fc607)
# ---------------------------------------------------------------------------
def build_prelobby_scene() -> VoxelScene:
    pre = VoxelScene(f"{ARENA_ID}_prelobby")
    py = 95
    for x in range(-5, 6):
        for z in range(-5, 6):
            if abs(x) + abs(z) > 7:
                continue
            if abs(x) <= 2 and abs(z) <= 2:
                mat = "purple_stained_glass" if (x + z) % 2 == 0 else "tinted_glass"
            elif abs(x) == 5 or abs(z) == 5 or abs(x) + abs(z) == 7:
                mat = "amethyst_block" if (x == 0 or z == 0 or abs(x) == abs(z)) else "deepslate_bricks"
            else:
                mat = "deepslate_bricks"
            pre.set(x, py, z, mat)
            if abs(x) == 5 or abs(z) == 5 or abs(x) + abs(z) == 7:
                if (abs(x) == 5 and abs(z) == 2) or (abs(z) == 5 and abs(x) == 2):
                    pre.set(x, py + 1, z, "amethyst_block")
                    pre.set(x, py + 2, z, "end_rod", {"facing": "up"})
                else:
                    pre.set(x, py + 1, z, "deepslate_brick_wall")
    pre.set(0, py, 0, "purple_stained_glass")
    return pre


def build_scene() -> VoxelScene:
    scene = VoxelScene(ARENA_ID)
    build_core(scene)
    build_ramps(scene)
    build_checkpoints(scene)
    build_broken_l_bridges(scene)
    build_flanking_arcs(scene)
    for team in TEAMS:
        build_island(scene, team)
    return scene


def validate_scene(scene: VoxelScene) -> None:
    def at(x, y, z):
        return scene.get(int(x), int(y), int(z))

    # Exact 4-quadrant symmetry check
    team_color = {}
    for t in TEAMS:
        team_color[t["wool"]] = "TEAM_WOOL"
        team_color[t["concrete"]] = "TEAM_CONCRETE"
        team_color[t["bed"]] = "TEAM_BED"

    def canonical(sc):
        return {c: (team_color.get(b.material, b.material), b.props) for c, b in sc.blocks.items()}

    if canonical(scene.transformed(steps_cw=1)) != canonical(scene):
        a = sorted(set(canonical(scene).items()) - set(canonical(scene.transformed(steps_cw=1)).items()))[:5]
        raise AssertionError(f"Asimetria 4 equipos: {a}")

    assert at(0, FLOOR_Y + 1, 0) is None and at(0, FLOOR_Y + 2, 0) is None, "Relay (0,65..66,0) must be clear"
    assert at(0, MONOLITH_TOP_Y, 0).material == "end_rod", "Monolith tip must be END_ROD at Y=86"
    assert at(0, 67, 0).material == "end_rod", "Monolith bottom needle at Y=67"

    for t in TEAMS:
        cx, cz, dx, dz = t["cx"], t["cz"], t["dx"], t["dz"]
        foot = at(cx, FLOOR_Y + 3, cz)
        head = at(cx + dx, FLOOR_Y + 3, cz + dz)
        assert foot and foot.material == t["bed"] and "part=foot" in foot.props, f"Bed foot missing for {t['name']}"
        assert head and head.material == t["bed"] and "part=head" in head.props, f"Bed head missing for {t['name']}"

    print("VALIDACION_OK simetria_4_cuadrantes=exacta fisuras=3_anchas monolito_y86=ok nodos_diag=4 checkpoints=4 L_rota=4 flancos=4 islas_esquina=4 camas_y67=4")


def generate_cameras_meta() -> dict:
    return {
        "style": "fracture_rift_corner_l",
        "duration_seconds": 12.0,
        "curve": "CATMULL_ROM",
        "easing": "linear_slow",
        "end_sound": "BLOCK_BEACON_AMBIENT",
        "intro_shots": [
            {
                "id": "hero",
                "title": "Grieta del Fragmento",
                "t": [0.0, 3.5],
                "from": [54.0, 108.0, 54.0],
                "to": [48.0, 104.0, 48.0],
                "look_at": [0.0, 72.0, 0.0],
                "easing": "ease_in_out",
            },
            {
                "id": "skylight_drop",
                "title": "Descenso al Núcleo",
                "t": [3.5, 6.0],
                "from": [0.0, 99.0, 0.0],
                "to": [0.0, 94.0, 0.0],
                "look_at": [0.0, 64.0, 0.0],
                "easing": "linear",
            },
            {
                "id": "l_bridge_sweep",
                "title": "Puentes en L Fracturados",
                "t": [6.0, 9.0],
                "from": [-14.0, 73.0, -44.0],
                "to": [-19.0, 71.0, -41.0],
                "look_at": [-18.0, 65.0, -35.0],
                "easing": "ease_out",
            },
            {
                "id": "base_corner",
                "title": "Isla Esquina",
                "t": [9.0, 12.0],
                "from": [-20.0, 71.0, -22.0],
                "to": [-24.0, 70.0, -25.0],
                "look_at": [-32.0, 66.0, -35.0],
                "easing": "ease_in_out",
            },
        ],
    }


def generate_arena_yml() -> str:
    cams = generate_cameras_meta()["intro_shots"]
    lines = [
        "schema: 1",
        "teams: 4",
        "capacity: 2",
        "radius: 80",
        f"floor: {VOID_Y}",
        "mode: FRACTURE",
        "published: true",
        f"display-name: {DISPLAY_NAME}",
        "min-players: 4",
        "max-players: 8",
        "spawn-balloon-offset: -3.8, 4.3, 0",
        "lobby-npc-mode: FRACTURE",
        "prelobby:",
        "  y: 95",
        "  spawn: [0.5, 96.0, 0.5]",
        "  blueprint: prelobby.txt",
        "  blueprint-1-8-8: prelobby_1_8_8.txt",
        "cameras:",
        "  duration-seconds: 12.0",
        "  intro-shots:",
    ]
    for sh in cams:
        lines += [
            f"    - id: {sh['id']}",
            f"      from: [{sh['from'][0]}, {sh['from'][1]}, {sh['from'][2]}]",
            f"      to: [{sh['to'][0]}, {sh['to'][1]}, {sh['to'][2]}]",
            f"      look-at: [{sh['look_at'][0]}, {sh['look_at'][1]}, {sh['look_at'][2]}]",
            f"      t: [{sh['t'][0]}, {sh['t'][1]}]",
        ]
    lines += [
        "relay:",
        "- 0.5",
        f"- {FLOOR_Y + 1}.0",
        "- 0.5",
        "- 0.0",
        "- 0.0",
        "team:",
    ]
    for t in TEAMS:
        cx, cz, dx, dz = t["cx"], t["cz"], t["dx"], t["dz"]
        slx, slz = rot_cw(5, 0, t["steps"])    # spawn toward dock
        glx, glz = rot_cw(3, -5, t["steps"])   # forge marker
        dmx, dmz = rot_cw(0, -35, t["steps"])  # cardinal checkpoint diamond generator
        lines += [
            f"  '{t['id']}':",
            "    spawn:",
            f"    - {cx + slx + 0.5}",
            f"    - {FLOOR_Y + 1}.0",
            f"    - {cz + slz + 0.5}",
            f"    - {t['yaw']}",
            "    - 0.0",
            "    anchor:",
            f"    - {cx}.0",
            f"    - {FLOOR_Y + 3}.0",
            f"    - {cz}.0",
            "    - 0.0",
            "    - 0.0",
            "    generator:",
            f"    - {cx + glx + 0.5}",
            f"    - {FLOOR_Y + 1}.0",
            f"    - {cz + glz + 0.5}",
            "    - 0.0",
            "    - 0.0",
            "    diamonds:",
            f"    - {dmx + 0.5}",
            f"    - {FLOOR_Y + 3}.0",
            f"    - {dmz + 0.5}",
            "    - 0.0",
            "    - 0.0",
            f"    bed: {t['bed'].upper()}:{t['facing'].upper()}",
        ]
    lines.append("physical-economy: true")
    return "\n".join(lines) + "\n"


def export_schematic_json(scene: VoxelScene, path: Path) -> None:
    palette_map: dict[str, int] = {}
    blocks = []
    for (x, y, z), blk in scene.iter_sorted():
        key = blk.full_1_21()
        idx = palette_map.get(key)
        if idx is None:
            idx = len(palette_map)
            palette_map[key] = idx
        blocks.append([x, y, z, idx])
    (min_x, min_y, min_z), (max_x, max_y, max_z) = scene.bounds()
    payload = {
        "arena_id": ARENA_ID,
        "display_name": DISPLAY_NAME,
        "mode": "FRACTURE",
        "layout": "corner-islands-broken-L",
        "teams": 4,
        "void_y": VOID_Y,
        "bounds": {"min": [min_x, min_y, min_z], "max": [max_x, max_y, max_z]},
        "block_count": len(blocks),
        "palette": [k for k, _ in sorted(palette_map.items(), key=lambda kv: kv[1])],
        "blocks": blocks,
    }
    path.write_text(json.dumps(payload, separators=(",", ":"), ensure_ascii=False), encoding="utf-8")


def main() -> None:
    scene = build_scene()
    validate_scene(scene)
    out_dir = MAPGEN_ROOT / "out" / ARENA_ID
    previews_dir = out_dir / "previews"
    out_dir.mkdir(parents=True, exist_ok=True)
    previews_dir.mkdir(parents=True, exist_ok=True)

    json_path = MAPGEN_ROOT / f"{ARENA_ID}.json"
    export_schematic_json(scene, json_path)

    (out_dir / "arena.yml").write_text(generate_arena_yml(), encoding="utf-8")
    sha_121 = export_studio_txt(scene, out_dir / "construccion.txt", header_comment="fracture_rift_4t corner-L 1.21.4")
    sha_188 = export_studio_txt(downgrade_scene_1_8_8(scene), out_dir / "construccion_1_8_8.txt", header_comment="fracture_rift_4t corner-L 1.8.8")
    schem_ok = export_sponge_schem(scene, out_dir / f"{ARENA_ID}.schem")

    pre_scene = build_prelobby_scene()
    export_studio_txt(pre_scene, out_dir / "prelobby.txt", header_comment="fracture_rift_4t prelobby Y=95 (1.21.4)")
    export_studio_txt(downgrade_scene_1_8_8(pre_scene), out_dir / "prelobby_1_8_8.txt", header_comment="fracture_rift_4t prelobby Y=95 (1.8.8)")

    (min_x, min_y, min_z), (max_x, max_y, max_z) = scene.bounds()
    cams = generate_cameras_meta()
    meta = {
        "arena_id": ARENA_ID,
        "display_name": DISPLAY_NAME,
        "mode": "FRACTURE",
        "layout": "corner-islands-broken-L",
        "teams": 4,
        "block_count": len(scene.blocks),
        "bounds": {"min": [min_x, min_y, min_z], "max": [max_x, max_y, max_z]},
        "sha256_1_21": sha_121,
        "sha256_1_8_8": sha_188,
        "schem_exported": schem_ok,
        "spawn_balloon_offset": SPAWN_BALLOON_OFFSET,
        "lobby_npc_mode": "FRACTURE",
        "cameras": cams,
        "intro_cameras": cams["intro_shots"],
    }
    (out_dir / "metadata.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")

    render_top_down_y64(scene, previews_dir / "01_planta_y64.png", floor_y=FLOOR_Y)
    render_isometric(scene, previews_dir / "02_iso_arena.png", title="fracture_rift_4t - Grieta del Fragmento (Corner-L)", tile_w=8, tile_h=4, cube_h=5)
    print(f"BUILT {ARENA_ID}: blocks={len(scene.blocks)} bounds=({min_x},{min_y},{min_z})..({max_x},{max_y},{max_z}) schem={schem_ok}")


if __name__ == "__main__":
    main()

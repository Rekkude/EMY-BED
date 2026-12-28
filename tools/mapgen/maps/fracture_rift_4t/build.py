#!/usr/bin/env python3
"""Modular map generator for FRACTURE arena: fracture_rift_4t ("Grieta del Fragmento").

Bed-anchored FRACTURE variant (4 teams, physical beds as respawn anchors, no portable-core geometry).

Exports:
- tools/mapgen/fracture_rift_4t.json (schematic block template + config)
- tools/mapgen/out/fracture_rift_4t/{arena.yml, construccion.txt, construccion_1_8_8.txt, metadata.json,
  fracture_rift_4t.schem, previews/01_planta_y64.png, previews/02_iso_arena.png}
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
ISLAND_DIST = 58
ISLAND_R = 10
MONOLITH_TOP_Y = 86
SPAWN_BALLOON_OFFSET = [-3.8, 4.3, 0.0]

# u = direction center -> island; d = island -> center; p = perpendicular (-uz, ux)
TEAMS = [
    {"id": 0, "name": "Rojo", "ux": 0, "uz": 1, "wool": "red_wool", "concrete": "red_concrete", "bed": "red_bed", "facing": "north", "yaw": 180.0},
    {"id": 1, "name": "Azul", "ux": 0, "uz": -1, "wool": "blue_wool", "concrete": "blue_concrete", "bed": "blue_bed", "facing": "south", "yaw": 0.0},
    {"id": 2, "name": "Verde", "ux": -1, "uz": 0, "wool": "green_wool", "concrete": "green_concrete", "bed": "green_bed", "facing": "east", "yaw": 270.0},
    {"id": 3, "name": "Amarillo", "ux": 1, "uz": 0, "wool": "yellow_wool", "concrete": "yellow_concrete", "bed": "yellow_bed", "facing": "west", "yaw": 90.0},
]
for _t in TEAMS:
    _t["cx"] = _t["ux"] * ISLAND_DIST
    _t["cz"] = _t["uz"] * ISLAND_DIST
    _t["dx"] = -_t["ux"]
    _t["dz"] = -_t["uz"]
    _t["px"] = -_t["uz"]
    _t["pz"] = _t["ux"]

FACING_CW = {"north": "east", "east": "south", "south": "west", "west": "north"}
FACE_DIR = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}

def rot_cw(x: int, z: int, steps: int) -> tuple[int, int]:
    for _ in range(steps % 4):
        x, z = -z, x
    return x, z


def set4(scene: VoxelScene, x: int, y: int, z: int, mat: str, props: dict | None = None) -> None:
    """Places a block and its 3 rotational copies around (0, *, 0) (exact 4-quadrant symmetry)."""
    for steps in range(4):
        rx, rz = rot_cw(x, z, steps)
        p = None
        if props:
            p = dict(props)
            if "facing" in p and p["facing"] in FACING_CW:
                f = p["facing"]
                for _ in range(steps):
                    f = FACING_CW[f]
                p["facing"] = f
        scene.set(rx, y, rz, mat, p)


def shash(a: int, b: int, c: int = 0) -> int:
    """Deterministic hash symmetric in a/b and sign-independent (8-fold symmetric under rotation/reflection)."""
    a, b = abs(int(a)), abs(int(b))
    if a > b:
        a, b = b, a
    h = (a * 374761393 + b * 668265263 + c * 2147483647 + 0x9E3779B9) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return (h ^ (h >> 16)) & 0xFFFFFFFF


# ----------------------------------------------------------------------------------------------------------------
# CENTRAL CORE - "Nucleo Agrietado" (radius 20, base at Y=64, floating monolith Y=68..82)
# ----------------------------------------------------------------------------------------------------------------

def build_core(scene: VoxelScene) -> None:
    for x in range(-CORE_R - 1, CORE_R + 2):
        for z in range(-CORE_R - 1, CORE_R + 2):
            d = math.hypot(x, z)
            if d > CORE_R + 0.35:
                continue
            ax, az = abs(x), abs(z)

            # Surface Y=64: deepslate bricks / cobbled deepslate body
            surf = "deepslate_bricks" if (ax + az) % 3 != 1 else "cobbled_deepslate"

            # Lower hull: deeper stepped volcanic hull with pronounced stalactites (deepslate bricks / cobbled deepslate / blackstone)
            depth = 2 + int(round((CORE_R + 0.35 - d) * 0.42)) + (shash(ax, az, 1) % 3) + (3 if d < 9.0 else 0)
            if shash(ax, az, 2) % 7 == 0:
                depth += 4
            depth = max(2, min(16, depth))
            for dy in range(1, depth + 1):
                if dy == 1:
                    mat = "cobbled_deepslate" if shash(ax, az, 3) % 2 else "deepslate_bricks"
                elif dy <= 3:
                    mat = "deepslate_bricks" if shash(ax, az, 4 + dy) % 2 else "cobbled_deepslate"
                elif dy <= 6:
                    mat = "blackstone" if shash(ax, az, 8 + dy) % 3 else "deepslate_bricks"
                else:
                    mat = "blackstone" if shash(ax, az, 12 + dy) % 4 else "cobbled_deepslate"
                scene.set(x, FLOOR_Y - dy, z, mat)

            scene.set(x, FLOOR_Y, z, surf)

    # Veins: crying obsidian + amethyst block (set4 -> exact 4-quadrant symmetry)
    veins = [
        (6, 3, "crying_obsidian"), (7, 3, "crying_obsidian"), (9, 5, "amethyst_block"), (10, 5, "amethyst_block"),
        (15, 5, "crying_obsidian"), (16, 6, "crying_obsidian"), (16, 9, "amethyst_block"), (15, 10, "amethyst_block"),
        (5, 15, "amethyst_block"), (4, 16, "amethyst_block"), (10, 17, "crying_obsidian"), (11, 17, "crying_obsidian"),
        (7, 9, "amethyst_block"), (3, 6, "crying_obsidian"), (17, 13, "crying_obsidian"), (18, 6, "amethyst_block"),
    ]
    for vx, vz, mat in veins:
        set4(scene, vx, FLOOR_Y, vz, mat)

    # Straight 3-block-wide cross fissures (N, S, E, W) over OBSIDIAN / CRYING_OBSIDIAN + symmetric SEA_LANTERN glow
    for r in range(2, CORE_R + 1):
        is_lantern = r in (6, 10, 14, 18)
        for lat in (-1, 0, 1):
            set4(scene, r, FLOOR_Y, lat, "purple_stained_glass")
            if abs(lat) == 1:
                set4(scene, r, FLOOR_Y - 1, lat, "sea_lantern" if is_lantern else "crying_obsidian")
            else:
                set4(scene, r, FLOOR_Y - 1, lat, "sea_lantern" if (r % 4 == 0) else "obsidian")
    # Center cross intersection under relay (keeps (0,65,0) free)
    for x in range(-1, 2):
        for z in range(-1, 2):
            scene.set(x, FLOOR_Y, z, "purple_stained_glass")
            scene.set(x, FLOOR_Y - 1, z, "sea_lantern" if (x == 0 and z == 0) else "obsidian")

    # 4 diagonal generator nodes: stepped QUARTZ_BLOCK + AMETHYST_BLOCK / AMETHYST_CLUSTER
    nx, nz = 12, 12
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            ax, az = nx + dx, nz + dz
            if abs(dx) == 2 or abs(dz) == 2:
                mat = "quartz_block"
            elif dx == 0 and dz == 0:
                mat = "quartz_block"
            else:
                mat = "amethyst_block"
            set4(scene, ax, FLOOR_Y, az, mat)
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            ax, az = nx + dx, nz + dz
            if abs(dx) == 1 and abs(dz) == 1:
                set4(scene, ax, FLOOR_Y + 1, az, "amethyst_cluster", {"facing": "up"})
            elif dx == 0 and dz == 0:
                set4(scene, ax, FLOOR_Y + 1, az, "amethyst_block")
            else:
                set4(scene, ax, FLOOR_Y + 1, az, "quartz_block")
    set4(scene, nx, FLOOR_Y + 2, nz, "amethyst_cluster", {"facing": "up"})

    # Taller, sleeker floating monolith Y=68..86 (center (0,65,0) and (0,66,0) stay clear as relay)
    widths = [1, 1, 2, 2, 3, 3, 3, 2, 2, 2, 2, 2, 1, 1, 1, 1, 1, 0]  # Y=68..85 (k=0..17); Y=86 holds END_ROD tip
    for k, w in enumerate(widths):
        y = 68 + k
        for x in range(-w, w + 1):
            for z in range(-w, w + 1):
                s = abs(x) + abs(z)
                if s > w:
                    continue
                if s == 0:
                    mat = "amethyst_block"
                elif w >= 2 and abs(x) == abs(z):
                    mat = "crying_obsidian" if k % 2 == 0 else "obsidian"
                elif w >= 2 and s == w:
                    mat = "obsidian" if k % 3 != 1 else "crying_obsidian"
                else:
                    mat = "amethyst_block" if k % 2 == 0 else "crying_obsidian"
                scene.set(x, y, z, mat)
    # Vertical END_RODs: sharp spire tip, hanging needle and glowing side sconces
    scene.set(0, MONOLITH_TOP_Y, 0, "end_rod", {"facing": "up"})
    scene.set(0, 67, 0, "end_rod", {"facing": "down"})
    for ry, w in ((71, 2), (76, 2), (81, 1)):
        set4(scene, w + 1, ry, 0, "end_rod", {"facing": "east"})
    # Amethyst clusters jutting cleanly from monolith faces
    for cy, w in ((70, 2), (73, 3), (78, 2), (83, 1)):
        set4(scene, w + 1, cy, 0, "amethyst_cluster", {"facing": "east"})


# ----------------------------------------------------------------------------------------------------------------
# BRIDGES (4 cardinal bridges: core edge r=20 -> island edge r=48)
# ----------------------------------------------------------------------------------------------------------------

RAMP_R = list(range(21, 32))

def ramp_height(r: int) -> int:
    if r <= 23:
        return FLOOR_Y
    if r <= 26:
        return FLOOR_Y + 1
    return FLOOR_Y + 2


def build_bridge(scene: VoxelScene, team: dict) -> None:
    ux, uz, px, pz = team["ux"], team["uz"], team["px"], team["pz"]

    def P(r: int, lat: int) -> tuple[int, int]:
        return ux * r + px * lat, uz * r + pz * lat

    def put(r: int, lat: int, y: int, mat: str, props: dict | None = None) -> None:
        x, z = P(r, lat)
        scene.set(x, y, z, mat, props)

    # --- Initial stepped ramp: r=21..31 rising Y=64 -> 66, DEEPSLATE_BRICKS + AMETHYST_BLOCK ---
    for r in RAMP_R:
        y = ramp_height(r)
        for lat in (-1, 0, 1):
            edge = abs(lat) == 1
            if edge and r in (22, 25, 28, 31):
                mat = "amethyst_block"
            else:
                mat = "deepslate_bricks"
            put(r, lat, y, mat)
            # solid stepped underside so no gap opens from the side
            for yy in range(FLOOR_Y - 1, y):
                put(r, lat, yy, "deepslate_bricks" if (r + abs(lat)) % 2 == 0 else "cobbled_deepslate")

    # --- Checkpoint + taller thicker arch at r=34: chamfered 7x7 / 5x5 core platform, deck at Y=66 ---
    CP_R = 34
    for lr in range(-3, 4):
        for lat in range(-3, 4):
            if abs(lr) + abs(lat) > 4:
                continue
            r = CP_R + lr
            if (abs(lr) == 2 and abs(lat) == 2) or (abs(lr) == 1 and abs(lat) == 1) or (lr == 0 and lat == 0):
                mat = "amethyst_block"
            else:
                mat = "deepslate_bricks"
            put(r, lat, FLOOR_Y + 2, mat)
            put(r, lat, FLOOR_Y + 1, "cobbled_deepslate" if (abs(lr) + abs(lat)) % 2 else "deepslate_bricks")
    for lr in range(-2, 3):
        for lat in range(-2, 3):
            if abs(lr) + abs(lat) <= 2:
                put(CP_R + lr, lat, FLOOR_Y, "amethyst_block" if (lr == 0 and lat == 0) else "deepslate_bricks")
    for lr, lat in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
        put(CP_R + lr, lat, FLOOR_Y - 1, "blackstone")
    put(CP_R, 0, FLOOR_Y - 2, "blackstone")
    put(CP_R, 0, FLOOR_Y - 3, "amethyst_cluster", {"facing": "down"})

    # Taller, thicker arch: obsidian pillars + amethyst heart & peaked lintel at Y=71..72
    for lat in (-2, 2):
        put(CP_R, lat, FLOOR_Y + 3, "obsidian")
        put(CP_R, lat, FLOOR_Y + 4, "obsidian")
        put(CP_R, lat, FLOOR_Y + 5, "amethyst_block")
        put(CP_R, lat, FLOOR_Y + 6, "obsidian")
        put(CP_R, lat, FLOOR_Y + 7, "obsidian")
    for lat in range(-2, 3):
        put(CP_R, lat, FLOOR_Y + 7, "amethyst_block" if lat in (-1, 0, 1) else "obsidian")
    for lat in range(-1, 2):
        put(CP_R, lat, FLOOR_Y + 8, "amethyst_block" if lat == 0 else "obsidian")
    # Decorative side buttresses on arch pillars
    for lat in (-3, 3):
        put(CP_R, lat, FLOOR_Y + 3, "deepslate_bricks")
        put(CP_R, lat, FLOOR_Y + 4, "amethyst_cluster", {"facing": "up"})

    # --- Broken parkour: floating 2x2 / 1x2 pads of DEEPSLATE_TILE_SLAB / DEEPSLATE_BRICKS,
    #     1-block gaps, descending Y=66 -> 65 -> 65 -> 64 ---
    def slab(r: int, lat: int, y: int) -> None:
        put(r, lat, y, "deepslate_tile_slab", {"type": "top"})

    def brick(r: int, lat: int, y: int) -> None:
        put(r, lat, y, "deepslate_bricks")

    # gap r=37
    # pad A: 2x2 at r=38..39, Y=66
    brick(38, -1, 66); slab(38, 0, 66)
    brick(39, -1, 66); slab(39, 0, 66)
    # gap r=40
    # pad B: 1x2 at r=41, Y=65
    slab(41, -1, 65); slab(41, 0, 65)
    # gap r=42
    # pad C: 2x2 at r=43..44, Y=65
    brick(43, -1, 65); slab(43, 0, 65)
    slab(44, -1, 65); brick(44, 0, 65)
    # gap r=45
    # pad D: 1x2 at r=46, Y=64
    slab(46, -1, 64); brick(46, 0, 64)
    # gap r=47 -> island edge at r=48 (Y=64)


# ----------------------------------------------------------------------------------------------------------------
# TEAM ISLANDS (center at 58 blocks, radius 10, bed anchor at center)
# ----------------------------------------------------------------------------------------------------------------

def team_offsets(team: dict) -> dict:
    dx, dz, px, pz = team["dx"], team["dz"], team["px"], team["pz"]
    return {
        "spawn": (dx * 3, dz * 3),
        "forge": (dx * 5 + px * 3, dz * 5 + pz * 3),
        "merchant": (dx * 5 - px * 3, dz * 5 - pz * 3),
        "post": (-int(round(px * 3.8)), -int(round(pz * 3.8))),
    }


def build_island(scene: VoxelScene, team: dict) -> None:
    cx, cz = team["cx"], team["cz"]
    dx, dz, px, pz = team["dx"], team["dz"], team["px"], team["pz"]
    wool, concrete = team["wool"], team["concrete"]

    def S(lx: int, y: int, lz: int, mat: str, props: dict | None = None) -> None:
        scene.set(cx + lx, y, cz + lz, mat, props)

    for lx in range(-ISLAND_R, ISLAND_R + 1):
        for lz in range(-ISLAND_R, ISLAND_R + 1):
            d = math.hypot(lx, lz)
            if d > ISLAND_R + 0.35:
                continue
            ax, az = abs(lx), abs(lz)
            # Deep conical hull: DEEPSLATE_BRICKS / BLACKSTONE
            depth = int(max(1, min(12, round((ISLAND_R + 0.35 - d) * 1.15 + 0.4))))
            for dy in range(1, depth + 1):
                if dy <= 2:
                    mat = "deepslate_bricks" if (ax + az) % 2 == 0 else "cobbled_deepslate"
                elif dy <= 5:
                    mat = "deepslate_bricks" if (ax + az + dy) % 2 == 0 else "blackstone"
                else:
                    mat = "blackstone" if (dy + ax + az) % 3 else "deepslate_bricks"
                S(lx, FLOOR_Y - dy, lz, mat)

            # Surface Y=64
            ang = (math.degrees(math.atan2(lz, lx)) + 360.0) % 360.0
            seg = int(ang // 22.5)  # 16 segments; 90 deg rotation = 4 segments (parity preserved)
            parity = (ax + az) % 2
            if d >= 8.3:
                # Checkered team rim: wool/concrete alternating with WHITE_CONCRETE
                if parity == 0:
                    mat = wool if seg % 2 == 0 else concrete
                else:
                    mat = "white_concrete"
            else:
                mat = "deepslate_bricks" if parity == 0 else "cobbled_deepslate"
                if 3.2 <= d < 4.1 and seg % 4 == 0:
                    mat = "amethyst_block"
            S(lx, FLOOR_Y, lz, mat)

    # 2-level stepped bed pedestal (DEEPSLATE_BRICKS + DEEPSLATE_TILE_SLAB skirt)
    for lx in range(-2, 3):
        for lz in range(-2, 3):
            if abs(lx) + abs(lz) <= 2:
                S(lx, FLOOR_Y + 1, lz, "deepslate_bricks")
            elif abs(lx) + abs(lz) == 3:
                S(lx, FLOOR_Y + 1, lz, "deepslate_tile_slab", {"type": "bottom"})
    # Bed at Y=66: foot at island center (anchor), head toward the core
    S(0, FLOOR_Y + 2, 0, team["bed"], {"part": "foot", "facing": team["facing"]})
    S(dx, FLOOR_Y + 2, dz, team["bed"], {"part": "head", "facing": team["facing"]})

    off = team_offsets(team)
    # Compact vertical forge: STONE_BRICKS / DEEPSLATE_BRICKS with CAMPFIRE / IRON_BARS & GOLD_BLOCK cap above (spawn cell clear)
    flx, flz = off["forge"]
    for ox in range(-1, 2):
        for oz in range(-1, 2):
            if ox == 0 and oz == 0:
                mat = "gold_block"
            elif ox == 0 or oz == 0:
                mat = "stone_bricks"
            else:
                mat = "deepslate_bricks"
            S(flx + ox, FLOOR_Y, flz + oz, mat)
    S(flx - dx, FLOOR_Y + 1, flz - dz, "campfire")
    S(flx + dx, FLOOR_Y + 1, flz + dz, "deepslate_bricks")
    S(flx + dx, FLOOR_Y + 2, flz + dz, "stone_bricks")
    S(flx + dx, FLOOR_Y + 3, flz + dz, "gold_block")
    S(flx + px, FLOOR_Y + 1, flz + pz, "iron_bars")
    S(flx - px, FLOOR_Y + 1, flz - pz, "iron_bars")

    # Merchant stall opposite the forge: DARK_OAK_FENCE posts + pitched DARK_OAK_SLAB/SPRUCE_SLAB roof + barrels & chest counter
    mlx, mlz = off["merchant"]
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
    S(mlx - dx, FLOOR_Y + 2, mlz - dz, "barrel")
    S(mlx - dx + px, FLOOR_Y + 1, mlz - dz + pz, "chest")

    # Balloon anchor post: OAK_FENCE, fully clear, offset -3.8 lateral (real Leash at runtime)
    plx, plz = off["post"]
    S(plx, FLOOR_Y, plz, "dark_oak_wood")
    for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
        S(plx, y, plz, "oak_fence")


def build_scene() -> VoxelScene:
    scene = VoxelScene(ARENA_ID)
    build_core(scene)
    for team in TEAMS:
        build_island(scene, team)
        build_bridge(scene, team)
    return scene


# ----------------------------------------------------------------------------------------------------------------
# VALIDATION
# ----------------------------------------------------------------------------------------------------------------

def validate_scene(scene: VoxelScene) -> None:
    """Asserts the geometric invariants required by Arena.validate() and exact 4-team rotation symmetry."""
    def at(x, y, z):
        return scene.get(int(x), int(y), int(z))

    def is_air(x, y, z):
        return at(x, y, z) is None

    def solid(x, y, z):
        return at(x, y, z) is not None

    # --- Exact 4-quadrant symmetry (canonicalize team palette) ---
    team_color = {}
    for t in TEAMS:
        team_color[t["wool"]] = "TEAM_WOOL"
        team_color[t["concrete"]] = "TEAM_CONCRETE"
        team_color[t["bed"]] = "TEAM_BED"

    def canonical(sc):
        return {coord: (team_color.get(blk.material, blk.material), blk.props) for coord, blk in sc.blocks.items()}

    rotated = scene.transformed(steps_cw=1)
    if canonical(rotated) != canonical(scene):
        only_a = sorted(set(canonical(scene).items()) - set(canonical(rotated).items()))[:5]
        only_b = sorted(set(canonical(rotated).items()) - set(canonical(scene).items()))[:5]
        raise AssertionError(f"Asimetria 4 equipos: {only_a} vs {only_b}")

    (min_x, min_y, min_z), (max_x, max_y, max_z) = scene.bounds()
    if max_y != MONOLITH_TOP_Y:
        raise AssertionError(f"Altura maxima {max_y} != {MONOLITH_TOP_Y}")
    if max(abs(min_x), abs(max_x), abs(min_z), abs(max_z)) > 80:
        raise AssertionError("Escena fuera de radio 80")

    # --- Core ---
    if not (is_air(0, FLOOR_Y + 1, 0) and is_air(0, FLOOR_Y + 2, 0) and solid(0, FLOOR_Y, 0)):
        raise AssertionError("Relevo central invalido en (0,65,0)")
    if at(0, MONOLITH_TOP_Y, 0).material != "end_rod":
        raise AssertionError("Cima del monolito debe ser END_ROD en Y=86")
    if at(0, 67, 0) is None or at(0, 67, 0).material != "end_rod" or at(0, 68, 0) is None:
        raise AssertionError("Monolito flotante mal definido (debe empezar en Y=68 con aguja inferior en Y=67)")
    if solid(0, FLOOR_Y + 1, 20) or not solid(0, FLOOR_Y, 20):
        raise AssertionError("Borde del nucleo invalido en (0,64,20)")
    # No lethal holes on the core surface: every column within r<=19.5 is covered at Y=64 with solid below
    for x in range(-20, 21):
        for z in range(-20, 21):
            if math.hypot(x, z) <= 19.5:
                if not solid(x, FLOOR_Y, z) or not solid(x, FLOOR_Y - 1, z):
                    raise AssertionError(f"Hueco letal en nucleo ({x},{z})")
    glass = sum(1 for (x, y, z), b in scene.blocks.items() if y == FLOOR_Y and b.material == "purple_stained_glass")
    if glass < 80:
        raise AssertionError(f"Canales de fisura insuficientes: {glass}")
    # Generator nodes at diagonals with free amethyst cluster tops
    for sx in (-1, 1):
        for sz in (-1, 1):
            nx, nz = 12 * sx, 12 * sz
            if at(nx, FLOOR_Y, nz).material != "quartz_block" or at(nx, FLOOR_Y + 1, nz).material != "amethyst_block" or at(nx, FLOOR_Y + 2, nz).material != "amethyst_cluster":
                raise AssertionError(f"Nodo generador invalido en ({nx},{nz})")

    # --- Bridges ---
    for t in TEAMS:
        ux, uz, px, pz = t["ux"], t["uz"], t["px"], t["pz"]

        def P(r, lat):
            return ux * r + px * lat, uz * r + pz * lat

        # Ramp: stepped 64 -> 66
        heights = []
        for r in RAMP_R:
            x, z = P(r, 0)
            blk = at(x, ramp_height(r), z)
            if blk is None or blk.material not in ("deepslate_bricks", "amethyst_block", "cobbled_deepslate"):
                raise AssertionError(f"Rampa invalida {t['name']} r={r}")
            heights.append(ramp_height(r))
        if heights[0] != 64 or heights[-1] != 66 or max(heights) != 66:
            raise AssertionError(f"Rampa no sube 64->66 en {t['name']}")
        # Checkpoint 5x5 at r=34 deck Y=66, arch and conical tip
        for lr in range(-2, 3):
            for lat in range(-2, 3):
                x, z = P(34 + lr, lat)
                if not solid(x, 66, z):
                    raise AssertionError(f"Checkpoint incompleto {t['name']} ({lr},{lat})")
        x, z = P(34, 2)
        if at(x, 71, z) is None or at(x, 67, z).material != "obsidian":
            raise AssertionError(f"Arco invalido en {t['name']}")
        x, z = P(34, 0)
        if at(x, 66, z) is None or at(x, 67, z) is not None or at(x, 62, z).material != "blackstone" or at(x, 61, z).material != "amethyst_cluster":
            raise AssertionError(f"Punta conica o paso del arco invalido en {t['name']}")
        # Parkour pads + exact 1-block gaps
        pad_rows = {38: 66, 39: 66, 41: 65, 43: 65, 44: 65, 46: 64}
        for r, y in pad_rows.items():
            cells = [at(P(r, lat)[0], y, P(r, lat)[1]) for lat in (-1, 0)]
            if any(c is None or c.material not in ("deepslate_tile_slab", "deepslate_bricks") for c in cells):
                raise AssertionError(f"Bloque parkour invalido {t['name']} r={r}")
            for lat in (-1, 0):
                x, z = P(r, lat)
                if solid(x, y - 1, z):
                    raise AssertionError(f"Parkour debe flotar {t['name']} r={r}")
        for r in (40, 42, 45, 47):
            for lat in (-2, -1, 0, 1, 2):
                x, z = P(r, lat)
                for y in range(63, 72):
                    if solid(x, y, z):
                        raise AssertionError(f"Hueco de 1 bloque obstruido {t['name']} r={r} lat={lat} y={y}")
        if any(at(P(r, 0)[0], y, P(r, 0)[1]) is not None for r, y in ((40, 65), (42, 65), (45, 65), (47, 64))):
            raise AssertionError(f"Huecos de parkour invalidos en {t['name']}")

    # --- Islands / team markers ---
    for t in TEAMS:
        cx, cz, dx, dz = t["cx"], t["cz"], t["dx"], t["dz"]
        off = team_offsets(t)
        slx, slz = off["spawn"]
        spx, spz = cx + slx, cz + slz
        glx, glz = off["forge"]
        gx, gz = cx + glx, cz + glz
        for label, (bx, bz) in (("spawn", (spx, spz)), ("generator", (gx, gz))):
            if not (is_air(bx, FLOOR_Y + 1, bz) and is_air(bx, FLOOR_Y + 2, bz) and solid(bx, FLOOR_Y, bz)):
                raise AssertionError(f"{label} invalido para {t['name']} en ({bx},{bz})")
        if at(gx, FLOOR_Y, gz).material != "gold_block":
            raise AssertionError(f"Forja debe descansar sobre GOLD_BLOCK: {t['name']}")
        # bed
        foot = at(cx, FLOOR_Y + 2, cz)
        head = at(cx + dx, FLOOR_Y + 2, cz + dz)
        if foot is None or foot.material != t["bed"] or "part=foot" not in foot.props or f"facing={t['facing']}" not in foot.props:
            raise AssertionError(f"Cama (pie) invalida para {t['name']}")
        if head is None or head.material != t["bed"] or "part=head" not in head.props or f"facing={t['facing']}" not in head.props:
            raise AssertionError(f"Cama (cabecera) invalida para {t['name']}")
        if at(cx, FLOOR_Y + 1, cz) is None or at(cx + dx, FLOOR_Y + 1, cz + dz) is None:
            raise AssertionError(f"Pedestal de cama sin soporte para {t['name']}")
        if at(cx, FLOOR_Y + 1, cz).material != "deepslate_bricks":
            raise AssertionError(f"Pedestal de cama debe ser DEEPSLATE_BRICKS: {t['name']}")
        # island edge r=48 present at the bridge landing and radius 10
        if not solid(t["ux"] * 48, FLOOR_Y, t["uz"] * 48):
            raise AssertionError(f"Borde de isla ausente en r=48 para {t['name']}")
        if solid(cx + dx * 11, FLOOR_Y, cz + dz * 11):
            raise AssertionError(f"Isla excede radio 10 en {t['name']}")
        # forge decoration & merchant stall
        fx2, fz2 = cx + glx - dx, cz + glz - dz
        if at(fx2, FLOOR_Y + 1, fz2).material != "campfire":
            raise AssertionError(f"Fogata de forja ausente en {t['name']}")
        mlx, mlz = off["merchant"]
        if not is_air(cx + mlx, FLOOR_Y + 1, cz + mlz) or not is_air(cx + mlx, FLOOR_Y + 2, cz + mlz):
            raise AssertionError(f"Puesto de mercader obstruido en {t['name']}")
        if at(cx + mlx - dx, FLOOR_Y + 1, cz + mlz - dz).material != "barrel":
            raise AssertionError(f"Barriles de mercader ausentes en {t['name']}")
        # balloon post: oak fence 4 high, clear around the spawn
        plx, plz = off["post"]
        px0, pz0 = cx + plx, cz + plz
        for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
            b = at(px0, y, pz0)
            if b is None or b.material != "oak_fence":
                raise AssertionError(f"Poste de globo invalido en {t['name']} y={y}")
        if at(px0, FLOOR_Y, pz0) is None:
            raise AssertionError(f"Poste de globo sin base en {t['name']}")
        if abs(px0 - spx) < 2 and abs(pz0 - spz) < 2:
            raise AssertionError(f"Poste de globo demasiado cerca del spawn en {t['name']}")

    print("VALIDACION_OK simetria_4_cuadrantes=exacta nucleo=ok fisuras=ok monolito_y82=ok puentes=4 parkour=ok islas=4 camas=4 generadores=4 spawns=4 relay=ok")


# ----------------------------------------------------------------------------------------------------------------
# EXPORTS
# ----------------------------------------------------------------------------------------------------------------

def generate_arena_yml() -> str:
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
        off = team_offsets(t)
        sp_x, sp_z = cx + off["spawn"][0] + 0.5, cz + off["spawn"][1] + 0.5
        gen_x, gen_z = cx + off["forge"][0] + 0.5, cz + off["forge"][1] + 0.5
        lines += [
            f"  '{t['id']}':",
            "    spawn:",
            f"    - {sp_x}",
            f"    - {FLOOR_Y + 1}.0",
            f"    - {sp_z}",
            f"    - {t['yaw']}",
            "    - 0.0",
            "    anchor:",
            f"    - {cx}.0",
            f"    - {FLOOR_Y + 2}.0",
            f"    - {cz}.0",
            "    - 0.0",
            "    - 0.0",
            "    generator:",
            f"    - {gen_x}",
            f"    - {FLOOR_Y + 1}.0",
            f"    - {gen_z}",
            "    - 0.0",
            "    - 0.0",
            f"    bed: {t['bed'].upper()}:{t['facing'].upper()}",
        ]
    lines.append("physical-economy: false")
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
    bases = {}
    for t in TEAMS:
        cx, cz, dx, dz = t["cx"], t["cz"], t["dx"], t["dz"]
        off = team_offsets(t)
        bases[t["name"]] = {
            "center": [cx, FLOOR_Y, cz],
            "spawn": [cx + off["spawn"][0] + 0.5, FLOOR_Y + 1, cz + off["spawn"][1] + 0.5, t["yaw"]],
            "bed_foot": [cx, FLOOR_Y + 2, cz, f"{t['bed']}:{t['facing']}"],
            "bed_head": [cx + dx, FLOOR_Y + 2, cz + dz],
            "anchor": [cx, FLOOR_Y + 2, cz],
            "generator": [cx + off["forge"][0] + 0.5, FLOOR_Y + 1, cz + off["forge"][1] + 0.5],
            "merchant_npc": [cx + off["merchant"][0] + 0.5, FLOOR_Y + 1, cz + off["merchant"][1] + 0.5],
            "balloon_post": [cx + off["post"][0], FLOOR_Y + 1, cz + off["post"][1]],
            "checkpoint": [t["ux"] * 34, FLOOR_Y + 3, t["uz"] * 34],
            "balloon_offset": SPAWN_BALLOON_OFFSET,
        }
    payload = {
        "arena_id": ARENA_ID,
        "display_name": DISPLAY_NAME,
        "mode": "FRACTURE",
        "fracture_variant": "bed-anchors",
        "teams": 4,
        "min_players": 4,
        "max_players": 8,
        "spawn_balloon_offset": SPAWN_BALLOON_OFFSET,
        "lobby_npc_mode": "FRACTURE",
        "center": [0, FLOOR_Y, 0],
        "relay": [0.5, FLOOR_Y + 1, 0.5],
        "void_y": VOID_Y,
        "bounds": {"min": [min_x, min_y, min_z], "max": [max_x, max_y, max_z]},
        "block_count": len(blocks),
        "palette": [k for k, _ in sorted(palette_map.items(), key=lambda kv: kv[1])],
        "blocks": blocks,
        "markers": {
            "relay": [0.5, FLOOR_Y + 1, 0.5],
            "monolith": {"base_y": 68, "tip_y": MONOLITH_TOP_Y, "center": [0, 68, 0]},
            "generator_nodes": [[12, FLOOR_Y, 12], [-12, FLOOR_Y, 12], [-12, FLOOR_Y, -12], [12, FLOOR_Y, -12]],
            "bases": bases,
        },
    }
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, separators=(",", ":"), ensure_ascii=False), encoding="utf-8")


def build_prelobby_scene() -> VoxelScene:
    """Floating octagonal thematic FRACTURE prelobby at Y=95 (above the Y=86 monolith tip)."""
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
            # Minimalist low railing on perimeter
            if abs(x) == 5 or abs(z) == 5 or abs(x) + abs(z) == 7:
                if (abs(x) == 5 and abs(z) == 2) or (abs(z) == 5 and abs(x) == 2):
                    pre.set(x, py + 1, z, "amethyst_block")
                    pre.set(x, py + 2, z, "end_rod", {"facing": "up"})
                else:
                    pre.set(x, py + 1, z, "deepslate_brick_wall")
    # Ensure center standing spot (0,96,0) is clear with solid glass under feet
    pre.set(0, py, 0, "purple_stained_glass")
    return pre


def main() -> None:
    scene = build_scene()
    validate_scene(scene)
    out_dir = MAPGEN_ROOT / "out" / ARENA_ID
    previews_dir = out_dir / "previews"
    out_dir.mkdir(parents=True, exist_ok=True)
    previews_dir.mkdir(parents=True, exist_ok=True)

    json_path = MAPGEN_ROOT / f"{ARENA_ID}.json"
    export_schematic_json(scene, json_path)

    arena_yml = generate_arena_yml()
    (out_dir / "arena.yml").write_text(arena_yml, encoding="utf-8")

    sha_121 = export_studio_txt(scene, out_dir / "construccion.txt", header_comment="fracture_rift_4t 1.21.4")
    legacy_scene = downgrade_scene_1_8_8(scene)
    sha_188 = export_studio_txt(legacy_scene, out_dir / "construccion_1_8_8.txt", header_comment="fracture_rift_4t 1.8.8")
    schem_ok = export_sponge_schem(scene, out_dir / f"{ARENA_ID}.schem")

    # Export thematic Y=95 prelobby (1.21.4 & 1.8.8 safe fallback)
    pre_scene = build_prelobby_scene()
    export_studio_txt(pre_scene, out_dir / "prelobby.txt", header_comment="fracture_rift_4t prelobby Y=95 (1.21.4)")
    export_studio_txt(downgrade_scene_1_8_8(pre_scene), out_dir / "prelobby_1_8_8.txt", header_comment="fracture_rift_4t prelobby Y=95 (1.8.8)")

    (min_x, min_y, min_z), (max_x, max_y, max_z) = scene.bounds()
    meta = {
        "arena_id": ARENA_ID,
        "display_name": DISPLAY_NAME,
        "mode": "FRACTURE",
        "fracture_variant": "bed-anchors",
        "teams": 4,
        "block_count": len(scene.blocks),
        "bounds": {"min": [min_x, min_y, min_z], "max": [max_x, max_y, max_z]},
        "sha256_1_21": sha_121,
        "sha256_1_8_8": sha_188,
        "schem_exported": schem_ok,
        "spawn_balloon_offset": SPAWN_BALLOON_OFFSET,
        "lobby_npc_mode": "FRACTURE",
    }
    (out_dir / "metadata.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")

    try:
        render_top_down_y64(scene, previews_dir / "01_planta_y64.png", floor_y=FLOOR_Y)
        render_isometric(scene, previews_dir / "02_iso_arena.png", title="fracture_rift_4t - Grieta del Fragmento (FRACTURE)", tile_w=8, tile_h=4, cube_h=5)
        print(f"PREVIEWS_OK {previews_dir}")
    except Exception as exc:
        print(f"PREVIEWS_WARN {exc}")

    print(f"BUILT {ARENA_ID}: blocks={len(scene.blocks)} bounds=({min_x},{min_y},{min_z})..({max_x},{max_y},{max_z}) schem={schem_ok} json={json_path}")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Generate the EMY-BED 6-team hexagonal CLASSIC SOLO map: hex_citadel_6.

Exact 60-degree symmetry around Mid (0, 120, 0):
- 6 team islands at R=54 (0, 60, 120, 180, 240, 300 deg)
- 6 diamond sub-islands at R=32 (30, 90, 150, 210, 270, 330 deg)
- Open-top central Mid citadel at (0, 120, 0) (no ceiling blocking camera)
- Floating PRELOBBY waiting sanctuary at (0, 168, 0) (outside camera sightlines)

Exports:
- hex_citadel_6.schem (Sponge Schematic v2)
- rx_hex_citadel_6/ (Anvil 1.21.4 world ready for EMY-BED)
- hex_citadel_6.yml (schema 1 arena definition)
- hex_citadel_6_cameras.json (mid_overview + team_island_<color> metadata)
- hex_citadel_6_report.json (symmetry, palette, counts, SHA-256)
"""

from __future__ import annotations

import argparse
import hashlib
import json
import math
import random
import sys
from pathlib import Path
from typing import Dict, List, Tuple

sys.path.insert(0, str(Path(__file__).resolve().parent))

from anvil_writer import write_anvil_world, write_sponge_schem
from palette_188 import validate_block, validate_palette

BlockMap = Dict[Tuple[int, int, int], str]

# Team palette matches ExperienceService.teamName(0..5) exactly
TEAMS = [
    {"id": 0, "name": "Rojo",     "slug": "rojo",     "angle": 0,   "wool": "red_wool",        "clay": "red_terracotta",        "glass": "red_stained_glass",        "carpet": "red_carpet"},
    {"id": 1, "name": "Azul",     "slug": "azul",     "angle": 60,  "wool": "blue_wool",       "clay": "blue_terracotta",       "glass": "blue_stained_glass",       "carpet": "blue_carpet"},
    {"id": 2, "name": "Verde",    "slug": "verde",    "angle": 120, "wool": "lime_wool",       "clay": "lime_terracotta",       "glass": "lime_stained_glass",       "carpet": "lime_carpet"},
    {"id": 3, "name": "Amarillo", "slug": "amarillo", "angle": 180, "wool": "yellow_wool",     "clay": "yellow_terracotta",     "glass": "yellow_stained_glass",     "carpet": "yellow_carpet"},
    {"id": 4, "name": "Aqua",     "slug": "aqua",     "angle": 240, "wool": "cyan_wool",       "clay": "cyan_terracotta",       "glass": "light_blue_stained_glass", "carpet": "cyan_carpet"},
    {"id": 5, "name": "Blanco",   "slug": "blanco",   "angle": 300, "wool": "white_wool",      "clay": "white_terracotta",      "glass": "white_stained_glass",      "carpet": "white_carpet"},
]

SURFACE_Y = 120
MID_RADIUS = 12.0
DIA_DIST = 32.0
DIA_RADIUS = 4.5
TEAM_DIST = 54.0
TEAM_RADIUS = 8.5
PRELOBBY_Y = 168
ARENA_FLOOR = 85
ARENA_RADIUS = 88

# Deterministic RNG for organic rocky noise
RNG = random.Random(20261224)


def _hash_noise(x: int, z: int, seed: int = 17) -> float:
    n = (x * 374761393 + z * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def set_block(blocks: BlockMap, x: int, y: int, z: int, state: str) -> None:
    full = state if state.startswith("minecraft:") else f"minecraft:{state}"
    if full == "minecraft:air":
        blocks.pop((x, y, z), None)
    else:
        blocks[(x, y, z)] = full


def clear_box(blocks: BlockMap, x0: int, y0: int, z0: int, x1: int, y1: int, z1: int) -> None:
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                blocks.pop((x, y, z), None)


def stone_mix(x: int, y: int, z: int) -> str:
    v = _hash_noise(x + y * 3, z - y * 5, 42)
    if v < 0.45:
        return "stone"
    if v < 0.72:
        return "andesite"
    if v < 0.90:
        return "cobblestone"
    if y < SURFACE_Y - 4 and v > 0.96:
        return "coal_ore"
    if y < SURFACE_Y - 5 and v > 0.94:
        return "iron_ore"
    return "mossy_cobblestone"


def floor_mix(x: int, z: int) -> str:
    v = _hash_noise(x, z, 99)
    if v < 0.50:
        return "stone_bricks"
    if v < 0.78:
        return "andesite"
    if v < 0.92:
        return "cracked_stone_bricks"
    return "mossy_stone_bricks"


def build_rock_cone(blocks: BlockMap, cx: int, cz: int, radius: float, depth: int, top_y: int = SURFACE_Y) -> None:
    """Organic tapered rocky cone under a floating island."""
    ir = int(math.ceil(radius)) + 1
    for dx in range(-ir, ir + 1):
        for dz in range(-ir, ir + 1):
            dist = math.sqrt(dx * dx + dz * dz)
            n = _hash_noise(cx + dx, cz + dz, 7) * 1.15
            eff_r = radius + (n - 0.55) * 0.85
            if dist > eff_r:
                continue
            # Tapered depth profile: deepest at center, jagged edges
            frac = max(0.0, 1.0 - dist / max(0.1, eff_r))
            col_depth = max(2, int(round(depth * (frac ** 0.72) + (_hash_noise(cx + dx, cz + dz, 13) - 0.35) * 2.2)))
            for dy in range(1, col_depth + 1):
                y = top_y - dy
                mat = "stone" if dy == 1 and dist < radius * 0.85 else stone_mix(cx + dx, y, cz + dz)
                set_block(blocks, cx + dx, y, cz + dz, mat)


def cardinal_facing(dx: float, dz: float) -> Tuple[str, int, int]:
    """Return cardinal facing string (NORTH/SOUTH/EAST/WEST) and unit (fx, fz)."""
    if abs(dx) >= abs(dz):
        return ("EAST", 1, 0) if dx >= 0 else ("WEST", -1, 0)
    return ("SOUTH", 0, 1) if dz >= 0 else ("NORTH", 0, -1)


def look_at(fx: float, fy: float, fz: float, tx: float, ty: float, tz: float) -> Tuple[float, float]:
    dx, dy, dz = tx - fx, ty - fy, tz - fz
    horiz = max(0.001, math.sqrt(dx * dx + dz * dz))
    yaw = math.degrees(math.atan2(-dx, dz))
    pitch = math.degrees(-math.atan2(dy, horiz))
    return round(yaw, 2), round(max(-90.0, min(90.0, pitch)), 2)


def build_mid(blocks: BlockMap) -> None:
    """Open-top central Hex Citadel plaza (no ceiling blocking diagonal camera)."""
    build_rock_cone(blocks, 0, 0, MID_RADIUS, depth=14, top_y=SURFACE_Y)
    ir = int(math.ceil(MID_RADIUS)) + 1
    for dx in range(-ir, ir + 1):
        for dz in range(-ir, ir + 1):
            d = math.sqrt(dx * dx + dz * dz)
            if d > MID_RADIUS:
                continue
            if d <= 1.6:
                mat = "smooth_sandstone" if (dx != 0 or dz != 0) else "emerald_block"
            elif d <= 3.3:
                mat = "chiseled_stone_bricks" if (abs(dx) == 2 and abs(dz) == 2) else "stone_bricks"
            elif d <= 6.2:
                mat = "sandstone" if (dx + dz) % 2 == 0 else "smooth_sandstone"
            elif d <= MID_RADIUS - 1.2:
                mat = floor_mix(dx, dz)
            else:
                mat = "polished_andesite"
            set_block(blocks, dx, SURFACE_Y, dz, mat)

    # Subtle glowing floor rings around the emerald altar (keeps 3x3 clear at y=121..124)
    for ox, oz in [(2, 0), (-2, 0), (0, 2), (0, -2)]:
        set_block(blocks, ox, SURFACE_Y, oz, "sea_lantern")
    for ox, oz in [(2, 2), (-2, 2), (2, -2), (-2, -2)]:
        set_block(blocks, ox, SURFACE_Y + 1, oz, "stone_brick_slab")

    # 6 radial stone trim paths leading toward each team axis (0, 60, 120, 180, 240, 300)
    for t in TEAMS:
        rad = math.radians(t["angle"])
        ux, uz = math.cos(rad), math.sin(rad)
        for s in range(5, 13):
            px, pz = int(round(ux * s)), int(round(uz * s))
            set_block(blocks, px, SURFACE_Y, pz, t["clay"])
        # Low decorative obelisk stub on perimeter (height 3, never blocks camera!)
        ox, oz = int(round(ux * 9.5)), int(round(uz * 9.5))
        set_block(blocks, ox, SURFACE_Y + 1, oz, "polished_andesite")
        set_block(blocks, ox, SURFACE_Y + 2, oz, "cobblestone_wall")

    # 6 corner lantern pedestals on intermediate axes (30, 90, 150, 210, 270, 330)
    for k in range(6):
        rad = math.radians(30 + k * 60)
        bx, bz = int(round(math.cos(rad) * 10.0)), int(round(math.sin(rad) * 10.0))
        set_block(blocks, bx, SURFACE_Y + 1, bz, "chiseled_stone_bricks")
        set_block(blocks, bx, SURFACE_Y + 2, bz, "sea_lantern")
        set_block(blocks, bx, SURFACE_Y + 3, bz, "stone_brick_slab")

    # 2 low open-top ruined stone arches (max height 4) perpendicular to camera sightline (+X)
    for sign_z in (-1, 1):
        az = sign_z * 7
        for ax in (-2, 2):
            set_block(blocks, ax, SURFACE_Y + 1, az, "stone_bricks")
            set_block(blocks, ax, SURFACE_Y + 2, az, "stone_bricks")
            set_block(blocks, ax, SURFACE_Y + 3, az, "chiseled_stone_bricks")
        for ax in range(-2, 3):
            set_block(blocks, ax, SURFACE_Y + 4, az, "stone_brick_slab")
        set_block(blocks, 0, SURFACE_Y + 4, az, "sea_lantern")


def build_diamond_island(blocks: BlockMap, cx: int, cz: int, idx: int) -> dict:
    """Floating Diamond sub-island on an intermediate hexagonal axis."""
    build_rock_cone(blocks, cx, cz, DIA_RADIUS, depth=10, top_y=SURFACE_Y)
    ir = int(math.ceil(DIA_RADIUS)) + 1
    for dx in range(-ir, ir + 1):
        for dz in range(-ir, ir + 1):
            d = math.sqrt(dx * dx + dz * dz)
            if d > DIA_RADIUS:
                continue
            if dx == 0 and dz == 0:
                mat = "diamond_block"
            elif d <= 1.8:
                mat = "light_blue_stained_glass" if abs(dx) == 1 and abs(dz) == 1 else "quartz_block"
            elif d <= 3.3:
                mat = "polished_diorite" if (dx + dz) % 2 == 0 else "stone_bricks"
            else:
                mat = "polished_andesite"
            set_block(blocks, cx + dx, SURFACE_Y, cz + dz, mat)

    # Diagonal sea lantern sconces on corners (keeps 3x3 center crystal clear)
    for sx, sz in [(2, 2), (-2, 2), (2, -2), (-2, -2)]:
        set_block(blocks, cx + sx, SURFACE_Y, cz + sz, "sea_lantern")
        set_block(blocks, cx + sx, SURFACE_Y + 1, cz + sz, "cobblestone_wall")

    # Small side ruin pillar facing outward away from Mid
    ang = math.atan2(cz, cx)
    px = cx + int(round(math.cos(ang) * 3.5))
    pz = cz + int(round(math.sin(ang) * 3.5))
    set_block(blocks, px, SURFACE_Y + 1, pz, "quartz_pillar")
    set_block(blocks, px, SURFACE_Y + 2, pz, "quartz_pillar")
    set_block(blocks, px, SURFACE_Y + 3, pz, "quartz_slab")

    return {
        "index": idx,
        "x": cx + 0.5,
        "y": float(SURFACE_Y + 1),
        "z": cz + 0.5,
        "block": [cx, SURFACE_Y, cz],
    }


def build_team_island(blocks: BlockMap, team: dict) -> dict:
    """Build a complete, balanced, decorated team island for hex_citadel_6."""
    rad = math.radians(team["angle"])
    ux, uz = math.cos(rad), math.sin(rad)
    ix = int(round(ux * TEAM_DIST))
    iz = int(round(uz * TEAM_DIST))

    # Tapered organic rocky base (depth 12)
    build_rock_cone(blocks, ix, iz, TEAM_RADIUS, depth=12, top_y=SURFACE_Y)

    ir = int(math.ceil(TEAM_RADIUS)) + 1
    for dx in range(-ir, ir + 1):
        for dz in range(-ir, ir + 1):
            d = math.sqrt(dx * dx + dz * dz)
            if d > TEAM_RADIUS:
                continue
            if d <= 1.2:
                mat = "iron_block" if (dx == 0 and dz == 0) else "gold_block"
            elif d <= 3.8:
                mat = floor_mix(ix + dx, iz + dz)
            elif d <= TEAM_RADIUS - 1.5:
                mat = team["clay"] if (abs(dx) + abs(dz)) % 4 == 0 else "stone_bricks"
            else:
                mat = team["wool"] if (dx + dz) % 2 == 0 else "polished_andesite"
            set_block(blocks, ix + dx, SURFACE_Y, iz + dz, mat)

    # Guarantee flat solid flooring & clear headroom for RecodexPlugin.spawnIslandNpcs():
    # TIENDA spawns at spawn + (+3, 0, 0), MEJORAS at spawn + (-3, 0, 0)
    shop_x, shop_z = ix + 3, iz
    upg_x, upg_z = ix - 3, iz
    for nx, nz in [(shop_x, shop_z), (upg_x, upg_z)]:
        for ox in (-1, 0, 1):
            for oz in (-1, 0, 1):
                set_block(blocks, nx + ox, SURFACE_Y, nz + oz, "polished_andesite" if (ox or oz) else "quartz_block")
        clear_box(blocks, nx - 1, SURFACE_Y + 1, nz - 1, nx + 1, SURFACE_Y + 3, nz + 1)
    # Subtle pedestal carpet markers on flanks (not blocking feet)
    set_block(blocks, shop_x, SURFACE_Y, shop_z, "emerald_block")
    set_block(blocks, upg_x, SURFACE_Y, upg_z, "diamond_block")

    # Bed placement: ~5 blocks toward Mid, cardinal facing toward Mid
    to_mid_x, to_mid_z = -ux, -uz
    bed_facing, fx, fz = cardinal_facing(to_mid_x, to_mid_z)
    foot_x = ix + int(round(to_mid_x * 4.6))
    foot_z = iz + int(round(to_mid_z * 4.6))
    head_x = foot_x + fx
    head_z = foot_z + fz

    # Ensure solid platform under bed + 5x5 clear fighting/defense perimeter
    for ox in range(-2, 3):
        for oz in range(-2, 3):
            set_block(blocks, foot_x + ox, SURFACE_Y, foot_z + oz, "stone_bricks")
            clear_box(blocks, foot_x + ox, SURFACE_Y + 1, foot_z + oz, foot_x + ox, SURFACE_Y + 3, foot_z + oz)
    # Ensure head block also sits on solid stone with headroom
    set_block(blocks, head_x, SURFACE_Y, head_z, team["wool"])
    set_block(blocks, foot_x, SURFACE_Y, foot_z, team["wool"])
    set_block(blocks, head_x, SURFACE_Y + 1, head_z, f"red_bed[facing={bed_facing.lower()},part=head,occupied=false]")
    set_block(blocks, foot_x, SURFACE_Y + 1, foot_z, f"red_bed[facing={bed_facing.lower()},part=foot,occupied=false]")

    # Clear 3x3 around spawn/generator
    clear_box(blocks, ix - 1, SURFACE_Y + 1, iz - 1, ix + 1, SURFACE_Y + 4, iz + 1)

    # Decorative back bastion & lighting pushed radially OUTWARD behind the spawn
    # (never obstructing spawn, NPCs, bed, or sightline to Mid)
    bx = ix + int(round(ux * 6.2))
    bz = iz + int(round(uz * 6.2))
    # Side vector perpendicular to radial axis
    px, pz = -uz, ux
    for s in (-2, -1, 0, 1, 2):
        wx = bx + int(round(px * s))
        wz = bz + int(round(pz * s))
        set_block(blocks, wx, SURFACE_Y, wz, "polished_andesite")
        if abs(s) == 2:
            set_block(blocks, wx, SURFACE_Y + 1, wz, "stone_bricks")
            set_block(blocks, wx, SURFACE_Y + 2, wz, "stone_bricks")
            set_block(blocks, wx, SURFACE_Y + 3, wz, team["wool"])
            set_block(blocks, wx, SURFACE_Y + 4, wz, "sea_lantern")
            set_block(blocks, wx, SURFACE_Y + 5, wz, "stone_brick_slab")
        elif abs(s) == 1:
            set_block(blocks, wx, SURFACE_Y + 1, wz, team["clay"])
            set_block(blocks, wx, SURFACE_Y + 2, wz, team["glass"])
            set_block(blocks, wx, SURFACE_Y + 4, wz, "stone_brick_slab")
        else:
            set_block(blocks, wx, SURFACE_Y + 4, wz, team["wool"])
            set_block(blocks, wx, SURFACE_Y + 5, wz, "stone_brick_slab")

    # Small recessed sea lanterns along island rim
    for ang_off in (-40, 40):
        lr = math.radians(team["angle"] + ang_off)
        lx = ix + int(round(math.cos(lr) * 6.0))
        lz = iz + int(round(math.sin(lr) * 6.0))
        if (lx, lz) not in {(shop_x, shop_z), (upg_x, upg_z), (foot_x, foot_z), (head_x, head_z)}:
            set_block(blocks, lx, SURFACE_Y, lz, "sea_lantern")

    # Chest & Ender Chest tucked neatly behind spawn (far from NPCs & bed)
    ch_x = ix + int(round(ux * 4.2 + px * 1.6))
    ch_z = iz + int(round(uz * 4.2 + pz * 1.6))
    ec_x = ix + int(round(ux * 4.2 - px * 1.6))
    ec_z = iz + int(round(uz * 4.2 - pz * 1.6))
    set_block(blocks, ch_x, SURFACE_Y, ch_z, "stone_bricks")
    set_block(blocks, ch_x, SURFACE_Y + 1, ch_z, "chest")
    set_block(blocks, ec_x, SURFACE_Y, ec_z, "stone_bricks")
    set_block(blocks, ec_x, SURFACE_Y + 1, ec_z, "ender_chest")

    # Short starter causeway stub (3 blocks) extending toward Mid (gap left for bridging!)
    for step in range(9, 12):
        sx = ix + int(round(to_mid_x * step))
        sz = iz + int(round(to_mid_z * step))
        set_block(blocks, sx, SURFACE_Y, sz, "stone_bricks")
        set_block(blocks, sx + int(round(px)), SURFACE_Y, sz + int(round(pz)), "stone_brick_slab")
        set_block(blocks, sx - int(round(px)), SURFACE_Y, sz - int(round(pz)), "stone_brick_slab")

    spawn_yaw, _ = look_at(ix + 0.5, SURFACE_Y + 1.0, iz + 0.5, 0.5, SURFACE_Y + 1.0, 0.5)

    return {
        "team": team,
        "center": [ix, SURFACE_Y, iz],
        "spawn": [ix + 0.5, float(SURFACE_Y + 1), iz + 0.5, spawn_yaw, 0.0],
        "anchor": [float(foot_x), float(SURFACE_Y + 1), float(foot_z), 0.0, 0.0],
        "generator": [ix + 0.5, float(SURFACE_Y + 1), iz + 0.5, 0.0, 0.0],
        "bed_facing": bed_facing,
        "bed_foot": [foot_x, SURFACE_Y + 1, foot_z],
        "bed_head": [head_x, SURFACE_Y + 1, head_z],
        "shop_npc": [shop_x + 0.5, float(SURFACE_Y + 1), shop_z + 0.5],
        "upgrades_npc": [upg_x + 0.5, float(SURFACE_Y + 1), upg_z + 0.5],
    }


def build_prelobby(blocks: BlockMap) -> dict:
    """Floating PRELOBBY waiting sanctuary at (0, 168, 0), above all camera sightlines."""
    r = 10.0
    for dx in range(-11, 12):
        for dz in range(-11, 12):
            d = math.sqrt(dx * dx + dz * dz)
            if d > r:
                continue
            if d <= 2.2:
                mat = "chiseled_quartz_block"
            elif d <= 5.0:
                mat = "quartz_block" if (dx + dz) % 2 == 0 else "white_stained_glass"
            elif d <= 7.8:
                mat = "polished_diorite"
            elif d <= 9.0:
                # Hexagonal team color ring
                ang = (math.degrees(math.atan2(dz, dx)) + 360.0) % 360.0
                idx = int(((ang + 30.0) % 360.0) // 60.0)
                mat = TEAMS[idx]["glass"]
            else:
                mat = "quartz_block"
            set_block(blocks, dx, PRELOBBY_Y, dz, mat)
            # Outer balustrade
            if 8.9 <= d <= r:
                set_block(blocks, dx, PRELOBBY_Y + 1, dz, "quartz_slab")
                if abs(dx) == 0 or abs(dz) == 0 or (abs(dx) == abs(dz)):
                    set_block(blocks, dx, PRELOBBY_Y + 1, dz, "sea_lantern")
                    set_block(blocks, dx, PRELOBBY_Y + 2, dz, "quartz_slab")
    return {"x": 0.5, "y": float(PRELOBBY_Y + 1), "z": 0.5}


def generate_arena_yaml(teams_data: List[dict], diamonds_data: List[dict]) -> str:
    lines = [
        "schema: 1",
        'display-name: "Aurelia"',
        "teams: 6",
        "capacity: 1",
        f"radius: {ARENA_RADIUS}",
        f"floor: {ARENA_FLOOR}",
        "mode: CLASSIC",
        "published: true",
        "physical-economy: true",
        "relay:",
        "- 0.5",
        f"- {float(SURFACE_Y + 1)}",
        "- 0.5",
        "- 0.0",
        "- 0.0",
        "team:",
    ]
    for i, td in enumerate(teams_data):
        dd = diamonds_data[i]
        lines.append(f"  '{i}':")
        lines.append("    spawn:")
        for v in td["spawn"]:
            lines.append(f"    - {v}")
        lines.append("    anchor:")
        for v in td["anchor"]:
            lines.append(f"    - {v}")
        lines.append("    generator:")
        for v in td["generator"]:
            lines.append(f"    - {v}")
        lines.append(f"    bed: RED_BED:{td['bed_facing']}")
        lines.append("    diamonds:")
        lines.append(f"    - {dd['x']}")
        lines.append(f"    - {dd['y']}")
        lines.append(f"    - {dd['z']}")
        lines.append("    - 0.0")
        lines.append("    - 0.0")
    return "\n".join(lines) + "\n"


def generate_cameras_json(teams_data: List[dict]) -> dict:
    mid_cam = (20.0 + 0.5, float(SURFACE_Y + 1) + 11.5, 0.5)
    mid_yaw, mid_pitch = look_at(mid_cam[0], mid_cam[1], mid_cam[2], 0.5, float(SURFACE_Y + 1), 0.5)
    cams = [{
        "id": "mid_overview",
        "label": "Mid",
        "x": mid_cam[0],
        "y": mid_cam[1],
        "z": mid_cam[2],
        "yaw": mid_yaw,
        "pitch": mid_pitch,
    }]
    for td in teams_data:
        sp = td["spawn"]
        dx, dz = sp[0] - 0.5, sp[2] - 0.5
        ln = max(1.0, math.sqrt(dx * dx + dz * dz))
        cx = sp[0] + (dx / ln) * 8.5
        cz = sp[2] + (dz / ln) * 8.5
        cy = sp[1] + 9.0
        yaw, pitch = look_at(cx, cy, cz, sp[0], sp[1], sp[2])
        cams.append({
            "id": f"team_island_{td['team']['slug']}",
            "plugin_id": f"team_island_{td['team']['id']}",
            "label": f"Isla {td['team']['name']}",
            "x": round(cx, 2),
            "y": round(cy, 2),
            "z": round(cz, 2),
            "yaw": yaw,
            "pitch": pitch,
        })
    return {"arena": "hex_citadel_6", "cameras": cams}


def verify_geometry(blocks: BlockMap, teams_data: List[dict], diamonds_data: List[dict]) -> dict:
    """Validate beds, NPC clearance, block whitelist, and rotational symmetry."""
    # 1. Whitelist check
    palette = validate_palette(list(set(blocks.values())))

    # 2. Bed & NPC checks
    for td in teams_data:
        fx, fy, fz = td["bed_foot"]
        hx, hy, hz = td["bed_head"]
        if (fx, fy, fz) not in blocks or "part=foot" not in blocks[(fx, fy, fz)]:
            raise AssertionError(f"Team {td['team']['name']}: missing bed FOOT at {(fx, fy, fz)}")
        if (hx, hy, hz) not in blocks or "part=head" not in blocks[(hx, hy, hz)]:
            raise AssertionError(f"Team {td['team']['name']}: missing bed HEAD at {(hx, hy, hz)}")
        if (fx, fy - 1, fz) not in blocks or (hx, hy - 1, hz) not in blocks:
            raise AssertionError(f"Team {td['team']['name']}: bed lacks solid block underneath")
        for label, pos in [("TIENDA", td["shop_npc"]), ("MEJORAS", td["upgrades_npc"])]:
            bx, by, bz = int(math.floor(pos[0])), int(math.floor(pos[1])), int(math.floor(pos[2]))
            if (bx, by - 1, bz) not in blocks:
                raise AssertionError(f"Team {td['team']['name']}: {label} lacks solid floor")
            if (bx, by, bz) in blocks or (bx, by + 1, bz) in blocks:
                raise AssertionError(f"Team {td['team']['name']}: {label} obstructed at {(bx, by, bz)}")

    # 3. Distance symmetry check
    mid_dists = []
    dia_dists = []
    adj_dists = []
    opp_dists = []
    for i, td in enumerate(teams_data):
        sx, _, sz = td["spawn"][0], td["spawn"][1], td["spawn"][2]
        mid_dists.append(round(math.hypot(sx - 0.5, sz - 0.5), 2))
        nd = min(math.hypot(sx - dd["x"], sz - dd["z"]) for dd in diamonds_data)
        dia_dists.append(round(nd, 2))
        nxt = teams_data[(i + 1) % 6]["spawn"]
        adj_dists.append(round(math.hypot(sx - nxt[0], sz - nxt[2]), 2))
        opp = teams_data[(i + 3) % 6]["spawn"]
        opp_dists.append(round(math.hypot(sx - opp[0], sz - opp[2]), 2))

    max_mid_spread = round(max(mid_dists) - min(mid_dists), 2)
    max_dia_spread = round(max(dia_dists) - min(dia_dists), 2)
    if max_mid_spread > 1.5 or max_dia_spread > 1.5:
        raise AssertionError(f"Symmetry violation: mid_spread={max_mid_spread}, dia_spread={max_dia_spread}")

    return {
        "palette_count": len(palette),
        "palette": palette,
        "total_blocks": len(blocks),
        "symmetry": {
            "mid_distances": mid_dists,
            "mid_spread": max_mid_spread,
            "nearest_diamond_distances": dia_dists,
            "diamond_spread": max_dia_spread,
            "adjacent_team_distances": adj_dists,
            "opposite_team_distances": opp_dists,
        },
    }


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--out", required=True, help="Output directory for generated artifacts")
    ap.add_argument("--template-level-dat", default="", help="Optional template level.dat from existing 1.21.4 void world")
    args = ap.parse_args()

    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=True)

    blocks: BlockMap = {}
    build_mid(blocks)
    diamonds_data = [
        build_diamond_island(
            blocks,
            int(round(math.cos(math.radians(30 + k * 60)) * DIA_DIST)),
            int(round(math.sin(math.radians(30 + k * 60)) * DIA_DIST)),
            k,
        )
        for k in range(6)
    ]
    teams_data = [build_team_island(blocks, team) for team in TEAMS]
    prelobby = build_prelobby(blocks)

    stats = verify_geometry(blocks, teams_data, diamonds_data)

    # Export Anvil world
    world_dir = out / "rx_hex_citadel_6"
    tpl = Path(args.template_level_dat) if args.template_level_dat else None
    anvil_info = write_anvil_world(blocks, world_dir, "rx_hex_citadel_6", spawn=(0, PRELOBBY_Y + 1, 0), template_level_dat=tpl)

    # Export Sponge Schematic v2 (.schem)
    schem_path = out / "hex_citadel_6.schem"
    schem_info = write_sponge_schem(blocks, schem_path, origin=(0, SURFACE_Y, 0))

    # Export Arena YAML & cameras metadata
    yml_path = out / "hex_citadel_6.yml"
    yml_path.write_text(generate_arena_yaml(teams_data, diamonds_data), encoding="utf-8")

    cam_path = out / "hex_citadel_6_cameras.json"
    cams = generate_cameras_json(teams_data)
    cam_path.write_text(json.dumps(cams, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    report = {
        "arena": "hex_citadel_6",
        "mode": "CLASSIC",
        "teams": 6,
        "capacity": 1,
        "prelobby": prelobby,
        "verify": stats,
        "anvil": anvil_info,
        "schematic": schem_info,
        "sha256": {
            "hex_citadel_6.schem": sha256_file(schem_path),
            "hex_citadel_6.yml": sha256_file(yml_path),
            "hex_citadel_6_cameras.json": sha256_file(cam_path),
        },
        "mid_camera_pitch": cams["cameras"][0]["pitch"],
    }
    report_path = out / "hex_citadel_6_report.json"
    report_path.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    print(f"GENERATED hex_citadel_6 -> {out}")
    print(f"  Blocks: {stats['total_blocks']} | Palette (1.8.8-clean): {stats['palette_count']}")
    print(f"  Symmetry mid spread: {stats['symmetry']['mid_spread']} | diamond spread: {stats['symmetry']['diamond_spread']}")
    print(f"  mid_overview pitch: {report['mid_camera_pitch']} deg")
    print(f"  Anvil: {anvil_info['regions']} regions, {anvil_info['chunks']} chunks")
    print(f"  Schem: {schem_info['width']}x{schem_info['height']}x{schem_info['length']} ({schem_info['size_bytes']} B)")
    print(f"  SHA-256 (.schem): {report['sha256']['hex_citadel_6.schem']}")
    print(f"  SHA-256 (.yml):   {report['sha256']['hex_citadel_6.yml']}")


if __name__ == "__main__":
    main()

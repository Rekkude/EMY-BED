#!/usr/bin/env python3
"""Modular map generator for BLITZ arena: blitz_casino_4t ("Casino All-In").

Follows AGENTS.md tools/mapgen/ pipeline and exports:
- tools/mapgen/blitz_casino_4t.json (schematic block template + config)
- tools/mapgen/out/blitz_casino_4t/{arena.yml, construccion.txt, construccion_1_8_8.txt, metadata.json, blitz_casino_4t.schem, previews/*.png}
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

ARENA_ID = "blitz_casino_4t"
FLOOR_Y = 64
VOID_Y = 38

TEAMS = [
    {"id": 0, "name": "Rojo", "cx": 0, "cz": 60, "dx": 0, "dz": -1, "wool": "red_wool", "bed": "red_bed", "facing": "north", "yaw": 180.0},
    {"id": 1, "name": "Azul", "cx": 0, "cz": -60, "dx": 0, "dz": 1, "wool": "blue_wool", "bed": "blue_bed", "facing": "south", "yaw": 0.0},
    {"id": 2, "name": "Verde", "cx": -60, "cz": 0, "dx": 1, "dz": 0, "wool": "green_wool", "bed": "green_bed", "facing": "east", "yaw": 270.0},
    {"id": 3, "name": "Amarillo", "cx": 60, "cz": 0, "dx": -1, "dz": 0, "wool": "yellow_wool", "bed": "yellow_bed", "facing": "west", "yaw": 90.0},
]


def build_center_table(scene: VoxelScene) -> None:
    """Builds the 44-block diameter roulette/poker table + Dealer Pavilion at (0, 64, 0)."""
    R = 22
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            d = math.hypot(x, z)
            if d > R + 0.35:
                continue
            # Tapered underside (dark_oak / stone / deepslate)
            depth = int(max(1, min(7, round((R - d) * 0.45 + 1.5))))
            for dy in range(1, depth):
                if dy == 1:
                    mat = "dark_oak_planks" if d > 17.5 else "stone"
                elif dy <= 3:
                    mat = "cobblestone" if (x + z) % 3 == 0 else "stone_bricks"
                else:
                    mat = "gray_concrete"
                scene.set(x, FLOOR_Y - dy, z, mat)

            # Top surface Y=64
            ang = (math.degrees(math.atan2(z, x)) + 360.0) % 360.0
            sector = int(ang // 15.0)
            if d >= 19.0:
                # Outer dark oak rim with gold inlays and glowing lamps
                if abs(x) <= 1 or abs(z) <= 1:
                    scene.set(x, FLOOR_Y, z, "gold_block")
                elif sector % 6 == 0 and d >= 20.5:
                    scene.set(x, FLOOR_Y, z, "glowstone")
                elif int(round(d)) == 20 and (x + z) % 3 == 0:
                    scene.set(x, FLOOR_Y, z, "redstone_lamp")
                elif (x + z) % 2 == 0 and d >= 21.0:
                    scene.set(x, FLOOR_Y, z, "gold_block")
                else:
                    scene.set(x, FLOOR_Y, z, "dark_oak_wood")
            elif d >= 15.0:
                # Roulette alternating red / black ring with gold trim
                if int(round(d)) == 15 or int(round(d)) == 18:
                    scene.set(x, FLOOR_Y, z, "gold_block" if sector % 2 == 0 else "dark_oak_planks")
                else:
                    scene.set(x, FLOOR_Y, z, "red_wool" if sector % 2 == 0 else "black_wool")
            else:
                # Classic casino green felt
                scene.set(x, FLOOR_Y, z, "green_wool")
                if 13.8 <= d < 15.0:
                    scene.set(x, FLOOR_Y + 1, z, "red_carpet" if sector % 2 == 0 else "black_carpet")

    # 4 cardinal entrance gold/red runners on the table edge (connecting bridges)
    for dx, dz in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        px, pz = -dz, dx
        for r in range(15, 23):
            cx, cz = dx * r, dz * r
            scene.set(cx, FLOOR_Y, cz, "red_wool")
            scene.set(cx + px, FLOOR_Y, cz + pz, "gold_block")
            scene.set(cx - px, FLOOR_Y, cz - pz, "gold_block")

    # 4 small diagonal betting pedestals
    for sx in (-10, 10):
        for sz in (-10, 10):
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    if abs(dx) == 2 and abs(dz) == 2:
                        continue
                    scene.set(sx + dx, FLOOR_Y, sz + dz, "blue_wool" if abs(dx) + abs(dz) <= 2 else "quartz_block")
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    scene.set(sx + dx, FLOOR_Y + 1, sz + dz, "gold_block" if (dx == 0 or dz == 0) else "smooth_quartz")
            scene.set(sx, FLOOR_Y + 2, sz, "gold_block")
            scene.set(sx, FLOOR_Y + 3, sz, "sea_lantern")

    # 4 subtle dice inlays on the green felt
    for dx, dz in ((0, 11), (0, -11), (11, 0), (-11, 0)):
        scene.set(dx, FLOOR_Y, dz, "quartz_block")
        scene.set(dx, FLOOR_Y + 1, dz, "white_carpet")

    # Central Pavilion ("El Pabellón del Crupier", R=5, Y=64..79)
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = math.hypot(x, z)
            if d <= 5.5:
                scene.set(x, FLOOR_Y, z, "dark_oak_planks" if d > 3.5 else "gold_block")

    # Horseshoe gold counter around Crupier (0, 65, 0)
    for x in range(-2, 3):
        for z in range(-2, 3):
            if abs(x) == 2 or abs(z) == 2:
                if z == 2 and x == 0:
                    continue  # open front side
                scene.set(x, FLOOR_Y + 1, z, "gold_block")
    scene.set(0, FLOOR_Y + 1, -2, "chest", {"facing": "south"})

    # 8 nether brick columns around gazebo (R=4.8)
    for i in range(8):
        ang = math.radians(i * 45 + 22.5)
        cx = int(round(math.cos(ang) * 4.8))
        cz = int(round(math.sin(ang) * 4.8))
        for y in range(FLOOR_Y + 1, FLOOR_Y + 7):
            mat = "nether_bricks" if y in (FLOOR_Y + 1, FLOOR_Y + 6) else "nether_brick_fence"
            scene.set(cx, y, cz, mat)

    # Gold cornice ring at Y=70 & domed copper/gold roof Y=71..74 (spire up to Y=78)
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = math.hypot(x, z)
            if 4.2 <= d <= 5.8:
                scene.set(x, FLOOR_Y + 6, z, "gold_block")
            if d <= 5.6:
                scene.set(x, FLOOR_Y + 7, z, "cut_copper" if d < 4.8 else "dark_oak_planks")
            if d <= 4.3:
                scene.set(x, FLOOR_Y + 8, z, "gold_block" if int(round(d)) == 4 else "dark_oak_wood")
            if d <= 3.0:
                scene.set(x, FLOOR_Y + 9, z, "cut_copper")
            if d <= 1.8:
                scene.set(x, FLOOR_Y + 10, z, "gold_block")
    scene.set(0, FLOOR_Y + 11, 0, "glowstone")
    for y in range(FLOOR_Y + 12, FLOOR_Y + 15):
        scene.set(0, y, 0, "gold_block" if y == FLOOR_Y + 12 else "end_rod")
    scene.set(0, FLOOR_Y + 15, 0, "sea_lantern")


def build_base_island(scene: VoxelScene, team: dict) -> None:
    """Builds a 22-block diameter giant poker-chip island."""
    cx, cz = team["cx"], team["cz"]
    dx, dz = team["dx"], team["dz"]
    px, pz = -dz, dx
    wool = team["wool"]
    R = 11

    for lx in range(-R, R + 1):
        for lz in range(-R, R + 1):
            d = math.hypot(lx, lz)
            if d > R + 0.25:
                continue
            x, z = cx + lx, cz + lz
            # Rounded poker-chip body underside
            depth = int(max(2, min(5, round((R - d) * 0.4 + 2))))
            for dy in range(1, depth):
                scene.set(x, FLOOR_Y - dy, z, "quartz_block" if dy == 1 and d > 8.5 else "stone_bricks" if dy <= 2 else "gray_concrete")

            # Checkered chip rim in team color + white quartz
            ang = (math.degrees(math.atan2(lz, lx)) + 360.0) % 360.0
            seg = int(ang // 30.0)
            if d >= 8.2:
                scene.set(x, FLOOR_Y, z, wool if seg % 2 == 0 else "quartz_block")
            else:
                scene.set(x, FLOOR_Y, z, wool if (abs(lx) + abs(lz)) % 3 != 0 else "smooth_quartz")

    # Elevated bed pedestal at center of island (Y=65..66)
    for lx in range(-2, 3):
        for lz in range(-2, 3):
            scene.set(cx + lx, FLOOR_Y + 1, cz + lz, "gold_block" if abs(lx) <= 1 and abs(lz) <= 1 else "oak_planks")
    # Bed at Y=66 (head facing away from center? or toward table)
    head_x, head_z = cx, cz
    foot_x, foot_z = cx - dx, cz - dz
    scene.set(head_x, FLOOR_Y + 2, head_z, team["bed"], {"part": "head", "facing": team["facing"]})
    scene.set(foot_x, FLOOR_Y + 2, foot_z, team["bed"], {"part": "foot", "facing": team["facing"]})

    # Golden forge / generator integrated in front toward center
    fx, fz = cx + dx * 5 + px * 3, cz + dz * 5 + pz * 3
    for ox in range(-1, 2):
        for oz in range(-1, 2):
            scene.set(fx + ox, FLOOR_Y, fz + oz, "gold_block" if ox == 0 and oz == 0 else "stone_bricks")
    scene.set(fx, FLOOR_Y + 1, fz, "gold_block")
    scene.set(fx, FLOOR_Y + 2, fz, "glowstone")

    # Shopkeeper platform beside generator (opposite side)
    sx, sz = cx + dx * 5 - px * 3, cz + dz * 5 - pz * 3
    scene.set(sx, FLOOR_Y, sz, "dark_oak_planks")
    scene.set(sx + px, FLOOR_Y, sz + pz, "dark_oak_planks")

    # Balloon anchor post offset (-3.8, 4.3, 0) rotated into island local frame
    ax = cx - int(round(px * 4)) - int(round(dx * 3))
    az = cz - int(round(pz * 4)) - int(round(dz * 3))
    scene.set(ax, FLOOR_Y, az, "dark_oak_wood")
    for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
        scene.set(ax, y, az, "oak_fence")
    # Floating mini golden chip balloon ornament above post (matching visual render)
    bx, by, bz = ax, FLOOR_Y + 6, az
    for ox in (-1, 0, 1):
        for oy in (0, 1, 2):
            for oz in (-1, 0, 1):
                if abs(ox) + abs(oz) == 2 and oy != 1:
                    continue
                scene.set(bx + ox, by + oy, bz + oz, "gold_block" if oy >= 1 and (ox == 0 or oz == 0) else wool)
    scene.set(bx, by + 3, bz, "gold_block")


def build_fragmented_bridge(scene: VoxelScene, team: dict) -> None:
    """Builds ~38-block broken parkour bridge with poker-chip checkpoint connecting base rim (R=49) to table rim (R=22)."""
    dx, dz = team["dx"], team["dz"]
    px, pz = -dz, dx
    wool = team["wool"]

    def place_from_center(r: int, lat: int, y: int, mat: str, props: dict | None = None) -> None:
        # r measured from origin (0,0) toward team island (sign inverted vs dx/dz)
        x = -dx * r + px * lat
        z = -dz * r + pz * lat
        scene.set(x, y, z, mat, props)

    # Initial ramp off base island (r=49 down to r=43): 3-wide red carpet + gold
    for r in range(43, 50):
        place_from_center(r, 0, FLOOR_Y, "red_wool")
        place_from_center(r, 1, FLOOR_Y, "gold_block")
        place_from_center(r, -1, FLOOR_Y, "gold_block")
        if r % 2 == 0:
            place_from_center(r, 0, FLOOR_Y + 1, "red_carpet")

    # Broken segment 1 (r=41..36): 1- and 2-block gaps, floating 1x2 / 2x2 steps
    # r=41 (gap at 42)
    place_from_center(41, 0, FLOOR_Y, "gold_block")
    place_from_center(41, 1, FLOOR_Y, "oak_planks")
    # r=39..38 (gap at 40)
    place_from_center(39, -1, FLOOR_Y, "red_wool")
    place_from_center(38, -1, FLOOR_Y, "gold_block")
    place_from_center(38, 0, FLOOR_Y, "oak_planks")
    # r=36 (gap at 37)
    place_from_center(36, 0, FLOOR_Y, "smooth_stone_slab", {"type": "top"})
    place_from_center(36, 1, FLOOR_Y, "smooth_stone_slab", {"type": "top"})

    # Mid checkpoint poker-chip platform at r=32 (diameter 6 -> R=3)
    for lr in range(-3, 4):
        for lat in range(-3, 4):
            d = math.hypot(lr, lat)
            if d <= 3.1:
                place_from_center(32 + lr, lat, FLOOR_Y - 1, "stone_bricks")
                place_from_center(32 + lr, lat, FLOOR_Y, wool if d < 2.2 else "quartz_block")
    # Mini stone/oak shelter canopy over checkpoint
    for lr in (-2, 2):
        for lat in (-2, 2):
            for oy in range(1, 4):
                place_from_center(32 + lr, lat, FLOOR_Y + oy, "oak_fence" if oy < 3 else "stone_bricks")
    for lr in range(-2, 3):
        for lat in range(-2, 3):
            place_from_center(32 + lr, lat, FLOOR_Y + 4, "oak_slab", {"type": "bottom"})
    place_from_center(32, 0, FLOOR_Y + 4, "glowstone")

    # Broken segment 2 (r=27..23): slabs & narrow jumps toward table rim (r=22)
    place_from_center(27, 0, FLOOR_Y, "gold_block")
    place_from_center(27, -1, FLOOR_Y, "red_wool")
    # r=25 (gap at 26)
    place_from_center(25, 0, FLOOR_Y, "smooth_stone_slab", {"type": "top"})
    place_from_center(25, 1, FLOOR_Y, "oak_planks")
    # r=23 (gap at 24)
    place_from_center(23, 0, FLOOR_Y, "gold_block")


def build_scene() -> VoxelScene:
    scene = VoxelScene(ARENA_ID)
    build_center_table(scene)
    for team in TEAMS:
        build_base_island(scene, team)
        build_fragmented_bridge(scene, team)
    return scene


def generate_arena_yml() -> str:
    lines = [
        "schema: 1",
        "teams: 4",
        "capacity: 2",
        "radius: 80",
        f"floor: {VOID_Y}",
        "mode: BLITZ",
        "published: true",
        "min-players: 4",
        "max-players: 8",
        "bed-lives: 3",
        "gold-bank: true",
        "spawn-balloon-offset: -3.8, 4.3, 0",
        "lobby-npc-mode: BLITZ",
        "bank-hologram: '&6&lBANCA / APUESTAS · BLITZ'",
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
        px, pz = -dz, dx
        sp_x, sp_z = cx + dx * 3 + 0.5, cz + dz * 3 + 0.5
        gen_x, gen_z = cx + dx * 5 + px * 3 + 0.5, cz + dz * 5 + pz * 3 + 0.5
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
    payload = {
        "arena_id": ARENA_ID,
        "display_name": "Casino All-In",
        "mode": "BLITZ",
        "teams": 4,
        "min_players": 4,
        "max_players": 8,
        "bed_lives": 3,
        "gold_bank": True,
        "spawn_balloon_offset": [-3.8, 4.3, 0],
        "lobby_npc_mode": "BLITZ",
        "center": [0, FLOOR_Y, 0],
        "void_y": VOID_Y,
        "bounds": {"min": [min_x, min_y, min_z], "max": [max_x, max_y, max_z]},
        "block_count": len(blocks),
        "palette": [k for k, _ in sorted(palette_map.items(), key=lambda kv: kv[1])],
        "blocks": blocks,
        "markers": {
            "crupier_npc": [0.5, FLOOR_Y + 1, 0.5],
            "bank_hologram": [0.5, 75.0, 0.5, "&6&lBANCA / APUESTAS · BLITZ"],
            "bases": {
                t["name"]: {
                    "center": [t["cx"], FLOOR_Y, t["cz"]],
                    "bed": [t["cx"], FLOOR_Y + 2, t["cz"], f"{t['bed']}:{t['facing']}"],
                    "balloon_offset": [-3.8, 4.3, 0],
                }
                for t in TEAMS
            },
        },
    }
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, separators=(",", ":"), ensure_ascii=False), encoding="utf-8")


def main() -> None:
    scene = build_scene()
    out_dir = MAPGEN_ROOT / "out" / ARENA_ID
    previews_dir = out_dir / "previews"
    out_dir.mkdir(parents=True, exist_ok=True)
    previews_dir.mkdir(parents=True, exist_ok=True)

    json_path = MAPGEN_ROOT / f"{ARENA_ID}.json"
    export_schematic_json(scene, json_path)

    arena_yml = generate_arena_yml()
    (out_dir / "arena.yml").write_text(arena_yml, encoding="utf-8")

    sha_121 = export_studio_txt(scene, out_dir / "construccion.txt", header_comment="blitz_casino_4t 1.21.4")
    legacy_scene = downgrade_scene_1_8_8(scene)
    sha_188 = export_studio_txt(legacy_scene, out_dir / "construccion_1_8_8.txt", header_comment="blitz_casino_4t 1.8.8")
    schem_ok = export_sponge_schem(scene, out_dir / f"{ARENA_ID}.schem")

    (min_x, min_y, min_z), (max_x, max_y, max_z) = scene.bounds()
    meta = {
        "arena_id": ARENA_ID,
        "display_name": "Casino All-In",
        "mode": "BLITZ",
        "teams": 4,
        "block_count": len(scene.blocks),
        "bounds": {"min": [min_x, min_y, min_z], "max": [max_x, max_y, max_z]},
        "sha256_1_21": sha_121,
        "sha256_1_8_8": sha_188,
        "schem_exported": schem_ok,
        "bed_lives": 3,
        "gold_bank": True,
        "spawn_balloon_offset": [-3.8, 4.3, 0],
        "lobby_npc_mode": "BLITZ",
    }
    (out_dir / "metadata.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")

    # Render preview PNGs
    try:
        render_top_down_y64(scene, previews_dir / "01_planta_y64.png", floor_y=FLOOR_Y)
        render_isometric(scene, previews_dir / "02_iso_arena.png", title="blitz_casino_4t - Casino All-In (BLITZ)", tile_w=8, tile_h=4, cube_h=5)
        print(f"PREVIEWS_OK {previews_dir}")
    except Exception as exc:
        print(f"PREVIEWS_WARN {exc}")

    print(f"BUILT {ARENA_ID}: blocks={len(scene.blocks)} bounds=({min_x},{min_y},{min_z})..({max_x},{max_y},{max_z}) schem={schem_ok} json={json_path}")


if __name__ == "__main__":
    main()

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
    {"id": 0, "name": "Rojo", "cx": 0, "cz": 60, "dx": 0, "dz": -1, "wool": "red_wool", "concrete": "red_concrete", "bed": "red_bed", "facing": "north", "yaw": 180.0},
    {"id": 1, "name": "Azul", "cx": 0, "cz": -60, "dx": 0, "dz": 1, "wool": "blue_wool", "concrete": "blue_concrete", "bed": "blue_bed", "facing": "south", "yaw": 0.0},
    {"id": 2, "name": "Verde", "cx": -60, "cz": 0, "dx": 1, "dz": 0, "wool": "green_wool", "concrete": "green_concrete", "bed": "green_bed", "facing": "east", "yaw": 270.0},
    {"id": 3, "name": "Amarillo", "cx": 60, "cz": 0, "dx": -1, "dz": 0, "wool": "yellow_wool", "concrete": "yellow_concrete", "bed": "yellow_bed", "facing": "west", "yaw": 90.0},
]

FACING_BY_VEC = {(0, -1): "north", (0, 1): "south", (1, 0): "east", (-1, 0): "west"}


def build_center_table(scene: VoxelScene) -> None:
    """Builds the 44-block diameter roulette/poker table + Dealer Pavilion at (0, 64, 0)."""
    R = 22
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            d = math.hypot(x, z)
            if d > R + 0.35:
                continue
            # Tapered underside hull: stone bricks / deepslate bricks with dark oak log beams
            depth = int(max(1, min(7, round((R - d) * 0.45 + 1.5))))
            for dy in range(1, depth):
                if dy == 1 and d > 17.5:
                    if abs(z) <= 1:
                        blk, bprops = "dark_oak_log", {"axis": "x"}
                    elif abs(x) <= 1:
                        blk, bprops = "dark_oak_log", {"axis": "z"}
                    else:
                        blk, bprops = "dark_oak_planks", None
                    scene.set(x, FLOOR_Y - dy, z, blk, bprops)
                elif dy == 1:
                    scene.set(x, FLOOR_Y - dy, z, "stone_bricks")
                elif dy <= 3:
                    scene.set(x, FLOOR_Y - dy, z, "deepslate_bricks" if (x + z) % 2 else "stone_bricks")
                else:
                    scene.set(x, FLOOR_Y - dy, z, "deepslate_bricks" if (x + z) % 2 == 0 else "stone_bricks")

            # Top surface Y=64
            ang = (math.degrees(math.atan2(z, x)) + 360.0) % 360.0
            sector = int(ang // 15.0)
            if d >= 19.0:
                # Outer dark oak rim with gold inlays and glowing lamps
                if abs(x) <= 1 or abs(z) <= 1:
                    scene.set(x, FLOOR_Y, z, "gold_block")
                elif sector % 6 == 0 and d >= 20.5:
                    scene.set(x, FLOOR_Y, z, "sea_lantern")
                elif int(round(d)) == 20 and sector % 2 == 0:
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
                    scene.set(sx + dx, FLOOR_Y, sz + dz, "lapis_block" if abs(dx) + abs(dz) <= 2 else "quartz_block")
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

    # 4-way symmetric horseshoe gold counter with barrel storage around Crupier (0, 65, 0)
    for x in range(-2, 3):
        for z in range(-2, 3):
            if abs(x) == 2 or abs(z) == 2:
                if x == 0 or z == 0:
                    continue  # 4 cardinal openings (accessible counter aisles, 4-fold symmetry)
                scene.set(x, FLOOR_Y + 1, z, "barrel" if abs(x) == 2 and abs(z) == 2 else "gold_block")

    # 8 nether brick columns around gazebo (R=4.8)
    for i in range(8):
        ang = math.radians(i * 45 + 22.5)
        cx = int(round(math.cos(ang) * 4.8))
        cz = int(round(math.sin(ang) * 4.8))
        for y in range(FLOOR_Y + 1, FLOOR_Y + 7):
            mat = "nether_bricks" if y in (FLOOR_Y + 1, FLOOR_Y + 6) else "nether_brick_fence"
            scene.set(cx, y, cz, mat)

    # Gold cornice ring at Y=70 & domed copper/dark prismarine/gold roof Y=71..80
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = math.hypot(x, z)
            if 4.2 <= d <= 5.8:
                scene.set(x, FLOOR_Y + 6, z, "gold_block")
            if d <= 5.6:
                scene.set(x, FLOOR_Y + 7, z, "cut_copper" if d < 4.8 else "dark_oak_planks")
            if d <= 4.3:
                scene.set(x, FLOOR_Y + 8, z, "gold_block" if int(round(d)) == 4 else "dark_prismarine")
            if d <= 3.0:
                scene.set(x, FLOOR_Y + 9, z, "cut_copper")
            if d <= 1.8:
                scene.set(x, FLOOR_Y + 10, z, "gold_block")
    scene.set(0, FLOOR_Y + 11, 0, "glowstone")
    for y in range(FLOOR_Y + 12, FLOOR_Y + 15):
        scene.set(0, y, 0, "gold_block" if y == FLOOR_Y + 12 else "end_rod")
    scene.set(0, FLOOR_Y + 16, 0, "sea_lantern")  # cuspide / altura maxima Y=80


def build_base_island(scene: VoxelScene, team: dict) -> None:
    """Builds a 22-block diameter giant poker-chip island."""
    cx, cz = team["cx"], team["cz"]
    dx, dz = team["dx"], team["dz"]
    px, pz = -dz, dx
    wool = team["wool"]
    concrete = team["concrete"]
    R = 11

    for lx in range(-R, R + 1):
        for lz in range(-R, R + 1):
            d = math.hypot(lx, lz)
            if d > R + 0.25:
                continue
            x, z = cx + lx, cz + lz
            # Rounded poker-chip body underside: stone bricks + deepslate bricks
            depth = int(max(2, min(5, round((R - d) * 0.4 + 2))))
            for dy in range(1, depth):
                if dy == 1 and d > 8.5:
                    scene.set(x, FLOOR_Y - dy, z, "quartz_block")
                elif dy <= 2:
                    scene.set(x, FLOOR_Y - dy, z, "stone_bricks")
                else:
                    scene.set(x, FLOOR_Y - dy, z, "deepslate_bricks")

            # Checkered chip rim alternating team color + quartz / white concrete
            ang = (math.degrees(math.atan2(lz, lx)) + 360.0) % 360.0
            seg = int(ang // 22.5)  # 16 segments: 90-degree rotation = 4 segments (preserves parity)
            if d >= 8.2:
                if seg % 2 == 0:
                    mat = wool if (lx + lz) % 2 == 0 else concrete
                else:
                    mat = "quartz_block" if (lx + lz) % 2 == 0 else "white_concrete"
                scene.set(x, FLOOR_Y, z, mat)
            else:
                scene.set(x, FLOOR_Y, z, wool if (abs(lx) + abs(lz)) % 3 != 0 else "smooth_quartz")

    # Elevated bed pedestal at center of island (Y=65; bed at Y=66)
    for lx in range(-2, 3):
        for lz in range(-2, 3):
            scene.set(cx + lx, FLOOR_Y + 1, cz + lz,
                      "gold_block" if abs(lx) <= 1 and abs(lz) <= 1 else "dark_oak_planks")
    # Arena anchor = bed FOOT at the island center; HEAD points one block toward the mesa.
    scene.set(cx, FLOOR_Y + 2, cz, team["bed"], {"part": "foot", "facing": team["facing"]})
    scene.set(cx + dx, FLOOR_Y + 2, cz + dz, team["bed"], {"part": "head", "facing": team["facing"]})

    # Forge / gold generator in front-lateral of the bed toward the center.
    # IMPORTANT: the arena generator marker (fx, 65, fz) must stay AIR (valid() checks it).
    fx, fz = cx + dx * 5 + px * 3, cz + dz * 5 + pz * 3
    for ox in range(-1, 2):
        for oz in range(-1, 2):
            if ox == 0 and oz == 0:
                mat = "gold_block"
            elif ox == 0 or oz == 0:
                mat = "iron_block"
            else:
                mat = "stone_bricks"
            scene.set(fx + ox, FLOOR_Y, fz + oz, mat)
    scene.set(fx - dx, FLOOR_Y + 1, fz - dz, "campfire")
    scene.set(fx + dx, FLOOR_Y + 1, fz + dz, "gold_block")
    scene.set(fx + px, FLOOR_Y + 1, fz + pz, "iron_bars")
    scene.set(fx - px, FLOOR_Y + 1, fz - pz, "iron_bars")

    # Merchant platform beside the bed pedestal (opposite side of the generator) with barrels/crates.
    sx, sz = cx + dx * 5 - px * 3, cz + dz * 5 - pz * 3
    scene.set(sx, FLOOR_Y, sz, "dark_oak_planks")
    scene.set(sx + px, FLOOR_Y, sz + pz, "dark_oak_planks")
    scene.set(sx - dx, FLOOR_Y + 1, sz - dz, "barrel")
    scene.set(sx - dx + px, FLOOR_Y + 1, sz - dz + pz, "barrel")
    scene.set(sx - dx - dx, FLOOR_Y, sz - dz - dz, "oak_planks")

    # Balloon anchor post offset 3.8 blocks laterally from the bed (rounded to 4 in block grid).
    ax = cx - int(round(px * 3.8))
    az = cz - int(round(pz * 3.8))
    scene.set(ax, FLOOR_Y, az, "dark_oak_wood")
    for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
        scene.set(ax, y, az, "oak_fence")
    # Floating mini golden chip balloon ornament above post (runtime rope/leash is handled by the plugin)
    bx, by, bz = ax, FLOOR_Y + 6, az
    for ox in (-1, 0, 1):
        for oy in (0, 1, 2):
            for oz in (-1, 0, 1):
                if abs(ox) + abs(oz) == 2 and oy != 1:
                    continue
                scene.set(bx + ox, by + oy, bz + oz, "gold_block" if oy >= 1 and (ox == 0 or oz == 0) else wool)
    scene.set(bx, by + 3, bz, "gold_block")


def build_fragmented_bridge(scene: VoxelScene, team: dict) -> None:
    """Builds a broken parkour bridge with a poker-chip checkpoint between base rim (R=49) and table rim (R=22)."""
    dx, dz = team["dx"], team["dz"]
    px, pz = -dz, dx
    wool = team["wool"]

    def place_from_center(r: int, lat: int, y: int, mat: str, props: dict | None = None) -> None:
        # r measured from origin (0,0) toward team island (sign inverted vs dx/dz)
        x = -dx * r + px * lat
        z = -dz * r + pz * lat
        scene.set(x, y, z, mat, props)

    def deck(r0: int, r1: int) -> None:
        """3-wide start deck: red carpet on dark oak planks, gold block trim."""
        for r in range(r0, r1 + 1):
            place_from_center(r, 0, FLOOR_Y, "dark_oak_planks")
            place_from_center(r, 0, FLOOR_Y + 1, "red_carpet")
            place_from_center(r, 1, FLOOR_Y, "gold_block")
            place_from_center(r, -1, FLOOR_Y, "gold_block")

    # Start decks at both ends: table edge (r=23..30) and island edge (r=44..49).
    deck(23, 30)
    deck(44, 49)

    # Mid checkpoint poker-chip platform centered at r=35 (diameter 6 -> R=3, spans r=32..38).
    cp = 35
    for lr in range(-3, 4):
        for lat in range(-3, 4):
            d = math.hypot(lr, lat)
            if d <= 3.1:
                place_from_center(cp + lr, lat, FLOOR_Y - 1, "stone_bricks")
                rim = "quartz_block" if (lr + lat) % 2 == 0 else "white_concrete"
                place_from_center(cp + lr, lat, FLOOR_Y, wool if d < 2.2 else rim)
    # Chest (checkpoint reward) at the center of the chip platform over a gold block base.
    place_from_center(cp, 0, FLOOR_Y + 1, "chest", {"facing": FACING_BY_VEC[(dx, dz)]})
    # Mini wooden gazebo: 4 dark oak posts + oak slab roof with gold trim and glowstone center.
    for lr in (-2, 2):
        for lat in (-2, 2):
            for oy in range(1, 4):
                place_from_center(cp + lr, lat, FLOOR_Y + oy, "dark_oak_fence")
    for lr in range(-2, 3):
        for lat in range(-2, 3):
            place_from_center(cp + lr, lat, FLOOR_Y + 4, "oak_slab", {"type": "bottom"})
    for lr, lat in ((-2, 0), (2, 0), (0, -2), (0, 2)):
        place_from_center(cp + lr, lat, FLOOR_Y + 4, "gold_block")
    place_from_center(cp, 0, FLOOR_Y + 4, "glowstone")

    # Broken segment between checkpoint edge (r=38) and island deck (r=44): 1-block gaps only.
    # gap r=39 -> floating 2x2 step at r=40
    for lat in (-1, 0):
        place_from_center(40, lat, FLOOR_Y, "smooth_stone_slab" if lat == -1 else "oak_planks", {"type": "top"} if lat == -1 else None)
    # gap r=41 -> floating 2x2 step at r=42 (gold corner)
    for lat in (0, 1):
        if lat == 1:
            place_from_center(42, lat, FLOOR_Y, "gold_block")
        else:
            place_from_center(42, lat, FLOOR_Y, "oak_planks")
    place_from_center(42, -1, FLOOR_Y, "dark_oak_slab", {"type": "top"})
    # gap r=43, then island deck at r=44


def build_scene() -> VoxelScene:
    scene = VoxelScene(ARENA_ID)
    build_center_table(scene)
    for team in TEAMS:
        build_base_island(scene, team)
        build_fragmented_bridge(scene, team)
    return scene


def validate_scene(scene: VoxelScene) -> None:
    """Asserts the geometric invariants required by Arena.validate() and 4-team rotation symmetry."""
    def at(x, y, z):
        return scene.get(int(x), int(y), int(z))

    def is_air(x, y, z):
        return at(x, y, z) is None

    # Exact 4-quadrant symmetry: rotating 90 degrees clockwise must reproduce the same scene
    # once each team's own palette (wool / concrete / bed) is canonicalized to a generic team slot.
    team_color = {}
    for t in TEAMS:
        team_color[t["wool"]] = "TEAM_WOOL"
        team_color[t["concrete"]] = "TEAM_CONCRETE"
        team_color[t["bed"]] = "TEAM_BED"

    def canonical(sc: VoxelScene) -> dict:
        return {coord: (team_color.get(blk.material, blk.material), blk.props) for coord, blk in sc.blocks.items()}

    rotated = scene.transformed(steps_cw=1)
    if canonical(rotated) != canonical(scene):
        only_a = sorted(set(canonical(scene).items()) - set(canonical(rotated).items()))[:5]
        only_b = sorted(set(canonical(rotated).items()) - set(canonical(scene).items()))[:5]
        raise AssertionError(f"Asimetria 4 equipos: {only_a} vs {only_b}")

    # Relay / Crupier position (0, 65, 0) must be free and stand on a solid block.
    if not (is_air(0, FLOOR_Y + 1, 0) and is_air(0, FLOOR_Y + 2, 0) and at(0, FLOOR_Y, 0) is not None):
        raise AssertionError("Relevo central invalido en (0,65,0)")

    for t in TEAMS:
        cx, cz, dx, dz = t["cx"], t["cz"], t["dx"], t["dz"]
        px, pz = -dz, dx
        spawn = (cx + dx * 3, cz + dz * 3)
        gen = (cx + dx * 5 + px * 3, cz + dz * 5 + pz * 3)
        for label, (bx, bz) in (("spawn", spawn), ("generator", gen)):
            if not (is_air(bx, FLOOR_Y + 1, bz) and is_air(bx, FLOOR_Y + 2, bz) and at(bx, FLOOR_Y, bz) is not None):
                raise AssertionError(f"{label} invalido para {t['name']} en ({bx},{bz})")
        foot = at(cx, FLOOR_Y + 2, cz)
        head = at(cx + dx, FLOOR_Y + 2, cz + dz)
        if foot is None or foot.material != t["bed"] or "part=foot" not in foot.props or f"facing={t['facing']}" not in foot.props:
            raise AssertionError(f"Cama (pie) invalida para {t['name']}")
        if head is None or head.material != t["bed"] or "part=head" not in head.props or f"facing={t['facing']}" not in head.props:
            raise AssertionError(f"Cama (cabecera) invalida para {t['name']}")
        foot_below = at(cx, FLOOR_Y + 1, cz)
        head_below = at(cx + dx, FLOOR_Y + 1, cz + dz)
        if foot_below is None or head_below is None:
            raise AssertionError(f"Pedestal de cama sin soporte para {t['name']}")
    print("VALIDACION_OK simetria_4_cuadrantes=exacta camas=4 generadores=4 spawns=4 relay=ok")


def generate_arena_yml() -> str:
    lines = [
        "schema: 1",
        "teams: 4",
        "capacity: 2",
        "radius: 80",
        f"floor: {VOID_Y}",
        "mode: BLITZ",
        "published: true",
        "display-name: Casino All-In",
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
                    "spawn": [t["cx"] + t["dx"] * 3 + 0.5, FLOOR_Y + 1, t["cz"] + t["dz"] * 3 + 0.5, t["yaw"]],
                    "bed_foot": [t["cx"], FLOOR_Y + 2, t["cz"], f"{t['bed']}:{t['facing']}"],
                    "bed_head": [t["cx"] + t["dx"], FLOOR_Y + 2, t["cz"] + t["dz"]],
                    "generator": [
                        t["cx"] + t["dx"] * 5 - t["dz"] * 3 + 0.5,
                        FLOOR_Y + 1,
                        t["cz"] + t["dz"] * 5 + t["dx"] * 3 + 0.5,
                    ],
                    "merchant_npc": [
                        t["cx"] + t["dx"] * 5 + t["dz"] * 3 + 0.5,
                        FLOOR_Y + 1,
                        t["cz"] + t["dz"] * 5 - t["dx"] * 3 + 0.5,
                    ],
                    "checkpoint_chest": [
                        -t["dx"] * 35 + 0.5,
                        FLOOR_Y + 1,
                        -t["dz"] * 35 + 0.5,
                    ],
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
    validate_scene(scene)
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

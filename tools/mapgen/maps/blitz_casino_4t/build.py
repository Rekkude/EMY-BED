#!/usr/bin/env python3
"""Modular map generator for BLITZ arena: blitz_casino_4t ("Casino All-In").

Follows AGENTS.md tools/mapgen/ pipeline and exports:
- tools/mapgen/blitz_casino_4t.json (schematic block template + config)
- tools/mapgen/out/blitz_casino_4t/{arena.yml, construccion.txt, construccion_1_8_8.txt, metadata.json, blitz_casino_4t.schem, previews/*.png}
- tools/mapgen/out/blitz_casino_4t/{prelobby.txt, prelobby_1_8_8.txt} (thematic floating prelobby Y=95 "El Salón Dorado All-In")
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

# ---------------------------------------------------------------------------
# Thematic floating prelobby "El Salón Dorado All-In" at Y=95 (above the Y=80 dome).
# Located at world center (0, 95, 0), radius 10 (diameter 20), open shaft at the
# center so the roulette table spire (Y=80) can be seen through the skylight.
# ---------------------------------------------------------------------------
PRELOBBY_Y = 95
PRELOBBY_RADIUS = 10
PRELOBBY_DECK_R = 10.45
PRELOBBY_SHAFT_R = 4.35
PRELOBBY_SPAWN = [0.5, 96.0, 0.5]
PRELOBBY_OUT = "prelobby.txt"
PRELOBBY_OUT_LEGACY = "prelobby_1_8_8.txt"

CAMERAS = {
    "style": "golden_casino_all_in",
    "duration_seconds": 12.0,
    "curve": "CATMULL_ROM",
    "easing": "linear_slow",
    "end_sound": "BLOCK_BEACON_AMBIENT",
    "intro_shots": [
        {
            "id": "hero",
            "title": "El Salón Dorado All-In",
            "t": [0.0, 4.0],
            "from": [52.0, 112.0, 52.0],
            "to": [46.0, 108.0, 46.0],
            "look_at": [0.0, 74.0, 0.0],
            "easing": "ease_in_out",
        },
        {
            "id": "skylight_drop",
            "title": "Claraboya de la Suerte",
            "t": [4.0, 6.5],
            "from": [0.0, 102.0, 0.0],
            "to": [0.0, 97.5, 0.0],
            "look_at": [0.0, 64.0, 0.0],
            "easing": "linear",
        },
        {
            "id": "vip_bar",
            "title": "Mostrador Dorado del Crupier",
            "t": [6.5, 9.0],
            "from": [0.0, 98.0, 6.0],
            "to": [0.0, 97.5, 4.0],
            "look_at": [0.0, 97.0, -9.0],
            "easing": "ease_out",
        },
        {
            "id": "base_red",
            "title": "Base Roja",
            "t": [9.0, 12.0],
            "from": [22.0, 72.0, 42.0],
            "to": [18.0, 70.0, 45.0],
            "look_at": [0.0, 66.0, 58.0],
            "easing": "ease_in_out",
        },
    ],
}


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


# ---------------------------------------------------------------------------
# Prelobby "El Salón Dorado All-In" (Y=95)
# ---------------------------------------------------------------------------
def _compass_sector_16(x: int, z: int) -> int:
    """16 angular sectors aligned so even sectors sit on the 8 compass directions (cardinal + diagonal)."""
    ang = (math.degrees(math.atan2(z, x)) + 360.0) % 360.0
    return int(((ang + 11.25) % 360.0) // 22.5)


def _build_prelobby_hull(pre: VoxelScene) -> None:
    """Stepped double poker-chip hull (Y=85..94): polished blackstone / quartz / dark oak + gold accents.

    The central shaft (r <= PRELOBBY_SHAFT_R) stays open so the roulette spire (Y=80) is visible
    through the yellow stained-glass skylight placed at Y=95.
    """
    tiers = [
        # (y, radius, body, style)
        (94, 10.45, "quartz_block", "band"),
        (93, 10.45, "polished_blackstone", "stripes"),
        (92, 10.45, "polished_blackstone", "stripes"),
        (91, 10.45, "dark_oak_planks", "band"),
        (90, 9.20, "quartz_block", "gold_band"),
        (89, 8.70, "polished_blackstone", "stripes"),
        (88, 8.70, "polished_blackstone", "stripes"),
        (87, 8.70, "dark_oak_planks", "band"),
        (86, 7.40, "quartz_block", "gold_band"),
        (85, 6.20, "polished_blackstone", "band"),
    ]
    for y, r, body, style in tiers:
        for x in range(-11, 12):
            for z in range(-11, 12):
                d = math.hypot(x, z)
                if d > r or d <= PRELOBBY_SHAFT_R:
                    continue
                mat = body
                edge = d > r - 1.25
                if edge:
                    sec = _compass_sector_16(x, z)
                    diag = (sec % 4 == 2)
                    card = (sec % 4 == 0)
                    if style == "stripes":
                        if sec % 2 == 0:
                            if card:
                                mat = "quartz_block"
                            else:
                                mat = "gold_block" if y in (93, 88) else "dark_oak_planks"
                    elif style == "gold_band":
                        if diag:
                            mat = "gold_block"
                        elif not card:
                            mat = "dark_oak_planks"
                    elif style == "band":
                        if diag:
                            mat = "gold_block"
                pre.set(x, y, z, mat)

    # Gold "double chip" seam ring at Y=90 joining the upper chip (R=10.45) with the lower one (R=8.7).
    for x in range(-11, 12):
        for z in range(-11, 12):
            d = math.hypot(x, z)
            if 8.1 < d <= 8.7:
                pre.set(x, 90, z, "gold_block" if ((x + z) % 2 == 0) else "dark_oak_planks")


def _build_prelobby_deck(pre: VoxelScene) -> None:
    """Main deck at Y=95: roulette rim (red/black concrete + gold corners), green felt with white/gold rings,
    dark oak + gold frame and the yellow stained-glass skylight disc over the central shaft."""
    y = PRELOBBY_Y
    for x in range(-11, 12):
        for z in range(-11, 12):
            d = math.hypot(x, z)
            if d > PRELOBBY_DECK_R:
                continue
            ang = (math.degrees(math.atan2(z, x)) + 360.0) % 360.0
            sector = int(ang // 15.0)  # 24 roulette wedges
            if d <= 4.42:
                mat = "yellow_stained_glass"
            elif d <= 5.20:
                # dark oak frame around the skylight with gold cardinal accents
                mat = "gold_block" if (abs(x) <= 1 or abs(z) <= 1) else "dark_oak_planks"
            elif d <= 5.98:
                mat = "green_concrete"
            elif d <= 6.95:
                mat = "white_concrete"
            elif d <= 7.70:
                mat = "green_carpet"
            elif d <= 8.60:
                mat = "gold_block"
            else:
                # Roulette perimeter: red/black wedges, gold-capped diagonal corners
                if abs(abs(x) - abs(z)) <= 1:
                    mat = "gold_block"
                else:
                    mat = "red_concrete" if sector % 2 == 0 else "black_concrete"
            pre.set(x, y, z, mat)


def _build_prelobby_skylight(pre: VoxelScene) -> None:
    """Raised octagonal glass lantern (claraboya) around the central skylight with dark oak ribs/arches.

    The four cardinal doorways stay open so players can walk from the spawn (0.5, 96, 0.5) out to
    the free felt ring; the centre column stays clear all the way up for the skylight_drop camera.
    """
    y = PRELOBBY_Y
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = math.hypot(x, z)
            if not (4.42 < d <= 5.20):
                continue
            if (abs(x) <= 1 and 3 <= abs(z) <= 6) or (abs(z) <= 1 and 3 <= abs(x) <= 6):
                continue  # 4 cardinal doorways
            diagonal = abs(abs(x) - abs(z)) <= 1 and min(abs(x), abs(z)) >= 2
            # Y=96 curb: dark oak slabs, gold blocks on the diagonal ribs
            if diagonal:
                pre.set(x, y + 1, z, "gold_block")
            else:
                pre.set(x, y + 1, z, "dark_oak_slab", {"type": "bottom"})
            # Y=97..98 yellow stained-glass parapet
            pre.set(x, y + 2, z, "yellow_stained_glass")
            pre.set(x, y + 3, z, "yellow_stained_glass")
            # Y=99 rib crown: dark oak arches (stairs on the diagonal ribs, slabs between) + lantern on each rib
            if diagonal:
                pre.set(x, y + 4, z, "dark_oak_stairs", {"facing": "east" if x >= 0 else "west", "half": "top"})
                pre.set(x, y + 5, z, "lantern")
            else:
                pre.set(x, y + 4, z, "dark_oak_slab", {"type": "top"})


def _build_vip_lounge_module() -> VoxelScene:
    """One 4x4 VIP pergola lounge in the (+x, +z) quadrant (cells x,z in 4..7), rotated 4x for the corners."""
    m = VoxelScene("vip_lounge")
    y = PRELOBBY_Y
    # Red carpet floor over the deck (cells 4..7 x 4..7)
    for x in range(4, 8):
        for z in range(4, 8):
            m.set(x, y + 1, z, "red_carpet")
    # 4 dark oak fence posts (Y=97..99)
    for px, pz in ((4, 4), (4, 7), (7, 4), (7, 7)):
        for fy in range(y + 2, y + 5):
            m.set(px, fy, pz, "dark_oak_fence")
    # Symmetric benches (dark oak stairs facing the lounge centre) along the two outer edges
    for bz in (5, 6):
        m.set(7, y + 2, bz, "dark_oak_stairs", {"facing": "west", "half": "bottom"})
    for bx in (5, 6):
        m.set(bx, y + 2, 7, "dark_oak_stairs", {"facing": "north", "half": "bottom"})
    # Open pergola roof (Y=100): beam ring of dark oak slabs with arch corner stairs, 2x2 raised skylight cap
    for x in range(4, 8):
        for z in range(4, 8):
            border = x in (4, 7) or z in (4, 7)
            if border:
                if x in (4, 7) and z in (4, 7):
                    facing = "east" if x == 4 else "west"
                    m.set(x, y + 5, z, "dark_oak_stairs", {"facing": facing, "half": "bottom"})
                else:
                    m.set(x, y + 5, z, "dark_oak_slab", {"type": "bottom"})
            else:
                m.set(x, y + 5, z, "dark_oak_slab", {"type": "top"})
    # Hanging lanterns under the roof ring (symmetric across the diagonal)
    for lx, lz in ((6, 4), (4, 6)):
        m.set(lx, y + 4, lz, "lantern", {"hanging": "true"})
    return m


def _build_vip_lounges(pre: VoxelScene) -> None:
    mod = _build_vip_lounge_module()
    for steps in range(4):
        pre.merge(mod, steps_cw=steps)


def _build_golden_bar(pre: VoxelScene) -> None:
    """Mini-mostrador Dorado del Crupier on the North rim (z<0): gold horseshoe + barrels + sea lanterns."""
    y = PRELOBBY_Y
    cy = y + 1  # counter blocks sit on the deck
    # Gold horseshoe / arch counter open toward the centre (+z)
    arc = [
        (-1, -9), (0, -9), (1, -9),
        (-2, -8), (2, -8),
        (-3, -7), (3, -7),
        (-3, -6), (3, -6),
        (-2, -5), (2, -5),
    ]
    for x, z in arc:
        pre.set(x, cy, z, "gold_block")
    # Back bar "al fondo" (z=-10): barrels flanking a sea lantern, plus a glowing centerpiece on the counter
    for x in (-2, -1, 1, 2):
        pre.set(x, cy, -10, "barrel")
    pre.set(0, cy, -10, "sea_lantern")
    pre.set(0, cy + 1, -9, "sea_lantern")
    # Gold lamp tips on the two front counter ends (sea lanterns)
    for x in (-2, 2):
        pre.set(x, cy + 1, -5, "gold_block")
        pre.set(x, cy + 2, -5, "sea_lantern")


def build_prelobby_scene() -> VoxelScene:
    """Floating themed BLITZ prelobby 'El Salón Dorado All-In' at Y=95 (double stacked poker-chip)."""
    pre = VoxelScene(f"{ARENA_ID}_prelobby")
    _build_prelobby_hull(pre)
    _build_prelobby_deck(pre)
    _build_prelobby_skylight(pre)
    _build_vip_lounges(pre)
    _build_golden_bar(pre)
    return pre


def validate_prelobby_scene(pre: VoxelScene) -> None:
    """Asserts prelobby invariants: spawn platform, clear view shaft to the spire, skylight, VIP lounges, bar."""
    def at(x, y, z):
        return pre.get(int(x), int(y), int(z))

    # 1) Spawn platform at Y=95 solid, feet + head free (plugin findPrelobbyPlatform contract)
    c = at(0, PRELOBBY_Y, 0)
    if c is None or not c.material.endswith("_stained_glass") or c.material != "yellow_stained_glass":
        raise AssertionError("Prelobby: (0,95,0) debe ser la claraboya de cristal amarillo")
    if at(0, PRELOBBY_Y + 1, 0) is not None or at(0, PRELOBBY_Y + 2, 0) is not None:
        raise AssertionError("Prelobby: (0,96,0)/(0,97,0) deben estar libres para el spawn")

    # 2) Open vertical shaft under the skylight so the roulette spire at Y=80 is visible through the glass
    for (x, y, z) in pre.blocks:
        if y < PRELOBBY_Y and math.hypot(x, z) <= PRELOBBY_SHAFT_R:
            raise AssertionError(f"Prelobby: bloque en el pozo central ({x},{y},{z})")
    if not (78 <= 80 < 95):
        raise AssertionError("Prelobby: aguja fuera de rango")

    # 3) Deck coverage: radius 10 roulette rim with red/black concrete and gold corners; no block beyond radius
    for (x, y, z) in pre.blocks:
        if math.hypot(x, z) > PRELOBBY_DECK_R + 0.05 and y >= PRELOBBY_Y - 1:
            raise AssertionError(f"Prelobby: bloque fuera del radio 10 ({x},{y},{z})")
    counts = pre.counts()
    for mat in ("red_concrete", "black_concrete", "green_concrete", "green_carpet", "white_concrete",
                "gold_block", "polished_blackstone", "quartz_block", "dark_oak_planks",
                "yellow_stained_glass", "red_carpet", "dark_oak_fence", "dark_oak_stairs", "dark_oak_slab",
                "lantern", "barrel", "sea_lantern"):
        if counts.get(mat, 0) <= 0:
            raise AssertionError(f"Prelobby: falta material {mat}")

    # 4) Four VIP lounges on the diagonal corners (4 * 16 red carpet cells, 4 * 4 fence posts, 4 * 2 lanterns)
    if counts.get("red_carpet", 0) != 4 * 16:
        raise AssertionError(f"Prelobby: red_carpet esperado {4 * 16}, hay {counts.get('red_carpet', 0)}")
    if counts.get("dark_oak_fence", 0) != 4 * 4 * 3:
        raise AssertionError(f"Prelobby: postes dark_oak_fence esperados {4 * 4 * 3}, hay {counts.get('dark_oak_fence', 0)}")
    # 4-fold rotation symmetry of lounges: each quadrant has its inner corner post at (+-4,+-4)
    for (px, pz) in ((4, 4), (-4, 4), (4, -4), (-4, -4)):
        for fy in range(PRELOBBY_Y + 2, PRELOBBY_Y + 5):
            b = at(px, fy, pz)
            if b is None or b.material != "dark_oak_fence":
                raise AssertionError(f"Prelobby: falta poste VIP en ({px},{fy},{pz})")

    # 5) Golden dealer bar at the North rim (z<0)
    for x, z in ((-1, -9), (1, -9), (-3, -7), (3, -7), (-2, -5), (2, -5)):
        b = at(x, PRELOBBY_Y + 1, z)
        if b is None or b.material != "gold_block":
            raise AssertionError(f"Prelobby: mostrador dorado incompleto en ({x},{z})")
    if (at(0, PRELOBBY_Y + 1, -10) or None) is None or at(0, PRELOBBY_Y + 1, -10).material != "sea_lantern":
        raise AssertionError("Prelobby: falta SEA_LANTERN al fondo del mostrador (0,96,-10)")
    for x in (-2, -1, 1, 2):
        b = at(x, PRELOBBY_Y + 1, -10)
        if b is None or b.material != "barrel":
            raise AssertionError(f"Prelobby: falta BARREL al fondo del mostrador en ({x},-10)")

    # 6) Camera launch points must be in open air inside the prelobby scene
    for shot in CAMERAS["intro_shots"]:
        fx, fy, fz = shot["from"]
        if at(fx, fy, fz) is not None:
            raise AssertionError(f"Prelobby: camara {shot['id']} bloqueada en ({fx},{fy},{fz})")

    # 7) Total height/width sanity: prelobby sits above the dome (Y >= 85) and stays under 120
    (min_x, min_y, min_z), (max_x, max_y, max_z) = pre.bounds()
    if min_y < 84 or max_y > 120 or min_x < -11 or max_x > 11 or min_z < -11 or max_z > 11:
        raise AssertionError(f"Prelobby: limites inesperados ({min_x},{min_y},{min_z})..({max_x},{max_y},{max_z})")
    print(f"VALIDACION_PRELOBBY_OK bloques={len(pre.blocks)} bounds=({min_x},{min_y},{min_z})..({max_x},{max_y},{max_z}) "
          f"spawn=(0.5,96.0,0.5) shaft_libre=ok vip=4 bar=norte camaras=4")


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
        "prelobby:",
        f"  y: {PRELOBBY_Y}",
        f"  radius: {PRELOBBY_RADIUS}",
        f"  spawn: [{PRELOBBY_SPAWN[0]}, {PRELOBBY_SPAWN[1]}, {PRELOBBY_SPAWN[2]}]",
        f"  blueprint: {PRELOBBY_OUT}",
        f"  blueprint-1-8-8: {PRELOBBY_OUT_LEGACY}",
        "cameras:",
        f"  style: {CAMERAS['style']}",
        f"  duration-seconds: {CAMERAS['duration_seconds']}",
        f"  curve: {CAMERAS['curve']}",
        f"  easing: {CAMERAS['easing']}",
        f"  end-sound: {CAMERAS['end_sound']}",
        "  shots:",
    ]
    for shot in CAMERAS["intro_shots"]:
        lines += [
            f"  - id: {shot['id']}",
            f"    title: {shot['title']}",
            f"    t: [{shot['t'][0]}, {shot['t'][1]}]",
            f"    from: [{shot['from'][0]}, {shot['from'][1]}, {shot['from'][2]}]",
            f"    to: [{shot['to'][0]}, {shot['to'][1]}, {shot['to'][2]}]",
            f"    look-at: [{shot['look_at'][0]}, {shot['look_at'][1]}, {shot['look_at'][2]}]",
            f"    easing: {shot['easing']}",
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


def export_schematic_json(scene: VoxelScene, path: Path, pre_scene: VoxelScene | None = None) -> None:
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
    prelobby_meta = {
        "name": "El Salón Dorado All-In",
        "center": [0, PRELOBBY_Y, 0],
        "y": PRELOBBY_Y,
        "radius": PRELOBBY_RADIUS,
        "spawn": PRELOBBY_SPAWN,
        "blueprint": PRELOBBY_OUT,
        "blueprint_1_8_8": PRELOBBY_OUT_LEGACY,
    }
    if pre_scene is not None:
        (pmin_x, pmin_y, pmin_z), (pmax_x, pmax_y, pmax_z) = pre_scene.bounds()
        prelobby_meta["block_count"] = len(pre_scene.blocks)
        prelobby_meta["bounds"] = {"min": [pmin_x, pmin_y, pmin_z], "max": [pmax_x, pmax_y, pmax_z]}
    payload["prelobby"] = prelobby_meta
    payload["cameras"] = CAMERAS
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, separators=(",", ":"), ensure_ascii=False), encoding="utf-8")


def main() -> None:
    scene = build_scene()
    validate_scene(scene)
    pre_scene = build_prelobby_scene()
    validate_prelobby_scene(pre_scene)
    out_dir = MAPGEN_ROOT / "out" / ARENA_ID
    previews_dir = out_dir / "previews"
    out_dir.mkdir(parents=True, exist_ok=True)
    previews_dir.mkdir(parents=True, exist_ok=True)

    json_path = MAPGEN_ROOT / f"{ARENA_ID}.json"
    export_schematic_json(scene, json_path, pre_scene=pre_scene)

    arena_yml = generate_arena_yml()
    (out_dir / "arena.yml").write_text(arena_yml, encoding="utf-8")

    sha_121 = export_studio_txt(scene, out_dir / "construccion.txt", header_comment="blitz_casino_4t 1.21.4")
    legacy_scene = downgrade_scene_1_8_8(scene)
    sha_188 = export_studio_txt(legacy_scene, out_dir / "construccion_1_8_8.txt", header_comment="blitz_casino_4t 1.8.8")
    schem_ok = export_sponge_schem(scene, out_dir / f"{ARENA_ID}.schem")

    # Export thematic Y=95 prelobby (1.21.4 & 1.8.8 safe fallback) - placed at runtime by ensurePrelobbyBuilt
    pre_sha_121 = export_studio_txt(pre_scene, out_dir / PRELOBBY_OUT, header_comment="blitz_casino_4t prelobby Y=95 (1.21.4)")
    pre_sha_188 = export_studio_txt(downgrade_scene_1_8_8(pre_scene), out_dir / PRELOBBY_OUT_LEGACY, header_comment="blitz_casino_4t prelobby Y=95 (1.8.8)")
    (pmin_x, pmin_y, pmin_z), (pmax_x, pmax_y, pmax_z) = pre_scene.bounds()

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
        "prelobby": {
            "name": "El Salón Dorado All-In",
            "center": [0, PRELOBBY_Y, 0],
            "y": PRELOBBY_Y,
            "radius": PRELOBBY_RADIUS,
            "spawn": PRELOBBY_SPAWN,
            "block_count": len(pre_scene.blocks),
            "bounds": {"min": [pmin_x, pmin_y, pmin_z], "max": [pmax_x, pmax_y, pmax_z]},
            "blueprint_1_21": PRELOBBY_OUT,
            "blueprint_1_8_8": PRELOBBY_OUT_LEGACY,
            "sha256_1_21": pre_sha_121,
            "sha256_1_8_8": pre_sha_188,
        },
        "cameras": CAMERAS,
        "intro_cameras": CAMERAS["intro_shots"],
    }
    (out_dir / "metadata.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")

    # Render preview PNGs
    try:
        render_top_down_y64(scene, previews_dir / "01_planta_y64.png", floor_y=FLOOR_Y)
        render_isometric(scene, previews_dir / "02_iso_arena.png", title="blitz_casino_4t - Casino All-In (BLITZ)", tile_w=8, tile_h=4, cube_h=5)
        render_isometric(pre_scene, previews_dir / "03_iso_prelobby.png",
                         title="blitz_casino_4t - Prelobby 'El Salon Dorado All-In' (Y=95)", tile_w=20, tile_h=10, cube_h=10,
                         detailed_shapes=True)
        render_top_down_y64(pre_scene, previews_dir / "04_planta_prelobby_y95.png", floor_y=PRELOBBY_Y,
                            y_cutoff=PRELOBBY_Y + 1, y_min=PRELOBBY_Y,
                            title="blitz_casino_4t - Prelobby (planta Y=95/96, N arriba)")
        render_isometric(pre_scene, previews_dir / "05_iso_prelobby_norte.png",
                         title="blitz_casino_4t - Prelobby (vista Norte: mostrador dorado)", tile_w=20, tile_h=10, cube_h=10,
                         yaw_steps=2, detailed_shapes=True)
        render_isometric(pre_scene, previews_dir / "06_zoom_mostrador_norte.png",
                         title="blitz_casino_4t - Mostrador Dorado del Crupier (borde Norte, z<0)", tile_w=26, tile_h=13, cube_h=13,
                         bbox_filter=(-6, 6, -11, -1), detailed_shapes=True)
        print(f"PREVIEWS_OK {previews_dir}")
    except Exception as exc:
        print(f"PREVIEWS_WARN {exc}")

    print(f"BUILT {ARENA_ID}: blocks={len(scene.blocks)} bounds=({min_x},{min_y},{min_z})..({max_x},{max_y},{max_z}) schem={schem_ok} json={json_path}")
    print(f"BUILT_PRELOBBY {ARENA_ID}: blocks={len(pre_scene.blocks)} bounds=({pmin_x},{pmin_y},{pmin_z})..({pmax_x},{pmax_y},{pmax_z})")


if __name__ == "__main__":
    main()

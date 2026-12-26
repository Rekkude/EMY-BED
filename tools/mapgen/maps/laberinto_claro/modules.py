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
    (14, SUB_Y, 14),     # #2 Nivel 2 balcón panorámico SE
    (-14, SUB_Y, -14),   # #3 Nivel 2 balcón panorámico NW
]
LEVEL3_Y = 48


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
    """R=28 3-level OPEN Maze Runner labyrinth (v3):
    - Nivel 1 (Y=64..71): 2 continuous concentric rings, 8 real arched gates, 9x9 La Caja w/ beams @ Y=70.
    - Nivel 2 (Y=55..61): wide open gallery ring, 4 huge diagonal panoramic openings, SE/NW emerald balconies.
    - Nivel 3 (Y=44..54): architectural hollow central pit to void, 4 rock arches, crossed walkways, 2 stone stairs.
    Strict 1.8.8/ViaRewind rules: 0 ladder, 0 lantern inside Mid/tunnels (torch + flush glowstone only).
    """
    rng = random.Random(seed)
    s = VoxelScene("mod_mid_labyrinth")

    entry_angles = [math.atan2(off[2], off[0]) for _i, _n, _b, _w, _st, off, _y in TEAM_SPECS]
    cardinal_angles = [0.0, math.pi / 2, math.pi, -math.pi / 2]
    diag_angles = [math.pi / 4, 3 * math.pi / 4, -3 * math.pi / 4, -math.pi / 4]

    def angle_diff(a: float, b: float) -> float:
        return abs((a - b + math.pi) % (2 * math.pi) - math.pi)

    def min_path_dist(x: int, z: int) -> float:
        d = math.hypot(x, z)
        if d < 0.5:
            return 0.0
        ang = math.atan2(z, x)
        return min(d * angle_diff(ang, a) for a in (entry_angles + cardinal_angles))

    # =========================================================================
    # 0. BASE ISLAND HULL (Y=44..64) — thick rock rim tapering naturally downward
    # =========================================================================
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if d > MID_RADIUS + (rng.random() - 0.5) * 0.55:
                continue
            s.set(x, FLOOR_Y, z, _glade_floor_grouped(x, z, rng, min_path_dist(x, z)))
            s.set(x, FLOOR_Y - 1, z, "coarse_dirt" if rng.random() < 0.5 else "dirt")

    # Sturdy outer shell from Y=62 down to Y=44 (we will carve open Nivel 2, Nivel 3 & central pit next)
    depth = 20  # Y=62..44
    for dy in range(2, depth + 1):
        frac = 1.0 - (dy - 1.0) / (depth + 1.5)
        layer_r = MID_RADIUS * (frac ** 0.52)
        lim = int(math.ceil(layer_r + 1))
        for x in range(-lim, lim + 1):
            for z in range(-lim, lim + 1):
                if math.hypot(x, z) <= layer_r + (rng.random() - 0.5) * 0.7:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    # =========================================================================
    # 1. NIVEL 1 — SUPERFICIE (Y=64..71)
    # =========================================================================
    # Outer wall (R=25..26, Y=65..70) with 8 wide arched gates (real inverted stair arches!) + 4 cardinal arches
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if not (24.5 <= d <= 26.5):
                continue
            ang = math.atan2(z, x)
            in_gate = any(d * angle_diff(ang, ea) < 2.3 for ea in entry_angles)
            in_card = any(d * angle_diff(ang, ca) < 2.0 for ca in cardinal_angles)
            if in_gate or in_card:
                min_ad = min(d * angle_diff(ang, a) for a in (entry_angles + cardinal_angles))
                for y in range(FLOOR_Y + 1, FLOOR_Y + 7):  # Y=65..70
                    if y <= FLOOR_Y + 4:
                        continue  # wide open arch 4-5 wide x 4 tall
                    if y == FLOOR_Y + 5 and min_ad < 1.35:
                        continue  # rounded arch crown apex (Y=69)
                    if y == FLOOR_Y + 5 and min_ad < 2.0:
                        fdir = "west" if x > abs(z) else ("east" if -x > abs(z) else ("north" if z > 0 else "south"))
                        s.set(x, y, z, "stone_brick_stairs", {"facing": fdir, "half": "top"})
                    else:
                        s.set(x, y, z, _maze_stone(rng))
            else:
                for y in range(FLOOR_Y + 1, FLOOR_Y + 7):
                    s.set(x, y, z, _maze_stone(rng))

    # 2 continuous concentric Maze Runner rings (R=11..12 and R=18..19, Y=65..68) with 3-block corridors
    for x in range(-14, 15):
        for z in range(-14, 15):
            d = math.hypot(x, z)
            if not (10.75 <= d <= 12.15):
                continue
            ang = math.atan2(z, x)
            if any(d * angle_diff(ang, ca) < 2.25 for ca in cardinal_angles):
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
            if any(d * angle_diff(ang, ea) < 2.35 for ea in entry_angles):
                continue
            if any(d * angle_diff(ang, da) < 2.0 for da in diag_angles):
                continue
            s.set(x, FLOOR_Y, z, "cobblestone" if rng.random() < 0.55 else "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
                s.set(x, y, z, _maze_stone(rng))

    # Long exterior hanging vines draping dramatically over the open ledges (off PvP corridors)
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if 26.5 < d <= 27.6 and rng.random() < 0.25:
                ang = math.atan2(z, x)
                if any(d * angle_diff(ang, a) < 2.8 for a in (entry_angles + cardinal_angles + diag_angles)):
                    continue
                vdir = "west" if x > abs(z) else ("east" if -x > abs(z) else ("north" if z > 0 else "south"))
                for y in range(FLOOR_Y + 6, FLOOR_Y + 2, -1):
                    s.set(x, y, z, "vine", {vdir: "true"})
            if 26.5 <= d <= 28.2 and rng.random() < 0.14:
                vdir = "west" if x > abs(z) else ("east" if -x > abs(z) else ("north" if z > 0 else "south"))
                for dy in range(1, rng.randint(5, 13)):
                    if FLOOR_Y - dy >= 42:
                        s.set(x, FLOOR_Y - dy, z, "vine", {vdir: "true"})

    # 9x9 Central Courtyard "La Caja" (x,z in [-4, 4], Y=64)
    for x in range(-4, 5):
        for z in range(-4, 5):
            on_rim = abs(x) == 4 or abs(z) == 4
            s.set(x, FLOOR_Y, z, "oak_planks" if on_rim else "gravel")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 8):
                s.clear(x, y, z)
    # Spruce log pillars at corners & mid-sides + overhead beams at Y=70 (5 blocks clear air Y=65..69!)
    for px, pz in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        for y in range(FLOOR_Y + 1, FLOOR_Y + 7):  # Y=65..70
            s.set(px, y, pz, "spruce_log", {"axis": "y"})
    for i in range(-3, 4):
        s.set(i, FLOOR_Y + 6, -4, "spruce_planks")
        s.set(i, FLOOR_Y + 6, 4, "spruce_planks")
        s.set(-4, FLOOR_Y + 6, i, "spruce_planks")
        s.set(4, FLOOR_Y + 6, i, "spruce_planks")
    # Spruce fence low corner accents + torches (0 lantern!)
    for fx, fz in ((-4, -3), (-3, -4), (4, -3), (3, -4), (-4, 3), (-3, 4), (4, 3), (3, 4)):
        s.set(fx, FLOOR_Y + 1, fz, "spruce_fence")
    for tx, tz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        s.set(tx, FLOOR_Y + 4, tz, "torch")
    # Iron bars viewing grates around La Caja rim opening down into the hollow shaft
    for gx, gz in ((-2, -4), (2, -4), (-2, 4), (2, 4), (-4, -2), (-4, 2), (4, -2), (4, 2)):
        s.set(gx, FLOOR_Y, gz, "iron_bars")
        for y in range(SUB_Y, FLOOR_Y):
            s.clear(gx, y, gz)

    # =========================================================================
    # 2. NIVEL 2 — GALERÍAS ABIERTAS Y BALCONES (Y=55..61, 6 blocks headroom!)
    # =========================================================================
    # Carve wide open gallery ring (r in 8.5..27.5 for Y=56..61) + flat floor Y=55
    for x in range(-27, 28):
        for z in range(-27, 28):
            d = math.hypot(x, z)
            if 8.5 <= d <= 24.5:
                s.set(x, SUB_Y, z, "andesite" if (x + z) % 3 == 0 else ("mossy_cobblestone" if (x * z) % 5 == 0 else "stone_bricks"))
                for y in range(SUB_Y + 1, SUB_Y + 7):  # Y=56..61 air (6 blocks!)
                    s.clear(x, y, z)
                # Flush glowstone lighting recessed in Y=62 ceiling (no hanging lanterns!)
                if x % 6 == 0 and z % 6 == 0:
                    s.set(x, SUB_Y + 7, z, "glowstone")
                else:
                    s.set(x, SUB_Y + 7, z, _maze_stone(rng))

    # 4 HUGE diagonal panoramic openings (9 wide x 5 high, Y=56..60) through the outer rock hull!
    # Lets sunset light flood straight into Nivel 2 & makes the balconies clearly visible from outside!
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if not (22.5 <= d <= MID_RADIUS + 1):
                continue
            ang = math.atan2(z, x)
            in_panoramic = any(d * angle_diff(ang, da) < 4.6 for da in diag_angles)
            if in_panoramic:
                for y in range(SUB_Y + 1, SUB_Y + 6):  # Y=56..60 wide open air
                    s.clear(x, y, z)
                # Low spruce_fence balcony guardrail right along the outer lip (d ~ 23.5..24.5)
                if 23.5 <= d <= 24.6:
                    s.set(x, SUB_Y, z, "stone_bricks")
                    if (abs(x) + abs(z)) % 2 == 0:
                        s.set(x, SUB_Y + 1, z, "spruce_fence")

    # Thick spruce_log pillars around Nivel 2 gallery (r~14 and r~20) + spruce_fence railings + torches
    for ang_deg in range(0, 360, 30):
        rad = math.radians(ang_deg)
        for rr in (10.5, 21.0):
            px = int(round(math.cos(rad) * rr))
            pz = int(round(math.sin(rad) * rr))
            if s.get(px, SUB_Y, pz) is not None and not (abs(px) in (13, 14, 15) and abs(pz) in (13, 14, 15)):
                for y in range(SUB_Y + 1, SUB_Y + 7):
                    s.set(px, y, pz, "spruce_log", {"axis": "y"})
                # Torch facing inward/outward on pillar (0 lantern!)
                tx = px - (1 if px > 0 else (-1 if px < 0 else 0))
                if s.get(tx, SUB_Y + 3, pz) is None:
                    s.set(tx, SUB_Y + 3, pz, "torch")

    # Carve SE (+14,+14) and NW (-14,-14) open panoramic emerald balconies completely clear overhead & outside
    for ex, ey, ez in EMERALD_COORDS[1:]:
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                s.set(ex + dx, SUB_Y, ez + dz, "stone_bricks" if (dx + dz) % 2 == 0 else "andesite")
                for y in range(SUB_Y + 1, SUB_Y + 7):
                    s.clear(ex + dx, y, ez + dz)
        # Balcony glowstone accents flush at corners in floor
        for cx, cz in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
            s.set(ex + cx, SUB_Y, ez + cz, "glowstone")

    # 4 monumental 3-wide descending stone staircases (Y=64 -> Y=55) along the 4 cardinal outer corridors
    stair_dirs = [
        (1, 0, "east"),
        (-1, 0, "west"),
        (0, 1, "south"),
        (0, -1, "north"),
    ]
    for dx, dz, facing in stair_dirs:
        rx, rz = -dz, dx
        for step in range(9):  # descends Y=63 -> Y=55 cleanly
            sy = FLOOR_Y - 1 - step
            dist = 22 - step
            for w in (-1, 0, 1):  # 3 blocks wide!
                sx = dx * dist + rx * w
                sz = dz * dist + rz * w
                s.set(sx, sy, sz, "stone_brick_stairs", {"facing": facing, "half": "bottom"})
                for cy in range(sy + 1, sy + 5):
                    if cy <= FLOOR_Y:
                        s.clear(sx, cy, sz)
        # Clear opening at top of stairs on Y=64
        for w in (-1, 0, 1):
            for dist in (21, 22, 23):
                s.clear(dx * dist + rx * w, FLOOR_Y, dz * dist + rz * w)

    # =========================================================================
    # 3. NIVEL 3 — FOSO CENTRAL HUECO Y PASARELAS (Y=44..54)
    # =========================================================================
    # Carve architectural hollow central shaft (11x11 stepped cavity x,z in [-5, 5]) straight down to VOID!
    for y in range(38, FLOOR_Y):
        lim = 5 if y >= 48 else 4
        for x in range(-lim, lim + 1):
            for z in range(-lim, lim + 1):
                s.clear(x, y, z)
    # Clean spruce_fence inner rim around the open shaft on Nivel 2 (Y=56)
    for i in range(-8, 9):
        for (px, pz) in ((i, -8), (i, 8), (-8, i), (8, i)):
            if abs(i) > 2:
                s.set(px, SUB_Y + 1, pz, "spruce_fence")

    # Carve Nivel 3 lower open ring chamber (Y=49..53 air, floor Y=48)
    for x in range(-20, 21):
        for z in range(-20, 21):
            d = math.hypot(x, z)
            if 5.5 <= d <= 17.5:
                s.set(x, LEVEL3_Y, z, _maze_stone(rng))
                for y in range(LEVEL3_Y + 1, SUB_Y):  # Y=49..54 clear air!
                    s.clear(x, y, z)
            if 10.0 <= d <= 17.5:
                # Re-ensure solid underside slab at Y=47 so Nivel 3 floor feels grounded
                if s.get(x, LEVEL3_Y - 1, z) is None:
                    s.set(x, LEVEL3_Y - 1, z, _cone_rock(rng))

    # 4 wide open rock arches/windows on diagonals (Y=46..52) so light streams through Nivel 3 from outside!
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if not (16.5 <= d <= MID_RADIUS + 1):
                continue
            ang = math.atan2(z, x)
            if any(d * angle_diff(ang, da) < 3.6 for da in diag_angles):
                for y in range(LEVEL3_Y - 1, SUB_Y):  # Y=47..54 wide open window!
                    s.clear(x, y, z)

    # Sturdy vertical rock/brick support piers connecting Nivel 2 (Y=55) to Nivel 3 (Y=48) — keeps panoramic arches open!
    for px, pz in ((15, 4), (15, -4), (-15, 4), (-15, -4), (4, 15), (-4, 15), (4, -15), (-4, -15)):
        for y in range(LEVEL3_Y + 1, SUB_Y):
            s.set(px, y, pz, _maze_stone(rng))

    # Crossed stone walkways (2-wide at Y=48) spanning across the hollow pit with symmetric ruin accents!
    for i in range(-12, 13):
        for w in (-1, 0):
            s.set(i, LEVEL3_Y, w, "stone_bricks" if i % 2 == 0 else "cobblestone")
            s.set(w, LEVEL3_Y, i, "stone_bricks" if i % 2 == 0 else "cobblestone")
        if abs(i) in (4, 8):
            s.set(i, LEVEL3_Y + 1, -2, "cobblestone_wall")
            s.set(i, LEVEL3_Y + 1, 1, "cobblestone_wall")
            s.set(-2, LEVEL3_Y + 1, i, "cobblestone_wall")
            s.set(1, LEVEL3_Y + 1, i, "cobblestone_wall")

    # 2 wide 2-block stone staircases climbing from Nivel 3 (Y=48) -> Nivel 2 (Y=55) (0 ladders!)
    for sign_x in (-1, 1):
        for step in range(7):  # Y=49..55
            sy = LEVEL3_Y + 1 + step
            sx = sign_x * (16 - step)
            for sz in (-1, 0):
                s.set(sx, sy, sz, "cobblestone_stairs", {"facing": "west" if sign_x > 0 else "east", "half": "bottom"})
                for cy in range(sy + 1, SUB_Y + 1):
                    s.clear(sx, cy, sz)
        # Glowstone marker flush at base of stairs
        s.set(sign_x * 16, LEVEL3_Y, 1, "glowstone")

    # Place ALL 3 emerald generators (#1 surface La Caja, #2 SE balcony, #3 NW balcony)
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

"""Modular Maze Runner pieces for `laberinto_claro` (8 teams, 13 islands, 0 bridges)."""
from __future__ import annotations

import math
import random

from core.voxel import VoxelScene

FLOOR_Y = 64
MID_RADIUS = 28
DIAMOND_OFFSET = 46
BASE_LONG = 53
BASE_SHORT = 22

# Exact EMY-BED team indices (ExperienceService.teamName):
# 0=Rojo, 1=Azul, 2=Verde, 3=Amarillo, 4=Aqua(cyan), 5=Blanco, 6=Rosa, 7=Gris
TEAM_SPECS = [
    # (idx, name, bed_mat, wool_mat, steps_cw, offset, yaw)
    # Local base faces North (-Z).
    # steps_cw=0 -> faces -Z (South pair, z=+53)
    # steps_cw=1 -> faces +X (West pair,  x=-53)
    # steps_cw=2 -> faces +Z (North pair, z=-53)
    # steps_cw=3 -> faces -X (East pair,  x=+53)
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
    # Low-frequency smooth patch field (zero noisy confetti!)
    wave = math.sin(x * 0.22 + 0.5) * math.cos(z * 0.22 - 0.3) + 0.45 * math.sin((x - z) * 0.16)
    if wave > 0.28:
        return "grass_block"
    if wave > -0.25:
        return "grass_block" if rng.random() < 0.72 else "dirt"
    if wave > -0.68:
        return "dirt" if rng.random() < 0.65 else "coarse_dirt"
    return "mossy_cobblestone" if rng.random() < 0.55 else "cobblestone"


def _place_vent_pad(scene: VoxelScene, gx: int, gz: int, center_mat: str) -> None:
    scene.set(gx, FLOOR_Y, gz, center_mat)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx == 0 and dz == 0:
                continue
            scene.set(gx + dx, FLOOR_Y, gz + dz, "iron_trapdoor", {"facing": "north", "half": "top", "open": "false"})


def build_mid_labyrinth(seed: int = 5050) -> VoxelScene:
    """R=28 circular Maze Runner labyrinth with 2 continuous concentric rings and clean 'La Caja'."""
    rng = random.Random(seed)
    s = VoxelScene("mod_mid_labyrinth")

    # 8 access angles pointing directly toward the 8 bases + 4 cardinal angles
    entry_angles = [math.atan2(off[2], off[0]) for _i, _n, _b, _w, _st, off, _y in TEAM_SPECS]
    cardinal_angles = [0.0, math.pi / 2, math.pi, -math.pi / 2]

    def angle_diff(a: float, b: float) -> float:
        d = (a - b + math.pi) % (2 * math.pi) - math.pi
        return abs(d)

    def min_path_dist(x: int, z: int) -> float:
        d = math.hypot(x, z)
        if d < 0.5:
            return 0.0
        ang = math.atan2(z, x)
        return min(d * angle_diff(ang, a) for a in (entry_angles + cardinal_angles))

    # 1. Floor (Y=64, smooth grouped patches) + dirt rim (Y=63) + irregular rocky cone (Y=48..62)
    for x in range(-MID_RADIUS, MID_RADIUS + 1):
        for z in range(-MID_RADIUS, MID_RADIUS + 1):
            d = math.hypot(x, z)
            if d > MID_RADIUS + (rng.random() - 0.5) * 0.55:
                continue
            s.set(x, FLOOR_Y, z, _glade_floor_grouped(x, z, rng, min_path_dist(x, z)))
            s.set(x, FLOOR_Y - 1, z, "coarse_dirt" if rng.random() < 0.5 else "dirt")

    depth = 16
    for dy in range(2, depth + 1):
        frac = 1.0 - (dy - 1.0) / (depth + 0.5)
        layer_r = MID_RADIUS * (frac ** 0.76)
        lim = int(math.ceil(layer_r + 1))
        for x in range(-lim, lim + 1):
            for z in range(-lim, lim + 1):
                if math.hypot(x, z) <= layer_r + (rng.random() - 0.5) * 1.1:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    # 2. Outer wall (R=25..26, Y=65..70) with 8 wide arched gates (4 wide x 5 tall) + 4 cardinal arches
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
                    if d * min([angle_diff(ang, a) for a in (entry_angles + cardinal_angles)]) < 1.1:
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
                length = rng.randint(2, 4)
                for y in range(FLOOR_Y + 6, FLOOR_Y + 6 - length, -1):
                    if y >= FLOOR_Y + 3:
                        s.set(x, y, z, "vine", {vdir: "true"})
            if 26.8 <= d <= 28.2 and rng.random() < 0.08:
                vdir = "west" if x > 0 else "east"
                for dy in range(1, rng.randint(3, 6)):
                    s.set(x, FLOOR_Y - dy, z, "vine", {vdir: "true"})

    # 3. TWO continuous concentric Maze Runner rings (R=11..12 and R=18..19, Y=65..68)
    #    Ring 1 (R=11..12): solid stone with 4 wide cardinal openings (aligned with La Caja!)
    for x in range(-14, 15):
        for z in range(-14, 15):
            d = math.hypot(x, z)
            if not (10.75 <= d <= 12.15):
                continue
            ang = math.atan2(z, x)
            if any(d * angle_diff(ang, ca) < 2.15 for ca in cardinal_angles):
                continue
            s.set(x, FLOOR_Y, z, "cobblestone" if rng.random() < 0.55 else "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):  # Y=65..68
                s.set(x, y, z, _maze_stone(rng))

    #    Ring 2 (R=18..19): solid stone with 8 clean openings aligned with the 8 outer base gates!
    for x in range(-21, 22):
        for z in range(-21, 22):
            d = math.hypot(x, z)
            if not (17.75 <= d <= 19.15):
                continue
            ang = math.atan2(z, x)
            if any(d * angle_diff(ang, ea) < 2.25 for ea in entry_angles):
                continue
            s.set(x, FLOOR_Y, z, "cobblestone" if rng.random() < 0.55 else "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):  # Y=65..68
                s.set(x, y, z, _maze_stone(rng))

    #    4 clean short radial walls linking Ring 1 to Ring 2 along the 4 diagonal midlines (leaves 3+ wide lanes!)
    for ang_deg in (45, 135, 225, 315):
        rad = math.radians(ang_deg)
        for rr in (12.0, 13.0, 14.0, 15.0):
            rx = int(round(math.cos(rad) * rr))
            rz = int(round(math.sin(rad) * rr))
            s.set(rx, FLOOR_Y, rz, "mossy_cobblestone")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 5):
                s.set(rx, y, rz, _maze_stone(rng))

    # Discreet corner torches on inner La Caja border and cardinal gates
    for tx, tz in ((3, 3), (-3, 3), (3, -3), (-3, -3), (10, 0), (-10, 0), (0, 10), (0, -10)):
        if s.get(tx, FLOOR_Y + 1, tz) is None:
            s.set(tx, FLOOR_Y + 1, tz, "torch")

    # 4. Central Courtyard "La Caja" (7x7, flat Y=64, clearly framed in oak_planks + gravel interior)
    for x in range(-3, 4):
        for z in range(-3, 4):
            on_rim = abs(x) == 3 or abs(z) == 3
            s.set(x, FLOOR_Y, z, "oak_planks" if on_rim else "gravel")
            for y in range(FLOOR_Y + 1, FLOOR_Y + 9):
                s.clear(x, y, z)
    for tx, tz in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
        s.set(tx, FLOOR_Y + 1, tz, "torch")

    _place_vent_pad(s, 0, 0, "emerald_block")
    s.add_marker("emerald", pos=(0, FLOOR_Y + 1, 0))
    return s


def build_diamond_island(seed: int = 6060) -> VoxelScene:
    """7x7 satellite island with mossy ceremonial arch >=4 blocks high above diamond vent."""
    rng = random.Random(seed)
    s = VoxelScene("mod_diamante")

    for x in range(-3, 4):
        for z in range(-3, 4):
            d = math.hypot(x, z)
            if d > 3.65:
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

    # Hanging edge vines
    for vx, vz, vdir in ((3, 0, "west"), (-3, 0, "east"), (0, 3, "north"), (0, -3, "south")):
        if rng.random() < 0.8:
            for dy in range(1, rng.randint(3, 5)):
                s.set(vx, FLOOR_Y - dy, vz, "vine", {vdir: "true"})

    _place_vent_pad(s, 0, 0, "diamond_block")

    # High ceremonial arch behind the diamond pad (z=+2, columns at x=±3 -> zero touch on 3x3 trapdoor!)
    for col_x in (-3, 3):
        for y in range(FLOOR_Y + 1, FLOOR_Y + 6):  # Y=65..69
            s.set(col_x, y, 2, _maze_stone(rng))
    s.set(-2, FLOOR_Y + 6, 2, _maze_stone(rng))
    s.set(2, FLOOR_Y + 6, 2, _maze_stone(rng))
    for ax in (-1, 0, 1):
        s.set(ax, FLOOR_Y + 7, 2, _maze_stone(rng))
    s.set(0, FLOOR_Y + 6, 2, "lantern", {"hanging": "true"})

    s.add_marker("diamond", pos=(0, FLOOR_Y + 1, 0))
    return s


def build_team_base(team_name: str = "rojo", bed_mat: str = "red_bed", wool_mat: str = "red_wool", seed: int = 7070) -> VoxelScene:
    """13x13 rustic Glade base facing North (-Z toward Mid), clear competitive interior."""
    rng = random.Random(seed)
    s = VoxelScene(f"mod_base_{team_name}")

    # 1. Floor 13x13 (x=-6..6, z=-6..6) at Y=64 + dirt rim (Y=63)
    for x in range(-6, 7):
        for z in range(-6, 7):
            fl = "oak_planks" if (abs(x) <= 4 and abs(z) <= 4) else "spruce_planks"
            s.set(x, FLOOR_Y, z, fl)
            s.set(x, FLOOR_Y - 1, z, "coarse_dirt" if rng.random() < 0.5 else "dirt")

    # Flat rear-central 3x3 forge pad flush at Y=64 (NO furnace, NO crafting_table, NO iron_block!)
    for x in (-1, 0, 1):
        for z in (2, 3, 4):
            s.set(x, FLOOR_Y, z, "andesite" if (x == 0 and z == 3) else "cobblestone")

    # Flush 2x2 front exit ledge facing Mid (-Z), same Y=64 (NO step down, NO bridge)
    for x in (-1, 0):
        for z in (-8, -7):
            s.set(x, FLOOR_Y, z, "oak_planks")
            s.set(x, FLOOR_Y - 1, z, "dirt")

    # Rocky floating cone underneath (Y=54..62)
    for dy in range(2, 11):
        rad = 6.2 * (1.0 - (dy - 1.0) / 10.5)
        for x in range(-6, 7):
            for z in range(-6, 7):
                if math.hypot(x, z) <= rad + (rng.random() - 0.5) * 0.65:
                    s.set(x, FLOOR_Y - dy, z, _cone_rock(rng))

    # Decorative hanging vines under outer corners
    for vx, vz, vdir in ((-6, -5, "east"), (6, -5, "west"), (-5, 6, "north"), (5, 6, "north")):
        for dy in range(1, rng.randint(3, 6)):
            s.set(vx, FLOOR_Y - dy, vz, "vine", {vdir: "true"})

    # 2. Rustic walls (cutaway: back & right full Y=65..70, left cutaway, front open toward Mid)
    # Corner spruce log pillars
    for px in (-6, 6):
        s.set(px, FLOOR_Y + 1, 6, "cobblestone")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            s.set(px, y, 6, "spruce_log", {"axis": "y"})
    # Short front corner spruce posts (do not block sightlines)
    for px in (-6, 6):
        s.set(px, FLOOR_Y + 1, -6, "cobblestone")
        s.set(px, FLOOR_Y + 2, -6, "spruce_log", {"axis": "y"})
        s.set(px, FLOOR_Y + 3, -6, "spruce_log", {"axis": "y"})

    # Back wall (z=+6, x=-5..5)
    for x in range(-5, 6):
        s.set(x, FLOOR_Y + 1, 6, "cobblestone")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            s.set(x, y, 6, "spruce_planks" if y == FLOOR_Y + 6 else "oak_planks")

    # Right wall (x=+6, z=-5..5)
    for z in range(-5, 6):
        s.set(6, FLOOR_Y + 1, z, "cobblestone")
        for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
            if z < -1 and y > FLOOR_Y + 3:
                continue  # gentle cutaway at front-right for openness
            s.set(6, y, z, "spruce_planks" if y == FLOOR_Y + 6 else "oak_planks")

    # Left wall (x=-6, cutaway: full rear z=1..5, low parapet z=-5..0)
    for z in range(-5, 6):
        s.set(-6, FLOOR_Y + 1, z, "cobblestone")
        if z >= 1:
            for y in range(FLOOR_Y + 2, FLOOR_Y + 7):
                s.set(-6, y, z, "spruce_planks" if y == FLOOR_Y + 6 else "oak_planks")
        else:
            s.set(-6, FLOOR_Y + 2, z, "oak_fence")

    # 3. Sloped wooden canopy roof over rear half (z=0..6 -> clear >=5 blocks headroom inside!)
    for x in range(-6, 7):
        s.set(x, FLOOR_Y + 6, 0, "spruce_slab", {"type": "top"})
        s.set(x, FLOOR_Y + 6, 1, "spruce_planks")
        s.set(x, FLOOR_Y + 7, 2, "spruce_stairs", {"facing": "south", "half": "bottom"})
        s.set(x, FLOOR_Y + 7, 3, "spruce_planks")
        s.set(x, FLOOR_Y + 7, 4, "spruce_planks")
        s.set(x, FLOOR_Y + 7, 5, "spruce_planks")
        s.set(x, FLOOR_Y + 7, 6, "spruce_planks")

    # Hanging lanterns high under canopy (Y=69 -> 4 full blocks clear air Y=65..68!)
    s.set(-3, FLOOR_Y + 5, 1, "lantern", {"hanging": "true"})
    s.set(0, FLOOR_Y + 6, 3, "lantern", {"hanging": "true"})
    s.set(3, FLOOR_Y + 5, 1, "lantern", {"hanging": "true"})

    # 4. Team wool flag on upper rear-right corner (x=+6, z=+6): 6-block mast + solid 4x3 banner
    for y in range(FLOOR_Y + 8, FLOOR_Y + 14):  # Y=72..77
        s.set(6, y, 6, "oak_fence")
    for fx in (5, 4, 3, 2):
        for y in range(FLOOR_Y + 11, FLOOR_Y + 14):  # Y=75..77
            s.set(fx, y, 6, wool_mat)

    # 5. Clear competitive interior (ZERO crafting_table, furnace, barrel, wheat, counter!)
    s.set(-5, FLOOR_Y + 1, 5, "chest", {"facing": "north", "type": "single"})
    s.set(5, FLOOR_Y + 1, 5, "ender_chest", {"facing": "north"})

    # Bed centered front-mid with >=2 clear blocks on every side
    s.set(0, FLOOR_Y + 1, -3, bed_mat, {"facing": "north", "part": "foot"})
    s.set(0, FLOOR_Y + 1, -4, bed_mat, {"facing": "north", "part": "head"})

    # Semantic markers (rotated automatically with the base)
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
                    for y in range(base_y + 1, base_y + 6):  # Y=126..130
                        s.set(x, y, z, "spruce_log", {"axis": "y"})
                else:
                    for y in range(base_y + 1, base_y + 4):  # Y=126..128
                        s.set(x, y, z, "iron_bars")
                    s.set(x, base_y + 4, z, "barrier")
                    s.set(x, base_y + 5, z, "barrier")

    # 4 corner lanterns + 4 vertical chain cables climbing to Y=152
    for lx, lz in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        s.set(lx, base_y + 1, lz, "lantern", {"hanging": "false"})
    for cx, cz in ((-5, -5), (5, -5), (-5, 5), (5, 5)):
        for y in range(base_y + 6, 153):
            s.set(cx, y, cz, "chain", {"axis": "y"})
    # Discreet hanging vines on 1 outer corner (+5, +6)
    for y in range(base_y + 4, base_y - 2, -1):
        s.set(5, y, 6, "vine", {"north": "true"})
    s.add_marker("prelobby_spawn", pos=(0, base_y + 1, 0))
    return s

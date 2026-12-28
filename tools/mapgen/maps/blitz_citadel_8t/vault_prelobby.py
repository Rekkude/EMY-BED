"""1:1 closed panoramic octagonal 'La Bóveda del Cielo' prelobby for `blitz_citadel_8t`.

Centered at (0, 95, 0), radius = 10, Y = 87..105:
- Stepped rocky underside hull (Y=87..94) in sandstone, red_sandstone, orange_terracotta & stone
- 8 chiseled_sandstone + gold_block pillars, arched sandstone lintels, panoramic tinted glass (360° closed!)
- Golden octagonal pyramidal dome (gold_block + sandstone_stairs) with central spire & 4 corner pinnacles
- Central transparent glass skylight (r <= 3 at Y=95) overlooking `La Banca`
- Radial orange/red terracotta & smooth_sandstone floor carpets
- Interior Mini-Bazar stall (red/white/orange striped awning), treasure gold piles & cactus pots
- Upper circular balcony walkway (Y=99) with fence railing
- Interactive 7-jump Parkour del Balcón Dorado (start plate -> Y=99 gold finish plate)
- 2 Impulsores de Espejismo launchpads (heavy_weighted_pressure_plate)
- Safe spawn at (0.5, 96.0, 5.5) looking north toward the skylight & mini-bazar
"""
from __future__ import annotations

import math
from typing import Tuple

from core.voxel import VoxelScene

BASE_Y = 95
RADIUS = 10
BALCONY_Y = 99


def _oct_dist(x: int, z: int) -> float:
    ax, az = abs(x), abs(z)
    return max(ax, az, (ax + az) * 0.72)


def _hull_mat(x: int, y: int, z: int) -> str:
    h = abs(x * 73856093 ^ y * 19349663 ^ z * 83492791) % 10
    if h < 4:
        return "sandstone"
    if h < 7:
        return "orange_terracotta"
    if h < 9:
        return "red_sandstone"
    return "stone"


def build_sky_vault_prelobby() -> VoxelScene:
    s = VoxelScene("la_boveda_del_cielo")
    r_max = float(RADIUS)

    # 1. Organic stepped rocky underside hull (Y = 87..94) + Main Floor (Y = 95)
    for x in range(-RADIUS, RADIUS + 1):
        for z in range(-RADIUS, RADIUS + 1):
            od = _oct_dist(x, z)
            r = math.hypot(x, z)
            if od > r_max + 0.15:
                continue

            # Underside hull tapering down to Y = 87 (zero flat bottom!)
            if r > 3.1:
                depth = max(1, int(round(8.0 - od * 0.65 + (abs(x * 3 - z * 5) % 2))))
                for dy in range(1, depth + 1):
                    yy = BASE_Y - dy
                    if yy >= 87:
                        s.set(x, yy, z, _hull_mat(x, yy, z))

            # Main floor (Y = 95)
            if r <= 3.1:
                s.set(x, BASE_Y, z, "glass")
            elif od >= r_max - 0.9:
                s.set(x, BASE_Y, z, "smooth_sandstone")
            elif (abs(x) <= 1 or abs(z) <= 1) and r > 3.1:
                s.set(x, BASE_Y, z, "orange_terracotta" if (x + z) % 2 == 0 else "red_terracotta")
            elif abs(abs(x) - abs(z)) <= 1 and r > 3.1:
                s.set(x, BASE_Y, z, "red_terracotta" if (x + z) % 2 == 0 else "orange_terracotta")
            else:
                s.set(x, BASE_Y, z, "smooth_sandstone" if (x + z) % 2 == 0 else "sandstone")

    # Ornamental skylight frame (r ~ 3.2..3.9)
    for x in range(-4, 5):
        for z in range(-4, 5):
            r = math.hypot(x, z)
            if 3.1 < r <= 3.9:
                s.set(x, BASE_Y, z, "chiseled_sandstone" if (x + z) % 2 == 0 else "gold_block")

    # 2. 360° closed panoramic walls (Y = 96..100) — 8 gold-accented pillars + tinted glass
    for x in range(-RADIUS, RADIUS + 1):
        for z in range(-RADIUS, RADIUS + 1):
            od = _oct_dist(x, z)
            if r_max - 0.95 <= od <= r_max + 0.15:
                is_pillar = (x == 0 and abs(z) >= RADIUS - 1) or (z == 0 and abs(x) >= RADIUS - 1) or (abs(x) == abs(z) and abs(x) >= 6)
                if is_pillar:
                    for dy in range(1, 7):
                        s.set(x, BASE_Y + dy, z, "gold_block" if dy in (3, 6) else "chiseled_sandstone")
                else:
                    s.set(x, BASE_Y + 1, z, "sandstone")
                    for dy in range(2, 6):
                        s.set(x, BASE_Y + dy, z, "yellow_stained_glass" if (x + z + dy) % 3 == 0 else "glass")
                    s.set(x, BASE_Y + 6, z, "smooth_sandstone")

    # 3. Upper circular balcony walkway (Y = 99) hugging the interior perimeter
    for x in range(-RADIUS + 1, RADIUS):
        for z in range(-RADIUS + 1, RADIUS):
            od = _oct_dist(x, z)
            if r_max - 2.35 <= od <= r_max - 1.05:
                s.set(x, BALCONY_Y, z, "smooth_sandstone" if (x + z) % 2 == 0 else "orange_terracotta")
                # Low inner railing (open gap near parkour landing at (-5, 5) / launchpads)
                if od <= r_max - 1.95 and (x, z) not in ((-7, 0), (7, 0), (0, -7)):
                    s.set(x, BALCONY_Y + 1, z, "oak_fence")

    # 4. Golden octagonal pyramidal dome roof (Y = 101..104) + spire & 4 pinnacles
    for dy, rad in ((6, 10.0), (7, 8.0), (8, 5.8), (9, 3.6), (10, 1.5)):
        yy = BASE_Y + dy
        for x in range(-RADIUS, RADIUS + 1):
            for z in range(-RADIUS, RADIUS + 1):
                od = _oct_dist(x, z)
                if dy == 10:
                    if od <= rad + 0.3:
                        s.set(x, yy, z, "gold_block")
                elif rad - 1.7 <= od <= rad + 0.35:
                    on_rib = (x == 0 or z == 0 or abs(x) == abs(z))
                    s.set(x, yy, z, "sandstone" if (on_rib and dy < 9) else "gold_block")
    # Central spire & 4 corner pinnacles
    s.set(0, BASE_Y + 11, 0, "glowstone")
    s.set(0, BASE_Y + 12, 0, "gold_block")
    for px, pz in ((-7, -7), (7, -7), (-7, 7), (7, 7)):
        s.set(px, BASE_Y + 7, pz, "sandstone")
        s.set(px, BASE_Y + 8, pz, "lantern")
    # Hanging interior lanterns from arch ribs
    for lx, lz in ((-6, 0), (6, 0), (0, -6), (0, 6)):
        s.set(lx, BASE_Y + 5, lz, "lantern", {"hanging": "true"})

    # 5. Mini-Bazar interior stall at the north side (z = -7..-5, x = -2..2)
    for sx in (-2, 2):
        s.set(sx, BASE_Y + 1, -7, "spruce_planks")
        s.set(sx, BASE_Y + 2, -7, "oak_fence")
        s.set(sx, BASE_Y + 2, -5, "oak_fence")
    for sx in (-1, 0, 1):
        s.set(sx, BASE_Y + 1, -5, "spruce_planks")
    s.set(-2, BASE_Y + 1, -6, "chest", {"facing": "south"})
    s.set( 2, BASE_Y + 1, -6, "chest", {"facing": "south"})
    for sx in range(-2, 3):
        for sz in (-7, -6, -5):
            aw = "red_wool" if sx % 2 == 0 else ("white_wool" if sz == -6 else "orange_wool")
            s.set(sx, BASE_Y + 3, sz, aw)

    # 6. Esquinas del Tesoro (gold piles + cactus accents)
    for gx, gz in ((-6, -6), (6, -6), (-6, 6), (6, 6)):
        s.set(gx, BASE_Y + 1, gz, "gold_block")
        s.set(gx + (1 if gx < 0 else -1), BASE_Y + 1, gz, "gold_block")
        s.set(gx, BASE_Y + 2, gz, "gold_block")

    # 7. Interactive Parkour del Balcón Dorado (start plate -> 7 hops -> Y=99 gold finish plate)
    s.set(-4, BASE_Y + 1, 5, "stone_pressure_plate")  # Start marker
    hops: Tuple[Tuple[int, int, int], ...] = (
        (-5, BASE_Y + 1, 3),
        (-6, BASE_Y + 2, 1),
        (-6, BASE_Y + 2, -2),
        (-5, BASE_Y + 3, -4),
        (-3, BASE_Y + 3, -5),
        (-1, BASE_Y + 4, -7),
    )
    for hx, hy, hz in hops:
        s.set(hx, hy, hz, "sandstone_slab")
    s.set(0, BALCONY_Y, -7, "gold_block")
    s.set(0, BALCONY_Y + 1, -7, "light_weighted_pressure_plate")  # Finish plate!

    # 8. 2 Impulsores de Espejismo (Launchpads on East & West flanks -> launch to Y=99 balcony!)
    s.set(-7, BASE_Y + 1, 0, "heavy_weighted_pressure_plate")
    s.set( 7, BASE_Y + 1, 0, "heavy_weighted_pressure_plate")

    # Markers
    s.add_marker("spawn", pos=(0, BASE_Y + 1, 5), yaw=180.0, pitch=0.0)
    s.add_marker("hologram", pos=(0, BASE_Y + 2, 0))
    s.add_marker("parkour_start", pos=(-4, BASE_Y + 1, 5))
    s.add_marker("parkour_finish", pos=(0, BALCONY_Y + 1, -7))
    s.add_marker("launchpad", pos=(-7, BASE_Y + 1, 0))
    s.add_marker("launchpad", pos=( 7, BASE_Y + 1, 0))
    return s

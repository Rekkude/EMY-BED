"""Assembles, validates, exports (.txt, .schem, arena.yml, metadata.json) and previews `laberinto_claro`."""
from __future__ import annotations

import json
import math
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]  # tools/mapgen
sys.path.insert(0, str(ROOT))

from core.compat import downgrade_scene_1_8_8
from core.exporters import export_sponge_schem, export_studio_txt
from core.renderer import render_isometric, render_side_profile, render_top_down_y64
from core.voxel import VoxelScene
from maps.laberinto_claro.modules import (
    DIAMOND_OFFSETS,
    FLOOR_Y,
    MID_RADIUS,
    TEAM_SPECS,
    build_diamond_island,
    build_mid_labyrinth,
    build_prelobby_cage,
    build_team_base,
)

OUT_DIR = ROOT / "out" / "laberinto_claro"
MOD_DIR = ROOT / "out" / "modulos"
PREV_DIR = OUT_DIR / "previews"


def _nearest_diamond(px: int, pz: int) -> tuple[int, int, int]:
    best = min(DIAMOND_OFFSETS, key=lambda d: (d[0] - px) ** 2 + (d[2] - pz) ** 2)
    return best


def build_arena_yml(scene: VoxelScene) -> str:
    spawns = {m["team"]: m for m in scene.markers.get("spawn", [])}
    forges = {m["team"]: m for m in scene.markers.get("forge", [])}
    beds = {m["team"]: m for m in scene.markers.get("bed_foot", [])}
    lines = [
        "schema: 1",
        "teams: 8",
        "capacity: 2",
        "radius: 90",
        "floor: 38",
        "mode: CLASSIC",
        "published: true",
        "relay:",
        "- 0.5",
        f"- {FLOOR_Y + 1}.0",
        "- 0.5",
        "- 0.0",
        "- 0.0",
        "team:",
    ]
    for idx, tname, bed_mat, _wool, _steps, _off, yaw in TEAM_SPECS:
        sp = spawns[tname]["pos"]
        fg = forges[tname]["pos"]
        bd = beds[tname]
        bp = bd["pos"]
        bf = bd["facing"].upper()
        dm = _nearest_diamond(sp[0], sp[2])
        lines += [
            f"  '{idx}':",
            "    spawn:",
            f"    - {sp[0] + 0.5}",
            f"    - {float(sp[1])}",
            f"    - {sp[2] + 0.5}",
            f"    - {yaw}",
            "    - 0.0",
            "    anchor:",
            f"    - {float(bp[0])}",
            f"    - {float(bp[1])}",
            f"    - {float(bp[2])}",
            "    - 0.0",
            "    - 0.0",
            "    generator:",
            f"    - {fg[0] + 0.5}",
            f"    - {float(fg[1])}",
            f"    - {fg[2] + 0.5}",
            "    - 0.0",
            "    - 0.0",
            f"    bed: {bed_mat.upper()}:{bf}",
            "    diamonds:",
            f"    - {dm[0] + 0.5}",
            f"    - {float(FLOOR_Y + 1)}",
            f"    - {dm[2] + 0.5}",
            "    - 0.0",
            "    - 0.0",
        ]
    lines.append("physical-economy: true")
    lines.append("display-name: El Laberinto del Claro")
    return "\n".join(lines) + "\n"


def validate_scene(scene: VoxelScene) -> list[str]:
    counts = scene.counts()
    errors = []
    for forbidden in ("stripped_bamboo_block", "moss_block", "moss_carpet", "birch_log", "nether_bricks", "crafting_table", "furnace", "barrel"):
        if counts.get(forbidden, 0) > 0:
            errors.append(f"Forbidden block {forbidden}={counts[forbidden]}")
    if counts.get("emerald_block", 0) != 1:
        errors.append(f"Expected 1 emerald_block, got {counts.get('emerald_block', 0)}")
    if counts.get("diamond_block", 0) != 4:
        errors.append(f"Expected 4 diamond_block, got {counts.get('diamond_block', 0)}")
    if counts.get("iron_trapdoor", 0) != 40:
        errors.append(f"Expected 40 iron_trapdoor, got {counts.get('iron_trapdoor', 0)}")
    if counts.get("chest", 0) != 8 or counts.get("ender_chest", 0) != 8:
        errors.append(f"Expected 8 chest/ender_chest, got {counts.get('chest',0)}/{counts.get('ender_chest',0)}")
    for _i, _n, bed_mat, wool_mat, *_ in TEAM_SPECS:
        if counts.get(bed_mat, 0) != 2:
            errors.append(f"Expected 2 halves of {bed_mat}, got {counts.get(bed_mat, 0)}")
        if counts.get(wool_mat, 0) != 12:
            errors.append(f"Expected 12 blocks of {wool_mat}, got {counts.get(wool_mat, 0)}")
    # Check 0 bridges in cardinal void gap between Mid (r=28) and Diamond islands (46-3=43)
    gap_blocks = 0
    for (x, y, z) in scene.blocks:
        if 30 <= abs(x) <= 41 and abs(z) <= 2 and 62 <= y <= 66:
            gap_blocks += 1
        if 30 <= abs(z) <= 41 and abs(x) <= 2 and 62 <= y <= 66:
            gap_blocks += 1
    if gap_blocks > 0:
        errors.append(f"Prebuilt bridge blocks in void gap: {gap_blocks}")
    return errors


def measure_gaps(scene: VoxelScene) -> dict[str, float]:
    def edge_dist(pts_a, pts_b) -> float:
        best = 9999.0
        for ax, az in pts_a:
            for bx, bz in pts_b:
                d = math.hypot(ax - bx, az - bz)
                if d < best:
                    best = d
        return round(best - 1.0, 2)

    mid_pts = [(x, z) for (x, y, z) in scene.blocks if y == FLOOR_Y and math.hypot(x, z) <= MID_RADIUS + 1]
    dia_pts = [(x, z) for (x, y, z) in scene.blocks if y == FLOOR_Y and abs(x) <= 3 and 42 <= z <= 50]
    base_a = [(x, z) for (x, y, z) in scene.blocks if y == FLOOR_Y and 15 <= x <= 29 and 46 <= z <= 60]
    base_b = [(x, z) for (x, y, z) in scene.blocks if y == FLOOR_Y and -29 <= x <= -15 and 46 <= z <= 60]
    return {
        "mid_to_diamond": edge_dist(mid_pts, dia_pts),
        "mid_to_base": edge_dist(mid_pts, base_a),
        "base_to_diamond": edge_dist(base_a, dia_pts),
        "base_to_neighbor_base": edge_dist(base_a, base_b),
    }


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    MOD_DIR.mkdir(parents=True, exist_ok=True)
    PREV_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Build standalone modules
    mod_mid = build_mid_labyrinth()
    mod_base_red = build_team_base("rojo", "red_bed", "red_wool")
    mod_diamond = build_diamond_island()
    mod_jaula = build_prelobby_cage(base_y=125)

    schem_ok = True
    for mname, mscene in [
        ("mod_mid_labyrinth", mod_mid),
        ("mod_base_roja", mod_base_red),
        ("mod_diamante", mod_diamond),
        ("mod_prelobby_jaula", mod_jaula),
    ]:
        export_studio_txt(mscene, MOD_DIR / f"{mname}.txt", header_comment=f"EMY-BED module {mname} (1.21.4)")
        ok = export_sponge_schem(mscene, MOD_DIR / f"{mname}.schem")
        schem_ok = schem_ok and ok

    # 2. Assemble main 13-island arena (0 bridges; prelobby cage kept separate as requested)
    arena = VoxelScene("laberinto_claro")
    arena.merge(mod_mid)

    for idx, tname, bed_mat, wool_mat, steps_cw, offset, _yaw in TEAM_SPECS:
        base = build_team_base(tname, bed_mat, wool_mat, seed=7070 + idx * 37)
        arena.merge(base, steps_cw=steps_cw, offset=offset)

    for i, off in enumerate(DIAMOND_OFFSETS):
        arena.merge(build_diamond_island(seed=6060 + i * 29), steps_cw=i, offset=off)

    errs = validate_scene(arena)
    if errs:
        print("VALIDATION FAILED:")
        for e in errs:
            print(" -", e)
        sys.exit(1)

    gaps = measure_gaps(arena)

    # 3. Export .txt (1.21.4 & 1.8.8), .schem, arena.yml, metadata.json
    sha = export_studio_txt(arena, OUT_DIR / "construccion.txt", header_comment="EMY-BED laberinto_claro (1.21.4) generated by tools/mapgen")
    arena_188 = downgrade_scene_1_8_8(arena)
    sha_188 = export_studio_txt(arena_188, OUT_DIR / "construccion_1_8_8.txt", header_comment="EMY-BED laberinto_claro (1.8.8 compat)")
    export_sponge_schem(arena, OUT_DIR / "laberinto_claro.schem")
    (OUT_DIR / "arena.yml").write_text(build_arena_yml(arena), encoding="utf-8")

    (mnx, mny, mnz), (mxx, mxy, mxz) = arena.bounds()
    chunks = {(x >> 4, z >> 4) for (x, _y, z) in arena.blocks}
    meta = {
        "schema_version": 1,
        "arena_id": "laberinto_claro",
        "mc_version": "1.21.4",
        "biome": "emybed:laberinto_claro",
        "time": 12500,
        "do_daylight_cycle": False,
        "do_weather_cycle": False,
        "block_count": len(arena.blocks),
        "chunk_count": len(chunks),
        "bed_count": 8,
        "generator_count": 13,
        "npc_count": 16,
        "bounds": {"min": [mnx, mny, mnz], "max": [mxx, mxy, mxz]},
        "sha256_construccion": sha,
        "sha256_1_8_8": sha_188,
        "gaps_blocks": gaps,
        "prelobby_cage": {"module": "mod_prelobby_jaula", "spawn": [0.5, 126.0, 0.5], "base_y": 125},
        "intro_cameras": [
            {"t": [0.0, 2.5], "from": [68, 102, 68], "to": [68, 102, 68], "look_at": [0, 66, 0], "note": "Plano general 13 islas"},
            {"t": [2.5, 5.0], "from": [-48, 73, -20], "to": [-28, 70, -12], "look_at": [-6, 67, -2], "note": "Aproximación arco del muro"},
            {"t": [5.0, 7.5], "from": [14, 84, -14], "to": [6, 74, -6], "look_at": [0, 64, 0], "note": "Picado laberinto a La Caja"},
            {"t": [7.5, 10.0], "relative_to_base": [0, 8, 8], "look_at": "bed_and_mid", "note": "Órbita base propia"},
        ],
        "generators": {
            "emerald": {"interval_s": 25, "coords": [[0.5, 65.0, 0.5]]},
            "diamond": {"interval_s": 25, "coords": [[d[0] + 0.5, 65.0, d[2] + 0.5] for d in DIAMOND_OFFSETS]},
        },
        "saved_at": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    }
    (OUT_DIR / "metadata.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")

    # 4. Render 5 crisp PNG previews (warm amber sunset backdrop!)
    import core.renderer as rnd
    rnd.BG_FOG = (212, 174, 122)
    render_top_down_y64(arena, PREV_DIR / "01_planta_y64.png", floor_y=FLOOR_Y)
    render_side_profile(arena, PREV_DIR / "02_corte_lateral.png", z_band=(-12, 12))
    render_isometric(arena, PREV_DIR / "03_iso_arena.png", "laberinto_claro — Vista Isométrica Completa (13 islas, 0 puentes)", tile_w=8, tile_h=4, cube_h=5)
    red_npcs = [(-4, FLOOR_Y + 1, -1, "TIENDA", (60, 180, 220)), (4, FLOOR_Y + 1, -1, "MEJORAS", (80, 200, 90))]
    render_isometric(mod_base_red, PREV_DIR / "04_iso_base_roja.png", "mod_base_roja — Base 13x13 (cutaway, bandera, forja plana)", tile_w=28, tile_h=14, cube_h=17, yaw_steps=2, extra_npcs=red_npcs)
    render_isometric(mod_mid, PREV_DIR / "05_zoom_mid_caja.png", "mod_mid_labyrinth — Zoom Laberinto y La Caja (R=28)", tile_w=12, tile_h=6, cube_h=7)

    c = arena.counts()
    c188 = arena_188.counts()
    print(f"OK laberinto_claro: blocks_1_21_4={len(arena.blocks)}, blocks_1_8_8={len(arena_188.blocks)}, chunks={len(chunks)}, schem={schem_ok}")
    print(f"  sha256={sha}")
    print(f"  beds: " + ", ".join(f"{n}={c.get(bm,0)//2}" for _i, n, bm, *_ in TEAM_SPECS))
    print(f"  wool: " + ", ".join(f"{n}={c.get(wm,0)}" for _i, n, _b, wm, *_ in TEAM_SPECS))
    print(f"  emerald={c.get('emerald_block',0)}, diamond={c.get('diamond_block',0)}, iron_trapdoor={c.get('iron_trapdoor',0)}, chest={c.get('chest',0)}, ender_chest={c.get('ender_chest',0)}")
    print(f"  1.21.4 lights/chains: lantern={c.get('lantern',0)}, torch={c.get('torch',0)}, iron_bars={c.get('iron_bars',0)}, vine={c.get('vine',0)}")
    print(f"  1.8.8 fallbacks: torch={c188.get('torch',0)}, smooth_brick={c188.get('smooth_brick',0)}, spruce_wood_stairs={c188.get('spruce_wood_stairs',0)}, wood_step={c188.get('wood_step',0)}")
    print(f"  gaps={gaps}")
    print(f"  jaula_blocks={len(mod_jaula.blocks)}")


if __name__ == "__main__":
    main()

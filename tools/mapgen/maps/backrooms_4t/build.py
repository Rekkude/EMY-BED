"""Assembles, validates, exports (.txt, .schem, arena.yml) and previews `backrooms_4t`."""
from __future__ import annotations

import hashlib
import json
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]  # tools/mapgen
sys.path.insert(0, str(ROOT))

from core.compat import downgrade_scene_1_8_8
from core.exporters import export_sponge_schem, export_studio_txt
from core.renderer import render_isometric, render_side_profile, render_top_down_y64
from core.voxel import VoxelScene
from maps.backrooms_4t.modules import (
    DIAMOND_OFFSET,
    FLOOR_Y,
    TEAM_SPECS,
    build_diamond_island,
    build_mid_full,
    build_mid_quadrant,
    build_team_base,
)

OUT_DIR = ROOT / "out" / "backrooms_4t"
MOD_DIR = ROOT / "out" / "modulos"
PREV_DIR = OUT_DIR / "previews"


def build_arena_yml(scene: VoxelScene) -> str:
    spawns = {m["team"]: m for m in scene.markers.get("spawn", [])}
    forges = {m["team"]: m for m in scene.markers.get("forge", [])}
    beds = {m["team"]: m for m in scene.markers.get("bed_foot", [])}
    dias = [m["pos"] for m in scene.markers.get("diamond", [])]
    lines = [
        "schema: 1",
        "teams: 4",
        "capacity: 2",
        "radius: 80",
        "floor: 38",
        "mode: CLASSIC",
        "published: true",
        "relay:",
        f"- 0.5",
        f"- {FLOOR_Y + 1}.0",
        f"- 0.5",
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
        dm = dias[idx]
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
            f"    - {float(dm[1])}",
            f"    - {dm[2] + 0.5}",
            "    - 0.0",
            "    - 0.0",
        ]
    lines.append("physical-economy: true")
    return "\n".join(lines) + "\n"


def validate_scene(scene: VoxelScene) -> list[str]:
    counts = scene.counts()
    errors = []
    for forbidden in ("birch_log", "stripped_birch_log", "stripped_bamboo_block", "nether_bricks", "crafting_table", "furnace", "white_stained_glass_pane", "blue_stained_glass"):
        if counts.get(forbidden, 0) > 0:
            errors.append(f"Forbidden block {forbidden}={counts[forbidden]}")
    if counts.get("emerald_block", 0) != 1:
        errors.append(f"Expected 1 emerald_block, got {counts.get('emerald_block', 0)}")
    if counts.get("diamond_block", 0) != 4:
        errors.append(f"Expected 4 diamond_block, got {counts.get('diamond_block', 0)}")
    for bed in ("red_bed", "blue_bed", "green_bed", "yellow_bed"):
        if counts.get(bed, 0) != 2:
            errors.append(f"Expected 2 halves of {bed}, got {counts.get(bed, 0)}")
    for wool in ("red_wool", "blue_wool", "green_wool", "yellow_wool"):
        if counts.get(wool, 0) != 12:
            errors.append(f"Expected 12 blocks of {wool}, got {counts.get(wool, 0)}")
    # Check 0 bridges in void gap between Mid (r=18) and Bases (46-5=41)
    gap_blocks = 0
    for (x, y, z) in scene.blocks:
        if 20 <= abs(x) <= 37 and abs(z) <= 2 and 62 <= y <= 66:
            gap_blocks += 1
        if 20 <= abs(z) <= 37 and abs(x) <= 2 and 62 <= y <= 66:
            gap_blocks += 1
    if gap_blocks > 0:
        errors.append(f"Prebuilt bridge blocks in void gap: {gap_blocks}")
    return errors


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    MOD_DIR.mkdir(parents=True, exist_ok=True)
    PREV_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Build reusable modules separately for Axiom / Litematica / FAWE
    mod_mid_q = build_mid_quadrant()
    mod_base_red = build_team_base("rojo", "red_bed", "red_wool")
    mod_diamond = build_diamond_island()

    schem_ok = True
    for mname, mscene in [
        ("mod_mid_cuadrante", mod_mid_q),
        ("mod_base_roja", mod_base_red),
        ("mod_diamante", mod_diamond),
    ]:
        export_studio_txt(mscene, MOD_DIR / f"{mname}.txt", header_comment=f"EMY-BED module {mname} (1.21.4)")
        ok = export_sponge_schem(mscene, MOD_DIR / f"{mname}.schem")
        schem_ok = schem_ok and ok

    # 2. Assemble full backrooms_4t arena (9 independent islands, 0 bridges)
    arena = VoxelScene("backrooms_4t")
    arena.merge(build_mid_full())

    for _idx, tname, bed_mat, wool_mat, steps_cw, offset, _yaw in TEAM_SPECS:
        base = build_team_base(tname, bed_mat, wool_mat, seed=3030 + _idx * 31)
        arena.merge(base, steps_cw=steps_cw, offset=offset)

    dia_coords = [
        (DIAMOND_OFFSET, 0, DIAMOND_OFFSET),
        (DIAMOND_OFFSET, 0, -DIAMOND_OFFSET),
        (-DIAMOND_OFFSET, 0, -DIAMOND_OFFSET),
        (-DIAMOND_OFFSET, 0, DIAMOND_OFFSET),
    ]
    for i, off in enumerate(dia_coords):
        arena.merge(build_diamond_island(seed=4040 + i * 29), steps_cw=i, offset=off)

    errs = validate_scene(arena)
    if errs:
        print("VALIDATION FAILED:")
        for e in errs:
            print(" -", e)
        sys.exit(1)

    # 3. Export .txt (1.21.4 & 1.8.8), .schem, arena.yml, and StudioBlueprint metadata.json
    sha = export_studio_txt(arena, OUT_DIR / "construccion.txt", header_comment="EMY-BED backrooms_4t (1.21.4) generated by tools/mapgen")
    arena_188 = downgrade_scene_1_8_8(arena)
    export_studio_txt(arena_188, OUT_DIR / "construccion_1_8_8.txt", header_comment="EMY-BED backrooms_4t (1.8.8 compat)")
    export_sponge_schem(arena, OUT_DIR / "backrooms_4t.schem")
    (OUT_DIR / "arena.yml").write_text(build_arena_yml(arena), encoding="utf-8")

    (mnx, mny, mnz), (mxx, mxy, mxz) = arena.bounds()
    chunks = {(x >> 4, z >> 4) for (x, _y, z) in arena.blocks}
    meta = {
        "schema_version": 1,
        "arena_id": "backrooms_4t",
        "mc_version": "1.21.4",
        "biome": "emybed:backrooms_level0",
        "block_count": len(arena.blocks),
        "chunk_count": len(chunks),
        "bed_count": 4,
        "generator_count": 9,
        "npc_count": 8,
        "bounds": {"min": [mnx, mny, mnz], "max": [mxx, mxy, mxz]},
        "sha256_construccion": sha,
        "saved_at": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    }
    (OUT_DIR / "metadata.json").write_text(json.dumps(meta, separators=(",", ":")), encoding="utf-8")

    # 4. Render 4 visual PNG previews
    render_top_down_y64(arena, PREV_DIR / "01_planta_y64.png", floor_y=FLOOR_Y)
    render_side_profile(arena, PREV_DIR / "02_corte_lateral.png", z_band=(-14, 14))
    render_isometric(arena, PREV_DIR / "03_iso_arena.png", "backrooms_4t — Vista Isométrica Completa (9 islas, 0 puentes)", tile_w=10, tile_h=5, cube_h=6)
    red_npcs = [
        (-4, FLOOR_Y + 1, -1, "TIENDA", (60, 180, 220)),
        (4, FLOOR_Y + 1, -1, "MEJORAS", (80, 200, 90)),
    ]
    render_isometric(mod_base_red, PREV_DIR / "04_iso_base_roja.png", "mod_base_roja — Base 11x11 (cutaway, bandera, forja plana)", tile_w=34, tile_h=17, cube_h=20, yaw_steps=2, extra_npcs=red_npcs)

    c = arena.counts()
    print(f"OK backrooms_4t: blocks={len(arena.blocks)}, chunks={len(chunks)}, schem={schem_ok}, sha256={sha}")
    print(f"  beds: red={c.get('red_bed',0)//2}, blue={c.get('blue_bed',0)//2}, green={c.get('green_bed',0)//2}, yellow={c.get('yellow_bed',0)//2}")
    print(f"  mid_portals=4 (8 pillars 2x2), end_rod={c.get('end_rod',0)}, chain={c.get('chain',0)}, sea_lantern={c.get('sea_lantern',0)}")
    print(f"  emerald={c.get('emerald_block',0)}, diamond={c.get('diamond_block',0)}, iron_trapdoor={c.get('iron_trapdoor',0)}")
    print(f"  forbidden: birch_log={c.get('birch_log',0)}, stripped_bamboo={c.get('stripped_bamboo_block',0)}, crafting_table={c.get('crafting_table',0)}, furnace={c.get('furnace',0)}")
    print(f"  previews: {PREV_DIR}")


if __name__ == "__main__":
    main()

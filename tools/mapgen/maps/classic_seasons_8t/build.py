"""Assembles, strictly validates (delta == 0.0 symmetry!), exports and renders previews for `classic_seasons_8t` ("Estaciones")."""
from __future__ import annotations

import json
import math
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))

from core.compat import downgrade_scene_1_8_8
from core.exporters import export_sponge_schem, export_studio_txt
import core.renderer as rnd
from core.renderer import render_isometric, render_side_profile, render_top_down_y64
from core.voxel import VoxelScene
from maps.classic_seasons_8t.modules import (
    EMERALD_COORDS,
    FLOOR_Y,
    PRELOBBY_Y,
    QUADRANT_SPECS,
    TEAM_SPECS,
    VOID_Y,
    build_central_dome,
    build_diamond_island,
    build_prelobby,
    build_ring_quadrant,
    build_team_base,
)

OUT_DIR = ROOT / "out" / "classic_seasons_8t"
PREV_DIR = OUT_DIR / "previews"


def _nearest_diamond(px: int, pz: int) -> tuple[int, int, int]:
    return min((q[2] for q in QUADRANT_SPECS), key=lambda d: (d[0] - px) ** 2 + (d[2] - pz) ** 2)


def build_arena_yml(scene: VoxelScene) -> str:
    spawns = {m["team"]: m for m in scene.markers.get("spawn", [])}
    forges = {m["team"]: m for m in scene.markers.get("forge", [])}
    beds = {m["team"]: m for m in scene.markers.get("bed_foot", [])}
    lines = [
        "schema: 1",
        "teams: 8",
        "capacity: 1",
        "radius: 90",
        f"floor: {VOID_Y}",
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
    for idx, tname, _sk, bed_mat, _wool, _steps, _off, yaw in TEAM_SPECS:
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
    lines += [
        "physical-economy: true",
        "display-name: Estaciones",
        "emeralds:",
    ]
    for ex, ey, ez in EMERALD_COORDS:
        lines.append(f"- [{ex + 0.5}, {ey + 1.0}, {ez + 0.5}]")
    lines += [
        "prelobby:",
        "  name: Observatorio de las 4 Estaciones",
        "  spawn: [0.5, 96.0, 4.5]",
        "  base-y: 95",
        "  rescue-y: 94",
        "  rescue-radius: 10",
        "cameras:",
        "  style: panoramic_seasons",
        "  duration-seconds: 10.0",
        "  curve: CATMULL_ROM",
        "  end-sound: ENTITY_EXPERIENCE_ORB_PICKUP",
        "  hero: {from: [42.0, 92.0, 42.0], look-at: [0.0, 64.0, 0.0]}",
        "  dome_skylight: {from: [0.0, 88.0, 18.0], look-at: [0.0, 65.0, 0.0]}",
        "  seasons_ring: {from: [-28.0, 74.0, 24.0], look-at: [0.0, 65.0, 0.0]}",
        "  island_showcase: {from: [52.0, 74.0, 52.0], look-at: [63.0, 65.0, 20.0]}",
    ]
    return "\n".join(lines) + "\n"


def validate_strict_symmetry(scene: VoxelScene) -> list[str]:
    errors = []
    counts = scene.counts()

    # 1. Zero blocks below Y = 46 & zero blocks outside arena radius (90)
    below46 = sum(1 for (_x, y, _z) in scene.blocks if y < 46)
    outside90 = sum(1 for (x, _y, z) in scene.blocks if math.hypot(x, z) > 90.0)
    if below46 > 0:
        errors.append(f"Blocks below Y=46: {below46}")
    if outside90 > 0:
        errors.append(f"Blocks outside radius 90: {outside90}")

    # 2. Exact entity/feature counts
    spawns = scene.markers.get("spawn", [])
    forges = scene.markers.get("forge", [])
    beds = scene.markers.get("bed_foot", [])
    shops = scene.markers.get("shop_npc", [])
    upgs = scene.markers.get("upgrade_npc", [])
    dias = scene.markers.get("diamond", [])
    emes = scene.markers.get("emerald", [])

    if len(spawns) != 8: errors.append(f"Expected 8 spawns, got {len(spawns)}")
    if len(forges) != 8: errors.append(f"Expected 8 forges, got {len(forges)}")
    if len(beds) != 8: errors.append(f"Expected 8 beds, got {len(beds)}")
    if len(shops) != 8: errors.append(f"Expected 8 shop NPCs, got {len(shops)}")
    if len(upgs) != 8: errors.append(f"Expected 8 upgrade NPCs, got {len(upgs)}")
    if len(dias) != 4: errors.append(f"Expected 4 diamond gens, got {len(dias)}")
    if len(emes) != 4: errors.append(f"Expected 4 emerald gens, got {len(emes)}")
    if counts.get("chest", 0) != 8: errors.append(f"Expected 8 chests, got {counts.get('chest', 0)}")
    if counts.get("ender_chest", 0) != 8: errors.append(f"Expected 8 ender_chests, got {counts.get('ender_chest', 0)}")
    if counts.get("diamond_block", 0) != 4: errors.append(f"Expected 4 diamond_block, got {counts.get('diamond_block', 0)}")

    # 3. EXACT mathematical symmetry (delta == 0.0) across ALL 8 teams
    center_dists = []
    dia_dists = []
    for sp in spawns:
        px, _py, pz = sp["pos"]
        center_dists.append(round(math.hypot(px, pz), 6))
        dm = _nearest_diamond(px, pz)
        dia_dists.append(round(math.hypot(px - dm[0], pz - dm[2]), 6))
    if len(set(center_dists)) != 1:
        errors.append(f"Asymmetric center distances: {center_dists}")
    if len(set(dia_dists)) != 1:
        errors.append(f"Asymmetric diamond distances: {dia_dists}")

    return errors


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    PREV_DIR.mkdir(parents=True, exist_ok=True)

    arena = VoxelScene("classic_seasons_8t")
    arena.merge(build_central_dome())

    for steps_cw, skey, _off in QUADRANT_SPECS:
        arena.merge(build_ring_quadrant(skey), steps_cw=steps_cw)
    for steps_cw, skey, off in QUADRANT_SPECS:
        arena.merge(build_diamond_island(skey), steps_cw=steps_cw, offset=off)
    for _idx, tname, skey, bed_mat, wool_mat, steps_cw, off, _yaw in TEAM_SPECS:
        arena.merge(build_team_base(tname, skey, bed_mat, wool_mat), steps_cw=steps_cw, offset=off)

    errs = validate_strict_symmetry(arena)
    if errs:
        print("SYMMETRY/VALIDATION FAILED:")
        for e in errs:
            print(" -", e)
        sys.exit(1)

    prelobby = build_prelobby()

    sha = export_studio_txt(arena, OUT_DIR / "construccion.txt", header_comment="EMY-BED classic_seasons_8t (Estaciones, 8T, 1.21.4)")
    arena_188 = downgrade_scene_1_8_8(arena)
    sha_188 = export_studio_txt(arena_188, OUT_DIR / "construccion_1_8_8.txt", header_comment="EMY-BED classic_seasons_8t (Estaciones, 8T, 1.8.8 compat)")
    export_studio_txt(prelobby, OUT_DIR / "prelobby.txt", header_comment="EMY-BED classic_seasons_8t prelobby (0,95,0)")
    prelobby_188 = downgrade_scene_1_8_8(prelobby)
    export_studio_txt(prelobby_188, OUT_DIR / "prelobby_1_8_8.txt", header_comment="EMY-BED classic_seasons_8t prelobby 1.8.8")
    schem_ok = export_sponge_schem(arena, OUT_DIR / "classic_seasons_8t.schem")
    (OUT_DIR / "arena.yml").write_text(build_arena_yml(arena), encoding="utf-8")

    (mnx, mny, mnz), (mxx, mxy, mxz) = arena.bounds()
    chunks = {(x >> 4, z >> 4) for (x, _y, z) in arena.blocks}
    meta = {
        "schema_version": 1,
        "arena_id": "classic_seasons_8t",
        "display_name": "Estaciones",
        "mc_version": "1.21.4",
        "mode": "CLASSIC",
        "teams": 8,
        "void_y": VOID_Y,
        "prelobby_y": PRELOBBY_Y,
        "block_count": len(arena.blocks),
        "chunk_count": len(chunks),
        "bed_count": 8,
        "forge_count": 8,
        "npc_count": 16,
        "diamond_gens": 4,
        "emerald_gens": 4,
        "min_y": mny,
        "max_y": mxy,
        "bounds": {"min": [mnx, mny, mnz], "max": [mxx, mxy, mxz]},
        "symmetry_center_dist": round(math.hypot(20, 63), 6),
        "symmetry_diamond_dist": round(math.hypot(10, 33), 6),
        "sha256_construccion": sha,
        "sha256_1_8_8": sha_188,
        "cameras": {
            "style": "panoramic_seasons",
            "duration_seconds": 10.0,
            "curve": "CATMULL_ROM",
            "intro_shots": [
                {"id": "hero", "title": "Las 4 Estaciones", "t": [0.0, 2.8], "from": [42.0, 92.0, 42.0], "to": [36.0, 86.0, 36.0], "look_at": [0.0, 64.0, 0.0], "easing": "ease_in_out"},
                {"id": "dome_skylight", "title": "El Domo Central", "t": [2.8, 5.4], "from": [0.0, 88.0, 18.0], "to": [0.0, 76.0, 14.0], "look_at": [0.0, 65.0, 0.0], "easing": "ease_in_out"},
                {"id": "seasons_ring", "title": "Anillo de Esmeraldas", "t": [5.4, 7.8], "from": [-28.0, 74.0, 24.0], "to": [-18.0, 72.0, 26.0], "look_at": [0.0, 65.0, 0.0], "easing": "ease_in_out"},
                {"id": "island_showcase", "title": "Tu Estaci\u00f3n", "t": [7.8, 10.0], "from": [52.0, 74.0, 52.0], "to": [56.0, 72.0, 38.0], "look_at": [63.0, 65.0, 20.0], "easing": "ease_out"},
            ],
        },
        "saved_at": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    }
    (OUT_DIR / "metadata.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")

    # Render PNG previews!
    rnd.BG_FOG = (162, 206, 238)
    render_top_down_y64(arena, PREV_DIR / "01_planta_y64.png", floor_y=FLOOR_Y)
    render_side_profile(arena, PREV_DIR / "02_corte_lateral.png", z_band=(-24, 24))
    render_isometric(arena, PREV_DIR / "03_iso_arena.png", "classic_seasons_8t — Estaciones (8 equipos, simetría exacta)", tile_w=5, tile_h=3, cube_h=4)
    sample_base = build_team_base("otono_rojo", "otono", "red_bed", "red_wool")
    render_isometric(sample_base, PREV_DIR / "04_iso_base_otono.png", "Estaciones — Isla Otoño (15x15 plantilla única)", tile_w=24, tile_h=12, cube_h=15, yaw_steps=2)
    ring_preview = VoxelScene("ring_center")
    ring_preview.merge(build_central_dome())
    for steps_cw, skey, _off in QUADRANT_SPECS:
        ring_preview.merge(build_ring_quadrant(skey), steps_cw=steps_cw)
    render_isometric(ring_preview, PREV_DIR / "05_iso_centro_anillo.png", "Estaciones — Anillo de 4 Estaciones + Domo Central", tile_w=10, tile_h=5, cube_h=6)

    print(f"OK classic_seasons_8t: blocks_1_21_4={len(arena.blocks)}, blocks_1_8_8={len(arena_188.blocks)}, prelobby={len(prelobby.blocks)}, chunks={len(chunks)}, schem={schem_ok}")
    print(f"  bounds=({mnx},{mny},{mnz})..({mxx},{mxy},{mxz}) | symmetry_center_dist={meta['symmetry_center_dist']} | symmetry_diamond_dist={meta['symmetry_diamond_dist']}")
    print(f"  markers: spawns=8, forges=8, beds=8, shops=8, upgrades=8, diamonds=4, emeralds=4")
    print(f"  sha256={sha}")


if __name__ == "__main__":
    main()

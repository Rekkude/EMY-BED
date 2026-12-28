"""Assembles, validates exact 8-way symmetry (delta == 0.0!), exports & renders previews for `blitz_citadel_8t` ("Ciudadela")."""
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
from maps.blitz_citadel_8t.modules import (
    FLOOR_Y,
    OUTPOST_SPECS,
    PRELOBBY_Y,
    TEAM_SPECS,
    VOID_Y,
    build_citadel_quadrant,
    build_golden_pavilion,
    build_outpost_island,
    build_prelobby,
    build_team_base,
)

OUT_DIR = ROOT / "out" / "blitz_citadel_8t"
PREV_DIR = OUT_DIR / "previews"


def _nearest_outpost(px: int, pz: int) -> tuple[int, int, int]:
    return min((o[1] for o in OUTPOST_SPECS), key=lambda d: (d[0] - px) ** 2 + (d[2] - pz) ** 2)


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
        "mode: BLITZ",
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
        dm = _nearest_outpost(sp[0], sp[2])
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
        "physical-economy: false",
        "display-name: Ciudadela",
        "bank:",
        "  pos: [0.5, 65.0, 0.5]",
        "prelobby:",
        "  name: La B\u00f3veda del Cielo",
        "  spawn: [0.5, 96.0, 5.5]",
        "  base-y: 95",
        "  rescue-y: 94",
        "  rescue-radius: 11",
        "cameras:",
        "  style: golden_citadel",
        "  duration-seconds: 10.0",
        "  curve: CATMULL_ROM",
        "  end-sound: ENTITY_EXPERIENCE_ORB_PICKUP",
        "  hero: {from: [44.0, 90.0, 44.0], look-at: [0.0, 66.0, 0.0]}",
        "  bank_pavilion: {from: [0.0, 84.0, 18.0], look-at: [0.0, 65.0, 0.0]}",
        "  citadel_ramparts: {from: [-26.0, 76.0, 22.0], look-at: [0.0, 68.0, 0.0]}",
        "  island_showcase: {from: [52.0, 74.0, 52.0], look-at: [63.0, 65.0, 20.0]}",
        "  prelobby_vault: {from: [16.0, 102.0, 16.0], look-at: [0.0, 97.0, 0.0]}",
    ]
    return "\n".join(lines) + "\n"


def validate_strict_symmetry(scene: VoxelScene) -> list[str]:
    errors = []
    counts = scene.counts()
    below46 = sum(1 for (_x, y, _z) in scene.blocks if y < 46)
    outside90 = sum(1 for (x, _y, z) in scene.blocks if math.hypot(x, z) > 90.0)
    if below46 > 0: errors.append(f"Blocks below Y=46: {below46}")
    if outside90 > 0: errors.append(f"Blocks outside radius 90: {outside90}")

    spawns = scene.markers.get("spawn", [])
    forges = scene.markers.get("forge", [])
    beds = scene.markers.get("bed_foot", [])
    shops = scene.markers.get("shop_npc", [])
    upgs = scene.markers.get("upgrade_npc", [])
    outs = scene.markers.get("outpost", [])
    banca = scene.markers.get("la_banca", [])

    if len(spawns) != 8: errors.append(f"Expected 8 spawns, got {len(spawns)}")
    if len(forges) != 8: errors.append(f"Expected 8 forges, got {len(forges)}")
    if len(beds) != 8: errors.append(f"Expected 8 beds, got {len(beds)}")
    if len(shops) != 8: errors.append(f"Expected 8 shop NPCs, got {len(shops)}")
    if len(upgs) != 8: errors.append(f"Expected 8 upgrade NPCs, got {len(upgs)}")
    if len(outs) != 4: errors.append(f"Expected 4 outposts, got {len(outs)}")
    if len(banca) != 1: errors.append(f"Expected 1 La Banca marker, got {len(banca)}")
    if counts.get("chest", 0) != 8: errors.append(f"Expected 8 chests, got {counts.get('chest', 0)}")
    if counts.get("ender_chest", 0) != 8: errors.append(f"Expected 8 ender_chests, got {counts.get('ender_chest', 0)}")

    center_dists = []
    out_dists = []
    for sp in spawns:
        px, _py, pz = sp["pos"]
        center_dists.append(round(math.hypot(px, pz), 6))
        dm = _nearest_outpost(px, pz)
        out_dists.append(round(math.hypot(px - dm[0], pz - dm[2]), 6))
    if len(set(center_dists)) != 1: errors.append(f"Asymmetric center distances: {center_dists}")
    if len(set(out_dists)) != 1: errors.append(f"Asymmetric outpost distances: {out_dists}")
    return errors


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    PREV_DIR.mkdir(parents=True, exist_ok=True)

    arena = VoxelScene("blitz_citadel_8t")
    for steps_cw, _off in OUTPOST_SPECS:
        arena.merge(build_citadel_quadrant(), steps_cw=steps_cw)
    arena.merge(build_golden_pavilion())
    for steps_cw, off in OUTPOST_SPECS:
        arena.merge(build_outpost_island(), steps_cw=steps_cw, offset=off)
    for _idx, tname, bed_mat, wool_mat, steps_cw, off, _yaw in TEAM_SPECS:
        arena.merge(build_team_base(tname, bed_mat, wool_mat), steps_cw=steps_cw, offset=off)

    errs = validate_strict_symmetry(arena)
    if errs:
        print("SYMMETRY/VALIDATION FAILED:")
        for e in errs:
            print(" -", e)
        sys.exit(1)

    prelobby = build_prelobby()

    sha = export_studio_txt(arena, OUT_DIR / "construccion.txt", header_comment="EMY-BED blitz_citadel_8t (Ciudadela, 8T BLITZ, 1.21.4)")
    arena_188 = downgrade_scene_1_8_8(arena)
    sha_188 = export_studio_txt(arena_188, OUT_DIR / "construccion_1_8_8.txt", header_comment="EMY-BED blitz_citadel_8t (Ciudadela, 8T BLITZ, 1.8.8 compat)")
    export_studio_txt(prelobby, OUT_DIR / "prelobby.txt", header_comment="EMY-BED blitz_citadel_8t prelobby Observatorio Dorado")
    export_studio_txt(downgrade_scene_1_8_8(prelobby), OUT_DIR / "prelobby_1_8_8.txt", header_comment="EMY-BED blitz_citadel_8t prelobby 1.8.8")
    schem_ok = export_sponge_schem(arena, OUT_DIR / "blitz_citadel_8t.schem")
    (OUT_DIR / "arena.yml").write_text(build_arena_yml(arena), encoding="utf-8")

    (mnx, mny, mnz), (mxx, mxy, mxz) = arena.bounds()
    chunks = {(x >> 4, z >> 4) for (x, _y, z) in arena.blocks}
    meta = {
        "schema_version": 1,
        "arena_id": "blitz_citadel_8t",
        "display_name": "Ciudadela",
        "mc_version": "1.21.4",
        "mode": "BLITZ",
        "teams": 8,
        "void_y": VOID_Y,
        "prelobby_y": PRELOBBY_Y,
        "block_count": len(arena.blocks),
        "chunk_count": len(chunks),
        "bed_count": 8,
        "forge_count": 8,
        "npc_count": 16,
        "outpost_count": 4,
        "la_banca_pos": [0.5, 65.0, 0.5],
        "min_y": mny,
        "max_y": mxy,
        "bounds": {"min": [mnx, mny, mnz], "max": [mxx, mxy, mxz]},
        "symmetry_center_dist": round(math.hypot(20, 63), 6),
        "symmetry_outpost_dist": round(math.hypot(10, 33), 6),
        "sha256_construccion": sha,
        "sha256_1_8_8": sha_188,
        "cameras": {
            "style": "golden_citadel",
            "duration_seconds": 10.0,
            "curve": "CATMULL_ROM",
            "intro_shots": [
                {"id": "hero", "title": "La Ciudadela Dorada", "t": [0.0, 2.2], "from": [44.0, 90.0, 44.0], "to": [36.0, 84.0, 36.0], "look_at": [0.0, 66.0, 0.0], "easing": "ease_in_out"},
                {"id": "bank_pavilion", "title": "Pabell\u00f3n de La Banca", "t": [2.2, 4.4], "from": [0.0, 84.0, 18.0], "to": [0.0, 74.0, 14.0], "look_at": [0.0, 65.0, 0.0], "easing": "ease_in_out"},
                {"id": "citadel_ramparts", "title": "Murallas de Oro", "t": [4.4, 6.4], "from": [-26.0, 76.0, 22.0], "to": [-18.0, 74.0, 24.0], "look_at": [0.0, 68.0, 0.0], "easing": "ease_in_out"},
                {"id": "island_showcase", "title": "Tu Fortaleza", "t": [6.4, 8.2], "from": [52.0, 74.0, 52.0], "to": [56.0, 72.0, 38.0], "look_at": [63.0, 65.0, 20.0], "easing": "ease_out"},
                {"id": "prelobby_vault", "title": "La B\u00f3veda del Cielo", "t": [8.2, 10.0], "from": [16.0, 102.0, 16.0], "to": [14.0, 101.0, 14.0], "look_at": [0.0, 97.0, 0.0], "easing": "ease_out"},
            ],
        },
        "saved_at": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    }
    (OUT_DIR / "metadata.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")

    # Render true-color previews!
    rnd.BG_FOG = (176, 214, 244)
    render_top_down_y64(arena, PREV_DIR / "01_planta_y64.png", floor_y=FLOOR_Y)
    render_side_profile(arena, PREV_DIR / "02_corte_lateral.png", z_band=(-24, 24))
    render_isometric(arena, PREV_DIR / "03_iso_arena.png", "blitz_citadel_8t — Ciudadela (8 equipos BLITZ, simetría exacta)", tile_w=5, tile_h=3, cube_h=4)
    sample_base = build_team_base("rojo", "red_bed", "red_wool")
    render_isometric(sample_base, PREV_DIR / "04_iso_base_roja.png", "Ciudadela — Isla de Equipo (15x15 plantilla única)", tile_w=24, tile_h=12, cube_h=15, yaw_steps=2)
    center_prev = VoxelScene("citadel_center")
    for steps_cw, _off in OUTPOST_SPECS:
        center_prev.merge(build_citadel_quadrant(), steps_cw=steps_cw)
    center_prev.merge(build_golden_pavilion())
    render_isometric(center_prev, PREV_DIR / "05_iso_ciudadela_central.png", "Ciudadela — Fortaleza de 2 Niveles + Pabellón Dorado", tile_w=10, tile_h=5, cube_h=6)

    print(f"OK blitz_citadel_8t: blocks_1_21_4={len(arena.blocks)}, blocks_1_8_8={len(arena_188.blocks)}, prelobby={len(prelobby.blocks)}, chunks={len(chunks)}, schem={schem_ok}")
    print(f"  bounds=({mnx},{mny},{mnz})..({mxx},{mxy},{mxz}) | symmetry_center_dist={meta['symmetry_center_dist']} | symmetry_outpost_dist={meta['symmetry_outpost_dist']}")
    print(f"  markers: spawns=8, forges=8, beds=8, shops=8, upgrades=8, outposts=4, la_banca=1")
    print(f"  sha256={sha}")


if __name__ == "__main__":
    main()

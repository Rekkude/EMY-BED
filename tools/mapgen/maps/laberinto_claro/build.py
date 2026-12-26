"""Assembles, validates, exports (.txt, .schem, arena.yml, metadata.json) and renders 7 PNGs for `laberinto_claro` v2."""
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
from maps.laberinto_claro.modules import (
    DIAMOND_OFFSETS,
    EMERALD_COORDS,
    FLOOR_Y,
    MID_RADIUS,
    SUB_Y,
    TEAM_SPECS,
    build_diamond_island,
    build_mid_labyrinth,
    build_team_base,
)

OUT_DIR = ROOT / "out" / "laberinto_claro"
MOD_DIR = ROOT / "out" / "modulos"
PREV_DIR = OUT_DIR / "previews"


def _nearest_diamond(px: int, pz: int) -> tuple[int, int, int]:
    return min(DIAMOND_OFFSETS, key=lambda d: (d[0] - px) ** 2 + (d[2] - pz) ** 2)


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
    lines += [
        "physical-economy: true",
        "display-name: El Laberinto del Claro",
        "emeralds:",
    ]
    for ex, ey, ez in EMERALD_COORDS:
        lines.append(f"- [{ex + 0.5}, {ey + 1.0}, {ez + 0.5}]")
    lines += [
        "cameras:",
        "  style: thriller_epico_maze_runner",
        "  duration-seconds: 10.0",
        "  curve: CATMULL_ROM",
        "  end-sound: BLOCK_PISTON_EXTEND",
    ]
    return "\n".join(lines) + "\n"


def validate_scene(scene: VoxelScene) -> list[str]:
    counts = scene.counts()
    errors = []
    for forbidden in ("stripped_bamboo_block", "moss_block", "moss_carpet", "birch_log", "nether_bricks", "crafting_table", "furnace", "barrel", "iron_block", "ladder"):
        if counts.get(forbidden, 0) > 0:
            errors.append(f"Forbidden block {forbidden}={counts[forbidden]}")
    if counts.get("emerald_block", 0) != 3:
        errors.append(f"Expected 3 emerald_block, got {counts.get('emerald_block', 0)}")
    if counts.get("diamond_block", 0) != 4:
        errors.append(f"Expected 4 diamond_block, got {counts.get('diamond_block', 0)}")
    if counts.get("iron_trapdoor", 0) != 56:
        errors.append(f"Expected 56 iron_trapdoor, got {counts.get('iron_trapdoor', 0)}")
    if counts.get("chest", 0) != 8 or counts.get("ender_chest", 0) != 8:
        errors.append(f"Expected 8 chest/ender_chest, got {counts.get('chest',0)}/{counts.get('ender_chest',0)}")
    for _i, _n, bed_mat, wool_mat, *_ in TEAM_SPECS:
        if counts.get(bed_mat, 0) != 2:
            errors.append(f"Expected 2 halves of {bed_mat}, got {counts.get(bed_mat, 0)}")
        if counts.get(wool_mat, 0) != 12:
            errors.append(f"Expected 12 blocks of {wool_mat}, got {counts.get(wool_mat, 0)}")
    gap_blocks = 0
    for (x, y, z) in scene.blocks:
        if 30 <= abs(x) <= 41 and abs(z) <= 2 and 62 <= y <= 66:
            gap_blocks += 1
        if 30 <= abs(z) <= 41 and abs(x) <= 2 and 62 <= y <= 66:
            gap_blocks += 1
    if gap_blocks > 0:
        errors.append(f"Prebuilt bridge blocks in void gap: {gap_blocks}")
    return errors


def check_intro_collisions(scene: VoxelScene) -> list[dict]:
    non_solid = {"air", "torch", "vine", "iron_bars", "chain", "end_rod", "lantern", "ladder"}
    shots = [
        ("desde_la_jaula", (62.0, 110.0, 62.0), (48.0, 86.0, 48.0)),
        ("frente_muralla", (-44.0, 67.0, -18.0), (-25.0, 67.5, -10.0)),
        ("atrapados_laberinto", (16.0, 75.0, -16.0), (6.0, 70.5, -6.0)),
    ]
    report = []
    for sid, p0, p1 in shots:
        hits = []
        for i in range(101):
            t = i / 100.0
            x = p0[0] + (p1[0] - p0[0]) * t
            y = p0[1] + (p1[1] - p0[1]) * t
            z = p0[2] + (p1[2] - p0[2]) * t
            for ox, oy, oz in ((0,0,0),(0.3,0,0),(-0.3,0,0),(0,0,0.3),(0,0,-0.3),(0,0.3,0),(0,-0.3,0)):
                b = scene.get(math.floor(x+ox), math.floor(y+oy), math.floor(z+oz))
                if b and b.material not in non_solid:
                    hits.append((round(t,2), (math.floor(x+ox), math.floor(y+oy), math.floor(z+oz)), b.material))
                    break
        report.append({"id": sid, "hits": len(hits), "sample": hits[:3]})
    return report


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    MOD_DIR.mkdir(parents=True, exist_ok=True)
    PREV_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Build standalone modules (do NOT touch mod_prelobby_jaula!)
    mod_mid = build_mid_labyrinth()
    mod_base_red = build_team_base("rojo", "red_bed", "red_wool")
    mod_diamond = build_diamond_island()

    for mname, mscene in [
        ("mod_mid_labyrinth", mod_mid),
        ("mod_base_roja", mod_base_red),
        ("mod_diamante", mod_diamond),
    ]:
        export_studio_txt(mscene, MOD_DIR / f"{mname}.txt", header_comment=f"EMY-BED module {mname} v2 (1.21.4)")
        export_sponge_schem(mscene, MOD_DIR / f"{mname}.schem")

    # 2. Assemble full 13-island arena
    arena = VoxelScene("laberinto_claro")
    arena.merge(mod_mid)
    for idx, tname, bed_mat, wool_mat, steps_cw, offset, _yaw in TEAM_SPECS:
        arena.merge(build_team_base(tname, bed_mat, wool_mat, seed=7070 + idx * 37), steps_cw=steps_cw, offset=offset)
    for i, off in enumerate(DIAMOND_OFFSETS):
        arena.merge(build_diamond_island(seed=6060 + i * 29), steps_cw=i, offset=off)

    errs = validate_scene(arena)
    if errs:
        print("VALIDATION FAILED:")
        for e in errs:
            print(" -", e)
        sys.exit(1)

    coll = check_intro_collisions(arena)

    # 3. Export .txt, _1_8_8.txt, .schem, arena.yml, metadata.json
    sha = export_studio_txt(arena, OUT_DIR / "construccion.txt", header_comment="EMY-BED laberinto_claro v2 (1.21.4, 2-level Mid)")
    arena_188 = downgrade_scene_1_8_8(arena)
    sha_188 = export_studio_txt(arena_188, OUT_DIR / "construccion_1_8_8.txt", header_comment="EMY-BED laberinto_claro v2 (1.8.8 compat)")
    schem_ok = export_sponge_schem(arena, OUT_DIR / "laberinto_claro.schem")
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
        "generator_count": 15,
        "npc_count": 16,
        "bounds": {"min": [mnx, mny, mnz], "max": [mxx, mxy, mxz]},
        "sha256_construccion": sha,
        "sha256_1_8_8": sha_188,
        "prelobby_cage": {"module": "mod_prelobby_jaula", "spawn": [0.5, 126.0, 0.5], "base_y": 125},
        "generators": {
            "emerald": {"interval_s": 25, "coords": [[e[0] + 0.5, e[1] + 1.0, e[2] + 0.5] for e in EMERALD_COORDS]},
            "diamond": {"interval_s": 25, "coords": [[d[0] + 0.5, FLOOR_Y + 1.0, d[2] + 0.5] for d in DIAMOND_OFFSETS]},
        },
        "cameras": {
            "style": "thriller_epico_maze_runner",
            "duration_seconds": 10.0,
            "curve": "CATMULL_ROM",
            "easing": "dynamic_fast",
            "end_sound": "BLOCK_PISTON_EXTEND",
            "end_sound_pitch": 0.6,
            "intro_shots": [
                {"id": "desde_la_jaula", "title": "Desde La Jaula", "t": [0.0, 2.5], "from": [62.0, 110.0, 62.0], "to": [48.0, 86.0, 48.0], "look_at": [0.0, 65.0, 0.0], "easing": "ease_out"},
                {"id": "frente_muralla", "title": "Frente a la Muralla", "t": [2.5, 5.2], "from": [-44.0, 67.0, -18.0], "to": [-25.0, 67.5, -10.0], "look_at": [-10.0, 69.0, -4.0], "easing": "ease_in_out"},
                {"id": "atrapados_laberinto", "title": "Atrapados en el Laberinto", "t": [5.2, 7.8], "from": [16.0, 75.0, -16.0], "to": [6.0, 70.5, -6.0], "look_at": [0.0, 64.0, 0.0], "easing": "ease_in_out"},
                {"id": "puertas_abren", "title": "Las Puertas se Abren", "t": [7.8, 10.0], "relative_to_base": [0.0, 8.0, 8.0], "look_at": "bed_bandera_mid", "easing": "ease_out"},
            ],
        },
        "saved_at": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    }
    meta["intro_cameras"] = meta["cameras"]["intro_shots"]
    (OUT_DIR / "metadata.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")

    # 4. Render ALL 7 PNG previews!
    rnd.BG_FOG = (212, 174, 122)
    render_top_down_y64(arena, PREV_DIR / "01_planta_y64.png", floor_y=FLOOR_Y)
    render_side_profile(arena, PREV_DIR / "02_corte_lateral.png", z_band=(-12, 12))
    render_isometric(arena, PREV_DIR / "03_iso_arena.png", "laberinto_claro v3 — Vista Isométrica (13 islas, Mid 3 niveles)", tile_w=8, tile_h=4, cube_h=5)
    red_npcs = [(-4, FLOOR_Y + 1, -1, "TIENDA", (60, 180, 220)), (4, FLOOR_Y + 1, -1, "MEJORAS", (80, 200, 90))]
    render_isometric(mod_base_red, PREV_DIR / "04_iso_base_roja.png", "mod_base_roja v2 — Base 13x13 (forja 3x3 piedra plana)", tile_w=28, tile_h=14, cube_h=17, yaw_steps=2, extra_npcs=red_npcs)
    render_isometric(mod_mid, PREV_DIR / "05_zoom_mid_caja.png", "mod_mid_labyrinth v3 — 3 Niveles Abiertos y Balcones", tile_w=12, tile_h=6, cube_h=7)

    # 06: Underground top-down slice at Y=55 (floor Y=55, obstacles Y=56, emerald vaults #2 & #3, void pits & ladders)
    sub_scene = VoxelScene("subsuelo_y55")
    for (x, y, z), blk in mod_mid.blocks.items():
        if SUB_Y - 3 <= y <= SUB_Y + 1:
            sub_scene.blocks[(x, y, z)] = blk
    for ex, ey, ez in EMERALD_COORDS[1:]:
        sub_scene.add_marker("forge", pos=(ex, ey + 1, ez))
    render_top_down_y64(sub_scene, PREV_DIR / "06_subsuelo_y55.png", floor_y=SUB_Y)

    # 07: True vertical cross-section slicing straight through X=-2..2 (La Caja + both underground vaults + void!)
    from PIL import Image, ImageDraw
    prof_img_w, prof_img_h = 620, 420
    img = Image.new("RGB", (prof_img_w, prof_img_h), rnd.BG_FOG)
    draw = ImageDraw.Draw(img)
    sc = 9
    for (x, y, z), blk in mod_mid.blocks.items():
        if -1 <= x <= 1 and -28 <= z <= 28 and 42 <= y <= 72:
            px = (z + 30) * sc
            py = (74 - y) * sc + 46
            c = rnd._color(blk.material)
            draw.rectangle([px, py, px + sc - 1, py + sc - 1], fill=c, outline=rnd._shade(c, 0.85))
    draw.rectangle([0, 0, prof_img_w, 38], fill=(42, 38, 28))
    draw.text((12, 10), "07_corte_subsuelo v3 — Corte Z/Y en X=0 (3 niveles + foso hueco)", fill=(242, 232, 188), font=rnd._font(14))
    img.save(PREV_DIR / "07_corte_subsuelo.png")

    # 08: Nivel 3 top-down slice at Y=48 (hollow central pit, crossed walkways, rock arches, stone stairs)
    n3_scene = VoxelScene("nivel3_y48")
    for (x, y, z), blk in mod_mid.blocks.items():
        if 46 <= y <= 49:
            n3_scene.blocks[(x, y, z)] = blk
    render_top_down_y64(n3_scene, PREV_DIR / "08_nivel3_y48.png", floor_y=48)

    c = arena.counts()
    mc = mod_mid.counts()
    print(f"OK laberinto_claro v3: blocks_1_21_4={len(arena.blocks)}, blocks_1_8_8={len(arena_188.blocks)}, chunks={len(chunks)}, schem={schem_ok}")
    print(f"  ladder={c.get('ladder',0)}, mid_lantern={mc.get('lantern',0)}, total_lantern={c.get('lantern',0)}, mid_torch={mc.get('torch',0)}, mid_glowstone={mc.get('glowstone',0)}")
    print(f"  emerald={c.get('emerald_block',0)}, diamond={c.get('diamond_block',0)}, iron_trapdoor={c.get('iron_trapdoor',0)}, chest={c.get('chest',0)}, ender_chest={c.get('ender_chest',0)}")
    print(f"  intro_collisions={coll}")
    print(f"  emeralds={EMERALD_COORDS}")
    print(f"  sha256={sha}")


if __name__ == "__main__":
    main()

"""Exports both standalone prelobby modules (.txt, _1_8_8.txt, .schem) and visual PNG previews."""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT))

from core.compat import downgrade_scene_1_8_8
from core.exporters import export_sponge_schem, export_studio_txt, load_studio_txt
import core.renderer as rnd
from core.renderer import render_isometric, render_side_profile
from core.voxel import VoxelScene
from maps.backrooms_4t.modules import build_prelobby_backrooms
from maps.laberinto_claro.modules import build_prelobby_cage

MOD_DIR = ROOT / "out" / "modulos"
PREV_DIR = ROOT / "out" / "prelobbies"


def main() -> None:
    MOD_DIR.mkdir(parents=True, exist_ok=True)
    PREV_DIR.mkdir(parents=True, exist_ok=True)

    # Register prelobby spawn in backrooms_4t metadata.json (laberinto_claro already has it)
    br_meta_path = ROOT / "out" / "backrooms_4t" / "metadata.json"
    if br_meta_path.is_file():
        bm = json.loads(br_meta_path.read_text(encoding="utf-8"))
        bm["prelobby_cage"] = {"module": "mod_prelobby_backrooms", "spawn": [0.5, 126.0, 0.5], "base_y": 125}
        br_meta_path.write_text(json.dumps(bm, indent=2), encoding="utf-8")

    specs = [
        ("mod_prelobby_backrooms", build_prelobby_backrooms(125), (212, 202, 152), "preview_prelobby_backrooms.png", "preview_corte_backrooms_prelobby.png", ROOT / "out" / "backrooms_4t" / "construccion.txt"),
        ("mod_prelobby_jaula",     build_prelobby_cage(125),      (212, 174, 122), "preview_prelobby_jaula.png",     "preview_corte_laberinto_prelobby.png", ROOT / "out" / "laberinto_claro" / "construccion.txt"),
    ]

    forbidden = ("birch_log", "stripped_bamboo_block", "moss_block", "moss_carpet", "nether_bricks", "crafting_table", "furnace", "barrel")
    for name, scene, bg, iso_name, side_name, arena_txt in specs:
        txt_path = MOD_DIR / f"{name}.txt"
        txt_188 = MOD_DIR / f"{name}_1_8_8.txt"
        schem_path = MOD_DIR / f"{name}.schem"
        sha = export_studio_txt(scene, txt_path, header_comment=f"EMY-BED {name} (1.21.4)")
        sc188 = downgrade_scene_1_8_8(scene)
        export_studio_txt(sc188, txt_188, header_comment=f"EMY-BED {name} (1.8.8 compat)")
        ok_s = export_sponge_schem(scene, schem_path)

        # Render visual iso preview WITHOUT invisible barrier cubes obstructing the view
        vis = VoxelScene(name)
        for coord, blk in scene.blocks.items():
            if blk.material != "barrier":
                vis.blocks[coord] = blk
        rnd.BG_FOG = bg
        render_isometric(vis, PREV_DIR / iso_name, f"{name} — 11x11 @ Y=125..130 (sin barreras visibles)", tile_w=28, tile_h=14, cube_h=16)

        # Render combined side profile (Mid + Prelobby overhead) to verify clearance & skylight!
        combined = load_studio_txt(arena_txt, name=f"{name}_clearance")
        for coord, blk in vis.blocks.items():
            combined.blocks[coord] = blk
        render_side_profile(combined, PREV_DIR / side_name, z_band=(-6, 6))

        c = scene.counts()
        c188 = sc188.counts()
        forb = {k: c.get(k, 0) for k in forbidden if c.get(k, 0) > 0}
        print(f"OK {name}: blocks={len(scene.blocks)}, blocks_1_8_8={len(sc188.blocks)}, schem={ok_s}, forbidden={forb}, sha256={sha}")
        print(f"  1.21.4: glass={c.get('glass',0)}, light_gray_stained_glass={c.get('light_gray_stained_glass',0)}, barrier={c.get('barrier',0)}, chain={c.get('chain',0)}, end_rod={c.get('end_rod',0)}, lantern={c.get('lantern',0)}, sea_lantern={c.get('sea_lantern',0)}, vine={c.get('vine',0)}")
        print(f"  1.8.8:  iron_fence={c188.get('iron_fence',0)}, sea_lantern={c188.get('sea_lantern',0)}, torch={c188.get('torch',0)}, stained_glass={c188.get('stained_glass',0)}")
        print(f"  previews: {PREV_DIR / iso_name} | {PREV_DIR / side_name}")


if __name__ == "__main__":
    main()

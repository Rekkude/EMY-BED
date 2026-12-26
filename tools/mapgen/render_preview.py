"""CLI preview generator for any EMY-BED Studio .txt build file."""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT))

from core.exporters import load_studio_txt
from core.renderer import render_isometric, render_side_profile, render_top_down_y64


def main() -> None:
    ap = argparse.ArgumentParser(description="Render 4 PNG previews from a Studio .txt build file.")
    ap.add_argument("input", help="Path to construccion.txt")
    ap.add_argument("--out", default=None, help="Output directory for PNG previews")
    ap.add_argument("--floor-y", type=int, default=64)
    args = ap.parse_args()

    inp = Path(args.input)
    out_dir = Path(args.out) if args.out else inp.parent / "previews"
    scene = load_studio_txt(inp, name=inp.stem)
    render_top_down_y64(scene, out_dir / "01_planta_y64.png", floor_y=args.floor_y)
    render_side_profile(scene, out_dir / "02_corte_lateral.png")
    render_isometric(scene, out_dir / "03_iso_arena.png", f"{scene.name} — Isométrica", tile_w=10, tile_h=5, cube_h=6)
    print(f"OK previews written to {out_dir}")


if __name__ == "__main__":
    main()

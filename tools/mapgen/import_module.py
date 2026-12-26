"""Lightweight re-importer for a .txt module edited manually in Axiom/Litematica/FAWE."""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT))

from core.exporters import export_studio_txt, load_studio_txt


def main() -> None:
    ap = argparse.ArgumentParser(description="Normalize/re-import a Studio .txt module.")
    ap.add_argument("input", help="Source .txt module")
    ap.add_argument("output", help="Destination normalized .txt module")
    args = ap.parse_args()

    scene = load_studio_txt(args.input, name=Path(args.input).stem)
    sha = export_studio_txt(scene, args.output, header_comment=f"Re-imported from {args.input}")
    print(f"OK imported {len(scene.blocks)} blocks -> {args.output} (sha256={sha})")


if __name__ == "__main__":
    main()

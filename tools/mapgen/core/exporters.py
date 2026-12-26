"""Exporters for EMY-BED Studio .txt (native) and Sponge Schematic v2 (.schem via nbtlib)."""
from __future__ import annotations

import hashlib
import os
from pathlib import Path
from typing import Optional

from .voxel import VoxelScene


def export_studio_txt(scene: VoxelScene, path: str | Path, header_comment: Optional[str] = None) -> str:
    """Writes sorted `x y z MATERIAL [blockData]` file compatible with StudioBlueprint. Returns SHA-256."""
    p = Path(path)
    p.parent.mkdir(parents=True, exist_ok=True)
    lines = []
    if header_comment:
        lines.append(f"# {header_comment}")
    for (x, y, z), blk in scene.iter_sorted():
        lines.append(blk.studio_line(x, y, z))
    payload = ("\n".join(lines) + "\n").encode("utf-8")
    p.write_bytes(payload)
    return hashlib.sha256(payload).hexdigest()


def load_studio_txt(path: str | Path, name: str = "imported") -> VoxelScene:
    from .voxel import parse_props
    scene = VoxelScene(name)
    text = Path(path).read_text(encoding="utf-8")
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        if len(parts) < 4:
            continue
        x, y, z = int(parts[0]), int(parts[1]), int(parts[2])
        mat = parts[3].lower()
        props = ""
        if len(parts) >= 5:
            bd = parts[4]
            if "[" in bd and bd.endswith("]"):
                mat_part, prop_part = bd.split("[", 1)
                mat = mat_part.replace("minecraft:", "").lower()
                props = "[" + prop_part
        scene.set(x, y, z, mat, parse_props(props) if props else None)
    return scene


def _encode_varint(val: int, buf: bytearray) -> None:
    v = val & 0xFFFFFFFF
    while True:
        b = v & 0x7F
        v >>= 7
        if v:
            buf.append(b | 0x80)
        else:
            buf.append(b)
            break


def export_sponge_schem(scene: VoxelScene, path: str | Path, mc_data_version: int = 4189) -> bool:
    """Exports Sponge Schematic v2 (.schem) compatible with FAWE / WorldEdit / Axiom / Litematica.

    DataVersion 4189 = Minecraft 1.21.4. Returns False if `nbtlib` is unavailable.
    """
    try:
        import nbtlib
        from nbtlib.tag import ByteArray, Compound, Int, IntArray, Short
    except ImportError:
        return False

    (min_x, min_y, min_z), (max_x, max_y, max_z) = scene.bounds()
    width = max_x - min_x + 1
    height = max_y - min_y + 1
    length = max_z - min_z + 1

    palette: dict[str, int] = {"minecraft:air": 0}
    block_data = bytearray()
    for y in range(min_y, max_y + 1):
        for z in range(min_z, max_z + 1):
            for x in range(min_x, max_x + 1):
                blk = scene.get(x, y, z)
                key = "minecraft:air" if blk is None else blk.full_1_21()
                idx = palette.get(key)
                if idx is None:
                    idx = len(palette)
                    palette[key] = idx
                _encode_varint(idx, block_data)

    signed_bytes = [b if b < 128 else b - 256 for b in block_data]
    root = Compound({
        "Version": Int(2),
        "DataVersion": Int(mc_data_version),
        "Width": Short(width),
        "Height": Short(height),
        "Length": Short(length),
        "Offset": IntArray([min_x, min_y, min_z]),
        "PaletteMax": Int(len(palette)),
        "Palette": Compound({k: Int(v) for k, v in palette.items()}),
        "BlockData": ByteArray(signed_bytes),
        "Metadata": Compound({
            "Name": nbtlib.String(scene.name),
            "Author": nbtlib.String("EMY-BED mapgen"),
        }),
    })
    p = Path(path)
    p.parent.mkdir(parents=True, exist_ok=True)
    nbtlib.File(root, root_name="Schematic", gzipped=True).save(str(p))
    return True

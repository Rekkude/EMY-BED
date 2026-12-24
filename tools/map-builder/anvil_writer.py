"""Pure-Python Anvil (1.21.4 / DataVersion 4189) and Sponge Schematic v2 (.schem) writer.

Uses only `nbtlib` and Python stdlib. Produces:
1. Valid Anvil `.mca` region files (`r.<rx>.<rz>.mca`) + `level.dat` (cloned cleanly
   from an existing void world or synthesized from scratch) ready for Bukkit/Purpur 1.21.4.
2. Valid Sponge Schematic v2 `.schem` file importable by FAWE/WorldEdit.
"""

from __future__ import annotations

import gzip
import io
import math
import struct
import time
import zlib
from collections import defaultdict
from pathlib import Path
from typing import Dict, List, Tuple

import nbtlib
from nbtlib import tag

DATA_VERSION_1_21_4 = 4189
MIN_SECTION_Y = -4   # y = -64
MAX_SECTION_Y = 19   # y = 319


def _parse_block_state(state_str: str) -> Tuple[str, Dict[str, str]]:
    """Parse 'minecraft:red_bed[facing=west,part=head]' -> (name, props)."""
    s = state_str if state_str.startswith("minecraft:") else f"minecraft:{state_str}"
    if "[" not in s:
        return s, {}
    name, rest = s.split("[", 1)
    props_str = rest.rstrip("]")
    props: Dict[str, str] = {}
    if props_str:
        for pair in props_str.split(","):
            k, v = pair.split("=", 1)
            props[k.strip()] = v.strip()
    return name, props


def _pack_longs(indices: List[int], bits_per_entry: int) -> List[int]:
    """Pack 4096 palette indices into signed 64-bit integers (1.16+ non-spanning format)."""
    per_long = 64 // bits_per_entry
    num_longs = math.ceil(len(indices) / per_long)
    out: List[int] = []
    mask = (1 << bits_per_entry) - 1
    idx = 0
    total = len(indices)
    for _ in range(num_longs):
        val = 0
        for slot in range(per_long):
            if idx >= total:
                break
            val |= (indices[idx] & mask) << (slot * bits_per_entry)
            idx += 1
        # Convert unsigned 64-bit to signed 64-bit
        if val >= (1 << 63):
            val -= (1 << 64)
        out.append(val)
    return out


def _encode_varint(n: int) -> bytes:
    out = bytearray()
    while True:
        b = n & 0x7F
        n >>= 7
        if n:
            out.append(b | 0x80)
        else:
            out.append(b)
            break
    return bytes(out)


def _make_chunk_nbt(
    cx: int,
    cz: int,
    sections_blocks: Dict[int, Dict[Tuple[int, int, int], str]],
) -> nbtlib.File:
    """Create a complete 1.21.4 Anvil chunk NBT structure."""
    sections = []
    for sy in range(MIN_SECTION_Y, MAX_SECTION_Y + 1):
        block_map = sections_blocks.get(sy)
        # Single-biome palette (plains)
        biome_compound = tag.Compound({
            "palette": tag.List[tag.String]([tag.String("minecraft:the_void")]),
        })
        if not block_map:
            # Skip completely empty sections outside [0..12] to keep files tiny
            if sy < 4 or sy > 12:
                continue
            bs = tag.Compound({
                "palette": tag.List[tag.Compound]([
                    tag.Compound({"Name": tag.String("minecraft:air")})
                ]),
            })
        else:
            palette_list = ["minecraft:air"]
            palette_idx = {"minecraft:air": 0}
            for st in block_map.values():
                if st not in palette_idx:
                    palette_idx[st] = len(palette_list)
                    palette_list.append(st)

            # Build 4096 entries in Y, Z, X order
            indices = [0] * 4096
            for (lx, ly, lz), st in block_map.items():
                i = (ly << 8) | (lz << 4) | lx
                indices[i] = palette_idx[st]

            pal_tags = []
            for st in palette_list:
                name, props = _parse_block_state(st)
                entry = tag.Compound({"Name": tag.String(name)})
                if props:
                    entry["Properties"] = tag.Compound({k: tag.String(v) for k, v in props.items()})
                pal_tags.append(entry)

            bits = max(4, math.ceil(math.log2(len(palette_list)))) if len(palette_list) > 1 else 0
            bs = tag.Compound({
                "palette": tag.List[tag.Compound](pal_tags),
            })
            if bits > 0:
                packed = _pack_longs(indices, bits)
                bs["data"] = tag.LongArray(packed)

        sections.append(tag.Compound({
            "Y": tag.Byte(sy),
            "block_states": bs,
            "biomes": biome_compound,
        }))

    chunk = tag.Compound({
        "DataVersion": tag.Int(DATA_VERSION_1_21_4),
        "xPos": tag.Int(cx),
        "yPos": tag.Int(MIN_SECTION_Y),
        "zPos": tag.Int(cz),
        "LastUpdate": tag.Long(0),
        "InhabitedTime": tag.Long(0),
        "Status": tag.String("minecraft:full"),
        "isLightOn": tag.Byte(0),
        "sections": tag.List[tag.Compound](sections),
        "block_entities": tag.List[tag.Compound]([]),
        "Heightmaps": tag.Compound({}),
        "structures": tag.Compound({
            "References": tag.Compound({}),
            "starts": tag.Compound({}),
        }),
    })
    return nbtlib.File(chunk)


def _nbt_bytes(nbt_file: nbtlib.File) -> bytes:
    buf = io.BytesIO()
    nbt_file.write(buf, byteorder="big")
    return buf.getvalue()


def write_anvil_world(
    blocks: Dict[Tuple[int, int, int], str],
    out_dir: Path,
    level_name: str,
    spawn: Tuple[int, int, int] = (0, 121, 0),
    template_level_dat: Path | None = None,
) -> dict:
    """Write a complete 1.21.4 Anvil world directory (`level.dat` + `region/r.*.mca`)."""
    out_dir.mkdir(parents=True, exist_ok=True)
    region_dir = out_dir / "region"
    region_dir.mkdir(parents=True, exist_ok=True)

    # Group blocks by region -> chunk -> section -> local (lx, ly, lz)
    regions: Dict[Tuple[int, int], Dict[Tuple[int, int], Dict[int, Dict[Tuple[int, int, int], str]]]] = defaultdict(
        lambda: defaultdict(lambda: defaultdict(dict))
    )
    for (x, y, z), state in blocks.items():
        if state == "minecraft:air":
            continue
        cx, cz = x >> 4, z >> 4
        rx, rz = cx >> 5, cz >> 5
        sy = y >> 4
        lx, ly, lz = x & 15, y & 15, z & 15
        regions[(rx, rz)][(cx, cz)][sy][(lx, ly, lz)] = state

    # Write each region file (.mca)
    now = int(time.time())
    region_files: List[Path] = []
    total_chunks = 0

    for (rx, rz), chunks in sorted(regions.items()):
        locations = bytearray(4096)
        timestamps = bytearray(4096)
        sector_data = bytearray()
        next_sector = 2  # Sectors 0 and 1 are header tables

        for (cx, cz), sec_map in sorted(chunks.items()):
            nbt_file = _make_chunk_nbt(cx, cz, sec_map)
            raw = _nbt_bytes(nbt_file)
            compressed = zlib.compress(raw, level=6)
            payload = struct.pack(">I", len(compressed) + 1) + b"\x02" + compressed
            sector_count = math.ceil(len(payload) / 4096)
            padded = payload + b"\x00" * (sector_count * 4096 - len(payload))

            local_idx = (cx & 31) + (cz & 31) * 32
            loc_entry = (next_sector << 8) | (sector_count & 0xFF)
            struct.pack_into(">I", locations, local_idx * 4, loc_entry)
            struct.pack_into(">I", timestamps, local_idx * 4, now)
            sector_data.extend(padded)
            next_sector += sector_count
            total_chunks += 1

        mca_path = region_dir / f"r.{rx}.{rz}.mca"
        mca_path.write_bytes(bytes(locations) + bytes(timestamps) + bytes(sector_data))
        region_files.append(mca_path)

    # Write level.dat (clone from template if provided to guarantee 1.21.4 Data compatibility)
    if template_level_dat and template_level_dat.exists():
        lvl = nbtlib.load(str(template_level_dat))
        data = lvl["Data"]
        data["LevelName"] = tag.String(level_name)
        data["SpawnX"] = tag.Int(spawn[0])
        data["SpawnY"] = tag.Int(spawn[1])
        data["SpawnZ"] = tag.Int(spawn[2])
        data["SpawnAngle"] = tag.Float(0.0)
        data["initialized"] = tag.Byte(1)
        data["LastPlayed"] = tag.Long(int(time.time() * 1000))
        if "Player" in data:
            del data["Player"]
        lvl.save(str(out_dir / "level.dat"), gzipped=True)
    else:
        lvl = nbtlib.File({
            "Data": tag.Compound({
                "DataVersion": tag.Int(DATA_VERSION_1_21_4),
                "version": tag.Int(19133),
                "Version": tag.Compound({
                    "Id": tag.Int(DATA_VERSION_1_21_4),
                    "Name": tag.String("1.21.4"),
                    "Series": tag.String("main"),
                    "Snapshot": tag.Byte(0),
                }),
                "LevelName": tag.String(level_name),
                "GameType": tag.Int(0),
                "Difficulty": tag.Byte(2),
                "DifficultyLocked": tag.Byte(1),
                "hardcore": tag.Byte(0),
                "initialized": tag.Byte(1),
                "allowCommands": tag.Byte(1),
                "SpawnX": tag.Int(spawn[0]),
                "SpawnY": tag.Int(spawn[1]),
                "SpawnZ": tag.Int(spawn[2]),
                "SpawnAngle": tag.Float(0.0),
                "Time": tag.Long(6000),
                "DayTime": tag.Long(6000),
                "LastPlayed": tag.Long(int(time.time() * 1000)),
                "raining": tag.Byte(0),
                "thundering": tag.Byte(0),
                "clearWeatherTime": tag.Int(999999),
                "RandomSeed": tag.Long(0),
                "GameRules": tag.Compound({
                    "doDaylightCycle": tag.String("false"),
                    "doWeatherCycle": tag.String("false"),
                    "doMobSpawning": tag.String("false"),
                    "doFireTick": tag.String("false"),
                    "keepInventory": tag.String("true"),
                    "mobGriefing": tag.String("false"),
                    "randomTickSpeed": tag.String("0"),
                    "announceAdvancements": tag.String("false"),
                }),
                "WorldGenSettings": tag.Compound({
                    "bonus_chest": tag.Byte(0),
                    "generate_features": tag.Byte(0),
                    "seed": tag.Long(0),
                    "dimensions": tag.Compound({
                        "minecraft:overworld": tag.Compound({
                            "type": tag.String("minecraft:overworld"),
                            "generator": tag.Compound({
                                "type": tag.String("minecraft:flat"),
                                "settings": tag.Compound({
                                    "biome": tag.String("minecraft:the_void"),
                                    "features": tag.Byte(0),
                                    "lakes": tag.Byte(0),
                                    "layers": tag.List[tag.Compound]([
                                        tag.Compound({
                                            "block": tag.String("minecraft:air"),
                                            "height": tag.Int(1),
                                        })
                                    ]),
                                    "structure_overrides": tag.List[tag.String]([]),
                                }),
                            }),
                        }),
                    }),
                }),
            })
        })
        lvl.save(str(out_dir / "level.dat"), gzipped=True)

    return {
        "regions": len(region_files),
        "chunks": total_chunks,
        "region_files": [str(p) for p in region_files],
    }


def write_sponge_schem(
    blocks: Dict[Tuple[int, int, int], str],
    out_path: Path,
    origin: Tuple[int, int, int] = (0, 120, 0),
) -> dict:
    """Write a Sponge Schematic v2 (.schem) file compatible with WorldEdit/FAWE."""
    out_path.parent.mkdir(parents=True, exist_ok=True)
    if not blocks:
        raise ValueError("Cannot write empty schematic")

    xs = [p[0] for p in blocks]
    ys = [p[1] for p in blocks]
    zs = [p[2] for p in blocks]
    min_x, max_x = min(xs), max(xs)
    min_y, max_y = min(ys), max(ys)
    min_z, max_z = min(zs), max(zs)

    width = max_x - min_x + 1
    height = max_y - min_y + 1
    length = max_z - min_z + 1

    palette: Dict[str, int] = {"minecraft:air": 0}
    for st in blocks.values():
        if st not in palette:
            palette[st] = len(palette)

    # Sponge v2 BlockData indexing: (y * length + z) * width + x
    buf = bytearray()
    for y in range(min_y, max_y + 1):
        for z in range(min_z, max_z + 1):
            for x in range(min_x, max_x + 1):
                st = blocks.get((x, y, z), "minecraft:air")
                buf.extend(_encode_varint(palette[st]))

    schem = nbtlib.File({
        "Version": tag.Int(2),
        "DataVersion": tag.Int(DATA_VERSION_1_21_4),
        "Width": tag.Short(width),
        "Height": tag.Short(height),
        "Length": tag.Short(length),
        "Offset": tag.IntArray([min_x - origin[0], min_y - origin[1], min_z - origin[2]]),
        "Metadata": tag.Compound({
            "WEOffsetX": tag.Int(min_x - origin[0]),
            "WEOffsetY": tag.Int(min_y - origin[1]),
            "WEOffsetZ": tag.Int(min_z - origin[2]),
        }),
        "PaletteMax": tag.Int(len(palette)),
        "Palette": tag.Compound({k: tag.Int(v) for k, v in palette.items()}),
        "BlockData": tag.ByteArray([b if b < 128 else b - 256 for b in buf]),
        "BlockEntities": tag.List[tag.Compound]([]),
    }, root_name="Schematic")

    schem.save(str(out_path), gzipped=True)
    return {
        "path": str(out_path),
        "width": width,
        "height": height,
        "length": length,
        "palette_size": len(palette),
        "size_bytes": out_path.stat().st_size,
    }

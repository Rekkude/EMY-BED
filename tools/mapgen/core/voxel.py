"""Voxel grid model with exact 90/180/270 rotation & directional block-state handling."""
from __future__ import annotations

from dataclasses import dataclass
from typing import Dict, Iterable, List, Optional, Tuple

Coord = Tuple[int, int, int]

# Clockwise rotation around +Y (looking down from +Y): (x, z) -> (-z, x)
_FACING_CW = {"north": "east", "east": "south", "south": "west", "west": "north"}
_AXIS_CW = {"x": "z", "z": "x", "y": "y"}


def parse_props(props: Optional[str]) -> Dict[str, str]:
    if not props:
        return {}
    s = props.strip()
    if s.startswith("[") and s.endswith("]"):
        s = s[1:-1]
    out: Dict[str, str] = {}
    for pair in s.split(","):
        if "=" in pair:
            k, v = pair.split("=", 1)
            out[k.strip()] = v.strip()
    return out


def format_props(props: Dict[str, str]) -> str:
    if not props:
        return ""
    return "[" + ",".join(f"{k}={props[k]}" for k in sorted(props)) + "]"


def rotate_props(props: Dict[str, str], steps_cw: int) -> Dict[str, str]:
    steps = steps_cw % 4
    if steps == 0 or not props:
        return dict(props)
    out = dict(props)
    if "facing" in out and out["facing"] in _FACING_CW:
        f = out["facing"]
        for _ in range(steps):
            f = _FACING_CW[f]
        out["facing"] = f
    if "axis" in out and out["axis"] in _AXIS_CW:
        a = out["axis"]
        for _ in range(steps):
            a = _AXIS_CW[a]
        out["axis"] = a
    # Rotate horizontal connection flags (iron_bars / fences / panes / walls)
    dirs = ("north", "east", "south", "west")
    if any(d in out for d in dirs):
        cur = {d: out.get(d) for d in dirs if d in out}
        for _ in range(steps):
            nxt = {}
            for d, v in cur.items():
                nxt[_FACING_CW[d]] = v
            cur = nxt
        for d in dirs:
            if d in out:
                del out[d]
        out.update(cur)
    return out


def rotate_coord(x: int, y: int, z: int, steps_cw: int) -> Coord:
    """Clockwise around (0, y, 0) looking down from +Y: (x, z) -> (-z, x)."""
    steps = steps_cw % 4
    rx, rz = x, z
    for _ in range(steps):
        rx, rz = -rz, rx
    return (rx, y, rz)


@dataclass(frozen=True)
class Block:
    material: str  # lowercase minecraft id without namespace, e.g. "cut_sandstone"
    props: str = ""  # canonical "[k=v,...]" or ""

    def full_1_21(self) -> str:
        return f"minecraft:{self.material}{self.props}"

    def studio_line(self, x: int, y: int, z: int) -> str:
        mat_upper = self.material.upper()
        if self.props:
            return f"{x} {y} {z} {mat_upper} minecraft:{self.material}{self.props}"
        return f"{x} {y} {z} {mat_upper}"


class VoxelScene:
    def __init__(self, name: str = "scene") -> None:
        self.name = name
        self.blocks: Dict[Coord, Block] = {}
        self.markers: Dict[str, List[dict]] = {}

    def set(self, x: int, y: int, z: int, material: str, props: Optional[Dict[str, str] | str] = None) -> None:
        mat = material.replace("minecraft:", "").strip().lower()
        if mat in ("air", "cave_air", "void_air"):
            self.blocks.pop((x, y, z), None)
            return
        if isinstance(props, dict):
            pstr = format_props(props)
        elif isinstance(props, str):
            pstr = format_props(parse_props(props))
        else:
            pstr = ""
        self.blocks[(x, y, z)] = Block(mat, pstr)

    def clear(self, x: int, y: int, z: int) -> None:
        self.blocks.pop((x, y, z), None)

    def get(self, x: int, y: int, z: int) -> Optional[Block]:
        return self.blocks.get((x, y, z))

    def fill(self, x0: int, y0: int, z0: int, x1: int, y1: int, z1: int, material: str, props=None) -> None:
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, material, props)

    def add_marker(self, kind: str, **data) -> None:
        self.markers.setdefault(kind, []).append(data)

    def transformed(self, steps_cw: int = 0, offset: Coord = (0, 0, 0)) -> "VoxelScene":
        ox, oy, oz = offset
        out = VoxelScene(self.name)
        for (x, y, z), blk in self.blocks.items():
            rx, ry, rz = rotate_coord(x, y, z, steps_cw)
            rprops = format_props(rotate_props(parse_props(blk.props), steps_cw))
            out.blocks[(rx + ox, ry + oy, rz + oz)] = Block(blk.material, rprops)
        for kind, items in self.markers.items():
            for it in items:
                copy_it = dict(it)
                if "pos" in copy_it:
                    px, py, pz = copy_it["pos"]
                    rx, ry, rz = rotate_coord(px, py, pz, steps_cw)
                    copy_it["pos"] = (rx + ox, ry + oy, rz + oz)
                if "facing" in copy_it and copy_it["facing"] in _FACING_CW:
                    f = copy_it["facing"]
                    for _ in range(steps_cw % 4):
                        f = _FACING_CW[f]
                    copy_it["facing"] = f
                out.add_marker(kind, **copy_it)
        return out

    def merge(self, other: "VoxelScene", steps_cw: int = 0, offset: Coord = (0, 0, 0)) -> None:
        t = other if (steps_cw % 4 == 0 and offset == (0, 0, 0)) else other.transformed(steps_cw, offset)
        self.blocks.update(t.blocks)
        for kind, items in t.markers.items():
            self.markers.setdefault(kind, []).extend(items)

    def bounds(self) -> Tuple[Coord, Coord]:
        if not self.blocks:
            return (0, 0, 0), (0, 0, 0)
        xs = [c[0] for c in self.blocks]
        ys = [c[1] for c in self.blocks]
        zs = [c[2] for c in self.blocks]
        return (min(xs), min(ys), min(zs)), (max(xs), max(ys), max(zs))

    def counts(self) -> Dict[str, int]:
        out: Dict[str, int] = {}
        for b in self.blocks.values():
            out[b.material] = out.get(b.material, 0) + 1
        return out

    def iter_sorted(self) -> Iterable[Tuple[Coord, Block]]:
        for c in sorted(self.blocks, key=lambda p: (p[1], p[0], p[2])):
            yield c, self.blocks[c]

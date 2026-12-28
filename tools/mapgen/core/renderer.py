"""Fast pure-Pillow + NumPy voxel preview renderer (4 views: top, profile, iso arena, iso zoom)."""
from __future__ import annotations

from pathlib import Path
from typing import Dict, Optional, Tuple

from PIL import Image, ImageDraw, ImageFont

from .voxel import Block, VoxelScene

# Approximate Backrooms Level 0 + Minecraft block colors (RGB)
BLOCK_COLORS: Dict[str, Tuple[int, int, int]] = {
    "sandstone": (223, 211, 155),
    "smooth_sandstone": (228, 217, 168),
    "cut_sandstone": (219, 206, 146),
    "birch_planks": (196, 179, 123),
    "oak_planks": (162, 130, 78),
    "stripped_bamboo_block": (195, 176, 94),
    "birch_log": (216, 215, 210),
    "nether_bricks": (44, 21, 26),
    "dirt": (134, 96, 67),
    "coarse_dirt": (119, 85, 59),
    "brown_terracotta": (77, 51, 35),
    "light_gray_terracotta": (152, 140, 128),
    "stone": (125, 125, 125),
    "cobblestone": (110, 110, 110),
    "andesite": (136, 136, 138),
    "mossy_cobblestone": (102, 118, 92),
    "deepslate": (80, 80, 85),
    "polished_diorite": (205, 204, 200),
    "light_gray_concrete": (182, 182, 178),
    "smooth_stone": (168, 168, 168),
    "sea_lantern": (220, 244, 240),
    "glowstone": (245, 208, 108),
    "end_rod": (250, 250, 240),
    "chain": (62, 68, 76),
    "iron_bars": (130, 134, 138),
    "iron_trapdoor": (198, 202, 206),
    "oak_fence": (150, 120, 70),
    "spruce_fence": (114, 84, 48),
    "emerald_block": (44, 204, 92),
    "diamond_block": (98, 224, 224),
    "chest": (162, 112, 48),
    "ender_chest": (42, 60, 62),
    "crafting_table": (146, 98, 56),
    "furnace": (115, 115, 115),
    "red_bed": (182, 42, 38),
    "blue_bed": (46, 78, 178),
    "green_bed": (78, 128, 38),
    "lime_bed": (112, 185, 25),
    "yellow_bed": (232, 202, 42),
    "red_wool": (176, 46, 38),
    "blue_wool": (60, 68, 170),
    "green_wool": (94, 124, 22),
    "yellow_wool": (244, 210, 56),
    "cyan_wool": (22, 156, 156),
    "white_wool": (236, 238, 240),
    "pink_wool": (238, 140, 170),
    "gray_wool": (72, 76, 82),
    "cyan_bed": (22, 156, 156),
    "light_blue_bed": (58, 176, 218),
    "white_bed": (236, 238, 240),
    "pink_bed": (238, 140, 170),
    "gray_bed": (72, 76, 82),
    "stone_bricks": (122, 122, 122),
    "mossy_stone_bricks": (106, 120, 96),
    "cracked_stone_bricks": (112, 112, 110),
    "gravel": (132, 128, 126),
    "grass_block": (114, 148, 72),
    "vine": (74, 108, 46),
    "spruce_log": (92, 66, 40),
    "spruce_planks": (122, 90, 54),
    "spruce_stairs": (116, 86, 52),
    "spruce_slab": (126, 94, 58),
    "lantern": (244, 198, 92),
    "torch": (248, 212, 88),
    "glass": (210, 232, 236),
    "light_gray_stained_glass": (196, 202, 202),
    "barrier": (220, 60, 60),
    "ladder": (168, 128, 66),
    "stone_brick_stairs": (122, 122, 120),
    "cobblestone_stairs": (108, 108, 108),
    "cobblestone_wall": (104, 106, 102),
    "quartz_block": (236, 234, 228),
    "smooth_quartz": (242, 238, 228),
    "gold_block": (246, 208, 60),
    "iron_block": (220, 220, 222),
    "dark_oak_planks": (66, 43, 22),
    "dark_oak_wood": (56, 36, 18),
    "dark_oak_log": (58, 42, 26),
    "dark_oak_fence": (66, 43, 22),
    "dark_oak_slab": (70, 46, 24),
    "oak_slab": (168, 136, 84),
    "smooth_stone_slab": (176, 176, 176),
    "red_carpet": (150, 32, 30),
    "snow_block": (244, 248, 252),
    "packed_ice": (138, 182, 246),
    "spruce_leaves": (62, 98, 62),
    "oak_leaves": (84, 134, 52),
    "cherry_leaves": (242, 168, 198),
    "pink_terracotta": (162, 78, 82),
    "white_terracotta": (210, 178, 161),
    "orange_terracotta": (166, 86, 42),
    "orange_wool": (236, 126, 36),
    "brown_wool": (114, 72, 42),
    "lime_wool": (112, 185, 25),
    "light_blue_wool": (58, 176, 218),
    "oak_log": (110, 86, 52),
    "stone_brick_slab": (122, 122, 120),
    "hopper": (76, 78, 82),
    "chiseled_sandstone": (216, 202, 142),
    "sandstone_stairs": (220, 208, 152),
    "sandstone_slab": (220, 208, 152),
    "sandstone_wall": (212, 198, 140),
    "red_sandstone": (186, 102, 52),
    "red_terracotta": (142, 60, 46),
    "yellow_terracotta": (186, 134, 36),
    "orange_stained_glass": (222, 142, 68),
    "yellow_stained_glass": (236, 222, 108),
    "anvil": (68, 68, 72),
    "netherrack": (110, 46, 46),
    "fire": (250, 146, 42),
    "gold_block": (246, 208, 60),
    "light_weighted_pressure_plate": (242, 206, 68),
    "polished_andesite": (136, 138, 142),
    "black_wool": (26, 26, 30),
    "black_carpet": (24, 24, 28),
    "white_carpet": (240, 240, 240),
    "redstone_lamp": (196, 128, 72),
    "cut_copper": (194, 108, 80),
    "dark_prismarine": (50, 92, 74),
    "deepslate_bricks": (72, 72, 76),
    "white_concrete": (232, 236, 238),
    "blue_concrete": (44, 70, 162),
    "red_concrete": (162, 42, 36),
    "green_concrete": (72, 122, 38),
    "yellow_concrete": (238, 200, 46),
    "lapis_block": (38, 68, 160),
    "barrel": (124, 92, 52),
    "campfire": (188, 112, 44),
    "nether_brick_fence": (52, 26, 30),
    # FRACTURE - Grieta del Fragmento palette
    "cobbled_deepslate": (72, 72, 78),
    "blackstone": (40, 34, 42),
    "obsidian": (24, 18, 38),
    "crying_obsidian": (42, 16, 92),
    "amethyst_block": (134, 92, 196),
    "amethyst_cluster": (172, 126, 228),
    "purple_stained_glass": (138, 66, 196),
    "deepslate_tile_slab": (66, 66, 72),
    "purple_wool": (124, 42, 176),
    "purple_concrete": (104, 32, 150),
    "purple_bed": (124, 42, 176),
    # BLITZ Casino All-In prelobby palette
    "polished_blackstone": (46, 40, 50),
    "black_concrete": (14, 16, 20),
    "green_carpet": (62, 102, 34),
    "yellow_stained_glass": (232, 200, 92),
    "dark_oak_stairs": (62, 41, 21),
}

BG_FOG = (212, 202, 152)  # Level 0 warm yellow fog backdrop


def _color(mat: str) -> Tuple[int, int, int]:
    return BLOCK_COLORS.get(mat, (180, 100, 180))


def _shade(rgb: Tuple[int, int, int], factor: float) -> Tuple[int, int, int]:
    return (
        max(0, min(255, int(rgb[0] * factor))),
        max(0, min(255, int(rgb[1] * factor))),
        max(0, min(255, int(rgb[2] * factor))),
    )


def _font(size: int) -> ImageFont.ImageFont:
    for candidate in ("C:/Windows/Fonts/segoeui.ttf", "C:/Windows/Fonts/arial.ttf", "C:/Windows/Fonts/consola.ttf"):
        if Path(candidate).is_file():
            try:
                return ImageFont.truetype(candidate, size)
            except Exception:
                pass
    return ImageFont.load_default()


def render_top_down_y64(
    scene: VoxelScene,
    out_path: Path,
    floor_y: int = 64,
    y_cutoff: Optional[int] = None,
    y_min: Optional[int] = None,
    title: Optional[str] = None,
) -> None:
    (min_x, _, min_z), (max_x, _, max_z) = scene.bounds()
    pad = 4
    w_blk = (max_x - min_x + 1) + pad * 2
    h_blk = (max_z - min_z + 1) + pad * 2
    scale = max(6, min(14, 1100 // max(w_blk, h_blk)))
    img = Image.new("RGB", (w_blk * scale, h_blk * scale + 54), BG_FOG)
    draw = ImageDraw.Draw(img)

    # Top-most visible block at or below Y=floor_y+1 (so roofs don't hide base interiors!)
    cutoff = floor_y + 1 if y_cutoff is None else y_cutoff
    top_map: Dict[Tuple[int, int], Tuple[int, Block]] = {}
    for (x, y, z), blk in scene.blocks.items():
        if y > cutoff:
            continue
        if y_min is not None and y < y_min:
            continue
        prev = top_map.get((x, z))
        if prev is None or y > prev[0]:
            top_map[(x, z)] = (y, blk)

    for (x, z), (y, blk) in top_map.items():
        px = (x - min_x + pad) * scale
        py = (z - min_z + pad) * scale + 42
        c = _color(blk.material)
        if y < floor_y:
            c = _shade(c, 0.78)
        elif y > floor_y:
            c = _shade(c, 1.06)
        draw.rectangle([px, py, px + scale - 1, py + scale - 1], fill=c)

    # Grid lines every 16 blocks
    grid_col = (182, 172, 128)
    for gx in range((min_x // 16) * 16, max_x + 16, 16):
        px = (gx - min_x + pad) * scale
        if 0 <= px < img.width:
            draw.line([(px, 42), (px, img.height - 12)], fill=grid_col, width=1)
    for gz in range((min_z // 16) * 16, max_z + 16, 16):
        py = (gz - min_z + pad) * scale + 42
        if 42 <= py < img.height - 12:
            draw.line([(0, py), (img.width, py)], fill=grid_col, width=1)

    # Draw markers (spawns, NPCs, forges, beds)
    f_sm = _font(11)
    for kind, col, label in [
        ("spawn", (255, 255, 255), "S"),
        ("forge", (255, 196, 40), "F"),
        ("npc_shop", (40, 200, 255), "T"),
        ("npc_upg", (70, 230, 90), "M"),
    ]:
        for m in scene.markers.get(kind, []):
            mx, _, mz = m["pos"]
            px = (mx - min_x + pad) * scale + scale // 2
            py = (mz - min_z + pad) * scale + 42 + scale // 2
            r = max(5, scale // 2)
            draw.ellipse([px - r, py - r, px + r, py + r], fill=col, outline=(25, 25, 25))
            draw.text((px - 3, py - 6), label, fill=(10, 10, 10), font=f_sm)

    draw.rectangle([0, 0, img.width, 40], fill=(42, 38, 28))
    header = title or f"{scene.name} — Planta Y={floor_y}..{floor_y+1}  |  S=Spawn  F=Forja  T=Tienda  M=Mejoras"
    draw.text((12, 10), header, fill=(242, 232, 188), font=_font(16))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)


def render_side_profile(scene: VoxelScene, out_path: Path, z_band: Tuple[int, int] = (-14, 54)) -> None:
    """Side cross-section looking along X (X vs Y) for verifying roof thickness, pillars & cones."""
    (min_x, min_y, _), (max_x, max_y, _) = scene.bounds()
    z0, z1 = z_band
    # Project Z=z0..z1 picking closest to viewer (max Z)
    prof: Dict[Tuple[int, int], Tuple[int, Block]] = {}
    for (x, y, z), blk in scene.blocks.items():
        if z < z0 or z > z1:
            continue
        prev = prof.get((x, y))
        if prev is None or z > prev[0]:
            prof[(x, y)] = (z, blk)

    scale = max(6, min(12, 1180 // max(1, max_x - min_x + 8)))
    pad = 4
    w = (max_x - min_x + 1 + pad * 2) * scale
    h = (max_y - min_y + 1 + pad * 2) * scale + 52
    img = Image.new("RGB", (w, h), BG_FOG)
    draw = ImageDraw.Draw(img)

    # Highlight Y=64 line
    fy = (max_y - 64 + pad) * scale + 42
    draw.line([(0, fy + scale), (w, fy + scale)], fill=(120, 110, 75), width=1)

    for (x, y), (_, blk) in prof.items():
        px = (x - min_x + pad) * scale
        py = (max_y - y + pad) * scale + 42
        c = _color(blk.material)
        draw.rectangle([px, py, px + scale - 1, py + scale - 1], fill=c, outline=_shade(c, 0.85))

    draw.rectangle([0, 0, w, 40], fill=(42, 38, 28))
    draw.text((12, 10), f"{scene.name} — Corte Lateral X/Y (Z={z0}..{z1}, Y={min_y}..{max_y})", fill=(242, 232, 188), font=_font(16))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)


def render_isometric(
    scene: VoxelScene,
    out_path: Path,
    title: str,
    tile_w: int = 12,
    tile_h: int = 6,
    cube_h: int = 7,
    yaw_steps: int = 0,
    bbox_filter: Optional[Tuple[int, int, int, int]] = None,
    extra_npcs: Optional[list] = None,
    detailed_shapes: bool = False,
) -> None:
    """Crisp painter's-algorithm isometric 3D voxel render with 3-face shading."""
    src = scene if yaw_steps % 4 == 0 else scene.transformed(yaw_steps)
    items = []
    for (x, y, z), blk in src.blocks.items():
        if bbox_filter is not None:
            x0, x1, z0, z1 = bbox_filter
            if x < x0 or x > x1 or z < z0 or z > z1:
                continue
        items.append((x, y, z, blk))
    if not items:
        return

    # Painter's sort: back-to-front for isometric view (+x down-right, +z down-left)
    items.sort(key=lambda t: (t[0] + t[2], t[1], t[0] - t[2]))

    def proj(x: float, y: float, z: float) -> Tuple[float, float]:
        sx = (x - z) * (tile_w / 2.0)
        sy = (x + z) * (tile_h / 2.0) - y * cube_h
        return sx, sy

    pts = [proj(x, y, z) for x, y, z, _ in items]
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    margin = max(48, tile_w * 4)
    img_w = int(max(xs) - min(xs) + margin * 2)
    img_h = int(max(ys) - min(ys) + margin * 2 + 44)
    ox = -min(xs) + margin
    oy = -min(ys) + margin + 40

    img = Image.new("RGB", (img_w, img_h), BG_FOG)
    draw = ImageDraw.Draw(img)

    hw = tile_w / 2.0
    hh = tile_h / 2.0

    # Helper to draw a thin/shaped block for beds, trapdoors, end_rods, chains, fences, bars
    for x, y, z, blk in items:
        cx, cy = proj(x, y, z)
        cx += ox
        cy += oy
        base = _color(blk.material)
        m = blk.material

        h_top = cube_h
        shrink = 1.0
        if m == "iron_trapdoor":
            h_top = max(2, int(cube_h * 0.25))
            cy += (cube_h - h_top) * 0.2  # flush near top of Y=64
        elif m.endswith("_bed"):
            h_top = max(3, int(cube_h * 0.56))
            cy += (cube_h - h_top)
        elif m == "end_rod":
            shrink = 0.28
            h_top = max(2, int(cube_h * 0.28))
            cy += cube_h * 0.35
        elif m in ("chain", "iron_bars", "oak_fence", "spruce_fence"):
            shrink = 0.24 if m in ("chain", "iron_bars") else 0.32
        if detailed_shapes:
            if m.endswith("_slab"):
                h_top = max(2, int(round(cube_h * 0.5)))
                if "type=top" not in blk.props:
                    cy += (cube_h - h_top)
            elif m.endswith("_carpet"):
                h_top = max(1, int(round(cube_h * 0.14)))
                cy += (cube_h - h_top)
            elif m.endswith("_stairs"):
                h_top = max(2, int(round(cube_h * 0.5)))
                if "half=top" not in blk.props:
                    cy += (cube_h - h_top)
            elif m == "lantern":
                shrink = 0.42
                h_top = max(2, int(round(cube_h * 0.62)))
                cy += (cube_h - h_top)
            elif m == "yellow_stained_glass":
                shrink = 0.94
            elif m in ("dark_oak_fence", "nether_brick_fence"):
                shrink = 0.28

        shw = hw * shrink
        shh = hh * shrink
        top = [(cx, cy - shh), (cx + shw, cy), (cx, cy + shh), (cx - shw, cy)]
        left = [(cx - shw, cy), (cx, cy + shh), (cx, cy + shh + h_top), (cx - shw, cy + h_top)]
        right = [(cx + shw, cy), (cx, cy + shh), (cx, cy + shh + h_top), (cx + shw, cy + h_top)]

        # Special pillow highlight on bed head
        top_c = _shade(base, 1.08)
        if m.endswith("_bed") and "part=head" in blk.props:
            top_c = (242, 240, 232)
        left_c = _shade(base, 0.80)
        right_c = _shade(base, 0.92)
        edge_c = _shade(base, 0.65) if tile_w >= 14 else None

        draw.polygon(left, fill=left_c, outline=edge_c)
        draw.polygon(right, fill=right_c, outline=edge_c)
        draw.polygon(top, fill=top_c, outline=edge_c)

    if extra_npcs:
        for nx, ny, nz, label, color in extra_npcs:
            cx, cy = proj(nx, ny, nz)
            cx += ox
            cy += oy
            draw.rectangle([cx - hw * 0.35, cy - cube_h * 1.4, cx + hw * 0.35, cy + cube_h * 0.6], fill=color, outline=(40, 30, 25))
            draw.ellipse([cx - hw * 0.32, cy - cube_h * 2.0, cx + hw * 0.32, cy - cube_h * 1.3], fill=(190, 140, 112), outline=(40, 30, 25))
            draw.text((cx - 18, cy - cube_h * 2.9), label, fill=(20, 20, 20), font=_font(max(10, tile_w // 2)))

    draw.rectangle([0, 0, img_w, 38], fill=(42, 38, 28))
    draw.text((12, 9), title, fill=(242, 232, 188), font=_font(16))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)

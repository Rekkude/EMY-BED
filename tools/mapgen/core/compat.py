"""1.21.4 -> 1.8.8 block compatibility table for dual-version mapgen exports."""
from __future__ import annotations

from .voxel import Block, VoxelScene

# Modern 1.21.4 block ID -> safe 1.8.8 material name (no blockData needed for legacy fallback)
EQUIV_1_21_TO_1_8: dict[str, str] = {
    "stripped_bamboo_block": "sandstone",
    "bamboo_block": "sandstone",
    "end_rod": "sea_lantern",
    "chain": "iron_fence",
    "iron_bars": "iron_fence",
    "light_gray_concrete": "quartz_block",
    "polished_diorite": "stone",
    "smooth_stone": "stone",
    "smooth_sandstone": "sandstone",
    "cut_sandstone": "sandstone",
    "smooth_sandstone_slab": "step",
    "light_gray_terracotta": "stained_clay",
    "brown_terracotta": "stained_clay",
    "coarse_dirt": "dirt",
    "andesite": "stone",
    "deepslate": "cobblestone",
    "mossy_cobblestone": "mossy_cobblestone",
    "oak_planks": "wood",
    "birch_planks": "wood",
    "oak_fence": "fence",
    "spruce_fence": "fence",
    "dark_oak_fence": "fence",
    "crafting_table": "workbench",
    "red_bed": "bed_block",
    "blue_bed": "bed_block",
    "green_bed": "bed_block",
    "lime_bed": "bed_block",
    "yellow_bed": "bed_block",
    "red_wool": "wool",
    "blue_wool": "wool",
    "green_wool": "wool",
    "yellow_wool": "wool",
    "cyan_wool": "wool",
    "white_wool": "wool",
    "pink_wool": "wool",
    "gray_wool": "wool",
    "cyan_bed": "bed_block",
    "light_blue_bed": "bed_block",
    "white_bed": "bed_block",
    "pink_bed": "bed_block",
    "gray_bed": "bed_block",
    "lantern": "torch",
    "soul_lantern": "torch",
    "barrel": "chest",
    "stone_bricks": "smooth_brick",
    "mossy_stone_bricks": "smooth_brick",
    "cracked_stone_bricks": "smooth_brick",
    "grass_block": "grass",
    "spruce_log": "log",
    "spruce_planks": "wood",
    "spruce_stairs": "spruce_wood_stairs",
    "spruce_slab": "wood_step",
    "stone_brick_stairs": "smooth_stairs",
    "cobblestone_stairs": "cobblestone_stairs",
    "cobblestone_wall": "cobble_wall",
    "mossy_cobblestone_wall": "cobble_wall",
    "vine": "vine",
    "vines": "vine",
    "light_gray_stained_glass": "stained_glass",
    "yellow_stained_glass": "stained_glass",
    "polished_blackstone": "obsidian",
    "dark_oak_slab": "wood_step",
    "oak_slab": "wood_step",
    "red_carpet": "carpet",
    "green_carpet": "carpet",
    "black_carpet": "carpet",
    "white_carpet": "carpet",
}


def downgrade_scene_1_8_8(scene: VoxelScene) -> VoxelScene:
    out = VoxelScene(f"{scene.name}_1_8_8")
    for coord, blk in scene.blocks.items():
        legacy = EQUIV_1_21_TO_1_8.get(blk.material, blk.material)
        out.blocks[coord] = Block(legacy, "")
    out.markers = {k: list(v) for k, v in scene.markers.items()}
    return out

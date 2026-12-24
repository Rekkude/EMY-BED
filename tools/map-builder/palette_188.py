"""Strict Minecraft 1.8.8 <-> 1.21.4 block whitelist validator for EMY-BED maps.

Only blocks that exist identically (semantically and visually) in BOTH Java 1.8.8
(via ViaBackwards / legacy support) and Java 1.21.4 (and Geyser/Bedrock) are allowed.
"""

from __future__ import annotations

ALLOWED_BLOCKS_188: frozenset[str] = frozenset({
    "air",
    # Stones & terrain
    "stone",
    "cobblestone",
    "mossy_cobblestone",
    "granite",
    "polished_granite",
    "diorite",
    "polished_diorite",
    "andesite",
    "polished_andesite",
    "sandstone",
    "smooth_sandstone",
    "chiseled_sandstone",
    "stone_bricks",
    "mossy_stone_bricks",
    "cracked_stone_bricks",
    "chiseled_stone_bricks",
    "quartz_block",
    "chiseled_quartz_block",
    "quartz_pillar",
    "dirt",
    "coarse_dirt",
    "grass_block",
    "gravel",
    "bedrock",
    # Wood (1.8.8 species only)
    "oak_planks",
    "spruce_planks",
    "birch_planks",
    "oak_log",
    "spruce_log",
    "oak_leaves",
    "spruce_leaves",
    # Slabs / stairs / walls / fences
    "stone_brick_slab",
    "cobblestone_slab",
    "smooth_stone_slab",
    "sandstone_slab",
    "quartz_slab",
    "oak_slab",
    "spruce_slab",
    "stone_brick_stairs",
    "cobblestone_stairs",
    "sandstone_stairs",
    "quartz_stairs",
    "spruce_stairs",
    "oak_stairs",
    "cobblestone_wall",
    "mossy_cobblestone_wall",
    "oak_fence",
    "spruce_fence",
    "iron_bars",
    # Glass
    "glass",
    "white_stained_glass",
    "red_stained_glass",
    "blue_stained_glass",
    "lime_stained_glass",
    "yellow_stained_glass",
    "cyan_stained_glass",
    "light_blue_stained_glass",
    "gray_stained_glass",
    "light_gray_stained_glass",
    # Wool & Terracotta (1.8.8 stained clay)
    "white_wool",
    "light_gray_wool",
    "gray_wool",
    "red_wool",
    "blue_wool",
    "lime_wool",
    "yellow_wool",
    "cyan_wool",
    "light_blue_wool",
    "white_terracotta",
    "light_gray_terracotta",
    "gray_terracotta",
    "red_terracotta",
    "blue_terracotta",
    "lime_terracotta",
    "yellow_terracotta",
    "cyan_terracotta",
    "light_blue_terracotta",
    "terracotta",
    # Carpets
    "white_carpet",
    "red_carpet",
    "blue_carpet",
    "lime_carpet",
    "yellow_carpet",
    "cyan_carpet",
    "gray_carpet",
    "light_gray_carpet",
    # Resource & utility blocks
    "iron_block",
    "gold_block",
    "diamond_block",
    "emerald_block",
    "lapis_block",
    "coal_ore",
    "iron_ore",
    "gold_ore",
    "glowstone",
    "sea_lantern",
    "torch",
    "anvil",
    "chest",
    "ender_chest",
    "crafting_table",
    "bookshelf",
    "obsidian",
    # Beds (RED_BED matches ClassicBed & Arena.load on both modern & legacy)
    "red_bed",
})


def base_name(block_state: str) -> str:
    """Strip minecraft: prefix and [prop=val,...] suffix."""
    s = block_state.strip()
    if s.startswith("minecraft:"):
        s = s[len("minecraft:"):]
    if "[" in s:
        s = s.split("[", 1)[0]
    return s


def validate_block(block_state: str) -> str:
    """Validate that a block state is strictly in the 1.8.8 <-> 1.21.4 whitelist."""
    name = base_name(block_state)
    if name not in ALLOWED_BLOCKS_188:
        raise ValueError(
            f"Block '{block_state}' (base='{name}') is NOT in the 1.8.8 <-> 1.21.4 whitelist!"
        )
    return block_state if block_state.startswith("minecraft:") else f"minecraft:{block_state}"


def validate_palette(blocks: set[str] | list[str]) -> list[str]:
    """Validate every block state in a palette and return sorted normalized list."""
    out = sorted({validate_block(b) for b in blocks})
    return out

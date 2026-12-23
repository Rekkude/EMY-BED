package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Per-player CLASSIC progression state (permanent armor 4/4, downgradable tools,
 * permanent shears, and current sword tier). Pure Java, zero Bukkit dependency.
 */
public final class PlayerLoadout {
    private int swordTier;   // 0=Wood, 1=Stone, 2=Iron, 3=Diamond
    private int armorTier;   // 0=Leather, 1=Chain, 2=Iron, 3=Diamond (permanent)
    private int pickaxeTier; // 0=None, 1=Wood, 2=Iron, 3=Gold, 4=Diamond (-1 on death)
    private int axeTier;     // 0=None, 1=Wood, 2=Stone, 3=Iron, 4=Diamond (-1 on death)
    private boolean shears;  // permanent

    public int swordTier() { return swordTier; }
    public int armorTier() { return armorTier; }
    public int pickaxeTier() { return pickaxeTier; }
    public int axeTier() { return axeTier; }
    public boolean hasShears() { return shears; }

    public int nextPickaxeTier() { return pickaxeTier >= 4 ? -1 : (pickaxeTier + 1); }
    public int nextAxeTier() { return axeTier >= 4 ? -1 : (axeTier + 1); }

    public boolean canBuy(ShopCatalog.TierGroup group, int weight) {
        switch (group) {
            case SWORD: return weight > swordTier;
            case ARMOR: return weight > armorTier;
            case PICKAXE: return pickaxeTier < 4;
            case AXE: return axeTier < 4;
            case SHEARS: return !shears;
            default: return true;
        }
    }

    public boolean applyBuy(ShopCatalog.TierGroup group, int weight) {
        if (!canBuy(group, weight)) return false;
        switch (group) {
            case SWORD: swordTier = weight; return true;
            case ARMOR: armorTier = weight; return true;
            case PICKAXE: pickaxeTier = Math.min(4, pickaxeTier + 1); return true;
            case AXE: axeTier = Math.min(4, axeTier + 1); return true;
            case SHEARS: shears = true; return true;
            default: return true;
        }
    }

    /** CLASSIC death rule: permanent armor & shears stay; sword resets to Wood; tools drop -1 (min 1). */
    public void onDeath() {
        swordTier = 0;
        if (pickaxeTier > 1) pickaxeTier--;
        if (axeTier > 1) axeTier--;
    }

    public static final class Registry {
        private final Map<UUID, PlayerLoadout> map = new HashMap<>();

        public PlayerLoadout get(UUID id) {
            return map.computeIfAbsent(id, k -> new PlayerLoadout());
        }

        public void remove(UUID id) {
            map.remove(id);
        }

        public void clearAll() {
            map.clear();
        }

        public int size() {
            return map.size();
        }
    }
}

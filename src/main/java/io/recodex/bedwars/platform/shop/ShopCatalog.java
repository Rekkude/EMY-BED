package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT declarative shop catalog for EMY-BED CLASSIC.
 * Zero Bukkit dependency so tab filtering, tier scaling, progress bars,
 * and explosion rules are deterministically unit-tested.
 */
public final class ShopCatalog {
    public enum Tab { QUICK, BLOCKS, WEAPONS, ARMOR, TOOLS, RANGED, POTIONS, UTILITY }

    public enum Currency {
        IRON("Hierro", "\u00a7f", "IRON_INGOT"),
        GOLD("Oro", "\u00a76", "GOLD_INGOT"),
        DIAMOND("Diamante", "\u00a7b", "DIAMOND"),
        EMERALD("Esmeralda", "\u00a7a", "EMERALD");

        public final String displayEs;
        public final String color;
        public final String materialName;

        Currency(String displayEs, String color, String materialName) {
            this.displayEs = displayEs;
            this.color = color;
            this.materialName = materialName;
        }
    }

    public enum TierGroup { NONE, SWORD, ARMOR, PICKAXE, AXE, SHEARS }

    public enum SpecialType {
        NONE, TEAM_WOOL, TEAM_CLAY, KB_STICK,
        BOW_POWER, BOW_POWER_PUNCH,
        POTION_SPEED, POTION_JUMP, POTION_INVIS, MAGIC_MILK,
        FIREBALL, TNT, ENDER_PEARL, WATER_BUCKET, SPONGE,
        BRIDGE_EGG, POPUP_TOWER, BED_BUG, GOLEM, TRACKER,
        CLUTCH_PAD, RECALL, TRAP_WEB, SLIME_PAD, BRIDGE_ANCHOR, DECOY_BELL
    }

    public static final int[] GRID_SLOTS = {
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    };

    public static final class OfferDef {
        public final String id;
        public final Tab category;
        public final int quickIndex; // -1 if not in default Quick Buy
        public final String title;
        public final String roleTag;
        public final String materialModern;
        public final String materialLegacy;
        public final int amount;
        public final Currency currency;
        public final int costSmall; // 1s/2s
        public final int costLarge; // 3s/4s+
        public final boolean stackable;
        public final TierGroup tierGroup;
        public final int tierWeight;
        public final SpecialType specialType;
        public final boolean cleanNbt;

        public OfferDef(
                String id, Tab category, int quickIndex, String title, String roleTag,
                String materialModern, String materialLegacy, int amount,
                Currency currency, int costSmall, int costLarge, boolean stackable,
                TierGroup tierGroup, int tierWeight, SpecialType specialType, boolean cleanNbt) {
            this.id = id;
            this.category = category;
            this.quickIndex = quickIndex;
            this.title = title;
            this.roleTag = roleTag;
            this.materialModern = materialModern;
            this.materialLegacy = materialLegacy;
            this.amount = amount;
            this.currency = currency;
            this.costSmall = costSmall;
            this.costLarge = costLarge;
            this.stackable = stackable;
            this.tierGroup = tierGroup;
            this.tierWeight = tierWeight;
            this.specialType = specialType;
            this.cleanNbt = cleanNbt;
        }

        public int cost(boolean largeTeams) {
            return largeTeams ? costLarge : costSmall;
        }
    }

    private static final List<OfferDef> ALL = Collections.unmodifiableList(Arrays.asList(
        // --- BLOCKS (1) ---
        new OfferDef("wool", Tab.BLOCKS, 0, "Lana de equipo", "Bloque \u2022 Puente", "WHITE_WOOL", "WOOL", 16, Currency.IRON, 4, 4, true, TierGroup.NONE, 0, SpecialType.TEAM_WOOL, true),
        new OfferDef("wood", Tab.BLOCKS, 7, "Madera", "Bloque \u2022 Defensa", "OAK_PLANKS", "WOOD", 16, Currency.GOLD, 4, 4, true, TierGroup.NONE, 0, SpecialType.NONE, true),
        new OfferDef("end_stone", Tab.BLOCKS, 14, "Piedra del End", "Bloque \u2022 Anti-Fuego", "END_STONE", "ENDER_STONE", 12, Currency.IRON, 24, 24, true, TierGroup.NONE, 0, SpecialType.NONE, true),
        new OfferDef("glass", Tab.BLOCKS, 1, "Cristal Anti-TNT", "Bloque \u2022 Anti-TNT", "GLASS", "GLASS", 4, Currency.IRON, 12, 12, true, TierGroup.NONE, 0, SpecialType.NONE, true),
        new OfferDef("ladder", Tab.BLOCKS, 8, "Escaleras", "Bloque \u2022 Clutch", "LADDER", "LADDER", 8, Currency.IRON, 4, 4, true, TierGroup.NONE, 0, SpecialType.NONE, true),
        new OfferDef("obsidian", Tab.BLOCKS, 15, "Obsidiana", "Bloque \u2022 Fortaleza", "OBSIDIAN", "OBSIDIAN", 4, Currency.EMERALD, 4, 4, true, TierGroup.NONE, 0, SpecialType.NONE, true),
        new OfferDef("clay", Tab.BLOCKS, -1, "Terracota de equipo", "Bloque \u2022 Defensa", "TERRACOTTA", "STAINED_CLAY", 16, Currency.IRON, 12, 12, true, TierGroup.NONE, 0, SpecialType.TEAM_CLAY, true),

        // --- WEAPONS (2) ---
        new OfferDef("stone_sword", Tab.WEAPONS, 2, "Espada de Piedra", "Arma \u2022 Cuerpo a cuerpo", "STONE_SWORD", "STONE_SWORD", 1, Currency.IRON, 10, 10, false, TierGroup.SWORD, 1, SpecialType.NONE, false),
        new OfferDef("iron_sword", Tab.WEAPONS, 9, "Espada de Hierro", "Arma \u2022 Cuerpo a cuerpo", "IRON_SWORD", "IRON_SWORD", 1, Currency.GOLD, 7, 7, false, TierGroup.SWORD, 2, SpecialType.NONE, false),
        new OfferDef("diamond_sword", Tab.WEAPONS, -1, "Espada de Diamante", "Arma \u2022 \u00c9lite", "DIAMOND_SWORD", "DIAMOND_SWORD", 1, Currency.EMERALD, 4, 4, false, TierGroup.SWORD, 3, SpecialType.NONE, false),
        new OfferDef("kb_stick", Tab.WEAPONS, 16, "Palo Empuje I", "Arma \u2022 Control", "STICK", "STICK", 1, Currency.GOLD, 5, 5, false, TierGroup.NONE, 0, SpecialType.KB_STICK, false),

        // --- ARMOR (3) --- (always 4/4 full permanent set with helmet)
        new OfferDef("chain_armor", Tab.ARMOR, 3, "Armadura de Malla", "Armadura \u2022 4/4 Permanente", "CHAINMAIL_BOOTS", "CHAINMAIL_BOOTS", 1, Currency.IRON, 40, 40, false, TierGroup.ARMOR, 1, SpecialType.NONE, false),
        new OfferDef("iron_armor", Tab.ARMOR, 10, "Armadura de Hierro", "Armadura \u2022 4/4 Permanente", "IRON_BOOTS", "IRON_BOOTS", 1, Currency.GOLD, 12, 12, false, TierGroup.ARMOR, 2, SpecialType.NONE, false),
        new OfferDef("diamond_armor", Tab.ARMOR, -1, "Armadura de Diamante", "Armadura \u2022 4/4 Permanente", "DIAMOND_BOOTS", "DIAMOND_BOOTS", 1, Currency.EMERALD, 6, 6, false, TierGroup.ARMOR, 3, SpecialType.NONE, false),

        // --- TOOLS (4) --- (stacked progressive pickaxe/axe, permanent shears)
        new OfferDef("pickaxe", Tab.TOOLS, 4, "Pico evolutivo", "Herramienta \u2022 -1 al morir", "WOODEN_PICKAXE", "WOOD_PICKAXE", 1, Currency.IRON, 10, 10, false, TierGroup.PICKAXE, 1, SpecialType.NONE, false),
        new OfferDef("axe", Tab.TOOLS, 11, "Hacha evolutiva", "Herramienta \u2022 -1 al morir", "WOODEN_AXE", "WOOD_AXE", 1, Currency.IRON, 10, 10, false, TierGroup.AXE, 1, SpecialType.NONE, false),
        new OfferDef("shears", Tab.TOOLS, 18, "Tijeras", "Herramienta \u2022 Permanente", "SHEARS", "SHEARS", 1, Currency.IRON, 20, 20, false, TierGroup.SHEARS, 1, SpecialType.NONE, false),

        // --- RANGED (5) ---
        new OfferDef("bow", Tab.RANGED, 5, "Arco", "Distancia \u2022 Est\u00e1ndar", "BOW", "BOW", 1, Currency.GOLD, 12, 12, false, TierGroup.NONE, 0, SpecialType.NONE, false),
        new OfferDef("bow_power", Tab.RANGED, -1, "Arco Poder I", "Distancia \u2022 Da\u00f1o", "BOW", "BOW", 1, Currency.GOLD, 24, 24, false, TierGroup.NONE, 0, SpecialType.BOW_POWER, false),
        new OfferDef("bow_punch", Tab.RANGED, -1, "Arco Poder I + Empuje I", "Distancia \u2022 \u00c9lite", "BOW", "BOW", 1, Currency.EMERALD, 6, 6, false, TierGroup.NONE, 0, SpecialType.BOW_POWER_PUNCH, false),
        new OfferDef("arrows", Tab.RANGED, 12, "Flechas", "Munici\u00f3n \u2022 Arco", "ARROW", "ARROW", 8, Currency.GOLD, 2, 2, true, TierGroup.NONE, 0, SpecialType.NONE, true),

        // --- POTIONS (6) ---
        new OfferDef("speed_pot", Tab.POTIONS, 19, "Velocidad II (45s)", "Poci\u00f3n \u2022 Movilidad", "POTION", "POTION", 1, Currency.EMERALD, 1, 1, false, TierGroup.NONE, 0, SpecialType.POTION_SPEED, false),
        new OfferDef("jump_pot", Tab.POTIONS, -1, "Salto V (45s)", "Poci\u00f3n \u2022 Vertical", "POTION", "POTION", 1, Currency.EMERALD, 1, 1, false, TierGroup.NONE, 0, SpecialType.POTION_JUMP, false),
        new OfferDef("invis_pot", Tab.POTIONS, -1, "Invisibilidad (30s)", "Poci\u00f3n \u2022 Sigilo", "POTION", "POTION", 1, Currency.EMERALD, 2, 2, false, TierGroup.NONE, 0, SpecialType.POTION_INVIS, false),
        new OfferDef("gapple", Tab.POTIONS, 17, "Manzana Dorada", "Curaci\u00f3n \u2022 Combate", "GOLDEN_APPLE", "GOLDEN_APPLE", 1, Currency.GOLD, 3, 3, true, TierGroup.NONE, 0, SpecialType.NONE, true),
        new OfferDef("magic_milk", Tab.POTIONS, -1, "Leche M\u00e1gica (30s)", "Utilidad \u2022 Anti-Trampas", "MILK_BUCKET", "MILK_BUCKET", 1, Currency.GOLD, 4, 4, false, TierGroup.NONE, 0, SpecialType.MAGIC_MILK, false),

        // --- UTILITY (7) ---
        new OfferDef("fireball", Tab.UTILITY, 6, "Bola de Fuego", "Utilidad \u2022 Salto / Presi\u00f3n", "FIRE_CHARGE", "FIREBALL", 1, Currency.IRON, 40, 40, false, TierGroup.NONE, 0, SpecialType.FIREBALL, false),
        new OfferDef("tnt", Tab.UTILITY, 13, "TNT Auto-encendida", "Utilidad \u2022 Explosi\u00f3n", "TNT", "TNT", 1, Currency.GOLD, 8, 4, false, TierGroup.NONE, 0, SpecialType.TNT, false),
        new OfferDef("pearl", Tab.UTILITY, 20, "Perla de Ender", "Utilidad \u2022 Escape", "ENDER_PEARL", "ENDER_PEARL", 1, Currency.EMERALD, 4, 4, true, TierGroup.NONE, 0, SpecialType.ENDER_PEARL, true),
        new OfferDef("water", Tab.UTILITY, -1, "Cubeta de Agua", "Utilidad \u2022 Anti-TNT", "WATER_BUCKET", "WATER_BUCKET", 1, Currency.GOLD, 3, 6, false, TierGroup.NONE, 0, SpecialType.WATER_BUCKET, false),
        new OfferDef("sponge", Tab.UTILITY, -1, "Esponja", "Utilidad \u2022 Seca agua", "SPONGE", "SPONGE", 4, Currency.GOLD, 3, 6, true, TierGroup.NONE, 0, SpecialType.SPONGE, true),
        new OfferDef("bridge_egg", Tab.UTILITY, -1, "Huevo Puente", "Utilidad \u2022 Puente r\u00e1pido", "EGG", "EGG", 1, Currency.EMERALD, 2, 1, false, TierGroup.NONE, 0, SpecialType.BRIDGE_EGG, false),
        new OfferDef("popup_tower", Tab.UTILITY, -1, "Torre Compacta", "Utilidad \u2022 Defensa r\u00e1pida", "CHEST", "CHEST", 1, Currency.IRON, 24, 24, false, TierGroup.NONE, 0, SpecialType.POPUP_TOWER, false),
        new OfferDef("bed_bug", Tab.UTILITY, -1, "Pez de Plata", "Utilidad \u2022 Distracci\u00f3n", "SNOWBALL", "SNOW_BALL", 1, Currency.IRON, 40, 40, false, TierGroup.NONE, 0, SpecialType.BED_BUG, false),
        new OfferDef("golem", Tab.UTILITY, -1, "Golem Defensor", "Utilidad \u2022 Guardi\u00e1n", "IRON_GOLEM_SPAWN_EGG", "MONSTER_EGG", 1, Currency.IRON, 120, 120, false, TierGroup.NONE, 0, SpecialType.GOLEM, false),
        new OfferDef("tracker", Tab.UTILITY, -1, "Br\u00fajula Rastreadora", "Utilidad \u2022 Caza final", "COMPASS", "COMPASS", 1, Currency.EMERALD, 2, 2, false, TierGroup.NONE, 0, SpecialType.TRACKER, false),
        new OfferDef("clutch_pad", Tab.UTILITY, -1, "Cristal de Emergencia", "Piso de cristal 3.5s bajo tus pies", "GLASS", "GLASS", 1, Currency.GOLD, 5, 5, false, TierGroup.NONE, 0, SpecialType.CLUTCH_PAD, false),
        new OfferDef("recall", Tab.UTILITY, -1, "Regreso a Base (5s)", "Emergencia \u2022 90s recarga", "FEATHER", "FEATHER", 1, Currency.EMERALD, 3, 3, false, TierGroup.NONE, 0, SpecialType.RECALL, false),
        new OfferDef("trap_web", Tab.UTILITY, -1, "Red de Retenci\u00f3n", "Al impactar crea 2\u20133 telara\u00f1as temporales (3 s) para frenar enemigos. No afecta camas ni generadores", "SNOWBALL", "SNOW_BALL", 1, Currency.IRON, 16, 16, false, TierGroup.NONE, 0, SpecialType.TRAP_WEB, false),
        new OfferDef("slime_pad", Tab.UTILITY, -1, "Slime Pad (15s)", "Trampol\u00edn 1 uso (sin da\u00f1o ca\u00edda)", "SLIME_BLOCK", "SLIME_BLOCK", 1, Currency.IRON, 16, 16, false, TierGroup.NONE, 0, SpecialType.SLIME_PAD, false),
        new OfferDef("bridge_anchor", Tab.UTILITY, -1, "Ancla de Puente", "Classic+ \u2022 20s anti-TNT/Fireball", "OBSIDIAN", "OBSIDIAN", 1, Currency.IRON, 24, 24, false, TierGroup.NONE, 0, SpecialType.BRIDGE_ANCHOR, false),
        new OfferDef("decoy_bell", Tab.UTILITY, -1, "Se\u00f1uelo de Sonido", "Classic+ \u2022 Pasos falsos 3s", "NOTE_BLOCK", "NOTE_BLOCK", 1, Currency.IRON, 12, 12, false, TierGroup.NONE, 0, SpecialType.DECOY_BELL, false)
    ));

    private ShopCatalog() {}

    public static List<OfferDef> all() { return ALL; }

    public static OfferDef byId(String id) {
        if (id == null) return null;
        for (OfferDef def : ALL) if (def.id.equals(id)) return def;
        return null;
    }

    /** Strictly filtered list of offers for a tab. QUICK returns the exact 21-slot mental grid. */
    public static List<OfferDef> offersForTab(Tab tab) {
        if (tab == Tab.QUICK) {
            OfferDef[] ordered = new OfferDef[GRID_SLOTS.length];
            for (OfferDef def : ALL) {
                if (def.quickIndex >= 0 && def.quickIndex < ordered.length) {
                    ordered[def.quickIndex] = def;
                }
            }
            List<OfferDef> out = new ArrayList<>();
            for (OfferDef def : ordered) if (def != null) out.add(def);
            return out;
        }
        List<OfferDef> out = new ArrayList<>();
        for (OfferDef def : ALL) if (def.category == tab) out.add(def);
        return out;
    }

    /** Clean progress bar matching the EMY generator style (handles 0%, partial, 100%, overflow). */
    public static String progressBar(int have, int need, int width) {
        if (width <= 0) return "";
        int safeNeed = Math.max(1, need);
        int safeHave = Math.max(0, have);
        int filled = safeHave >= safeNeed ? width : Math.min(width, (int) Math.floor((double) safeHave * width / safeNeed));
        String color = safeHave >= safeNeed ? "\u00a7a" : (filled >= Math.max(1, width / 2) ? "\u00a7e" : "\u00a7c");
        StringBuilder sb = new StringBuilder(width * 2 + 8);
        sb.append(color);
        for (int i = 0; i < filled; i++) sb.append('\u25b0');
        sb.append("\u00a78");
        for (int i = filled; i < width; i++) sb.append('\u25b1');
        return sb.toString();
    }

    /** Escalated trap queue cost: 1st = 1, 2nd = 2, 3rd = 4 Diamonds. */
    public static int trapCost(int armedCount) {
        if (armedCount <= 0) return 1;
        if (armedCount == 1) return 2;
        return 4;
    }

    /** Pickaxe progressive cost (tier 1..4). */
    public static int pickaxeCost(int nextTier) {
        if (nextTier == 1) return 10; // Iron
        if (nextTier == 2) return 10; // Iron
        if (nextTier == 3) return 3;  // Gold
        if (nextTier == 4) return 6;  // Gold
        return -1;
    }

    public static Currency pickaxeCurrency(int nextTier) {
        return nextTier <= 2 ? Currency.IRON : Currency.GOLD;
    }

    public static String pickaxeName(int tier) {
        switch (tier) {
            case 1: return "Madera (Efic. I)";
            case 2: return "Hierro (Efic. II)";
            case 3: return "Oro (Efic. III)";
            case 4: return "Diamante (Efic. III)";
            default: return "Ninguno";
        }
    }

    public static int axeCost(int nextTier) { return pickaxeCost(nextTier); }
    public static Currency axeCurrency(int nextTier) { return pickaxeCurrency(nextTier); }

    public static String axeName(int tier) {
        switch (tier) {
            case 1: return "Madera (Efic. I)";
            case 2: return "Piedra (Efic. I)";
            case 3: return "Hierro (Efic. II)";
            case 4: return "Diamante (Efic. III)";
            default: return "Ninguno";
        }
    }

    /** Strict explosion block matrix: Fireball breaks wool/wood only; TNT also breaks end_stone. */
    public static boolean explosionBreaks(boolean isFireball, String materialName) {
        if (materialName == null) return false;
        String m = materialName.toUpperCase(Locale.ROOT);
        if (m.contains("GLASS") || m.equals("OBSIDIAN")) return false;
        if (m.contains("WOOL") || m.contains("PLANKS") || m.equals("WOOD")) return true;
        if (!isFireball && (m.equals("END_STONE") || m.equals("ENDER_STONE"))) return true;
        return false;
    }

    /** Direct 1-click Smart Defense mineral cost per missing block (rounded up per unit bundle). */
    public static int defenseBlockCost(int missingBlocks, int bundleSize, int bundlePrice) {
        if (missingBlocks <= 0) return 0;
        return (int) Math.ceil((double) missingBlocks * bundlePrice / Math.max(1, bundleSize));
    }
}

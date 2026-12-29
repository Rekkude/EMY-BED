package io.recodex.bedwars.platform;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

/**
 * Per-UUID BedWars cosmetics persisted in cosmetics.yml.
 * Spaced 54-slot main GUI (10 categories), 13 custom-textured balloon styles,
 * expanded effects/sounds/messages, unique icons, colored rarities, hidden glow,
 * right-click preview. Dual 1.8.8 / 1.21.4 compatible.
 */
public final class CosmeticsManager {
    public static final String GUI_MAIN_TITLE = "\u00a76EMY \u00a78\u00b7 \u00a7fCosm\u00e9ticos";
    public static final String GUI_CAT_PREFIX = "\u00a76Cosm\u00e9ticos \u00a78\u00b7 \u00a7f";
    // Spaced layout with dark glass breathing room between every category
    public static final int[] MAIN_SLOTS = {19, 21, 23, 25, 28, 30, 32, 34, 39, 41};

    // Verified HTTP 200 Mojang texture hashes (textures.minecraft.net/texture/<hash>)
    public static final String TEX_RED_BALLOON    = "52dd11da04252f76b6934bc26612f54f264f30eed74df89941209e191bebc0a2";
    public static final String TEX_BLUE_BALLOON   = "b03338e1e9ae77cb28a195790fcbc0601c6588830ca429af19205c3e0642bed7";
    public static final String TEX_YELLOW_BALLOON = "cb1ae7a471729651b5667b81694e492808c5090c2b168f0a9190fd002ee50a26";
    public static final String TEX_WHITE_BALLOON  = "506e6d83cf7ed5cf7bf0e018ecb6039b046d8dc6db5569014fcab37b617f1399";
    public static final String TEX_GOLD_CROWN     = "91b0a5bbc697c0c42a6cf1b9c4c4435b07322fce5bb27d82b6930843e5ab7a09";
    public static final String TEX_BLAZE          = "b78ef2e4cf2c41a2d14bfde9caff10219f5b1bf5b35a49eb51c6467882cb5f0";
    public static final String TEX_ICE_CLEAR      = "82da68bbc9bd4ccbc6dac39dfde5db5b0bca8358224b4df3fbf0fb6f37bf7499";
    public static final String TEX_POKEBALL       = "d43d4b7ac24a1d650ddf73bd140f49fc12d2736fc14a8dc25c0f3f29d85f8f";
    public static final String TEX_EARTH_PLANET   = "1289d5b178626ea23d0b0c3d2df5c085e8375056bf685b5ed5bb477fe8472d94";
    public static final String TEX_DRAGON         = "ffcdae586b52403b92b1857ee4331bac636af08bab92ba5750a54a83331a6353";
    public static final String TEX_STEAMPUNK      = "5123b88846d66e1cfe2f664a36ad4a22b1a4c2f2e4d295f41fe5e929b9e7d8";

    private static final Map<String, ItemStack> HEAD_CACHE = new HashMap<>();

    public enum Category {
        VICTORY("Victoria", Material.NETHER_STAR,
            new String[]{"NONE", "FIREWORKS", "GOLD_RAIN", "SOFT_LIGHTNING", "CONFETTI_STORM", "GOLDEN_ASCENSION", "DRAGON_RING", "METEOR_STORM", "EMERALD_THRONE"}),
        KILL("Kill", Material.IRON_SWORD,
            new String[]{"NONE", "SPARKS", "SMOKE", "HEARTS", "GOLD_FLASH", "SOUL_BLAST", "MUSICAL_NOTES", "ELECTRIC_LIGHTNING", "CONFETTI_BURST", "DARK_WHIRLWIND"}),
        BED("Romper Cama", Studio.material("RED_BED", "BED"),
            new String[]{"NONE", "SOFT_LIGHTNING", "FIREWORKS", "AMETHYST_BURST", "FLAMES", "PURPLE_VORTEX", "SHATTERED_ICE", "SHOCKWAVE", "INK_CLOUD", "SOLAR_ERUPTION", "STAR_SHOWER"}),
        ARROW("Estela de Flechas", Material.ARROW,
            new String[]{"NONE", "CRIT", "FLAME", "HEART", "NOTE", "STAR_DUST", "BLACK_SMOKE", "BUBBLES", "EMERALD_GLINT", "RAINBOW", "MAGMA_TRAIL"}),
        FINAL_SOUND("Sonido Final", Material.NOTE_BLOCK,
            new String[]{"DEFAULT", "THUNDER", "ANVIL", "LEVEL_UP", "SOFT_WITHER", "BELL", "END_PORTAL", "SOFT_DRAGON", "BEACON", "GLASS_SHATTER"}),
        BALLOON("Globos de Isla", Studio.material("LEAD", "LEASH"),
            BalloonCatalog.allIds()),
        SHOP_NPC("Apariencia NPC", Material.EMERALD,
            new String[]{"VILLAGER", "BLACKSMITH", "LIBRARIAN", "WITCH", "WITHER_SKELETON"}),
        KILL_MESSAGE("Mensajes Kill/Cama", Material.PAPER,
            new String[]{"CLASSIC", "MEDIEVAL", "CHAOTIC", "PIRATE", "ELEGANT", "CYBER", "MYTHIC"}),
        LOBBY_AURA("Aura de Lobby", Studio.material("BLAZE_POWDER", "GLOWSTONE_DUST"),
            new String[]{"NONE", "GOLD", "FLAME", "HEARTS", "PORTAL", "ICE", "EMERALD_RING", "ASTRAL_FLASH"}),
        WAR_CRY("Grito de Guerra", Studio.material("GOAT_HORN", "GOLD_INGOT"),
            new String[]{"NONE", "HORN", "BELL", "SOFT_THUNDER", "BATTLE_SHOUT", "ENDER_ROAR", "WARDEN_ECHO"});

        public final String label;
        public final Material icon;
        public final String[] options;

        Category(String label, Material icon, String[] options) {
            this.label = label;
            this.icon = icon;
            this.options = options;
        }
    }

    private final File file;
    private final YamlConfiguration cfg;
    private final Map<UUID, Integer> categoryPage = new HashMap<>();
    private final Map<UUID, List<String>> categorySlotOptions = new HashMap<>();

    public CosmeticsManager(File dataFolder) {
        this.file = new File(dataFolder, "cosmetics.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public YamlConfiguration config() { return cfg; }

    public int getCategoryPage(UUID id) {
        return id == null ? 0 : categoryPage.getOrDefault(id, 0);
    }

    public String optionAtSlot(UUID id, int rawSlot) {
        if (id == null) return null;
        List<String> opts = categorySlotOptions.get(id);
        if (opts == null) return null;
        int[] slots = PAGED_SLOTS;
        for (int i = 0; i < slots.length && i < opts.size(); i++) {
            if (slots[i] == rawSlot) return opts.get(i);
        }
        return null;
    }

    public boolean isBalloonEnabled(String id) {
        String k = BalloonCatalog.normalizeId(id).toLowerCase(Locale.ROOT);
        return cfg.getBoolean("balloon-enabled." + k, true);
    }

    public void setBalloonEnabled(String id, boolean enabled) {
        String k = BalloonCatalog.normalizeId(id).toLowerCase(Locale.ROOT);
        cfg.set("balloon-enabled." + k, enabled);
        save();
    }

    public void setBalloonPriceOverride(String id, long price) {
        String k = BalloonCatalog.normalizeId(id).toLowerCase(Locale.ROOT);
        cfg.set("balloon-prices." + k, Math.max(0L, price));
        save();
    }

    public void revoke(UUID id, Category cat, String option) {
        if (id == null || option == null) return;
        String k = normalizeOption(cat, option);
        cfg.set(id + ".unlocked." + cat.name() + "." + k, null);
        if (cat == Category.BALLOON && k.equalsIgnoreCase(get(id, Category.BALLOON))) {
            cfg.set(id + ".BALLOON", "CLASSIC");
        }
        save();
    }

    private static String normalizeOption(Category cat, String v) {
        if (v == null) return null;
        String k = v.toUpperCase(Locale.ROOT);
        if (cat == Category.BALLOON) {
            if ("BLAZE_FIRE".equals(k)) k = "BLAZE";
            else if ("ICE_CYAN".equals(k)) k = "ICE";
        }
        return k;
    }

    public String get(UUID id, Category cat) {
        if (id == null) return cat.options[0];
        String v = normalizeOption(cat, cfg.getString(id + "." + cat.name(), cat.options[0]));
        for (String o : cat.options) if (o.equalsIgnoreCase(v)) return o;
        return cat.options[0];
    }

    public void set(UUID id, Category cat, String option) {
        if (id == null || option == null) return;
        cfg.set(id + "." + cat.name(), normalizeOption(cat, option));
        save();
    }

    public boolean isUnlocked(UUID id, Category cat, String option) {
        if (option == null) return false;
        String k = normalizeOption(cat, option);
        if ("NONE".equals(k) || "DEFAULT".equals(k) || "VILLAGER".equals(k) || "CLASSIC".equals(k)) return true;
        if (id == null) return false;
        if (cfg.getBoolean(id + ".unlocked." + cat.name() + "." + k, false)) return true;
        if (cat == Category.BALLOON) {
            if ("BLAZE".equals(k) && cfg.getBoolean(id + ".unlocked.BALLOON.BLAZE_FIRE", false)) return true;
            if ("ICE".equals(k) && cfg.getBoolean(id + ".unlocked.BALLOON.ICE_CYAN", false)) return true;
        }
        return false;
    }

    public void unlock(UUID id, Category cat, String option) {
        if (id == null || option == null) return;
        cfg.set(id + ".unlocked." + cat.name() + "." + normalizeOption(cat, option), true);
        save();
    }

    public int[] countUnlocked(UUID id) {
        int owned = 0, total = 0;
        for (Category c : Category.values()) {
            for (String o : c.options) {
                total++;
                if (isUnlocked(id, c, o)) owned++;
            }
        }
        return new int[]{owned, total};
    }

    public int[] countUnlockedForCategory(UUID id, Category cat) {
        int owned = 0;
        for (String o : cat.options) if (isUnlocked(id, cat, o)) owned++;
        return new int[]{owned, cat.options.length};
    }

    public void save() {
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            File tmp = new File(parent, file.getName() + ".tmp");
            cfg.save(tmp);
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {}
    }

    public static final int[] PAGED_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    };

    public static int sizeForCategory(Category cat) {
        return (cat != null && cat.options.length > 7) ? 54 : 27;
    }

    public static int[] slotsForCount(int count) {
        if (count == 5) return new int[]{11, 12, 13, 14, 15};
        if (count == 6) return new int[]{10, 11, 12, 14, 15, 16};
        if (count == 7) return new int[]{10, 11, 12, 13, 14, 15, 16};
        if (count == 8) return new int[]{11, 12, 13, 14, 15, 21, 22, 23};
        if (count == 9) return new int[]{10, 11, 12, 13, 14, 15, 16, 21, 23};
        if (count == 10) return new int[]{11, 12, 13, 14, 15, 20, 21, 22, 23, 24};
        if (count == 11) return new int[]{10, 11, 12, 13, 14, 15, 16, 20, 21, 23, 24};
        if (count == 12) return new int[]{10, 11, 12, 13, 14, 15, 16, 20, 21, 22, 23, 24};
        if (count == 13) return new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 23, 24, 25};
        return new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    }

    private static ItemStack iconForOption(Category cat, String opt) {
        String k = normalizeOption(cat, opt);
        if ("NONE".equals(k)) return new ItemStack(Studio.material("BARRIER", "REDSTONE"), 1);
        if (cat == Category.VICTORY) {
            if ("FIREWORKS".equals(k)) return new ItemStack(Studio.material("FIREWORK_ROCKET", "FIREWORK"), 1);
            if ("GOLD_RAIN".equals(k)) return new ItemStack(Material.GOLD_BLOCK, 1);
            if ("SOFT_LIGHTNING".equals(k)) return new ItemStack(Material.NETHER_STAR, 1);
            if ("CONFETTI_STORM".equals(k)) return woolItem("MAGENTA_WOOL", 2);
            if ("GOLDEN_ASCENSION".equals(k)) return new ItemStack(Material.FEATHER, 1);
            if ("DRAGON_RING".equals(k)) return new ItemStack(Material.DRAGON_EGG, 1);
            if ("METEOR_STORM".equals(k)) return new ItemStack(Studio.material("FIRE_CHARGE", "FIREBALL"), 1);
            if ("EMERALD_THRONE".equals(k)) return new ItemStack(Material.EMERALD_BLOCK, 1);
        } else if (cat == Category.KILL) {
            if ("SPARKS".equals(k)) return new ItemStack(Material.FLINT_AND_STEEL, 1);
            if ("SMOKE".equals(k)) return new ItemStack(Material.COAL, 1);
            if ("HEARTS".equals(k)) return new ItemStack(Material.APPLE, 1);
            if ("GOLD_FLASH".equals(k)) return new ItemStack(Material.GLOWSTONE_DUST, 1);
            if ("SOUL_BLAST".equals(k)) return new ItemStack(Material.SOUL_SAND, 1);
            if ("MUSICAL_NOTES".equals(k)) return new ItemStack(Material.NOTE_BLOCK, 1);
            if ("ELECTRIC_LIGHTNING".equals(k)) return new ItemStack(Material.BLAZE_ROD, 1);
            if ("CONFETTI_BURST".equals(k)) return new ItemStack(Studio.material("FIREWORK_STAR", "SLIME_BALL"), 1);
            if ("DARK_WHIRLWIND".equals(k)) return new ItemStack(Material.OBSIDIAN, 1);
        } else if (cat == Category.BED) {
            if ("SOFT_LIGHTNING".equals(k)) return new ItemStack(Material.NETHER_STAR, 1);
            if ("FIREWORKS".equals(k)) return new ItemStack(Studio.material("FIREWORK_ROCKET", "FIREWORK"), 1);
            if ("AMETHYST_BURST".equals(k)) return new ItemStack(Studio.material("AMETHYST_CLUSTER", "PRISMARINE_CRYSTALS"), 1);
            if ("FLAMES".equals(k)) return new ItemStack(Material.BLAZE_POWDER, 1);
            if ("PURPLE_VORTEX".equals(k)) return new ItemStack(Material.ENDER_PEARL, 1);
            if ("SHATTERED_ICE".equals(k)) return new ItemStack(Material.PACKED_ICE, 1);
            if ("SHOCKWAVE".equals(k)) return new ItemStack(Material.TNT, 1);
            if ("INK_CLOUD".equals(k)) return new ItemStack(Studio.material("INK_SAC", "INK_SACK"), 1);
            if ("SOLAR_ERUPTION".equals(k)) return new ItemStack(Studio.material("MAGMA_BLOCK", "NETHERRACK"), 1);
            if ("STAR_SHOWER".equals(k)) return new ItemStack(Material.GLOWSTONE, 1);
        } else if (cat == Category.ARROW) {
            if ("CRIT".equals(k)) return new ItemStack(Material.IRON_SWORD, 1);
            if ("FLAME".equals(k)) return new ItemStack(Material.BLAZE_ROD, 1);
            if ("HEART".equals(k)) return new ItemStack(Material.GOLDEN_APPLE, 1);
            if ("NOTE".equals(k)) return new ItemStack(Material.JUKEBOX, 1);
            if ("STAR_DUST".equals(k)) return new ItemStack(Material.GLOWSTONE, 1);
            if ("BLACK_SMOKE".equals(k)) return new ItemStack(Material.COAL_BLOCK, 1);
            if ("BUBBLES".equals(k)) return new ItemStack(Material.WATER_BUCKET, 1);
            if ("EMERALD_GLINT".equals(k)) return new ItemStack(Material.EMERALD, 1);
            if ("RAINBOW".equals(k)) return new ItemStack(Studio.material("PRISMARINE_CRYSTALS", "GLOWSTONE_DUST"), 1);
            if ("MAGMA_TRAIL".equals(k)) return new ItemStack(Material.LAVA_BUCKET, 1);
        } else if (cat == Category.FINAL_SOUND) {
            if ("DEFAULT".equals(k)) return new ItemStack(Material.PAPER, 1);
            if ("THUNDER".equals(k)) return new ItemStack(Material.FLINT, 1);
            if ("ANVIL".equals(k)) return new ItemStack(Material.ANVIL, 1);
            if ("LEVEL_UP".equals(k)) return new ItemStack(Studio.material("EXPERIENCE_BOTTLE", "EXP_BOTTLE"), 1);
            if ("SOFT_WITHER".equals(k)) {
                Material m = Studio.material("WITHER_SKELETON_SKULL", "SKULL_ITEM");
                return m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 1) : new ItemStack(m, 1);
            }
            if ("BELL".equals(k)) return new ItemStack(Material.GOLD_INGOT, 1);
            if ("END_PORTAL".equals(k)) return new ItemStack(Studio.material("END_PORTAL_FRAME", "ENDER_PORTAL_FRAME"), 1);
            if ("SOFT_DRAGON".equals(k)) return new ItemStack(Material.DRAGON_EGG, 1);
            if ("BEACON".equals(k)) return new ItemStack(Material.BEACON, 1);
            if ("GLASS_SHATTER".equals(k)) return new ItemStack(Material.GLASS, 1);
        } else if (cat == Category.BALLOON) {
            return resolveBalloonItem(k, 0);
        } else if (cat == Category.SHOP_NPC) {
            if ("VILLAGER".equals(k)) return new ItemStack(Material.EMERALD, 1);
            if ("BLACKSMITH".equals(k)) return new ItemStack(Material.ANVIL, 1);
            if ("LIBRARIAN".equals(k)) return new ItemStack(Material.BOOKSHELF, 1);
            if ("WITCH".equals(k)) return new ItemStack(Material.GLASS_BOTTLE, 1);
            if ("WITHER_SKELETON".equals(k)) {
                Material m = Studio.material("WITHER_SKELETON_SKULL", "SKULL_ITEM");
                return m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 1) : new ItemStack(m, 1);
            }
        } else if (cat == Category.KILL_MESSAGE) {
            if ("CLASSIC".equals(k)) return new ItemStack(Material.BOOK, 1);
            if ("MEDIEVAL".equals(k)) return new ItemStack(Material.IRON_CHESTPLATE, 1);
            if ("CHAOTIC".equals(k)) return new ItemStack(Material.BLAZE_POWDER, 1);
            if ("PIRATE".equals(k)) return new ItemStack(Material.COMPASS, 1);
            if ("ELEGANT".equals(k)) return new ItemStack(Material.PAPER, 1);
            if ("CYBER".equals(k)) return new ItemStack(Studio.material("REDSTONE_TORCH", "REDSTONE_TORCH_ON"), 1);
            if ("MYTHIC".equals(k)) return new ItemStack(Material.NETHER_STAR, 1);
        } else if (cat == Category.LOBBY_AURA) {
            if ("GOLD".equals(k)) return new ItemStack(Material.GOLD_INGOT, 1);
            if ("FLAME".equals(k)) return new ItemStack(Material.BLAZE_POWDER, 1);
            if ("HEARTS".equals(k)) return new ItemStack(Material.APPLE, 1);
            if ("PORTAL".equals(k)) return new ItemStack(Studio.material("ENDER_EYE", "EYE_OF_ENDER"), 1);
            if ("ICE".equals(k)) return new ItemStack(Studio.material("SNOWBALL", "SNOW_BALL"), 1);
            if ("EMERALD_RING".equals(k)) return new ItemStack(Material.EMERALD, 1);
            if ("ASTRAL_FLASH".equals(k)) return new ItemStack(Material.NETHER_STAR, 1);
        } else if (cat == Category.WAR_CRY) {
            if ("HORN".equals(k)) return new ItemStack(Studio.material("GOAT_HORN", "BLAZE_ROD"), 1);
            if ("BELL".equals(k)) return new ItemStack(Material.GOLD_INGOT, 1);
            if ("SOFT_THUNDER".equals(k)) return new ItemStack(Material.FLINT, 1);
            if ("BATTLE_SHOUT".equals(k)) return new ItemStack(Material.IRON_SWORD, 1);
            if ("ENDER_ROAR".equals(k)) return new ItemStack(Material.DRAGON_EGG, 1);
            if ("WARDEN_ECHO".equals(k)) return new ItemStack(Studio.material("SCULK", "ENDER_PEARL"), 1);
        }
        return new ItemStack(cat.icon, 1);
    }

    private static ItemStack woolItem(String modernName, int legacyData) {
        Material m = Material.matchMaterial(modernName);
        if (m != null) return new ItemStack(m, 1);
        Material old = Material.matchMaterial("WOOL");
        return old != null ? new ItemStack(old, 1, (short) legacyData) : new ItemStack(Material.PAPER, 1);
    }

    public static int rarityRank(long price) {
        if (price <= 500L) return 0; // Común
        if (price <= 1050L) return 1; // Raro
        if (price <= 1800L) return 2; // Épico
        return 3; // Legendario
    }

    private static String rarityOf(long price) {
        int r = rarityRank(price);
        if (r == 0) return "\u00a77Com\u00fan";
        if (r == 1) return "\u00a7bRaro";
        if (r == 2) return "\u00a75\u00c9pico";
        return "\u00a76Legendario";
    }

    private static String shortDesc(Category cat, String opt) {
        String k = normalizeOption(cat, opt);
        if ("NONE".equals(k) || "DEFAULT".equals(k)) return "Sin efecto adicional.";
        if (cat == Category.VICTORY) return "Celebra tu victoria al terminar la partida.";
        if (cat == Category.KILL) return "Efecto visual ligero al eliminar rivales.";
        if (cat == Category.BED) return "Efecto al destruir la cama enemiga.";
        if (cat == Category.ARROW) return "Part\u00edcula tenue siguiendo tus flechas.";
        if (cat == Category.FINAL_SOUND) return "Sonido distintivo en eliminaci\u00f3n final.";
        if (cat == Category.BALLOON) return "Globo flotante con cuerda sobre tu isla.";
        if (cat == Category.SHOP_NPC) return "Variante visual del NPC de tienda.";
        if (cat == Category.KILL_MESSAGE) return "Estilo de mensaje al eliminar o romper cama.";
        if (cat == Category.WAR_CRY) return "Sonido corto al iniciar partida o romper cama.";
        return "Aura sutil alrededor de ti en el lobby.";
    }

    private static String categoryDesc(Category c) {
        switch (c) {
            case VICTORY: return "Celebraciones al ganar una partida.";
            case KILL: return "Part\u00edculas al eliminar a un rival.";
            case BED: return "Impacto visual al destruir una cama.";
            case ARROW: return "Estela ligera que sigue tus flechas.";
            case FINAL_SOUND: return "Sonido especial en eliminaci\u00f3n final.";
            case BALLOON: return "Globo 3D con cuerda sobre tu isla.";
            case SHOP_NPC: return "Apariencia del aldeano de tu tienda.";
            case KILL_MESSAGE: return "Frases personalizadas de kill y cama.";
            case LOBBY_AURA: return "Aura discreta en el lobby de BedWars.";
            case WAR_CRY: return "Sonido breve al empezar o romper cama.";
            default: return "";
        }
    }

    private static String categoryHighlights(Category c) {
        switch (c) {
            case VICTORY: return "Meteoros \u00b7 Trono \u00b7 Drag\u00f3n";
            case KILL: return "Confeti \u00b7 Rayo \u00b7 Torbellino";
            case BED: return "Erupci\u00f3n Solar \u00b7 Estrellas";
            case ARROW: return "Arco\u00edris \u00b7 Magma \u00b7 Esmeralda";
            case FINAL_SOUND: return "Faro \u00b7 Cristal \u00b7 Drag\u00f3n";
            case BALLOON: return "Pok\u00e9bola \u00b7 Drag\u00f3n \u00b7 Tu Cabeza";
            case SHOP_NPC: return "Herrero \u00b7 Bruja \u00b7 Wither";
            case KILL_MESSAGE: return "Cyber \u00b7 M\u00edtico \u00b7 Pirata";
            case LOBBY_AURA: return "Esmeraldas \u00b7 Destello Astral";
            case WAR_CRY: return "Cuerno \u00b7 Ender \u00b7 Eco Warden";
            default: return "";
        }
    }

    public static String optionLabel(String key) {
        if (key == null) return "";
        BalloonCatalog.BalloonDef bd = BalloonCatalog.find(key);
        if (bd != null) return bd.label;
        switch (key.toUpperCase(Locale.ROOT)) {
            case "NONE": return "Ninguno";
            case "DEFAULT": return "Por defecto";
            case "FIREWORKS": return "Fuegos artificiales";
            case "GOLD_RAIN": return "Lluvia dorada";
            case "SOFT_LIGHTNING": return "Rayo cosm\u00e9tico";
            case "CONFETTI_STORM": return "Tormenta de confeti";
            case "GOLDEN_ASCENSION": return "Ascensi\u00f3n dorada";
            case "DRAGON_RING": return "Anillo de drag\u00f3n";
            case "METEOR_STORM": return "Tormenta de meteoros";
            case "EMERALD_THRONE": return "Trono de esmeraldas";
            case "SPARKS": return "Chispas";
            case "SMOKE": return "Humo";
            case "HEARTS": return "Corazones";
            case "GOLD_FLASH": return "Destello dorado";
            case "SOUL_BLAST": return "Explosi\u00f3n de alma";
            case "MUSICAL_NOTES": return "Notas musicales";
            case "ELECTRIC_LIGHTNING": return "Rayo el\u00e9ctrico";
            case "CONFETTI_BURST": return "Explosi\u00f3n de confeti";
            case "DARK_WHIRLWIND": return "Torbellino oscuro";
            case "FLAMES": return "Llamas";
            case "PURPLE_VORTEX": return "V\u00f3rtice morado";
            case "SHATTERED_ICE": return "Hielo roto";
            case "SHOCKWAVE": return "Onda expansiva";
            case "INK_CLOUD": return "Nube de tinta";
            case "SOLAR_ERUPTION": return "Erupci\u00f3n solar";
            case "STAR_SHOWER": return "Lluvia de estrellas";
            case "CRIT": return "Cr\u00edtico";
            case "FLAME": return "Llama";
            case "HEART": return "Corazones";
            case "NOTE": return "Nota musical";
            case "STAR_DUST": return "Polvo de estrella";
            case "BLACK_SMOKE": return "Humo negro";
            case "BUBBLES": return "Burbujas";
            case "EMERALD_GLINT": return "Esmeralda brillante";
            case "RAINBOW": return "Arco\u00edris";
            case "MAGMA_TRAIL": return "Rastro de magma";
            case "THUNDER": return "Trueno";
            case "ANVIL": return "Yunque";
            case "LEVEL_UP": return "Nivel subido";
            case "SOFT_WITHER": return "Wither suave";
            case "BELL": return "Campana";
            case "END_PORTAL": return "Portal del End";
            case "SOFT_DRAGON": return "Drag\u00f3n suave";
            case "BEACON": return "Faro / Beacon";
            case "GLASS_SHATTER": return "Cristal roto";
            case "VILLAGER": return "Aldeano (cl\u00e1sico)";
            case "BLACKSMITH": return "Herrero";
            case "LIBRARIAN": return "Bibliotecario";
            case "WITCH": return "Bruja";
            case "WITHER_SKELETON": return "Wither Skeleton";
            case "CLASSIC": return "Cl\u00e1sico";
            case "CASINO_CHIP": return "Ficha All-In";
            case "AMETHYST_CRYSTAL": return "Cristal de Amatista";
            case "GOLD": return "Corona dorada";
            case "AMETHYST_BURST": return "Explosi\u00f3n de Amatista";
            case "EMERALD": return "Esmeralda";
            case "DIAMOND": return "Diamante";
            case "CRIMSON": return "Carmes\u00ed";
            case "OBSIDIAN": return "Obsidiana";
            case "BLAZE":
            case "BLAZE_FIRE": return "Blaze / Fuego";
            case "ICE":
            case "ICE_CYAN": return "Hielo cristalino";
            case "POKEBALL": return "Pok\u00e9bola";
            case "PLANET": return "Planeta Tierra";
            case "DRAGON": return "Drag\u00f3n del End";
            case "STEAMPUNK": return "Steampunk";
            case "PLAYER_HEAD": return "Tu Cabeza";
            case "MEDIEVAL": return "Medieval";
            case "CHAOTIC": return "Ca\u00f3tico";
            case "PIRATE": return "Pirata";
            case "ELEGANT": return "Elegante";
            case "CYBER": return "Cyber / Gamer";
            case "MYTHIC": return "M\u00edtico";
            case "PORTAL": return "Portal";
            case "EMERALD_RING": return "Anillo de esmeraldas";
            case "ASTRAL_FLASH": return "Destello astral";
            case "HORN": return "Cuerno";
            case "SOFT_THUNDER": return "Trueno suave";
            case "BATTLE_SHOUT": return "Grito de batalla";
            case "ENDER_ROAR": return "Rugido de Ender";
            case "WARDEN_ECHO": return "Eco del Warden";
            default: return key;
        }
    }

    /** Returns a custom textured PlayerHead ItemStack (or vibrant block fallback) for the chosen balloon. */
    public static ItemStack resolveBalloonItem(String opt, int teamIdx) {
        return resolveBalloonItem(opt, teamIdx, null);
    }

    /** Overload that supports PLAYER_HEAD using the owning player's real skin + upgraded BalloonCatalog icons. */
    public static ItemStack resolveBalloonItem(String opt, int teamIdx, String ownerName) {
        if (opt == null) return null;
        String k = normalizeOption(Category.BALLOON, opt);
        if ("NONE".equals(k)) return null;
        BalloonCatalog.BalloonDef bd = BalloonCatalog.find(k);
        if ("PLAYER_HEAD".equals(k)) return makeSkull(ownerName);
        if ("CLASSIC".equals(k)) {
            String tex = TEX_WHITE_BALLOON;
            if (teamIdx == 0) tex = TEX_RED_BALLOON;
            else if (teamIdx == 1) tex = TEX_BLUE_BALLOON;
            else if (teamIdx == 3) tex = TEX_YELLOW_BALLOON;
            String col = BedMaterialAdapter.normalizeColor(BedMaterialAdapter.defaultColorForTeam(teamIdx));
            Material wm = Material.matchMaterial(col + "_WOOL");
            Material fb = wm != null ? wm : Studio.material("WHITE_WOOL", "WOOL");
            if (teamIdx == 0 || teamIdx == 1 || teamIdx == 3 || teamIdx == 5) {
                return texturedHead(tex, fb);
            }
            return new ItemStack(fb, 1);
        }
        if ("CREEPER".equals(k)) {
            Material m = Studio.material("CREEPER_HEAD", "SKULL_ITEM");
            return m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 4) : new ItemStack(m, 1);
        }
        if ("WITHER".equals(k)) {
            Material m = Studio.material("WITHER_SKELETON_SKULL", "SKULL_ITEM");
            return m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 1) : new ItemStack(m, 1);
        }
        if (bd != null) {
            Material iconMat = Studio.material(bd.modernIcon, bd.legacyIcon);
            if (bd.textureHash != null && !bd.textureHash.isEmpty()) {
                return texturedHead(bd.textureHash, iconMat != null ? iconMat : Material.PAPER);
            }
            if (iconMat != null) return new ItemStack(iconMat, 1);
        }
        return new ItemStack(Studio.material("WHITE_WOOL", "WOOL"), 1);
    }

    public static Material resolveBalloonMaterial(String opt, int teamIdx) {
        ItemStack is = resolveBalloonItem(opt, teamIdx);
        return is == null ? null : is.getType();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ItemStack texturedHead(String textureHash, Material fallback) {
        if (textureHash == null || textureHash.isEmpty()) return new ItemStack(fallback, 1);
        ItemStack cached = HEAD_CACHE.get(textureHash);
        if (cached != null) return cached.clone();
        String urlStr = "http://textures.minecraft.net/texture/" + textureHash;
        try {
            Material headMat = Studio.material("PLAYER_HEAD", "SKULL_ITEM");
            ItemStack item = headMat.name().equals("SKULL_ITEM") ? new ItemStack(headMat, 1, (short) 3) : new ItemStack(headMat, 1);
            ItemMeta rawMeta = item.getItemMeta();
            if (!(rawMeta instanceof SkullMeta)) return new ItemStack(fallback, 1);
            SkullMeta meta = (SkullMeta) rawMeta;
            boolean applied = false;
            try {
                java.lang.reflect.Method createProfile = Bukkit.class.getMethod("createPlayerProfile", UUID.class, String.class);
                UUID stableId = UUID.nameUUIDFromBytes(("emy-balloon:" + textureHash).getBytes(StandardCharsets.UTF_8));
                Object profile = createProfile.invoke(null, stableId, "EMYBalloon");
                Object textures = profile.getClass().getMethod("getTextures").invoke(profile);
                textures.getClass().getMethod("setSkin", URL.class).invoke(textures, new URL(urlStr));
                profile.getClass().getMethod("setTextures", textures.getClass().getInterfaces().length > 0
                    ? textures.getClass().getInterfaces()[0] : textures.getClass()).invoke(profile, textures);
                Class<?> ppClass = Class.forName("org.bukkit.profile.PlayerProfile");
                meta.getClass().getMethod("setOwnerProfile", ppClass).invoke(meta, profile);
                applied = true;
            } catch (Throwable ignored) {}
            if (!applied) {
                try {
                    String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + urlStr + "\"}}}";
                    String b64 = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
                    Class<?> gpCls = Class.forName("com.mojang.authlib.GameProfile");
                    Class<?> propCls = Class.forName("com.mojang.authlib.properties.Property");
                    UUID stableId = UUID.nameUUIDFromBytes(("emy-balloon:" + textureHash).getBytes(StandardCharsets.UTF_8));
                    Object gp = gpCls.getConstructor(UUID.class, String.class).newInstance(stableId, "EMYBalloon");
                    Object props = gpCls.getMethod("getProperties").invoke(gp);
                    Object prop = propCls.getConstructor(String.class, String.class).newInstance("textures", b64);
                    props.getClass().getMethod("put", Object.class, Object.class).invoke(props, "textures", prop);
                    java.lang.reflect.Field field = meta.getClass().getDeclaredField("profile");
                    field.setAccessible(true);
                    field.set(meta, gp);
                    applied = true;
                } catch (Throwable ignored) {}
            }
            if (!applied) return new ItemStack(fallback, 1);
            item.setItemMeta(meta);
            HEAD_CACHE.put(textureHash, item.clone());
            return item;
        } catch (Throwable ignored) {
            return new ItemStack(fallback, 1);
        }
    }

    public static String formatKillMessage(String style, String victim, String killer) {
        switch (style == null ? "CLASSIC" : style.toUpperCase(Locale.ROOT)) {
            case "MEDIEVAL": return "\u00a7e" + victim + " \u00a77cay\u00f3 ante la espada de \u00a76" + killer + "\u00a77.";
            case "CHAOTIC": return "\u00a7d" + victim + " \u00a77fue borrado del mapa por \u00a7c" + killer + "\u00a77.";
            case "PIRATE": return "\u00a7b" + victim + " \u00a77se fue por la borda gracias a \u00a7e" + killer + "\u00a77.";
            case "ELEGANT": return "\u00a7f" + victim + " \u00a77fue superado con estilo por \u00a7a" + killer + "\u00a77.";
            case "CYBER": return "\u00a7b" + victim + " \u00a77fue desconectado por \u00a73" + killer + " \u00a78[GG]\u00a77.";
            case "MYTHIC": return "\u00a76" + victim + " \u00a77fue sellado en el vac\u00edo por \u00a7e\u00a7l" + killer + "\u00a77.";
            default: return "\u00a7c" + victim + " \u00a77fue eliminado por \u00a7e" + killer + "\u00a77.";
        }
    }

    public void openMainGui(Player p) { openMainGui(p, null); }

    public void openMainGui(Player p, EconomyManager econ) {
        Inventory inv = Bukkit.createInventory(null, 54, GUI_MAIN_TITLE);
        ItemStack pane = makeGlass();
        for (int i = 0; i < 54; i++) inv.setItem(i, pane);
        int[] stats = countUnlocked(p.getUniqueId());
        ItemStack head = makeSkull(p.getName());
        ItemMeta hm = head.getItemMeta();
        if (hm != null) {
            hm.setDisplayName("\u00a7e\u00a7l" + p.getName());
            hm.setLore(Arrays.asList(
                "\u00a76Monedas: \u00a7e" + (econ != null ? econ.balance(p.getUniqueId()) : 0L),
                "\u00a77Desbloqueados: \u00a7a" + stats[0] + "\u00a78/\u00a7f" + stats[1],
                "\u00a78Solo cosm\u00e9ticos \u2022 0 pay-to-win"
            ));
            head.setItemMeta(hm);
        }
        inv.setItem(4, head);

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length && i < MAIN_SLOTS.length; i++) {
            Category c = cats[i];
            String eq = optionLabel(get(p.getUniqueId(), c));
            int[] cs = countUnlockedForCategory(p.getUniqueId(), c);
            inv.setItem(MAIN_SLOTS[i], makeItem(c.icon, "\u00a7e\u00a7l" + c.label,
                "\u00a77" + categoryDesc(c),
                "\u00a78\u2726 " + categoryHighlights(c),
                "\u00a77Desbloqueados: \u00a7b" + cs[0] + "\u00a78/\u00a7f" + cs[1],
                "\u00a77Equipado: \u00a7a" + eq,
                "\u00a7eClic para abrir"));
        }
        inv.setItem(49, makeItem(Studio.material("BARRIER", "REDSTONE"), "\u00a7cCerrar"));
        p.openInventory(inv);
    }

    public void openCategoryGui(Player p, Category cat, EconomyManager econ, FileConfiguration mainCfg) {
        openCategoryGui(p, cat, econ, mainCfg, 0);
    }

    public void openCategoryGui(Player p, Category cat, EconomyManager econ, FileConfiguration mainCfg, int page) {
        int size = sizeForCategory(cat);
        List<String> visible = new ArrayList<>();
        for (String opt : cat.options) {
            if (cat == Category.BALLOON && !isBalloonEnabled(opt) && !isUnlocked(p.getUniqueId(), cat, opt)) continue;
            visible.add(opt);
        }
        boolean paged = (cat == Category.BALLOON || visible.size() > 14);
        int perPage = paged ? PAGED_SLOTS.length : visible.size();
        int totalPages = Math.max(1, (visible.size() + PAGED_SLOTS.length - 1) / PAGED_SLOTS.length);
        int safePage = paged ? Math.max(0, Math.min(totalPages - 1, page)) : 0;
        categoryPage.put(p.getUniqueId(), safePage);
        String title = GUI_CAT_PREFIX + cat.label;
        Inventory inv = Bukkit.createInventory(null, size, title);
        ItemStack pane = makeGlass();
        for (int i = 0; i < size; i++) inv.setItem(i, pane);
        String current = get(p.getUniqueId(), cat);
        int[] slots = paged ? PAGED_SLOTS : slotsForCount(visible.size());
        int from = paged ? safePage * PAGED_SLOTS.length : 0;
        int to = paged ? Math.min(visible.size(), from + PAGED_SLOTS.length) : visible.size();
        List<String> mapped = new ArrayList<>();
        for (int idx = from, sIdx = 0; idx < to && sIdx < slots.length; idx++, sIdx++) {
            String opt = visible.get(idx);
            mapped.add(opt);
            boolean equipped = opt.equalsIgnoreCase(current);
            long price = EconomyManager.priceOf(cat, opt, mainCfg, cfg);
            boolean owned = econ == null || isUnlocked(p.getUniqueId(), cat, opt) || price == 0L;
            ItemStack item = (cat == Category.BALLOON && "PLAYER_HEAD".equalsIgnoreCase(opt))
                ? makeSkull(p.getName()) : iconForOption(cat, opt);
            BalloonCatalog.Rarity br = cat == Category.BALLOON ? BalloonCatalog.rarityByPriceOrDef(opt, price) : null;
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                String nameCol = equipped ? "\u00a7a" : (br != null ? br.color : (owned ? "\u00a7f" : "\u00a77"));
                meta.setDisplayName(nameCol + optionLabel(opt) + (equipped ? " \u2713" : ""));
                String status = equipped ? "\u00a7aEquipado \u2713"
                    : (owned ? "\u00a7bDesbloqueado" : "\u00a7cBloqueado");
                String desc = (cat == Category.BALLOON && BalloonCatalog.find(opt) != null)
                    ? BalloonCatalog.find(opt).shortDesc : shortDesc(cat, opt);
                List<String> lore = new ArrayList<>();
                lore.add("\u00a77Rareza: " + (br != null ? (br.color + br.label) : rarityOf(price)));
                lore.add("\u00a77Precio: " + (price == 0L ? "\u00a7aGratis" : "\u00a7e" + price + " monedas"));
                lore.add("\u00a77Estado: " + status);
                lore.add("\u00a78" + desc);
                if (cat == Category.KILL_MESSAGE) {
                    lore.add("\u00a78Ejemplo: " + formatKillMessage(opt, "Steve", p.getName()));
                }
                lore.add("\u00a7eClic izq.: " + (equipped ? "Equipado" : (owned ? "Equipar" : "Comprar")) + " \u00b7 Clic der.: Vista previa");
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
            if (equipped) addGlow(item);
            inv.setItem(slots[sIdx], item);
        }
        categorySlotOptions.put(p.getUniqueId(), mapped);
        int backSlot = size == 54 ? 49 : 22;
        int coinSlot = size == 54 ? 50 : 26;
        inv.setItem(backSlot, makeItem(Material.ARROW, "\u00a7eVolver", "\u00a77Regresar a categor\u00edas"));
        if (paged && safePage > 0) inv.setItem(45, makeItem(Material.ARROW, "\u00a7e\u25c4 Anterior", "\u00a77P\u00e1gina " + safePage + "/" + totalPages));
        if (paged && safePage + 1 < totalPages) inv.setItem(53, makeItem(Material.ARROW, "\u00a7eSiguiente \u25ba", "\u00a77P\u00e1gina " + (safePage + 2) + "/" + totalPages));
        if (econ != null) {
            inv.setItem(size == 54 ? 48 : coinSlot, makeItem(Material.EMERALD, "\u00a7aTus monedas", "\u00a76Saldo: \u00a7e" + econ.balance(p.getUniqueId())));
        }
        p.openInventory(inv);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addGlow(ItemStack item) {
        try {
            org.bukkit.enchantments.Enchantment ench = org.bukkit.enchantments.Enchantment.getByName("UNBREAKING");
            if (ench == null) ench = org.bukkit.enchantments.Enchantment.getByName("DURABILITY");
            if (ench != null) item.addUnsafeEnchantment(ench, 1);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                try {
                    Class<?> flagCls = Class.forName("org.bukkit.inventory.ItemFlag");
                    Object hide = Enum.valueOf((Class<Enum>) flagCls.asSubclass(Enum.class), "HIDE_ENCHANTS");
                    Object arr = java.lang.reflect.Array.newInstance(flagCls, 1);
                    java.lang.reflect.Array.set(arr, 0, hide);
                    meta.getClass().getMethod("addItemFlags", arr.getClass()).invoke(meta, arr);
                } catch (Throwable ignored) {}
                item.setItemMeta(meta);
            }
        } catch (Throwable ignored) {}
    }

    public void previewOption(Player p, Category cat, String opt) {
        if (p == null || cat == null || opt == null) return;
        Location loc = p.getLocation().clone().add(0, 1.0, 0);
        if (cat == Category.FINAL_SOUND) playFinalKillSoundByOpt(opt, p);
        else if (cat == Category.WAR_CRY) playWarCryByOpt(opt, p);
        else if (cat == Category.KILL) playKillEffectByOpt(opt, loc);
        else if (cat == Category.BED) playBedBreakEffectByOpt(opt, loc);
        else if (cat == Category.VICTORY) playVictoryEffectByOpt(opt, loc);
        else if (cat == Category.ARROW) playArrowTrailByOpt(opt, loc);
        else if (cat == Category.LOBBY_AURA) playLobbyAuraByOpt(opt, p.getLocation());
        else if (cat == Category.KILL_MESSAGE) p.sendMessage("\u00a76EMY \u00a78\u25b8 " + formatKillMessage(opt, "Steve", p.getName()));
        else p.sendMessage("\u00a76EMY \u00a78\u25b8 \u00a77Vista previa: \u00a7e" + optionLabel(opt));
    }

    public static Category categoryByLabel(String label) {
        for (Category c : Category.values()) if (c.label.equalsIgnoreCase(label)) return c;
        return null;
    }

    public void playKillEffect(UUID killerId, Location loc) { playKillEffectByOpt(get(killerId, Category.KILL), loc); }
    private void playKillEffectByOpt(String opt, Location loc) {
        if (loc == null || loc.getWorld() == null || "NONE".equals(opt)) return;
        if ("SPARKS".equals(opt)) spawnParticle(loc, "FIREWORKS_SPARK", "FIREWORK", 6, 0.35);
        else if ("SMOKE".equals(opt)) spawnParticle(loc, "SMOKE_NORMAL", "SMOKE", 8, 0.35);
        else if ("HEARTS".equals(opt)) spawnParticle(loc, "HEART", "HEART", 4, 0.4);
        else if ("GOLD_FLASH".equals(opt)) spawnParticle(loc, "END_ROD", "CRIT", 6, 0.3);
        else if ("SOUL_BLAST".equals(opt)) spawnParticle(loc, "SPELL_WITCH", "SOUL_FIRE_FLAME", 8, 0.45);
        else if ("MUSICAL_NOTES".equals(opt)) spawnParticle(loc, "NOTE", "NOTE", 6, 0.5);
        else if ("ELECTRIC_LIGHTNING".equals(opt)) {
            try { loc.getWorld().strikeLightningEffect(loc); } catch (Throwable ignored) {}
            spawnParticle(loc, "FIREWORKS_SPARK", "ELECTRIC_SPARK", 10, 0.4);
        } else if ("CONFETTI_BURST".equals(opt)) {
            spawnParticle(loc, "NOTE", "NOTE", 8, 0.55);
            spawnParticle(loc, "FIREWORKS_SPARK", "FIREWORK", 6, 0.45);
        } else if ("DARK_WHIRLWIND".equals(opt)) {
            spawnParticle(loc, "SMOKE_LARGE", "LARGE_SMOKE", 8, 0.45);
            spawnParticle(loc, "PORTAL", "PORTAL", 12, 0.55);
        }
    }

    public void playBedBreakEffect(UUID breakerId, Location loc) { playBedBreakEffectByOpt(get(breakerId, Category.BED), loc, -1); }
    public void playBedBreakEffect(UUID breakerId, Location loc, int teamIdx) { playBedBreakEffectByOpt(get(breakerId, Category.BED), loc, teamIdx); }
    private void playBedBreakEffectByOpt(String opt, Location loc) { playBedBreakEffectByOpt(opt, loc, -1); }
    private void playBedBreakEffectByOpt(String opt, Location loc, int teamIdx) {
        if (loc == null || loc.getWorld() == null || "NONE".equals(opt)) return;
        if ("SOFT_LIGHTNING".equals(opt)) { try { loc.getWorld().strikeLightningEffect(loc); } catch (Throwable ignored) {} }
        else if ("FIREWORKS".equals(opt)) spawnTeamFirework(loc, teamIdx);
        else if ("AMETHYST_BURST".equals(opt)) {
            spawnParticle(loc.clone().add(0, 0.7, 0), "PORTAL", "PORTAL", 18, 0.65);
            spawnParticle(loc.clone().add(0, 0.9, 0), "FIREWORKS_SPARK", "END_ROD", 12, 0.55);
            Sound chime = findSound("BLOCK_AMETHYST_BLOCK_BREAK", "GLASS");
            if (chime != null) try { loc.getWorld().playSound(loc, chime, 0.9f, 1.15f); } catch (Throwable ignored) {}
        }
        else if ("FLAMES".equals(opt)) spawnParticle(loc.clone().add(0, 0.6, 0), "FLAME", "FLAME", 10, 0.5);
        else if ("PURPLE_VORTEX".equals(opt)) spawnParticle(loc.clone().add(0, 0.6, 0), "PORTAL", "PORTAL", 14, 0.6);
        else if ("SHATTERED_ICE".equals(opt)) spawnParticle(loc.clone().add(0, 0.6, 0), "SNOWBALL", "SNOWFLAKE", 10, 0.5);
        else if ("SHOCKWAVE".equals(opt)) spawnParticle(loc.clone().add(0, 0.4, 0), "EXPLOSION_NORMAL", "CLOUD", 12, 0.7);
        else if ("INK_CLOUD".equals(opt)) spawnParticle(loc.clone().add(0, 0.5, 0), "SMOKE_LARGE", "SQUID_INK", 16, 0.65);
        else if ("SOLAR_ERUPTION".equals(opt)) {
            for (int i = 0; i < 12; i++) {
                double a = (Math.PI * 2.0 * i) / 12.0;
                spawnParticle(loc.clone().add(Math.cos(a) * 1.1, 0.5, Math.sin(a) * 1.1), "FLAME", "FLAME", 2, 0.08);
            }
        } else if ("STAR_SHOWER".equals(opt)) {
            spawnParticle(loc.clone().add(0, 1.8, 0), "FIREWORKS_SPARK", "END_ROD", 14, 0.8);
        }
    }

    public void playVictoryEffect(UUID winnerId, Location loc) { playVictoryEffectByOpt(get(winnerId, Category.VICTORY), loc); }
    private void playVictoryEffectByOpt(String opt, Location loc) {
        if (loc == null || loc.getWorld() == null || "NONE".equals(opt)) return;
        if ("FIREWORKS".equals(opt) || "CONFETTI_STORM".equals(opt)) spawnFirework(loc);
        else if ("GOLD_RAIN".equals(opt)) spawnParticle(loc.clone().add(0, 2.2, 0), "VILLAGER_HAPPY", "HAPPY_VILLAGER", 12, 1.2);
        else if ("GOLDEN_ASCENSION".equals(opt)) spawnParticle(loc.clone().add(0, 1.0, 0), "FIREWORKS_SPARK", "END_ROD", 12, 0.5);
        else if ("SOFT_LIGHTNING".equals(opt)) { try { loc.getWorld().strikeLightningEffect(loc); } catch (Throwable ignored) {} }
        else if ("DRAGON_RING".equals(opt)) {
            for (int i = 0; i < 16; i++) {
                double a = (Math.PI * 2.0 * i) / 16.0;
                spawnParticle(loc.clone().add(Math.cos(a) * 1.6, 0.8, Math.sin(a) * 1.6), "PORTAL", "DRAGON_BREATH", 2, 0.08);
            }
        } else if ("METEOR_STORM".equals(opt)) {
            spawnParticle(loc.clone().add(0, 3.0, 0), "FLAME", "FLAME", 14, 1.4);
            spawnParticle(loc.clone().add(0, 2.4, 0), "SMOKE_NORMAL", "SMOKE", 8, 1.2);
        } else if ("EMERALD_THRONE".equals(opt)) {
            for (int i = 0; i < 14; i++) {
                double a = (Math.PI * 2.0 * i) / 14.0;
                spawnParticle(loc.clone().add(Math.cos(a) * 1.3, 0.6, Math.sin(a) * 1.3), "VILLAGER_HAPPY", "HAPPY_VILLAGER", 2, 0.08);
                if (i % 2 == 0) spawnParticle(loc.clone().add(Math.cos(a) * 1.0, 1.0, Math.sin(a) * 1.0), "FIREWORKS_SPARK", "END_ROD", 1, 0.05);
            }
        }
    }

    public void playArrowTrail(UUID shooterId, Location loc) { playArrowTrailByOpt(get(shooterId, Category.ARROW), loc); }
    private void playArrowTrailByOpt(String opt, Location loc) {
        if (loc == null || loc.getWorld() == null || "NONE".equals(opt)) return;
        if ("CRIT".equals(opt)) spawnParticle(loc, "CRIT", "CRIT", 1, 0.05);
        else if ("FLAME".equals(opt)) spawnParticle(loc, "FLAME", "FLAME", 1, 0.05);
        else if ("HEART".equals(opt)) spawnParticle(loc, "HEART", "HEART", 1, 0.05);
        else if ("NOTE".equals(opt)) spawnParticle(loc, "NOTE", "NOTE", 1, 0.05);
        else if ("STAR_DUST".equals(opt)) spawnParticle(loc, "FIREWORKS_SPARK", "END_ROD", 1, 0.05);
        else if ("BLACK_SMOKE".equals(opt)) spawnParticle(loc, "SMOKE_NORMAL", "SMOKE", 1, 0.05);
        else if ("BUBBLES".equals(opt)) spawnParticle(loc, "WATER_SPLASH", "BUBBLE_POP", 2, 0.08);
        else if ("EMERALD_GLINT".equals(opt)) spawnParticle(loc, "VILLAGER_HAPPY", "HAPPY_VILLAGER", 2, 0.08);
        else if ("RAINBOW".equals(opt)) {
            if (((int) (System.currentTimeMillis() / 80L) & 1) == 0) spawnParticle(loc, "NOTE", "NOTE", 1, 0.08);
            else spawnParticle(loc, "FIREWORKS_SPARK", "FIREWORK", 1, 0.06);
        } else if ("MAGMA_TRAIL".equals(opt)) {
            spawnParticle(loc, "DRIP_LAVA", "DRIPPING_LAVA", 1, 0.05);
            spawnParticle(loc, "SMOKE_NORMAL", "SMOKE", 1, 0.04);
        }
    }

    public void playLobbyAura(Player p) {
        if (p == null || !p.isOnline()) return;
        playLobbyAuraByOpt(get(p.getUniqueId(), Category.LOBBY_AURA), p.getLocation());
    }
    private void playLobbyAuraByOpt(String opt, Location loc) {
        if (loc == null || loc.getWorld() == null || "NONE".equals(opt)) return;
        Location base = loc.clone().add(0, 0.3, 0);
        if ("GOLD".equals(opt)) spawnParticle(base, "FIREWORKS_SPARK", "END_ROD", 2, 0.35);
        else if ("FLAME".equals(opt)) spawnParticle(base, "FLAME", "FLAME", 2, 0.35);
        else if ("HEARTS".equals(opt)) spawnParticle(base.clone().add(0, 0.8, 0), "HEART", "HEART", 1, 0.4);
        else if ("PORTAL".equals(opt)) spawnParticle(base, "PORTAL", "PORTAL", 3, 0.4);
        else if ("ICE".equals(opt)) spawnParticle(base, "SNOWBALL", "SNOWFLAKE", 2, 0.4);
        else if ("EMERALD_RING".equals(opt)) spawnParticle(base.clone().add(0, 0.2, 0), "VILLAGER_HAPPY", "HAPPY_VILLAGER", 2, 0.55);
        else if ("ASTRAL_FLASH".equals(opt)) spawnParticle(base.clone().add(0, 0.9, 0), "FIREWORKS_SPARK", "END_ROD", 2, 0.45);
    }

    public void playFinalKillSound(UUID killerId, Player recipient) { playFinalKillSoundByOpt(get(killerId, Category.FINAL_SOUND), recipient); }
    private void playFinalKillSoundByOpt(String opt, Player recipient) {
        if (recipient == null || !recipient.isOnline() || "DEFAULT".equals(opt)) return;
        Sound s = null; float vol = 0.7f, pitch = 1.0f;
        if ("THUNDER".equals(opt)) { s = findSound("ENTITY_LIGHTNING_BOLT_THUNDER", "AMBIENCE_THUNDER"); vol = 0.5f; }
        else if ("ANVIL".equals(opt)) { s = findSound("BLOCK_ANVIL_LAND", "ANVIL_LAND"); pitch = 1.2f; }
        else if ("LEVEL_UP".equals(opt)) { s = findSound("ENTITY_PLAYER_LEVELUP", "LEVEL_UP"); pitch = 1.1f; }
        else if ("SOFT_WITHER".equals(opt)) { s = findSound("ENTITY_WITHER_SPAWN", "WITHER_SPAWN"); vol = 0.35f; pitch = 1.3f; }
        else if ("BELL".equals(opt)) { s = findSound("BLOCK_BELL_USE", "NOTE_PLING"); pitch = 1.4f; }
        else if ("END_PORTAL".equals(opt)) { s = findSound("BLOCK_END_PORTAL_SPAWN", "ENDERDRAGON_GROWL"); vol = 0.4f; pitch = 1.2f; }
        else if ("SOFT_DRAGON".equals(opt)) { s = findSound("ENTITY_ENDER_DRAGON_GROWL", "ENDERDRAGON_GROWL"); vol = 0.25f; pitch = 1.2f; }
        else if ("BEACON".equals(opt)) { s = findSound("BLOCK_BEACON_ACTIVATE", "LEVEL_UP"); vol = 0.65f; pitch = 1.15f; }
        else if ("GLASS_SHATTER".equals(opt)) { s = findSound("BLOCK_GLASS_BREAK", "GLASS"); vol = 0.75f; pitch = 1.05f; }
        if (s != null) { try { recipient.playSound(recipient.getLocation(), s, vol, pitch); } catch (Throwable ignored) {} }
    }

    public void playWarCry(UUID playerId, Player recipient) { playWarCryByOpt(get(playerId, Category.WAR_CRY), recipient); }
    private void playWarCryByOpt(String opt, Player recipient) {
        if (recipient == null || !recipient.isOnline() || "NONE".equals(opt)) return;
        Sound s = null; float vol = 0.45f, pitch = 1.0f;
        if ("HORN".equals(opt)) { s = findSound("EVENT_RAID_HORN", "ENDERDRAGON_GROWL"); vol = 0.38f; pitch = 1.05f; }
        else if ("BELL".equals(opt)) { s = findSound("BLOCK_BELL_USE", "NOTE_PLING"); vol = 0.55f; pitch = 1.2f; }
        else if ("SOFT_THUNDER".equals(opt)) { s = findSound("ENTITY_LIGHTNING_BOLT_THUNDER", "AMBIENCE_THUNDER"); vol = 0.32f; pitch = 1.1f; }
        else if ("BATTLE_SHOUT".equals(opt)) { s = findSound("ENTITY_ENDER_DRAGON_GROWL", "ENDERDRAGON_GROWL"); vol = 0.28f; pitch = 1.35f; }
        else if ("ENDER_ROAR".equals(opt)) { s = findSound("ENTITY_ENDER_DRAGON_GROWL", "ENDERDRAGON_GROWL"); vol = 0.25f; pitch = 0.9f; }
        else if ("WARDEN_ECHO".equals(opt)) { s = findSound("ENTITY_WARDEN_ROAR", "WITHER_SPAWN"); vol = 0.3f; pitch = 0.85f; }
        if (s != null) { try { recipient.playSound(recipient.getLocation(), s, vol, pitch); } catch (Throwable ignored) {} }
    }

    private static Sound findSound(String modern, String legacy) {
        try { return Sound.valueOf(modern); } catch (Throwable ignored) {}
        try { return Sound.valueOf(legacy); } catch (Throwable ignored) {}
        return null;
    }

    private static void spawnFirework(Location loc) { spawnTeamFirework(loc, -1); }
    private static void spawnTeamFirework(Location loc, int teamIdx) {
        try {
            Firework fw = loc.getWorld().spawn(loc.clone().add(0, 1, 0), Firework.class);
            org.bukkit.inventory.meta.FireworkMeta fm = fw.getFireworkMeta();
            fm.setPower(1);
            Color primary = Color.YELLOW;
            Color fade = Color.ORANGE;
            if (teamIdx == 0) { primary = Color.RED; fade = Color.WHITE; }
            else if (teamIdx == 1) { primary = Color.BLUE; fade = Color.AQUA; }
            else if (teamIdx == 2) { primary = Color.GREEN; fade = Color.LIME; }
            else if (teamIdx == 3) { primary = Color.YELLOW; fade = Color.WHITE; }
            else if (teamIdx == 4) { primary = Color.AQUA; fade = Color.WHITE; }
            else if (teamIdx == 5) { primary = Color.FUCHSIA; fade = Color.WHITE; }
            else if (teamIdx == 6) { primary = Color.WHITE; fade = Color.SILVER; }
            else if (teamIdx == 7) { primary = Color.ORANGE; fade = Color.YELLOW; }
            fm.addEffect(FireworkEffect.builder().withColor(primary).withFade(fade).with(FireworkEffect.Type.BURST).build());
            fw.setFireworkMeta(fm);
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void spawnParticle(Location loc, String legacyName, String modernName, int count, double spread) {
        try {
            Class<?> partClass = Class.forName("org.bukkit.Particle");
            Object particle = null;
            try { particle = Enum.valueOf((Class<Enum>) partClass.asSubclass(Enum.class), modernName); } catch (Throwable ignored) {}
            if (particle == null) { try { particle = Enum.valueOf((Class<Enum>) partClass.asSubclass(Enum.class), legacyName); } catch (Throwable ignored) {} }
            if (particle != null) {
                loc.getWorld().getClass()
                    .getMethod("spawnParticle", partClass, Location.class, int.class, double.class, double.class, double.class, double.class)
                    .invoke(loc.getWorld(), particle, loc, count, spread, spread, spread, 0.02);
            }
        } catch (Throwable ignored) {}
    }

    private static ItemStack makeSkull(String owner) {
        Material m = Studio.material("PLAYER_HEAD", "SKULL_ITEM");
        ItemStack is = m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 3) : new ItemStack(m, 1);
        try {
            SkullMeta sm = (SkullMeta) is.getItemMeta();
            if (sm != null && owner != null && !owner.isEmpty()) {
                boolean set = false;
                try {
                    java.lang.reflect.Method cp = Bukkit.class.getMethod("createPlayerProfile", String.class);
                    Object prof = cp.invoke(null, owner);
                    Class<?> ppCls = Class.forName("org.bukkit.profile.PlayerProfile");
                    sm.getClass().getMethod("setOwnerProfile", ppCls).invoke(sm, prof);
                    set = true;
                } catch (Throwable ignored) {}
                if (!set) {
                    try { sm.setOwner(owner); } catch (Throwable ignored) {}
                }
                is.setItemMeta(sm);
            }
        } catch (Throwable ignored) {}
        return is;
    }

    private static ItemStack makeGlass() {
        ItemStack is;
        try {
            Material m = Studio.material("GRAY_STAINED_GLASS_PANE", "STAINED_GLASS_PANE");
            is = m.name().equals("STAINED_GLASS_PANE") ? new ItemStack(m, 1, (short) 7) : new ItemStack(m, 1);
        } catch (Throwable ignored) { is = new ItemStack(Material.GLASS, 1); }
        ItemMeta meta = is.getItemMeta();
        if (meta != null) { meta.setDisplayName(" "); is.setItemMeta(meta); }
        return is;
    }

    private static ItemStack makeItem(Material mat, String name, String... lore) {
        ItemStack is = new ItemStack(mat != null ? mat : Material.PAPER, 1);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && lore.length > 0) meta.setLore(Arrays.asList(lore));
            is.setItemMeta(meta);
        }
        return is;
    }
}

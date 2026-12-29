package io.recodex.bedwars.platform;

import java.io.*;
import java.util.*;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Own balanced BedWars coins economy persisted in economy.yml (cosmetics only, zero pay-to-win).
 * Includes anti-farming cooldown for repeat kills on the same victim.
 */
public final class EconomyManager {
    private final File file;
    private final YamlConfiguration cfg;
    private final Map<String, Long> lastKillRewardMs = new HashMap<>();

    public EconomyManager(File dataFolder) {
        this.file = new File(dataFolder, "economy.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public long balance(UUID id) {
        return id == null ? 0L : Math.max(0L, cfg.getLong("balances." + id, 0L));
    }

    public void set(UUID id, long amount) {
        if (id == null) return;
        cfg.set("balances." + id, Math.max(0L, amount));
        save();
    }

    public long give(UUID id, long amount) {
        if (id == null || amount <= 0L) return balance(id);
        long next = balance(id) + amount;
        set(id, next);
        return next;
    }

    public boolean take(UUID id, long amount) {
        if (id == null || amount < 0L) return false;
        long cur = balance(id);
        if (cur < amount) return false;
        set(id, cur - amount);
        return true;
    }

    public boolean canClaimKillReward(UUID killer, UUID victim, int antiFarmSeconds) {
        if (killer == null || victim == null || killer.equals(victim)) return false;
        long now = System.currentTimeMillis();
        long cdMs = Math.max(1, antiFarmSeconds) * 1000L;
        String key = killer + ":" + victim;
        Long prev = lastKillRewardMs.get(key);
        if (prev != null && (now - prev) < cdMs) return false;
        lastKillRewardMs.put(key, now);
        return true;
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

    public Set<UUID> knownPlayerIds() {
        Set<UUID> out = new HashSet<>();
        if (cfg.isConfigurationSection("balances")) {
            for (String k : cfg.getConfigurationSection("balances").getKeys(false)) {
                try { out.add(UUID.fromString(k)); } catch (IllegalArgumentException ignored) {}
            }
        }
        return out;
    }

    public static long defaultPrice(CosmeticsManager.Category cat, String opt) {
        if (opt == null) return 0L;
        String k = opt.toUpperCase(Locale.ROOT);
        if ("NONE".equals(k) || "DEFAULT".equals(k) || "VILLAGER".equals(k) || "CLASSIC".equals(k)) return 0L;
        switch (cat) {
            case ARROW:
                if ("CRIT".equals(k)) return 250L;
                if ("FLAME".equals(k)) return 350L;
                if ("HEART".equals(k)) return 400L;
                if ("EMERALD_GLINT".equals(k)) return 650L;
                if ("RAINBOW".equals(k)) return 850L;
                if ("MAGMA_TRAIL".equals(k)) return 750L;
                return 450L;
            case FINAL_SOUND:
                if ("LEVEL_UP".equals(k)) return 250L;
                if ("ANVIL".equals(k)) return 350L;
                if ("THUNDER".equals(k)) return 450L;
                if ("GLASS_SHATTER".equals(k)) return 550L;
                if ("BEACON".equals(k)) return 750L;
                return 500L;
            case KILL:
                if ("SMOKE".equals(k)) return 600L;
                if ("SPARKS".equals(k)) return 750L;
                if ("HEARTS".equals(k)) return 850L;
                if ("CONFETTI_BURST".equals(k)) return 1100L;
                if ("DARK_WHIRLWIND".equals(k)) return 1300L;
                if ("ELECTRIC_LIGHTNING".equals(k)) return 1400L;
                return 1000L;
            case BED:
                if ("FLAMES".equals(k)) return 700L;
                if ("SOFT_LIGHTNING".equals(k)) return 850L;
                if ("INK_CLOUD".equals(k)) return 1200L;
                if ("AMETHYST_BURST".equals(k)) return 1300L;
                if ("SOLAR_ERUPTION".equals(k)) return 1450L;
                if ("STAR_SHOWER".equals(k)) return 1600L;
                return 1000L;
            case BALLOON: {
                BalloonCatalog.BalloonDef bd = BalloonCatalog.find(k);
                return bd != null ? bd.defaultPrice : 1500L;
            }
            case VICTORY:
                if ("SOFT_LIGHTNING".equals(k)) return 1200L;
                if ("GOLD_RAIN".equals(k)) return 1600L;
                if ("EMERALD_THRONE".equals(k)) return 2200L;
                if ("METEOR_STORM".equals(k)) return 2400L;
                if ("DRAGON_RING".equals(k)) return 2500L;
                return 2000L;
            case SHOP_NPC:
                if ("BLACKSMITH".equals(k)) return 1200L;
                if ("LIBRARIAN".equals(k)) return 1300L;
                if ("WITHER_SKELETON".equals(k)) return 1800L;
                if ("WITCH".equals(k)) return 1900L;
                return 2200L;
            case KILL_MESSAGE:
                if ("CYBER".equals(k)) return 950L;
                if ("MYTHIC".equals(k)) return 1400L;
                return 650L;
            case LOBBY_AURA:
                if ("EMERALD_RING".equals(k)) return 900L;
                if ("ASTRAL_FLASH".equals(k)) return 1300L;
                return 600L;
            case WAR_CRY:
                if ("BELL".equals(k)) return 500L;
                if ("SOFT_THUNDER".equals(k)) return 650L;
                if ("HORN".equals(k)) return 800L;
                if ("BATTLE_SHOUT".equals(k)) return 1000L;
                if ("ENDER_ROAR".equals(k)) return 1150L;
                if ("WARDEN_ECHO".equals(k)) return 1350L;
                return 600L;
            default:
                return 500L;
        }
    }

    public static long priceOf(CosmeticsManager.Category cat, String opt, FileConfiguration config) {
        return priceOf(cat, opt, config, null);
    }

    public static long priceOf(CosmeticsManager.Category cat, String opt, FileConfiguration config, FileConfiguration cosmeticsCfg) {
        long def = defaultPrice(cat, opt);
        if (opt == null) return def;
        String normOpt = (cat == CosmeticsManager.Category.BALLOON ? BalloonCatalog.normalizeId(opt) : opt).toLowerCase(Locale.ROOT);
        if (cat == CosmeticsManager.Category.BALLOON && cosmeticsCfg != null) {
            String cp = "balloon-prices." + normOpt;
            if (cosmeticsCfg.contains(cp)) return Math.max(0L, cosmeticsCfg.getLong(cp, def));
        }
        if (config == null) return def;
        String path = "economy.prices." + cat.name().toLowerCase(Locale.ROOT) + "." + normOpt;
        return Math.max(0L, config.getLong(path, def));
    }

    public void clearCooldowns() {
        lastKillRewardMs.clear();
    }
}

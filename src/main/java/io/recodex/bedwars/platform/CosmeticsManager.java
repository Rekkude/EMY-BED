package io.recodex.bedwars.platform;

import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Per-UUID BedWars cosmetics persisted in cosmetics.yml.
 * Lightweight low-density effects compatible with 1.8.8 and 1.21.4.
 */
public final class CosmeticsManager {
    public static final String GUI_MAIN_TITLE = "\u00a76EMY \u00a78\u00b7 \u00a7fCosm\u00e9ticos";
    public static final String GUI_CAT_PREFIX = "\u00a76Cosm\u00e9ticos \u00a78\u00b7 \u00a7f";

    public enum Category {
        VICTORY("Victoria", Material.NETHER_STAR, new String[]{"NONE", "FIREWORKS", "GOLD_RAIN", "SOFT_LIGHTNING"}),
        KILL("Kill", Material.IRON_SWORD, new String[]{"NONE", "SPARKS", "SMOKE", "HEARTS", "GOLD_FLASH"}),
        BED("Romper Cama", Studio.material("RED_BED", "BED"), new String[]{"NONE", "SOFT_LIGHTNING", "FIREWORKS", "FLAMES"}),
        ARROW("Estela de Flechas", Material.ARROW, new String[]{"NONE", "CRIT", "FLAME", "HEART", "NOTE"}),
        FINAL_SOUND("Sonido Final", Material.NOTE_BLOCK, new String[]{"DEFAULT", "THUNDER", "ANVIL", "LEVEL_UP", "SOFT_WITHER"}),
        SHOP_NPC("NPC Tienda", Material.EMERALD, new String[]{"VILLAGER", "WITCH", "BLAZE", "IRON_GOLEM", "SKELETON"}),
        BALLOON("Globos de Isla", Studio.material("LEAD", "LEASH"), new String[]{"NONE", "CLASSIC", "GOLD", "EMERALD", "DIAMOND", "CRIMSON", "OBSIDIAN"});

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

    public CosmeticsManager(File dataFolder) {
        this.file = new File(dataFolder, "cosmetics.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public String get(UUID id, Category cat) {
        if (id == null) return cat.options[0];
        String v = cfg.getString(id + "." + cat.name(), cat.options[0]);
        for (String o : cat.options) if (o.equalsIgnoreCase(v)) return o;
        return cat.options[0];
    }

    public void set(UUID id, Category cat, String option) {
        if (id == null || option == null) return;
        cfg.set(id + "." + cat.name(), option.toUpperCase(Locale.ROOT));
        save();
    }

    public boolean isUnlocked(UUID id, Category cat, String option) {
        if (option == null) return false;
        String k = option.toUpperCase(Locale.ROOT);
        if ("NONE".equals(k) || "DEFAULT".equals(k) || "VILLAGER".equals(k) || "CLASSIC".equals(k)) return true;
        if (id == null) return false;
        return cfg.getBoolean(id + ".unlocked." + cat.name() + "." + k, false);
    }

    public void unlock(UUID id, Category cat, String option) {
        if (id == null || option == null) return;
        cfg.set(id + ".unlocked." + cat.name() + "." + option.toUpperCase(Locale.ROOT), true);
        save();
    }

    public void save() {
        try { cfg.save(file); } catch (IOException ignored) {}
    }

    public static String optionLabel(String key) {
        switch (key.toUpperCase(Locale.ROOT)) {
            case "NONE": return "Ninguno";
            case "DEFAULT": return "Por defecto";
            case "FIREWORKS": return "Fuegos artificiales";
            case "GOLD_RAIN": return "Lluvia dorada";
            case "SOFT_LIGHTNING": return "Rayo suave";
            case "SPARKS": return "Chispas";
            case "SMOKE": return "Humo";
            case "HEARTS": return "Corazones";
            case "GOLD_FLASH": return "Destello dorado";
            case "FLAMES": return "Llamas";
            case "CRIT": return "Cr\u00edtico";
            case "FLAME": return "Llama";
            case "HEART": return "Corazones";
            case "NOTE": return "Nota musical";
            case "THUNDER": return "Trueno";
            case "ANVIL": return "Yunque";
            case "LEVEL_UP": return "Nivel subido";
            case "SOFT_WITHER": return "Wither suave";
            case "VILLAGER": return "Aldeano (cl\u00e1sico)";
            case "WITCH": return "Bruja";
            case "BLAZE": return "Blaze";
            case "IRON_GOLEM": return "G\u00f3lem de hierro";
            case "SKELETON": return "Esqueleto";
            case "CLASSIC": return "Cl\u00e1sico (equipo)";
            case "GOLD": return "Oro";
            case "EMERALD": return "Esmeralda";
            case "DIAMOND": return "Diamante";
            case "CRIMSON": return "Carmes\u00ed";
            case "OBSIDIAN": return "Obsidiana";
            default: return key;
        }
    }

    public void openMainGui(Player p) {
        openMainGui(p, null);
    }

    public void openMainGui(Player p, EconomyManager econ) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_MAIN_TITLE);
        ItemStack pane = makeGlass();
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        int[] slots = {10, 11, 12, 13, 14, 15, 16};
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length && i < slots.length; i++) {
            Category c = cats[i];
            String eq = optionLabel(get(p.getUniqueId(), c));
            inv.setItem(slots[i], makeItem(c.icon, "\u00a7e" + c.label,
                "\u00a77Equipado: \u00a7a" + eq,
                "\u00a77Clic para elegir"));
        }
        if (econ != null) {
            inv.setItem(22, makeItem(Material.GOLD_INGOT, "\u00a76Tus monedas: \u00a7e" + econ.balance(p.getUniqueId()),
                "\u00a77Gana monedas jugando BedWars."));
        }
        p.openInventory(inv);
    }

    public void openCategoryGui(Player p, Category cat) {
        openCategoryGui(p, cat, null, null);
    }

    public void openCategoryGui(Player p, Category cat, EconomyManager econ, org.bukkit.configuration.file.FileConfiguration mainCfg) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_CAT_PREFIX + cat.label);
        ItemStack pane = makeGlass();
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        String current = get(p.getUniqueId(), cat);
        int[] slots = {10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < cat.options.length && i < slots.length; i++) {
            String opt = cat.options[i];
            boolean equipped = opt.equalsIgnoreCase(current);
            boolean owned = econ == null || isUnlocked(p.getUniqueId(), cat, opt);
            long price = EconomyManager.priceOf(cat, opt, mainCfg);
            if (!owned && price == 0L) owned = true;
            Material m = equipped ? Studio.material("LIME_DYE", "EMERALD") : (owned ? cat.icon : Material.GOLD_NUGGET);
            String line2 = equipped ? "\u00a7aEquipado \u2713"
                : (owned ? "\u00a7bDesbloqueado \u00a77(Clic para equipar)" : "\u00a76Precio: \u00a7e" + price + " monedas");
            inv.setItem(slots[i], makeItem(m,
                (equipped ? "\u00a7a" : (owned ? "\u00a7f" : "\u00a77")) + optionLabel(opt),
                line2));
        }
        inv.setItem(22, makeItem(Material.ARROW, "\u00a7eVolver", "\u00a77Regresar a categor\u00edas"));
        if (econ != null) {
            inv.setItem(26, makeItem(Material.GOLD_INGOT, "\u00a76Monedas: \u00a7e" + econ.balance(p.getUniqueId())));
        }
        p.openInventory(inv);
    }

    public static Material resolveBalloonMaterial(String opt, int teamIdx) {
        if (opt == null) return null;
        switch (opt.toUpperCase(Locale.ROOT)) {
            case "NONE": return null;
            case "GOLD": return Material.GOLD_BLOCK;
            case "EMERALD": return Material.EMERALD_BLOCK;
            case "DIAMOND": return Material.DIAMOND_BLOCK;
            case "CRIMSON": return Material.REDSTONE_BLOCK;
            case "OBSIDIAN": return Material.OBSIDIAN;
            case "CLASSIC":
            default: {
                String col = BedMaterialAdapter.normalizeColor(BedMaterialAdapter.defaultColorForTeam(teamIdx));
                Material wm = Material.matchMaterial(col + "_WOOL");
                return wm != null ? wm : Studio.material("WHITE_WOOL", "WOOL");
            }
        }
    }

    public static Category categoryByLabel(String label) {
        for (Category c : Category.values()) {
            if (c.label.equalsIgnoreCase(label)) return c;
        }
        return null;
    }

    public void playKillEffect(UUID killerId, Location loc) {
        if (killerId == null || loc == null || loc.getWorld() == null) return;
        String opt = get(killerId, Category.KILL);
        if ("NONE".equals(opt)) return;
        if ("SPARKS".equals(opt)) spawnParticle(loc, "FIREWORKS_SPARK", "FIREWORK", 6, 0.35);
        else if ("SMOKE".equals(opt)) spawnParticle(loc, "SMOKE_NORMAL", "SMOKE", 8, 0.35);
        else if ("HEARTS".equals(opt)) spawnParticle(loc, "HEART", "HEART", 4, 0.4);
        else if ("GOLD_FLASH".equals(opt)) spawnParticle(loc, "END_ROD", "CRIT", 6, 0.3);
    }

    public void playBedBreakEffect(UUID breakerId, Location loc) {
        if (breakerId == null || loc == null || loc.getWorld() == null) return;
        String opt = get(breakerId, Category.BED);
        if ("NONE".equals(opt)) return;
        if ("SOFT_LIGHTNING".equals(opt)) {
            try { loc.getWorld().strikeLightningEffect(loc); } catch (Throwable ignored) {}
        } else if ("FIREWORKS".equals(opt)) {
            spawnFirework(loc);
        } else if ("FLAMES".equals(opt)) {
            spawnParticle(loc.clone().add(0, 0.6, 0), "FLAME", "FLAME", 10, 0.5);
        }
    }

    public void playVictoryEffect(UUID winnerId, Location loc) {
        if (winnerId == null || loc == null || loc.getWorld() == null) return;
        String opt = get(winnerId, Category.VICTORY);
        if ("NONE".equals(opt)) return;
        if ("FIREWORKS".equals(opt)) spawnFirework(loc);
        else if ("GOLD_RAIN".equals(opt)) spawnParticle(loc.clone().add(0, 2.2, 0), "VILLAGER_HAPPY", "HAPPY_VILLAGER", 12, 1.2);
        else if ("SOFT_LIGHTNING".equals(opt)) {
            try { loc.getWorld().strikeLightningEffect(loc); } catch (Throwable ignored) {}
        }
    }

    public void playArrowTrail(UUID shooterId, Location loc) {
        if (shooterId == null || loc == null || loc.getWorld() == null) return;
        String opt = get(shooterId, Category.ARROW);
        if ("NONE".equals(opt)) return;
        if ("CRIT".equals(opt)) spawnParticle(loc, "CRIT", "CRIT", 1, 0.05);
        else if ("FLAME".equals(opt)) spawnParticle(loc, "FLAME", "FLAME", 1, 0.05);
        else if ("HEART".equals(opt)) spawnParticle(loc, "HEART", "HEART", 1, 0.05);
        else if ("NOTE".equals(opt)) spawnParticle(loc, "NOTE", "NOTE", 1, 0.05);
    }

    public void playFinalKillSound(UUID killerId, Player recipient) {
        if (killerId == null || recipient == null || !recipient.isOnline()) return;
        String opt = get(killerId, Category.FINAL_SOUND);
        if ("DEFAULT".equals(opt)) return;
        Sound s = null;
        float vol = 0.7f, pitch = 1.0f;
        if ("THUNDER".equals(opt)) { s = findSound("ENTITY_LIGHTNING_BOLT_THUNDER", "AMBIENCE_THUNDER"); vol = 0.5f; }
        else if ("ANVIL".equals(opt)) { s = findSound("BLOCK_ANVIL_LAND", "ANVIL_LAND"); pitch = 1.2f; }
        else if ("LEVEL_UP".equals(opt)) { s = findSound("ENTITY_PLAYER_LEVELUP", "LEVEL_UP"); pitch = 1.1f; }
        else if ("SOFT_WITHER".equals(opt)) { s = findSound("ENTITY_WITHER_SPAWN", "WITHER_SPAWN"); vol = 0.35f; pitch = 1.3f; }
        if (s != null) {
            try { recipient.playSound(recipient.getLocation(), s, vol, pitch); } catch (Throwable ignored) {}
        }
    }

    private static Sound findSound(String modern, String legacy) {
        try { return Sound.valueOf(modern); } catch (Throwable ignored) {}
        try { return Sound.valueOf(legacy); } catch (Throwable ignored) {}
        return null;
    }

    private static void spawnFirework(Location loc) {
        try {
            Firework fw = loc.getWorld().spawn(loc.clone().add(0, 1, 0), Firework.class);
            org.bukkit.inventory.meta.FireworkMeta fm = fw.getFireworkMeta();
            fm.setPower(1);
            fm.addEffect(FireworkEffect.builder().withColor(Color.YELLOW, Color.ORANGE).with(FireworkEffect.Type.BURST).build());
            fw.setFireworkMeta(fm);
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void spawnParticle(Location loc, String legacyName, String modernName, int count, double spread) {
        try {
            Class<?> partClass = Class.forName("org.bukkit.Particle");
            Object particle = null;
            try { particle = Enum.valueOf((Class<Enum>) partClass.asSubclass(Enum.class), modernName); } catch (Throwable ignored) {}
            if (particle == null) {
                try { particle = Enum.valueOf((Class<Enum>) partClass.asSubclass(Enum.class), legacyName); } catch (Throwable ignored) {}
            }
            if (particle != null) {
                loc.getWorld().getClass()
                    .getMethod("spawnParticle", partClass, Location.class, int.class, double.class, double.class, double.class, double.class)
                    .invoke(loc.getWorld(), particle, loc, count, spread, spread, spread, 0.02);
            }
        } catch (Throwable ignored) {}
    }

    private static ItemStack makeGlass() {
        ItemStack is;
        try {
            Material m = Studio.material("GRAY_STAINED_GLASS_PANE", "STAINED_GLASS_PANE");
            is = m.name().equals("STAINED_GLASS_PANE") ? new ItemStack(m, 1, (short) 7) : new ItemStack(m, 1);
        } catch (Throwable ignored) {
            is = new ItemStack(Material.GLASS, 1);
        }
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

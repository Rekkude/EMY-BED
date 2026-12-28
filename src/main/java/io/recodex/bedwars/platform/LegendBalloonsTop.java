package io.recodex.bedwars.platform;

import java.io.*;
import java.time.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.EulerAngle;

/**
 * EMY · Salón de Leyendas:
 * - Period stats (DIARIO, MENSUAL, GLOBAL) in stats_periods.yml with automatic cutoff
 * - 1 floating #1 head animated in 3D (gold block trophy fallback when empty)
 * - Rotation bounce + soft chime (<16 blocks) every 35s
 * - Clean 8-line Top 5 hologram (0.28 block vertical spacing)
 * - Symmetric 54-slot GUI ("EMY · Top 10") with cached player heads
 */
public final class LegendBalloonsTop {
    public static final String GUI_TITLE = "\u00a76EMY \u00a78\u00b7 \u00a7fTop 10";
    public static final String ENTITY_TAG = "EMY_LEGEND_TOP";
    private static final double LINE_STEP = 0.34;

    public enum Metric {
        WINS("wins", "Victorias", Material.GOLD_INGOT),
        BEDS("beds", "Camas", Studio.material("RED_BED", "BED")),
        KILLS("kills", "Asesinatos", Material.IRON_SWORD),
        FINAL_KILLS("final_kills", "Asesinatos Finales", Material.DIAMOND_SWORD);

        public final String key;
        public final String label;
        public final Material icon;
        Metric(String key, String label, Material icon) {
            this.key = key;
            this.label = label;
            this.icon = icon;
        }
    }

    public enum Period {
        DAILY("DIARIO"),
        MONTHLY("MENSUAL"),
        GLOBAL("GLOBAL");

        public final String label;
        Period(String label) { this.label = label; }
    }

    public static final class Entry {
        public final UUID id;
        public final String name;
        public final long value;
        Entry(UUID id, String name, long value) {
            this.id = id;
            this.name = name;
            this.value = value;
        }
    }

    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration cfg;
    private final List<Entity> spawned = new ArrayList<>();
    private final List<ArmorStand> holoLines = new ArrayList<>();
    private final Map<String, ItemStack> skullCache = new HashMap<>();
    private ArmorStand headStand;
    private Location headBaseLoc;
    private final double headVisualOffsetY = 1.65;
    private final Map<UUID, Metric> viewerMetric = new HashMap<>();
    private final Map<UUID, Period> viewerPeriod = new HashMap<>();
    private int rotationIndex = 0;
    private long animTick = 0L;
    private int bounceFrames = 0;
    private Location center;

    public LegendBalloonsTop(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats_periods.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
        ensurePeriodCutoffs();
        loadCenterFromConfig();
    }

    private void ensurePeriodCutoffs() {
        String today = LocalDate.now().toString();
        String month = YearMonth.now().toString();
        boolean dirty = false;
        if (!today.equals(cfg.getString("cutoff.daily"))) {
            cfg.set("daily", null);
            cfg.set("cutoff.daily", today);
            dirty = true;
        }
        if (!month.equals(cfg.getString("cutoff.monthly"))) {
            cfg.set("monthly", null);
            cfg.set("cutoff.monthly", month);
            dirty = true;
        }
        if (dirty) save();
    }

    public void recordStat(UUID id, String name, Metric metric, long delta) {
        if (id == null || delta <= 0) return;
        ensurePeriodCutoffs();
        if (name != null && !name.isEmpty()) cfg.set("names." + id, name);
        addKey("daily." + id + "." + metric.key, delta);
        addKey("monthly." + id + "." + metric.key, delta);
        addKey("global." + id + "." + metric.key, delta);
        save();
    }

    private void addKey(String path, long delta) {
        cfg.set(path, cfg.getLong(path, 0L) + delta);
    }

    public void save() {
        try { cfg.save(file); } catch (IOException ignored) {}
    }

    public void loadCenterFromConfig() {
        String wn = plugin.getConfig().getString("legend-top.world", "world");
        World w = Bukkit.getWorld(wn);
        if (w == null) { center = null; return; }
        double x = plugin.getConfig().getDouble("legend-top.x", 0.5);
        double y = plugin.getConfig().getDouble("legend-top.y", 65.0);
        double z = plugin.getConfig().getDouble("legend-top.z", -11.5);
        float yaw = (float) plugin.getConfig().getDouble("legend-top.yaw", 0.0);
        center = new Location(w, x, y, z, yaw, 0f);
    }

    public void setCenter(Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        plugin.getConfig().set("legend-top.world", loc.getWorld().getName());
        plugin.getConfig().set("legend-top.x", loc.getX());
        plugin.getConfig().set("legend-top.y", loc.getY());
        plugin.getConfig().set("legend-top.z", loc.getZ());
        plugin.getConfig().set("legend-top.yaw", loc.getYaw());
        plugin.saveConfig();
        center = loc.clone();
        respawnBalloons();
    }

    public List<Entry> top(Metric metric, Period period, int limit) {
        ensurePeriodCutoffs();
        String secName = period.name().toLowerCase(Locale.ROOT);
        ConfigurationSection sec = cfg.getConfigurationSection(secName);
        if (sec == null) return Collections.emptyList();
        List<Entry> out = new ArrayList<>();
        for (String key : sec.getKeys(false)) {
            long val = sec.getLong(key + "." + metric.key, 0L);
            if (val <= 0) continue;
            try {
                UUID id = UUID.fromString(key);
                String name = cfg.getString("names." + key, key.substring(0, 6));
                out.add(new Entry(id, name, val));
            } catch (IllegalArgumentException ignored) {}
        }
        out.sort((a, b) -> Long.compare(b.value, a.value));
        return out.size() > limit ? out.subList(0, limit) : out;
    }

    public void cleanupWorldEntities() {
        for (Entity e : spawned) {
            try { if (e != null && e.isValid()) e.remove(); } catch (Throwable ignored) {}
        }
        spawned.clear();
        holoLines.clear();
        headStand = null;
        headBaseLoc = null;
        World w = center != null ? center.getWorld() : Bukkit.getWorld("world");
        if (w != null) {
            for (Entity e : w.getEntities()) {
                if (e instanceof ArmorStand) {
                    String cn = e.getCustomName();
                    if (cn != null && (cn.startsWith(ENTITY_TAG)
                        || cn.contains("SAL\u00d3N DE LEYENDAS")
                        || cn.contains("Shift+Clic: periodo")
                        || cn.contains("Clic: Top 10")
                        || cn.contains("Asesinatos")
                        || cn.contains("DIARIO")
                        || cn.contains("MENSUAL")
                        || cn.contains("Periodo:")
                        || cn.contains("\u00a78\u2502 \u00a77clic: men\u00fa"))) {
                        try { e.remove(); } catch (Throwable ignored) {}
                    } else if (center != null && e.getLocation().getWorld().equals(w)
                            && e.getLocation().distanceSquared(center) <= 25.0
                            && cn != null && !cn.isEmpty() && !((ArmorStand) e).isVisible()) {
                        if (cn.contains("Victorias") || cn.contains("Camas") || cn.contains("Finales") || cn.contains("GLOBAL") || cn.contains("#1 ") || cn.contains("#2 ") || cn.contains("#3 ")) {
                            try { e.remove(); } catch (Throwable ignored) {}
                        }
                    }
                }
            }
        }
    }

    private String[] buildLines(Metric metric, Period period, List<Entry> list) {
        String[] colors = {"\u00a76", "\u00a7b", "\u00a76", "\u00a77", "\u00a77"};
        String[] lines = new String[9];
        lines[0] = "\u00a76\u00a7lEMY \u00a78\u00b7 \u00a7fSAL\u00d3N DE LEYENDAS";
        lines[1] = "\u00a7bCategor\u00eda: \u00a7f" + metric.label;
        lines[2] = "\u00a77Periodo: \u00a7e" + period.label;
        for (int i = 0; i < 5; i++) {
            Entry en = i < list.size() ? list.get(i) : null;
            String nick = en != null ? en.name : "---";
            long val = en != null ? en.value : 0L;
            lines[3 + i] = colors[i] + "#" + (i + 1) + " \u00a7f" + nick + " \u00a78\u2014 \u00a7e" + val;
        }
        lines[8] = "\u00a78Clic: Top 10  \u2502  Shift+Clic: periodo";
        return lines;
    }

    private ItemStack resolveTopHelmet(List<Entry> list) {
        if (list == null || list.isEmpty() || list.get(0).value <= 0) {
            return new ItemStack(Material.GOLD_BLOCK, 1);
        }
        return getCachedSkull(list.get(0).name);
    }

    public void respawnBalloons() {
        cleanupWorldEntities();
        if (center == null || center.getWorld() == null) loadCenterFromConfig();
        if (center == null || center.getWorld() == null) return;
        Metric metric = currentMetric();
        Period period = currentPeriod();
        List<Entry> list = top(metric, period, 5);
        String[] lines = buildLines(metric, period, list);

        double topLineY = center.getY() + 0.45 + (lines.length - 1) * LINE_STEP;
        for (int i = 0; i < lines.length; i++) {
            Location lineLoc = new Location(center.getWorld(), center.getX(), topLineY - i * LINE_STEP, center.getZ(), center.getYaw(), 0f);
            ArmorStand hs = spawnHoloLine(lineLoc, lines[i]);
            spawned.add(hs);
            holoLines.add(hs);
        }

        double visualHeadY = topLineY + 1.10;
        headBaseLoc = new Location(center.getWorld(), center.getX(), visualHeadY - headVisualOffsetY, center.getZ(), center.getYaw(), 0f);
        headStand = spawnStand(headBaseLoc, false, false);
        headStand.setCustomName(ENTITY_TAG + "_HEAD");
        headStand.setCustomNameVisible(false);
        try { headStand.setHelmet(resolveTopHelmet(list)); } catch (Throwable ignored) {}
        spawned.add(headStand);

        Location clickLoc = new Location(center.getWorld(), center.getX(), center.getY() + 0.4, center.getZ(), center.getYaw(), 0f);
        ArmorStand clickBox = spawnStand(clickLoc, false, false);
        clickBox.setCustomName(ENTITY_TAG + "_CLICK");
        clickBox.setCustomNameVisible(false);
        spawned.add(clickBox);
    }

    private void updateContentInPlace() {
        if (headStand == null || !headStand.isValid() || holoLines.size() != 9) {
            respawnBalloons();
            return;
        }
        Metric metric = currentMetric();
        Period period = currentPeriod();
        List<Entry> list = top(metric, period, 5);
        String[] lines = buildLines(metric, period, list);
        for (int i = 0; i < lines.length; i++) {
            ArmorStand hs = holoLines.get(i);
            if (hs != null && hs.isValid()) hs.setCustomName(lines[i]);
        }
        try { headStand.setHelmet(resolveTopHelmet(list)); } catch (Throwable ignored) {}
    }

    public boolean isTopEntity(Entity e) {
        if (e == null) return false;
        if (spawned.contains(e)) return true;
        String cn = e.getCustomName();
        return cn != null && (cn.startsWith(ENTITY_TAG)
            || cn.contains("SAL\u00d3N DE LEYENDAS")
            || cn.contains("Shift+Clic: periodo"));
    }

    /** Called every 2 ticks (~0.1s). Paused automatically when world has no players. */
    public void tickBobAndParticles() {
        if (center == null || center.getWorld() == null) return;
        if (center.getWorld().getPlayers().isEmpty()) return;
        if (headStand == null || !headStand.isValid() || headBaseLoc == null) return;
        animTick += 2L;
        double tick = animTick;
        double bounce = 0.0;
        if (bounceFrames > 0) {
            bounce = Math.sin((bounceFrames / 8.0) * Math.PI) * 0.35;
            bounceFrames--;
        }
        double dy = Math.sin(tick * 0.08) * 0.14 + bounce;
        Location target = headBaseLoc.clone().add(0, dy, 0);
        try { headStand.teleport(target); } catch (Throwable ignored) {}
        double pitch = Math.sin(tick * 0.05) * 0.18;
        double yaw = (tick * 0.045) % (Math.PI * 2);
        double roll = Math.cos(tick * 0.06) * 0.14;
        try { headStand.setHeadPose(new EulerAngle(pitch, yaw, roll)); } catch (Throwable ignored) {}

        if (animTick % 8L == 0L) {
            double ang = tick * 0.12;
            double r = 0.48;
            double vy = target.getY() + headVisualOffsetY;
            Location p1 = new Location(target.getWorld(), target.getX() + Math.cos(ang) * r, vy, target.getZ() + Math.sin(ang) * r);
            spawnSimpleParticle(p1, "FIREWORKS_SPARK", "END_ROD", 1, 0.005);
        }
    }

    public void rotateNext() {
        rotationIndex = (rotationIndex + 1) % (Metric.values().length * Period.values().length);
        bounceFrames = 8;
        updateContentInPlace();
        if (center != null && center.getWorld() != null && !center.getWorld().getPlayers().isEmpty()) {
            Sound chime = null;
            try { chime = Sound.valueOf("BLOCK_NOTE_BLOCK_CHIME"); } catch (Throwable ignored) {}
            if (chime == null) try { chime = Sound.valueOf("NOTE_PLING"); } catch (Throwable ignored) {}
            if (chime != null) {
                for (Player pl : center.getWorld().getPlayers()) {
                    if (pl.getLocation().distanceSquared(center) <= 256.0) {
                        try { pl.playSound(pl.getLocation(), chime, 0.25f, 1.5f); } catch (Throwable ignored) {}
                    }
                }
            }
        }
    }

    public Metric currentMetric() {
        return Metric.values()[(rotationIndex / Period.values().length) % Metric.values().length];
    }

    public Period currentPeriod() {
        return Period.values()[rotationIndex % Period.values().length];
    }

    public void openTopGui(Player p) {
        Metric m = viewerMetric.getOrDefault(p.getUniqueId(), currentMetric());
        Period per = viewerPeriod.getOrDefault(p.getUniqueId(), currentPeriod());
        openTopGui(p, m, per);
    }

    public void cycleViewerFilter(Player p) {
        Period cur = viewerPeriod.getOrDefault(p.getUniqueId(), currentPeriod());
        Period next = Period.values()[(cur.ordinal() + 1) % Period.values().length];
        viewerPeriod.put(p.getUniqueId(), next);
        openTopGui(p, viewerMetric.getOrDefault(p.getUniqueId(), currentMetric()), next);
    }

    public void openTopGui(Player p, Metric m, Period per) {
        viewerMetric.put(p.getUniqueId(), m);
        viewerPeriod.put(p.getUniqueId(), per);
        Inventory inv = Bukkit.createInventory(null, 54, GUI_TITLE);
        ItemStack pane = makeGlass();
        for (int i = 0; i < 54; i++) inv.setItem(i, pane);

        // Top row: categories (slots 1, 3, 5, 7)
        Metric[] ms = Metric.values();
        int[] mSlots = {1, 3, 5, 7};
        for (int i = 0; i < ms.length; i++) {
            boolean sel = ms[i] == m;
            ItemStack btn = makeItem(ms[i].icon,
                (sel ? "\u00a7a\u00a7l" : "\u00a7e") + ms[i].label + (sel ? " \u2713" : ""),
                sel ? "\u00a7aACTIVA" : "\u00a77Clic para filtrar");
            if (sel) addGlow(btn);
            inv.setItem(mSlots[i], btn);
        }

        // Center: Top 10 (slots 19-23, 28-32) with cached heads
        List<Entry> all = top(m, per, 200);
        int[] tSlots = {19, 20, 21, 22, 23, 28, 29, 30, 31, 32};
        for (int i = 0; i < 10; i++) {
            String rc = i == 0 ? "\u00a76" : (i == 1 ? "\u00a7b" : (i == 2 ? "\u00a7e" : "\u00a77"));
            if (i < all.size()) {
                Entry en = all.get(i);
                boolean on = Bukkit.getPlayer(en.id) != null;
                ItemStack sk = getCachedSkull(en.name).clone();
                ItemMeta sm = sk.getItemMeta();
                if (sm != null) {
                    sm.setDisplayName(rc + "#" + (i + 1) + " \u00a7f" + en.name + " " + (on ? "\u00a7a\u25cf" : "\u00a78\u25cb"));
                    sm.setLore(Arrays.asList("\u00a7e" + en.value + " \u00a77" + m.label, "\u00a78Periodo: " + per.label));
                    sk.setItemMeta(sm);
                }
                inv.setItem(tSlots[i], sk);
            } else {
                inv.setItem(tSlots[i], makeItem(Material.PAPER, rc + "#" + (i + 1) + " \u00a78---", "\u00a78Sin registros"));
            }
        }

        // Bottom row: periods (47, 48, 49) + personal summary (51) + close (53)
        Period[] ps = Period.values();
        int[] pSlots = {47, 48, 49};
        for (int i = 0; i < ps.length; i++) {
            boolean sel = ps[i] == per;
            Material pm = sel ? Studio.material("LIME_DYE", "EMERALD") : Studio.material("CLOCK", "WATCH");
            inv.setItem(pSlots[i], makeItem(pm,
                (sel ? "\u00a7a\u00a7l" : "\u00a7f") + ps[i].label + (sel ? " \u2713" : ""),
                sel ? "\u00a7a\u2713 ACTIVO" : "\u00a77Clic para cambiar",
                "\u00a78" + resetCountdown(ps[i])));
        }

        int myRank = -1;
        long myVal = 0L;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(p.getUniqueId())) {
                myRank = i + 1;
                myVal = all.get(i).value;
                break;
            }
        }
        String summary;
        if (myRank == 1) summary = "\u00a7a\u00a1Eres #1 con " + myVal + "!";
        else if (myRank > 1) {
            long need = Math.max(1L, all.get(myRank - 2).value - myVal + 1);
            summary = "\u00a77Tu puesto: \u00a7e#" + myRank + " \u00a78\u00b7 \u00a77te faltan \u00a7f" + need + " \u00a77para subir al #" + (myRank - 1);
        } else {
            summary = "\u00a77Sin puesto a\u00fan en \u00a7e" + per.label;
        }
        ItemStack myHead = getCachedSkull(p.getName()).clone();
        ItemMeta mm = myHead.getItemMeta();
        if (mm != null) {
            mm.setDisplayName("\u00a7eTu puesto");
            mm.setLore(Arrays.asList(summary, "\u00a78" + m.label + " \u2502 " + per.label));
            myHead.setItemMeta(mm);
        }
        inv.setItem(51, myHead);

        inv.setItem(53, makeItem(Studio.material("BARRIER", "REDSTONE"), "\u00a7cCerrar", "\u00a77Clic para salir"));
        p.openInventory(inv);
    }

    public void handleGuiClick(Player p, int slot) {
        Metric m = viewerMetric.getOrDefault(p.getUniqueId(), currentMetric());
        Period per = viewerPeriod.getOrDefault(p.getUniqueId(), currentPeriod());
        if (slot == 1) m = Metric.WINS;
        else if (slot == 3) m = Metric.BEDS;
        else if (slot == 5) m = Metric.KILLS;
        else if (slot == 7) m = Metric.FINAL_KILLS;
        else if (slot == 47) per = Period.DAILY;
        else if (slot == 48) per = Period.MONTHLY;
        else if (slot == 49) per = Period.GLOBAL;
        else if (slot == 53) { p.closeInventory(); return; }
        else return;
        openTopGui(p, m, per);
    }

    private ItemStack getCachedSkull(String owner) {
        String key = (owner == null || owner.isEmpty()) ? "MHF_Question" : owner.toLowerCase(Locale.ROOT);
        ItemStack cached = skullCache.get(key);
        if (cached != null) return cached;
        Material m = Studio.material("PLAYER_HEAD", "SKULL_ITEM");
        ItemStack is = m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 3) : new ItemStack(m, 1);
        try {
            SkullMeta sm = (SkullMeta) is.getItemMeta();
            if (sm != null && owner != null && !owner.isEmpty()) {
                sm.setOwner(owner);
                is.setItemMeta(sm);
            }
        } catch (Throwable ignored) {}
        skullCache.put(key, is);
        return is;
    }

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

    private static String resetCountdown(Period per) {
        if (per == Period.GLOBAL) return "Nunca se reinicia";
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = per == Period.DAILY
            ? now.toLocalDate().plusDays(1).atStartOfDay()
            : YearMonth.from(now).plusMonths(1).atDay(1).atStartOfDay();
        Duration d = Duration.between(now, next);
        long h = d.toHours(), min = d.toMinutes() % 60;
        return "Reinicio en " + (h >= 24 ? (h / 24) + "d " + (h % 24) + "h" : h + "h " + min + "m");
    }

    private static ArmorStand spawnStand(Location loc, boolean marker, boolean small) {
        ArmorStand st = loc.getWorld().spawn(loc, ArmorStand.class);
        st.setVisible(false);
        st.setGravity(false);
        st.setBasePlate(false);
        st.setArms(false);
        try { st.setSmall(small); } catch (Throwable ignored) {}
        try { st.setMarker(marker); } catch (Throwable ignored) {}
        try { st.getClass().getMethod("setInvulnerable", boolean.class).invoke(st, true); } catch (Throwable ignored) {}
        return st;
    }

    private static ArmorStand spawnHoloLine(Location loc, String text) {
        ArmorStand st = spawnStand(loc, true, true);
        st.setCustomName(text);
        st.setCustomNameVisible(true);
        return st;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void spawnSimpleParticle(Location loc, String legacyName, String modernName, int count, double spread) {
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
                    .invoke(loc.getWorld(), particle, loc, count, spread, spread, spread, 0.0);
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

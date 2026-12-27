package io.recodex.bedwars.platform;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import io.recodex.bedwars.core.Match;

/**
 * Per-mode animated NPCs in the BedWars lobby:
 * - CLASSIC: VILLAGER (static gold/yellow title)
 * - BLITZ: BLAZE (fast shine sweep animation)
 * - FRACTURE: WITHER_SKELETON (subtle purple/gray/fuchsia pulse/glitch)
 * Configurable via mode-npcs.<MODE>.entity in config.yml.
 * Silent, no-AI, invulnerable, internal customName hidden, dual 1.8.8 / 1.21.4.
 */
public final class LobbyModeNpcManager {
    public static final String ENTITY_TAG = "EMY_MODE_NPC_";
    public static final String GUI_PREFIX = "\u00a76EMY \u00a78\u00b7 \u00a7f";

    private final JavaPlugin plugin;
    private final List<Entity> spawned = new ArrayList<>();
    private final Map<UUID, Match.Mode> entityToMode = new HashMap<>();
    private final Map<Match.Mode, ArmorStand> titleLines = new EnumMap<>(Match.Mode.class);
    private final Map<Match.Mode, ArmorStand> countLines = new EnumMap<>(Match.Mode.class);
    private int animFrame = 0;

    public LobbyModeNpcManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void cleanup() {
        for (Entity e : spawned) {
            try { if (e != null && e.isValid()) e.remove(); } catch (Throwable ignored) {}
        }
        spawned.clear();
        entityToMode.clear();
        titleLines.clear();
        countLines.clear();
        String wn = plugin.getConfig().getString("worlds.bedwars-lobby", "world");
        World w = Bukkit.getWorld(wn);
        if (w != null) {
            for (Entity e : w.getEntities()) {
                String cn = e.getCustomName();
                if (cn != null && (cn.startsWith(ENTITY_TAG)
                    || cn.contains("\u00a77Clic para jugar"))) {
                    try { e.remove(); } catch (Throwable ignored) {}
                }
            }
        }
    }

    public void respawnAll(Collection<Arena> arenas) {
        cleanup();
        String wn = plugin.getConfig().getString("worlds.bedwars-lobby", "world");
        World w = Bukkit.getWorld(wn);
        if (w == null) return;
        double[][] defs = {
            {-4.5, 65.0, 8.5, 0.0},
            {0.5, 65.0, 6.5, 0.0},
            {5.5, 65.0, 8.5, 0.0}
        };
        Match.Mode[] modes = {Match.Mode.CLASSIC, Match.Mode.BLITZ, Match.Mode.FRACTURE};
        for (int i = 0; i < modes.length; i++) {
            Match.Mode mode = modes[i];
            String base = "lobby-npcs." + mode.name();
            double x = plugin.getConfig().getDouble(base + ".x", defs[i][0]);
            double y = plugin.getConfig().getDouble(base + ".y", defs[i][1]);
            double z = plugin.getConfig().getDouble(base + ".z", defs[i][2]);
            float yaw = (float) plugin.getConfig().getDouble(base + ".yaw", defs[i][3]);
            Location loc = new Location(w, x, y, z, yaw, 0f);
            spawnOne(loc, mode, countPlayers(arenas, mode));
        }
    }

    public void setNpcLocation(Match.Mode mode, Location loc, Collection<Arena> arenas) {
        if (mode == null || loc == null || loc.getWorld() == null) return;
        String base = "lobby-npcs." + mode.name();
        plugin.getConfig().set(base + ".world", loc.getWorld().getName());
        plugin.getConfig().set(base + ".x", loc.getX());
        plugin.getConfig().set(base + ".y", loc.getY());
        plugin.getConfig().set(base + ".z", loc.getZ());
        plugin.getConfig().set(base + ".yaw", loc.getYaw());
        plugin.saveConfig();
        respawnAll(arenas);
    }

    private EntityType resolveEntityType(Match.Mode mode) {
        String def = mode == Match.Mode.CLASSIC ? "VILLAGER"
            : (mode == Match.Mode.BLITZ ? "BLAZE" : "WITHER_SKELETON");
        String configured = plugin.getConfig().getString("mode-npcs." + mode.name() + ".entity", def);
        if (configured != null && !configured.trim().isEmpty()) {
            try { return EntityType.valueOf(configured.trim().toUpperCase(Locale.ROOT)); } catch (Throwable ignored) {}
        }
        try { return EntityType.valueOf(def); } catch (Throwable ignored) {}
        if (mode == Match.Mode.FRACTURE) {
            try { return EntityType.valueOf("SKELETON"); } catch (Throwable ignored) {}
        }
        return EntityType.VILLAGER;
    }

    private double holoHeightFor(EntityType type) {
        if (type == null) return 2.35;
        String n = type.name();
        if (n.equals("WITHER_SKELETON")) return 2.90;
        if (n.equals("WITHER")) return 3.60;
        if (n.equals("BLAZE")) return 2.30;
        return 2.35;
    }

    private void spawnOne(Location loc, Match.Mode mode, int playing) {
        EntityType type = resolveEntityType(mode);
        Entity ent = loc.getWorld().spawnEntity(loc, type);
        ent.setCustomName(ENTITY_TAG + mode.name());
        ent.setCustomNameVisible(false);
        if (ent instanceof LivingEntity) {
            LivingEntity lv = (LivingEntity) ent;
            lv.setRemoveWhenFarAway(false);
            try { lv.getClass().getMethod("setAI", boolean.class).invoke(lv, false); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setSilent", boolean.class).invoke(lv, true); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setInvulnerable", boolean.class).invoke(lv, true); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setCollidable", boolean.class).invoke(lv, false); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setGravity", boolean.class).invoke(lv, false); } catch (Throwable ignored) {}
        }
        // Safe fallback on 1.8.8 if WITHER_SKELETON fell back to SKELETON
        if (mode == Match.Mode.FRACTURE && ent.getType().name().equals("SKELETON")) {
            try {
                Class<?> stCls = Class.forName("org.bukkit.entity.Skeleton$SkeletonType");
                Object wither = Enum.valueOf((Class<Enum>) stCls.asSubclass(Enum.class), "WITHER");
                ent.getClass().getMethod("setSkeletonType", stCls).invoke(ent, wither);
            } catch (Throwable ignored) {}
        }
        spawned.add(ent);
        entityToMode.put(ent.getUniqueId(), mode);

        double hTop = holoHeightFor(ent.getType());
        ArmorStand title = spawnHolo(loc.clone().add(0, hTop, 0), animatedTitleFor(mode, 0));
        ArmorStand sub = spawnHolo(loc.clone().add(0, hTop - 0.28, 0), formatCountLine(playing));
        spawned.add(title);
        spawned.add(sub);
        entityToMode.put(title.getUniqueId(), mode);
        entityToMode.put(sub.getUniqueId(), mode);
        titleLines.put(mode, title);
        countLines.put(mode, sub);
    }

    /** Called every 3 ticks. Paused automatically when world has no players. */
    public void tickAnimations() {
        String wn = plugin.getConfig().getString("worlds.bedwars-lobby", "world");
        World w = Bukkit.getWorld(wn);
        if (w == null || w.getPlayers().isEmpty() || titleLines.isEmpty()) return;
        animFrame = (animFrame + 1) % 60;
        for (Map.Entry<Match.Mode, ArmorStand> en : titleLines.entrySet()) {
            Match.Mode mode = en.getKey();
            if (mode == Match.Mode.CLASSIC) continue;
            ArmorStand st = en.getValue();
            if (st != null && st.isValid()) {
                st.setCustomName(animatedTitleFor(mode, animFrame));
            }
        }
    }

    private static String animatedTitleFor(Match.Mode mode, int frame) {
        if (mode == Match.Mode.CLASSIC) {
            return "\u00a7e\u00a7lCLASSIC";
        }
        if (mode == Match.Mode.BLITZ) {
            String word = "BLITZ";
            int pos = frame % 12;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < word.length(); i++) {
                int d = Math.abs(i - pos);
                if (pos >= 7) sb.append("\u00a76\u00a7l");
                else if (d == 0) sb.append("\u00a7f\u00a7l");
                else if (d == 1) sb.append("\u00a7e\u00a7l");
                else sb.append("\u00a76\u00a7l");
                sb.append(word.charAt(i));
            }
            return sb.toString();
        }
        // FRACTURE: subtle purple/gray/fuchsia pulse/glitch
        int step = (frame / 4) % 4;
        if (step == 0) return "\u00a75\u00a7lFRACTURE";
        if (step == 1) return "\u00a7d\u00a7lFR\u00a78\u00a7lAC\u00a75\u00a7lTURE";
        if (step == 2) return "\u00a75\u00a7lFRAC\u00a7d\u00a7lTU\u00a78\u00a7lRE";
        return "\u00a75\u00a7lFRACTURE";
    }

    public void refreshCounts(Collection<Arena> arenas) {
        for (Map.Entry<Match.Mode, ArmorStand> en : countLines.entrySet()) {
            ArmorStand st = en.getValue();
            if (st != null && st.isValid()) {
                st.setCustomName(formatCountLine(countPlayers(arenas, en.getKey())));
            }
        }
    }

    public Match.Mode modeOfEntity(Entity e) {
        if (e == null) return null;
        Match.Mode m = entityToMode.get(e.getUniqueId());
        if (m != null) return m;
        String cn = e.getCustomName();
        if (cn != null && cn.startsWith(ENTITY_TAG)) {
            try { return Match.Mode.valueOf(cn.substring(ENTITY_TAG.length())); } catch (Throwable ignored) {}
        }
        return null;
    }

    public void openModeGui(Player p, Match.Mode mode, Collection<Arena> arenas) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_PREFIX + mode.name());
        ItemStack pane = makeGlass();
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        int[] caps = {1, 2, 4};
        String[] labels = {"SOLOS", "DUOS", "SQUADS"};
        Material[] icons = {Material.IRON_SWORD, Studio.material("GOLDEN_SWORD", "GOLD_SWORD"), Material.DIAMOND_SWORD};
        int[] slots = {11, 13, 15};
        for (int i = 0; i < 3; i++) {
            int playing = 0, rooms = 0;
            for (Arena a : arenas) {
                if (!a.published || a.mode != mode) continue;
                if (a.capacity == caps[i]) {
                    rooms++;
                    playing += a.match.members().size();
                }
            }
            inv.setItem(slots[i], makeItem(icons[i], "\u00a7e\u00a7l" + labels[i],
                "\u00a77En cola / jugando: \u00a7a" + playing,
                "\u00a77Salas disponibles: \u00a7f" + rooms,
                "\u00a7aClic para jugar"));
        }
        p.openInventory(inv);
    }

    private static String formatCountLine(int n) {
        return "\u00a77Jugadores: \u00a7a" + n + " \u00a78\u2502 \u00a77Clic para jugar";
    }

    private static int countPlayers(Collection<Arena> arenas, Match.Mode mode) {
        if (arenas == null) return 0;
        int total = 0;
        for (Arena a : arenas) {
            if (a.published && a.mode == mode) total += a.match.members().size();
        }
        return total;
    }

    private static ArmorStand spawnHolo(Location loc, String text) {
        ArmorStand st = loc.getWorld().spawn(loc, ArmorStand.class);
        st.setVisible(false);
        st.setGravity(false);
        st.setBasePlate(false);
        st.setArms(false);
        try { st.setSmall(true); } catch (Throwable ignored) {}
        try { st.setMarker(true); } catch (Throwable ignored) {}
        try { st.getClass().getMethod("setInvulnerable", boolean.class).invoke(st, true); } catch (Throwable ignored) {}
        st.setCustomName(text);
        st.setCustomNameVisible(true);
        return st;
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

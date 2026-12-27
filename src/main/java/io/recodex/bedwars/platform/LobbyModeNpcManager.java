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
 * Per-mode Villager NPCs (CLASSIC, BLITZ, FRACTURE) in the BedWars lobby.
 * Silent, no-AI, invulnerable, with 2-line holograms and full cleanup on enable/disable.
 * Dual 1.8.8 / 1.21.4 compatible.
 */
public final class LobbyModeNpcManager {
    public static final String ENTITY_TAG = "EMY_MODE_NPC_";
    public static final String GUI_PREFIX = "\u00a76EMY \u00a78\u00b7 \u00a7f";

    private final JavaPlugin plugin;
    private final List<Entity> spawned = new ArrayList<>();
    private final Map<UUID, Match.Mode> entityToMode = new HashMap<>();
    private final Map<Match.Mode, ArmorStand> countLines = new EnumMap<>(Match.Mode.class);

    public LobbyModeNpcManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void cleanup() {
        for (Entity e : spawned) {
            try { if (e != null && e.isValid()) e.remove(); } catch (Throwable ignored) {}
        }
        spawned.clear();
        entityToMode.clear();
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

    private void spawnOne(Location loc, Match.Mode mode, int playing) {
        Villager v = loc.getWorld().spawn(loc, Villager.class);
        v.setCustomName(ENTITY_TAG + mode.name());
        v.setCustomNameVisible(false);
        v.setRemoveWhenFarAway(false);
        try { v.getClass().getMethod("setAI", boolean.class).invoke(v, false); } catch (Throwable ignored) {}
        try { v.getClass().getMethod("setSilent", boolean.class).invoke(v, true); } catch (Throwable ignored) {}
        try { v.getClass().getMethod("setInvulnerable", boolean.class).invoke(v, true); } catch (Throwable ignored) {}
        try { v.getClass().getMethod("setCollidable", boolean.class).invoke(v, false); } catch (Throwable ignored) {}
        try { v.getClass().getMethod("setGravity", boolean.class).invoke(v, false); } catch (Throwable ignored) {}
        spawned.add(v);
        entityToMode.put(v.getUniqueId(), mode);

        ArmorStand title = spawnHolo(loc.clone().add(0, 2.35, 0), "\u00a7e\u00a7l" + mode.name());
        ArmorStand sub = spawnHolo(loc.clone().add(0, 2.07, 0), formatCountLine(playing));
        spawned.add(title);
        spawned.add(sub);
        entityToMode.put(title.getUniqueId(), mode);
        entityToMode.put(sub.getUniqueId(), mode);
        countLines.put(mode, sub);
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

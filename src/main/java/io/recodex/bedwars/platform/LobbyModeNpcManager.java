package io.recodex.bedwars.platform;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import io.recodex.bedwars.core.Match;

/**
 * Per-mode animated NPCs in the BedWars lobby:
 * - No visible customName (uses ScoreboardTag + Metadata + UUID map so hover never shows internal tags)
 * - 3-step selector flow:
 *   1) EMY · <MODO> (SOLOS / DUOS / SQUADS)
 *   2) EMY · <MODO> · <CAT> (Partida Aleatoria vs Escoger Mapa)
 *   3) EMY · Mapas · <MODO> (54-slot sorted map picker: waiting -> empty A-Z -> live)
 * Dual 1.8.8 / 1.21.4 compatible.
 */
public final class LobbyModeNpcManager {
    public static final String ENTITY_TAG = "EMY_MODE_NPC_";
    public static final String SB_TAG_PREFIX = "emy_mode_npc_";
    public static final String META_KEY = "emy_mode_npc";
    public static final String GUI_PREFIX = "\u00a76EMY \u00a78\u00b7 \u00a7f";
    public static final String GUI_MAPS_PREFIX = "\u00a76EMY \u00a78\u00b7 \u00a7fMapas \u00a78\u00b7 \u00a7e";

    private final JavaPlugin plugin;
    private final List<Entity> spawned = new ArrayList<>();
    private final Map<UUID, Match.Mode> entityToMode = new HashMap<>();
    private final Map<Match.Mode, ArmorStand> titleLines = new EnumMap<>(Match.Mode.class);
    private final Map<Match.Mode, ArmorStand> countLines = new EnumMap<>(Match.Mode.class);
    private final Map<UUID, Match.Mode> viewerMode = new HashMap<>();
    private final Map<UUID, Integer> viewerCap = new HashMap<>();
    private final Map<UUID, List<String>> viewerMapList = new HashMap<>();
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
                boolean remove = false;
                if (hasModeTag(e) || e.hasMetadata(META_KEY)) remove = true;
                String cn = e.getCustomName();
                if (cn != null && (cn.startsWith(ENTITY_TAG)
                    || cn.contains("\u00a77Clic para jugar"))) {
                    remove = true;
                }
                if (remove) {
                    try { e.remove(); } catch (Throwable ignored) {}
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean hasModeTag(Entity e) {
        if (e == null) return false;
        try {
            Set<String> tags = (Set<String>) e.getClass().getMethod("getScoreboardTags").invoke(e);
            if (tags != null) {
                for (String t : tags) if (t.startsWith(SB_TAG_PREFIX)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    @SuppressWarnings("unchecked")
    private static Match.Mode readModeTag(Entity e) {
        if (e == null) return null;
        try {
            Set<String> tags = (Set<String>) e.getClass().getMethod("getScoreboardTags").invoke(e);
            if (tags != null) {
                for (String t : tags) {
                    if (t.startsWith(SB_TAG_PREFIX)) {
                        return Match.Mode.valueOf(t.substring(SB_TAG_PREFIX.length()));
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void addModeTag(Entity e, Match.Mode mode) {
        if (e == null || mode == null) return;
        try {
            e.getClass().getMethod("addScoreboardTag", String.class).invoke(e, SB_TAG_PREFIX + mode.name());
        } catch (Throwable ignored) {}
    }

    public static String featuredArenaForMode(Match.Mode mode) { return ArenaRouting.featuredArenaForMode(mode); }
    public static int arenaPriorityRank(Match.Mode mode, String arenaId) { return ArenaRouting.arenaPriorityRank(mode, arenaId); }

    public static int countRooms(Collection<Arena> arenas, Match.Mode mode) {
        if (arenas == null || mode == null) return 0;
        int total = 0;
        for (Arena a : arenas) {
            if (a != null && a.published && !a.resetting && a.supportsMode(mode)) total++;
        }
        return total;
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
            spawnOne(loc, mode, countPlayers(arenas, mode), countRooms(arenas, mode));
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void spawnOne(Location loc, Match.Mode mode, int playing) { spawnOne(loc, mode, playing, 0); }
    private void spawnOne(Location loc, Match.Mode mode, int playing, int rooms) {
        EntityType type = resolveEntityType(mode);
        Entity ent = loc.getWorld().spawnEntity(loc, type);
        // Clear customName completely so Minecraft never renders internal tag on hover
        ent.setCustomName(null);
        ent.setCustomNameVisible(false);
        addModeTag(ent, mode);
        ent.setMetadata(META_KEY, new FixedMetadataValue(plugin, mode.name()));
        if (ent instanceof LivingEntity) {
            LivingEntity lv = (LivingEntity) ent;
            lv.setRemoveWhenFarAway(false);
            try { lv.getClass().getMethod("setAI", boolean.class).invoke(lv, false); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setSilent", boolean.class).invoke(lv, true); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setInvulnerable", boolean.class).invoke(lv, true); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setCollidable", boolean.class).invoke(lv, false); } catch (Throwable ignored) {}
            try { lv.getClass().getMethod("setGravity", boolean.class).invoke(lv, false); } catch (Throwable ignored) {}
        }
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
        ArmorStand title = spawnHolo(loc.clone().add(0, hTop, 0), animatedTitleFor(mode, 0), mode);
        ArmorStand sub = spawnHolo(loc.clone().add(0, hTop - 0.28, 0), formatCountLine(playing, rooms), mode);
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
        if (mode == Match.Mode.CLASSIC) return "\u00a7e\u00a7lCLASSIC";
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
                st.setCustomName(formatCountLine(countPlayers(arenas, en.getKey()), countRooms(arenas, en.getKey())));
            }
        }
    }

    public Match.Mode modeOfEntity(Entity e) {
        if (e == null) return null;
        Match.Mode m = entityToMode.get(e.getUniqueId());
        if (m != null) return m;
        m = readModeTag(e);
        if (m != null) return m;
        if (e.hasMetadata(META_KEY) && !e.getMetadata(META_KEY).isEmpty()) {
            try { return Match.Mode.valueOf(e.getMetadata(META_KEY).get(0).asString()); } catch (Throwable ignored) {}
        }
        String cn = e.getCustomName();
        if (cn != null && cn.startsWith(ENTITY_TAG)) {
            try { return Match.Mode.valueOf(cn.substring(ENTITY_TAG.length())); } catch (Throwable ignored) {}
        }
        return null;
    }

    public Match.Mode getViewerMode(UUID id) { return viewerMode.get(id); }
    public int getViewerCap(UUID id) { return viewerCap.getOrDefault(id, 2); }
    public List<String> getViewerMapList(UUID id) { return viewerMapList.getOrDefault(id, Collections.emptyList()); }

    /** Step 1: Choose category (SOLOS / DUOS / SQUADS). */
    public void openModeGui(Player p, Match.Mode mode, Collection<Arena> arenas) {
        viewerMode.put(p.getUniqueId(), mode);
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
                if (!a.published || a.capacity != caps[i]) continue;
                if (a.supportsMode(mode)) rooms++;
                if (a.mode == mode) playing += a.match.members().size();
            }
            inv.setItem(slots[i], makeItem(icons[i], "\u00a7e\u00a7l" + labels[i],
                "\u00a77En cola / jugando: \u00a7a" + playing,
                "\u00a77Salas disponibles: \u00a7f" + rooms,
                "\u00a7aClic para continuar"));
        }
        p.openInventory(inv);
    }

    /** Step 2: Two clear paths (Partida Aleatoria vs Escoger Mapa). */
    public void openMethodGui(Player p, Match.Mode mode, int cap) {
        viewerMode.put(p.getUniqueId(), mode);
        viewerCap.put(p.getUniqueId(), cap);
        String catLabel = cap == 1 ? "SOLOS" : (cap == 2 ? "DUOS" : "SQUADS");
        Inventory inv = Bukkit.createInventory(null, 27, GUI_PREFIX + mode.name() + " \u00a78\u00b7 \u00a7f" + catLabel);
        ItemStack pane = makeGlass();
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        inv.setItem(11, makeItem(Studio.material("ENDER_EYE", "EYE_OF_ENDER"), "\u00a7a\u00a7lPartida Aleatoria",
            "\u00a77Te une a la mejor sala",
            "\u00a77de \u00a7e" + mode.name() + " " + catLabel + "\u00a77 (con tu party)."));
        inv.setItem(15, makeItem(Studio.material("MAP", "EMPTY_MAP"), "\u00a7e\u00a7lEscoger Mapa",
            "\u00a77Explora las salas activas",
            "\u00a77ordenadas por estado y jugadores."));
        inv.setItem(22, makeItem(Material.ARROW, "\u00a7eVolver", "\u00a77Regresar a categor\u00edas"));
        p.openInventory(inv);
    }

    /** Step 3: Sorted 54-slot Map Picker (waiting -> empty A-Z -> live). */
    public void openMapPickerGui(Player p, Match.Mode mode, int cap, Collection<Arena> arenas) {
        viewerMode.put(p.getUniqueId(), mode);
        viewerCap.put(p.getUniqueId(), cap);
        String catLabel = cap == 1 ? "SOLOS" : (cap == 2 ? "DUOS" : "SQUADS");
        List<Arena> waiting = new ArrayList<>();
        List<Arena> empty = new ArrayList<>();
        List<Arena> live = new ArrayList<>();
        for (Arena a : arenas) {
            if (!a.published || !a.supportsMode(mode) || a.capacity != cap) continue;
            boolean busyOtherMode = a.mode != mode && (!a.match.members().isEmpty() || a.match.state() == Match.State.LIVE);
            if (a.match.state() == Match.State.LIVE || busyOtherMode) live.add(a);
            else if (!a.match.members().isEmpty()) waiting.add(a);
            else empty.add(a);
        }
        waiting.sort((a, b) -> {
            int cmp = Integer.compare(b.match.members().size(), a.match.members().size());
            if (cmp != 0) return cmp;
            return Integer.compare(arenaPriorityRank(mode, a.id), arenaPriorityRank(mode, b.id));
        });
        empty.sort((a, b) -> {
            int pr = Integer.compare(arenaPriorityRank(mode, a.id), arenaPriorityRank(mode, b.id));
            if (pr != 0) return pr;
            return (a.displayName != null ? a.displayName : a.id).compareToIgnoreCase(b.displayName != null ? b.displayName : b.id);
        });
        live.sort((a, b) -> a.id.compareToIgnoreCase(b.id));
        List<Arena> ordered = new ArrayList<>();
        ordered.addAll(waiting);
        ordered.addAll(empty);
        ordered.addAll(live);

        Inventory inv = Bukkit.createInventory(null, 54, GUI_MAPS_PREFIX + mode.name());
        ItemStack pane = makeGlass();
        for (int i = 0; i < 54; i++) inv.setItem(i, pane);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < ordered.size() && i < 45; i++) {
            Arena a = ordered.get(i);
            ids.add(a.id);
            int cur = a.match.members().size();
            int max = a.capacity * a.spawn.length;
            boolean busyOtherMode = a.mode != mode && (!a.match.members().isEmpty() || a.match.state() == Match.State.LIVE);
            boolean isLive = a.match.state() == Match.State.LIVE || busyOtherMode;
            boolean isWait = !isLive && cur > 0;
            ItemStack icon = woolIcon(isLive ? 14 : (isWait ? 4 : 5), isLive ? "RED_WOOL" : (isWait ? "YELLOW_WOOL" : "LIME_WOOL"));
            String dn = a.displayName != null ? a.displayName : a.id;
            String status = busyOtherMode ? ("\u00a7cEn uso (" + a.mode.name() + ")") : (isLive ? "\u00a7cEn juego" : (isWait ? "\u00a7eEsperando jugadores" : "\u00a7aDisponible"));
            ItemMeta im = icon.getItemMeta();
            if (im != null) {
                im.setDisplayName((isLive ? "\u00a7c" : (isWait ? "\u00a7e" : "\u00a7a")) + dn);
                im.setLore(Arrays.asList(
                    "\u00a77Estado: " + status,
                    "\u00a77Formato: \u00a7f" + a.spawn.length + " Equipos",
                    "\u00a77Modo: \u00a7f" + mode.name() + " \u00a78\u2502 \u00a7f" + catLabel,
                    "\u00a77Jugadores: \u00a7f" + cur + "/" + max,
                    busyOtherMode ? ("\u00a78Sala activa en " + a.mode.name()) : (isLive ? "\u00a78Partida en curso" : "\u00a7aClic: entrar")
                ));
                icon.setItemMeta(im);
            }
            inv.setItem(i, icon);
        }
        viewerMapList.put(p.getUniqueId(), ids);
        inv.setItem(45, makeItem(Studio.material("ENDER_EYE", "EYE_OF_ENDER"), "\u00a7aPartida Aleatoria", "\u00a77Unirse a la mejor sala"));
        inv.setItem(49, makeItem(Material.ARROW, "\u00a7eVolver", "\u00a77Elegir m\u00e9todo"));
        inv.setItem(53, makeItem(Studio.material("BARRIER", "REDSTONE"), "\u00a7cCerrar"));
        p.openInventory(inv);
    }

    private static ItemStack woolIcon(int legacyData, String modernName) {
        Material m = Material.matchMaterial(modernName);
        if (m != null) return new ItemStack(m, 1);
        Material old = Material.matchMaterial("WOOL");
        return old != null ? new ItemStack(old, 1, (short) legacyData) : new ItemStack(Material.PAPER, 1);
    }

    private static String formatCountLine(int n) { return formatCountLine(n, 0); }
    private static String formatCountLine(int n, int rooms) {
        if (rooms > 0) return "\u00a77Jugadores: \u00a7a" + n + " \u00a78\u2502 \u00a77Salas: \u00a7f" + rooms;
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

    private ArmorStand spawnHolo(Location loc, String text, Match.Mode mode) {
        ArmorStand st = loc.getWorld().spawn(loc, ArmorStand.class);
        st.setVisible(false);
        st.setGravity(false);
        st.setBasePlate(false);
        st.setArms(false);
        try { st.setSmall(true); } catch (Throwable ignored) {}
        try { st.setMarker(true); } catch (Throwable ignored) {}
        try { st.getClass().getMethod("setInvulnerable", boolean.class).invoke(st, true); } catch (Throwable ignored) {}
        addModeTag(st, mode);
        st.setMetadata(META_KEY, new FixedMetadataValue(plugin, mode.name()));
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

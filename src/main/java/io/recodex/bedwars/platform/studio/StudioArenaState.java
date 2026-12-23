package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Pure-Java configuration, team chest / ender chest tracking, and strict
 * pre-publish validator model for EMY STUDIO PRO (MIT Clean-Room).
 * Zero Bukkit dependency for deterministic unit testing.
 */
public final class StudioArenaState {
    public static final int MAX_MENU_TITLE_188 = 30;

    // EMY UI Studio Menu Titles (dark theme, <= 30 chars for 1.8.8 safety)
    public static final String TITLE_MAIN = "\u00a78EMY \u00a77\u25b8 \u00a7b\u00a7lSTUDIO";
    public static final String TITLE_IMPORTS = "\u00a78EMY \u00a77\u25b8 \u00a7a\u00a7lIMPORTAR";
    public static final String TITLE_ARENAS = "\u00a78EMY \u00a77\u25b8 \u00a7e\u00a7lARENAS";
    public static final String TITLE_CAMERAS = "\u00a78EMY \u00a77\u25b8 \u00a73\u00a7lC\u00c1MARAS";
    public static final String TITLE_SETTINGS = "\u00a78EMY \u00a77\u25b8 \u00a76\u00a7lAJUSTES";
    public static final String TITLE_TEAMS = "\u00a78EMY \u00a77\u25b8 \u00a7a\u00a7lEQUIPOS";
    public static final String TITLE_GENERATORS = "\u00a78EMY \u00a77\u25b8 \u00a7b\u00a7lGENERADORES";
    public static final String TITLE_PRELOBBY = "\u00a78EMY \u00a77\u25b8 \u00a7d\u00a7lL\u00cdMITES";
    public static final String TITLE_AUTODETECT = "\u00a78EMY \u00a77\u25b8 \u00a7e\u00a7lAUTO-DETECTAR";
    public static final String TITLE_CHECKLIST = "\u00a78EMY \u00a77\u25b8 \u00a7a\u00a7lPUBLICAR";
    public static final String TITLE_EXIT = "\u00a78EMY \u00a77\u25b8 \u00a7c\u00a7lSALIR";

    public enum Status {
        ENABLED("\u00a7a\u25cf HABILITADA"),
        DRAFT("\u00a7e\u25cf BORRADOR"),
        INCOMPLETE("\u00a7c\u25cf INCOMPLETA"),
        IN_USE("\u00a77\u25cf EN USO");

        public final String badge;
        Status(String badge) { this.badge = badge; }
    }

    public enum Level { OK, WARN, BLOCKER }

    public static final class CheckItem {
        public final Level level;
        public final String code;
        public final String message;

        public CheckItem(Level level, String code, String message) {
            this.level = level;
            this.code = code;
            this.message = message;
        }
    }

    public static final class ChecklistReport {
        public final List<CheckItem> items;
        public final int okCount;
        public final int warnCount;
        public final int blockerCount;

        public ChecklistReport(List<CheckItem> items) {
            this.items = Collections.unmodifiableList(new ArrayList<>(items));
            int ok = 0, w = 0, b = 0;
            for (CheckItem i : items) {
                if (i.level == Level.OK) ok++;
                else if (i.level == Level.WARN) w++;
                else b++;
            }
            this.okCount = ok;
            this.warnCount = w;
            this.blockerCount = b;
        }

        public boolean canPublish() { return blockerCount == 0; }
    }

    public static final class TeamMarkers {
        public Vec3i spawn;
        public Vec3i bedHead;
        public Vec3i shopNpc;
        public Vec3i upgradesNpc;
        public Vec3i forge;
        public Vec3i teamChest;
        public Vec3i enderChest;

        public TeamMarkers copy() {
            TeamMarkers c = new TeamMarkers();
            c.spawn = spawn;
            c.bedHead = bedHead;
            c.shopNpc = shopNpc;
            c.upgradesNpc = upgradesNpc;
            c.forge = forge;
            c.teamChest = teamChest;
            c.enderChest = enderChest;
            return c;
        }
    }

    public String arenaId;
    public String displayName;
    public String mode = "CLASSIC"; // CLASSIC, BLITZ, FRACTURE
    public Status status = Status.DRAFT;
    public boolean worldExists = true;
    public Vec3i prelobbySpawn;
    public int minY = 40;
    public int maxBuildY = 120;
    public int versionMaxBuildY = 319;
    public Vec3i pos1;
    public Vec3i pos2;
    public int minPlayers = 2;
    public int maxPlayers = 8;
    public int teamSize = 2;
    public final Map<Integer, TeamMarkers> teams = new LinkedHashMap<>();
    public final List<Vec3i> diamondGenerators = new ArrayList<>();
    public final List<Vec3i> emeraldGenerators = new ArrayList<>();
    public StudioCameraEditor cameras = new StudioCameraEditor();

    // Runtime-cleared chest / ender chest contents tracker (keyed by team index / player UUID).
    private final Map<Integer, List<String>> activeTeamChestItems = new HashMap<>();
    private final Map<UUID, List<String>> activeEnderChestItems = new HashMap<>();

    public StudioArenaState(String arenaId, String mode) {
        this.arenaId = arenaId;
        this.displayName = arenaId;
        this.mode = mode == null ? "CLASSIC" : mode.toUpperCase(Locale.ROOT);
    }

    public TeamMarkers ensureTeam(int index) {
        return teams.computeIfAbsent(index, k -> new TeamMarkers());
    }

    /** Bind a CHEST block to a team without destroying the block. Rejects duplicates across teams. */
    public boolean assignTeamChest(int teamIndex, Vec3i pos) {
        if (pos == null) return false;
        for (Map.Entry<Integer, TeamMarkers> e : teams.entrySet()) {
            if (e.getKey() != teamIndex && pos.equals(e.getValue().teamChest)) {
                return false;
            }
        }
        ensureTeam(teamIndex).teamChest = pos;
        return true;
    }

    /** Bind an ENDER_CHEST block to a team without destroying the block. Rejects duplicates across teams. */
    public boolean assignEnderChest(int teamIndex, Vec3i pos) {
        if (pos == null) return false;
        for (Map.Entry<Integer, TeamMarkers> e : teams.entrySet()) {
            if (e.getKey() != teamIndex && pos.equals(e.getValue().enderChest)) {
                return false;
            }
        }
        ensureTeam(teamIndex).enderChest = pos;
        return true;
    }

    public void recordTeamChestItem(int teamIndex, String itemTag) {
        activeTeamChestItems.computeIfAbsent(teamIndex, k -> new ArrayList<>()).add(itemTag);
    }

    public void recordEnderChestItem(UUID playerId, String itemTag) {
        activeEnderChestItems.computeIfAbsent(playerId, k -> new ArrayList<>()).add(itemTag);
    }

    public int teamChestItemCount(int teamIndex) {
        List<String> list = activeTeamChestItems.get(teamIndex);
        return list == null ? 0 : list.size();
    }

    public int enderChestItemCount(UUID playerId) {
        List<String> list = activeEnderChestItems.get(playerId);
        return list == null ? 0 : list.size();
    }

    /** Clear all match-scoped team chests and ender chests (called on start, reset, abort). */
    public void clearMatchChests() {
        activeTeamChestItems.clear();
        activeEnderChestItems.clear();
    }

    public boolean insideBounds(Vec3i v) {
        if (v == null) return false;
        if (v.y < minY || v.y > maxBuildY) return false;
        if (pos1 != null && pos2 != null) {
            int minX = Math.min(pos1.x, pos2.x), maxX = Math.max(pos1.x, pos2.x);
            int minZ = Math.min(pos1.z, pos2.z), maxZ = Math.max(pos1.z, pos2.z);
            return v.x >= minX && v.x <= maxX && v.z >= minZ && v.z <= maxZ;
        }
        return true;
    }

    /** Deterministic pre-publish checklist separating BLOCKER, WARN and OK items. */
    public ChecklistReport validate() {
        List<CheckItem> items = new ArrayList<>();
        if (worldExists) items.add(new CheckItem(Level.OK, "WORLD", "Mundo/plantilla valida"));
        else items.add(new CheckItem(Level.BLOCKER, "WORLD", "Falta mundo/plantilla valida"));

        boolean validMode = "CLASSIC".equals(mode) || "BLITZ".equals(mode) || "FRACTURE".equals(mode);
        if (validMode) items.add(new CheckItem(Level.OK, "MODE", "Modo asignado: " + mode));
        else items.add(new CheckItem(Level.BLOCKER, "MODE", "Modo invalido: " + mode));

        if (prelobbySpawn != null) items.add(new CheckItem(Level.OK, "PRELOBBY", "Prelobby definido"));
        else items.add(new CheckItem(Level.BLOCKER, "PRELOBBY", "Falta spawn de Prelobby"));

        if (minY < maxBuildY && (maxBuildY - minY) >= 20) {
            items.add(new CheckItem(Level.OK, "HEIGHT", "Rango vertical seguro (" + minY + ".." + maxBuildY + ")"));
        } else {
            items.add(new CheckItem(Level.BLOCKER, "HEIGHT", "minY/maxBuildY requieren >= 20 bloques de margen"));
        }

        if (teams.size() < 2) {
            items.add(new CheckItem(Level.BLOCKER, "TEAMS", "Se requieren al menos 2 equipos"));
        } else {
            items.add(new CheckItem(Level.OK, "TEAMS", teams.size() + " equipos configurados"));
        }

        Set<Vec3i> usedBeds = new HashSet<>();
        Set<Vec3i> usedTeamChests = new HashSet<>();
        Set<Vec3i> usedEnderChests = new HashSet<>();
        for (Map.Entry<Integer, TeamMarkers> e : teams.entrySet()) {
            int n = e.getKey() + 1;
            TeamMarkers tm = e.getValue();
            if (tm.spawn == null) items.add(new CheckItem(Level.BLOCKER, "SPAWN_" + n, "Equipo " + n + " sin Spawn"));
            else {
                if (tm.spawn.y - minY < 3) items.add(new CheckItem(Level.WARN, "SPAWN_LOW_" + n, "Spawn equipo " + n + " muy cerca de minY"));
                if (pos1 != null && pos2 != null && !insideBounds(tm.spawn)) {
                    items.add(new CheckItem(Level.WARN, "SPAWN_OUT_" + n, "Spawn equipo " + n + " fuera de limites"));
                }
            }
            if (tm.bedHead == null) items.add(new CheckItem(Level.BLOCKER, "BED_" + n, "Equipo " + n + " sin Cama"));
            else if (!usedBeds.add(tm.bedHead)) items.add(new CheckItem(Level.BLOCKER, "BED_DUP_" + n, "Cama duplicada en equipo " + n));
            if (tm.shopNpc == null) items.add(new CheckItem(Level.BLOCKER, "SHOP_" + n, "Equipo " + n + " sin NPC TIENDA"));
            if (tm.upgradesNpc == null) items.add(new CheckItem(Level.BLOCKER, "UPG_" + n, "Equipo " + n + " sin NPC MEJORAS"));
            if (tm.forge == null) items.add(new CheckItem(Level.BLOCKER, "FORGE_" + n, "Equipo " + n + " sin Forja de isla"));

            if (tm.teamChest == null) {
                items.add(new CheckItem(Level.WARN, "CHEST_" + n, "Equipo " + n + " sin Cofre de Equipo"));
            } else {
                if (!usedTeamChests.add(tm.teamChest)) items.add(new CheckItem(Level.BLOCKER, "CHEST_DUP_" + n, "Cofre de Equipo duplicado en equipo " + n));
                if (!insideBounds(tm.teamChest)) items.add(new CheckItem(Level.WARN, "CHEST_OUT_" + n, "Cofre de Equipo " + n + " fuera de limites"));
            }
            if (tm.enderChest == null) {
                items.add(new CheckItem(Level.WARN, "ECHEST_" + n, "Equipo " + n + " sin Ender Chest"));
            } else {
                if (!usedEnderChests.add(tm.enderChest)) items.add(new CheckItem(Level.BLOCKER, "ECHEST_DUP_" + n, "Ender Chest duplicado en equipo " + n));
                if (!insideBounds(tm.enderChest)) items.add(new CheckItem(Level.WARN, "ECHEST_OUT_" + n, "Ender Chest " + n + " fuera de limites"));
            }
        }

        if (diamondGenerators.isEmpty()) items.add(new CheckItem(Level.BLOCKER, "GEN_DIAMOND", "Falta >= 1 generador de Diamante"));
        else items.add(new CheckItem(Level.OK, "GEN_DIAMOND", diamondGenerators.size() + " generador(es) de Diamante"));

        if (emeraldGenerators.isEmpty()) items.add(new CheckItem(Level.BLOCKER, "GEN_EMERALD", "Falta >= 1 generador de Esmeralda"));
        else items.add(new CheckItem(Level.OK, "GEN_EMERALD", emeraldGenerators.size() + " generador(es) de Esmeralda"));

        if (!cameras.hasPath(StudioCameraEditor.Track.INTRO)) {
            items.add(new CheckItem(Level.WARN, "CAM_INTRO", "Sin ruta de camara INTRO"));
        }
        if (minPlayers > maxPlayers || minPlayers < 2) {
            items.add(new CheckItem(Level.WARN, "PLAYERS", "minPlayers/maxPlayers incoherentes (" + minPlayers + "/" + maxPlayers + ")"));
        }
        if (maxBuildY >= versionMaxBuildY - 2) {
            items.add(new CheckItem(Level.WARN, "BUILD_CEIL", "maxBuildY muy cerca del techo (" + versionMaxBuildY + ")"));
        }
        return new ChecklistReport(items);
    }

    public StudioArenaState copy() {
        StudioArenaState c = new StudioArenaState(arenaId, mode);
        c.displayName = displayName;
        c.status = status;
        c.worldExists = worldExists;
        c.prelobbySpawn = prelobbySpawn;
        c.minY = minY;
        c.maxBuildY = maxBuildY;
        c.versionMaxBuildY = versionMaxBuildY;
        c.pos1 = pos1;
        c.pos2 = pos2;
        c.minPlayers = minPlayers;
        c.maxPlayers = maxPlayers;
        c.teamSize = teamSize;
        for (Map.Entry<Integer, TeamMarkers> e : teams.entrySet()) {
            c.teams.put(e.getKey(), e.getValue().copy());
        }
        c.diamondGenerators.addAll(diamondGenerators);
        c.emeraldGenerators.addAll(emeraldGenerators);
        c.cameras = cameras.copy();
        return c;
    }

    public static List<String> allMenuTitles() {
        return Arrays.asList(TITLE_MAIN, TITLE_IMPORTS, TITLE_ARENAS, TITLE_CAMERAS, TITLE_SETTINGS,
                TITLE_TEAMS, TITLE_GENERATORS, TITLE_PRELOBBY, TITLE_AUTODETECT, TITLE_CHECKLIST, TITLE_EXIT);
    }
}

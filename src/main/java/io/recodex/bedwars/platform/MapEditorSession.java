package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java session manager with dual Undo/Redo stacks (max 50), block-change deltas,
 * revert-to-saved snapshot, exit/revert double confirmation, and exact post-save message formatting.
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class MapEditorSession {
    public static final int MAX_UNDO = 50;
    public static final int MAX_BATCH_STEPS = 10;
    public static final long CONFIRM_WINDOW_MS = 5000L;
    public static final double CROSS_ISLAND_DRAG_LIMIT = 24.0;

    public enum NpcType {
        SHOP("TIENDA"),
        UPGRADES("MEJORAS"),
        BANK("LA BANCA");

        public final String label;

        NpcType(String label) {
            this.label = label;
        }

        public NpcType next() {
            NpcType[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public enum ActionType {
        ADD_NPC,
        MOVE_NPC,
        REMOVE_NPC,
        ADD_GEN,
        MOVE_GEN,
        REMOVE_GEN,
        ADD_CHEST,
        MOVE_CHEST,
        REMOVE_CHEST,
        AUTO_CHESTS,
        REALIGN_HOLOS,
        BLOCK_CHANGE
    }

    public static final class ChestPoint {
        public int team;
        public int x, y, z;
        public boolean ender;
        public String facing;

        public ChestPoint(int team, int x, int y, int z, boolean ender, String facing) {
            this.team = team;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ender = ender;
            this.facing = facing == null ? "NORTH" : facing.toUpperCase(Locale.ROOT);
        }

        public ChestPoint copy() {
            return new ChestPoint(team, x, y, z, ender, facing);
        }

        public String key() {
            return HologramLayout.cellKey(x, y, z);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof ChestPoint)) return false;
            ChestPoint c = (ChestPoint) o;
            return team == c.team && x == c.x && y == c.y && z == c.z && ender == c.ender && Objects.equals(facing, c.facing);
        }

        @Override
        public int hashCode() {
            return Objects.hash(team, x, y, z, ender, facing);
        }
    }

    public static final class NpcPoint {
        public NpcType type;
        public int team;
        public double x;
        public double y;
        public double z;
        public float yaw;

        public NpcPoint(NpcType type, int team, double x, double y, double z, float yaw) {
            this.type = type == null ? NpcType.SHOP : type;
            this.team = team;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }

        public NpcPoint copy() {
            return new NpcPoint(type, team, x, y, z, yaw);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof NpcPoint)) return false;
            NpcPoint n = (NpcPoint) o;
            return type == n.type && team == n.team
                    && Math.abs(x - n.x) < 1e-4
                    && Math.abs(y - n.y) < 1e-4
                    && Math.abs(z - n.z) < 1e-4
                    && Math.abs(yaw - n.yaw) < 1e-2f;
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, team, Math.round(x * 100), Math.round(y * 100), Math.round(z * 100), Math.round(yaw));
        }
    }

    public static final class GenPoint {
        public int x;
        public int y;
        public int z;

        public GenPoint(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public GenPoint copy() {
            return new GenPoint(x, y, z);
        }

        public String key() {
            return HologramLayout.cellKey(x, y, z);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof GenPoint)) return false;
            GenPoint g = (GenPoint) o;
            return x == g.x && y == g.y && z == g.z;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y, z);
        }
    }

    public static final class BlockDelta {
        public final int x, y, z;
        public final String oldMat;
        public final String oldBlockData;
        public final byte oldLegacy;
        public final String newMat;
        public final String newBlockData;
        public final byte newLegacy;

        public BlockDelta(int x, int y, int z,
                          String oldMat, String oldBlockData, byte oldLegacy,
                          String newMat, String newBlockData, byte newLegacy) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.oldMat = oldMat == null ? "AIR" : oldMat;
            this.oldBlockData = oldBlockData;
            this.oldLegacy = oldLegacy;
            this.newMat = newMat == null ? "AIR" : newMat;
            this.newBlockData = newBlockData;
            this.newLegacy = newLegacy;
        }

        public BlockDelta reversed() {
            return new BlockDelta(x, y, z, newMat, newBlockData, newLegacy, oldMat, oldBlockData, oldLegacy);
        }
    }

    public static final class Snapshot {
        public final List<NpcPoint> npcs;
        public final List<GenPoint> diamonds;
        public final List<GenPoint> emeralds;
        public final List<ChestPoint> chests;

        Snapshot(List<NpcPoint> npcs, List<GenPoint> diamonds, List<GenPoint> emeralds, List<ChestPoint> chests) {
            this.npcs = copyNpcs(npcs);
            this.diamonds = copyGens(diamonds);
            this.emeralds = copyGens(emeralds);
            this.chests = copyChests(chests);
        }

        public boolean sameLayout(List<NpcPoint> otherNpcs, List<GenPoint> otherDias, List<GenPoint> otherEms, List<ChestPoint> otherChests) {
            return Objects.equals(npcs, otherNpcs)
                    && Objects.equals(diamonds, otherDias)
                    && Objects.equals(emeralds, otherEms)
                    && Objects.equals(chests, otherChests);
        }
    }

    public static final class HistoryEntry {
        public final ActionType type;
        public final String description;
        public final Snapshot before;
        public final Snapshot after;
        public final BlockDelta blockDelta;

        HistoryEntry(ActionType type, String description, Snapshot before, Snapshot after, BlockDelta blockDelta) {
            this.type = type;
            this.description = description == null ? type.name() : description;
            this.before = before;
            this.after = after;
            this.blockDelta = blockDelta;
        }
    }

    public static final class SaveValidationReport {
        public final String arenaId;
        public final boolean saveOk;
        public final boolean activatedOk;
        public final String errorCause;
        public final boolean exitToSpawn;
        public final long yamlBytes;
        public final String yamlMtime;
        public final boolean dirtyBlocksSynced;
        public final boolean templateSynced;
        public final String liveState;
        public final boolean published;
        public final boolean editingActive;
        public final int npcsActual;
        public final int npcsExpected;
        public final int diamondsActual;
        public final int diamondsExpected;
        public final int emeraldsActual;
        public final int emeraldsExpected;
        public final int holosActual;
        public final int holosExpected;
        public final int holosDuplicate;
        public final int dedupedDiamonds;
        public final int dedupedEmeralds;
        public int chestsActual;
        public int chestsExpected;
        public int endersActual;
        public int endersExpected;
        public final List<String> warnings;

        public SaveValidationReport(String arenaId, boolean saveOk, boolean activatedOk, String errorCause,
                                    boolean exitToSpawn, long yamlBytes, String yamlMtime,
                                    boolean dirtyBlocksSynced, boolean templateSynced,
                                    String liveState, boolean published, boolean editingActive,
                                    int npcsActual, int npcsExpected,
                                    int diamondsActual, int diamondsExpected,
                                    int emeraldsActual, int emeraldsExpected,
                                    int holosActual, int holosExpected, int holosDuplicate,
                                    int dedupedDiamonds, int dedupedEmeralds,
                                    List<String> warnings) {
            this.arenaId = arenaId;
            this.saveOk = saveOk;
            this.activatedOk = activatedOk;
            this.errorCause = errorCause;
            this.exitToSpawn = exitToSpawn;
            this.yamlBytes = yamlBytes;
            this.yamlMtime = yamlMtime == null ? "" : yamlMtime;
            this.dirtyBlocksSynced = dirtyBlocksSynced;
            this.templateSynced = templateSynced;
            this.liveState = liveState == null ? "UNKNOWN" : liveState;
            this.published = published;
            this.editingActive = editingActive;
            this.npcsActual = npcsActual;
            this.npcsExpected = npcsExpected;
            this.diamondsActual = diamondsActual;
            this.diamondsExpected = diamondsExpected;
            this.emeraldsActual = emeraldsActual;
            this.emeraldsExpected = emeraldsExpected;
            this.holosActual = holosActual;
            this.holosExpected = holosExpected;
            this.holosDuplicate = holosDuplicate;
            this.dedupedDiamonds = dedupedDiamonds;
            this.dedupedEmeralds = dedupedEmeralds;
            this.warnings = warnings == null ? new ArrayList<>() : new ArrayList<>(warnings);
        }
    }

    public static final class Session {
        public final UUID adminId;
        public final String arenaId;
        public final List<NpcPoint> npcs;
        public final List<GenPoint> diamonds;
        public final List<GenPoint> emeralds;
        public final List<ChestPoint> chests = new ArrayList<>();
        public final Deque<HistoryEntry> undoStack = new ArrayDeque<>();
        public final Deque<HistoryEntry> redoStack = new ArrayDeque<>();
        public Snapshot savedSnapshot;
        public int selectedNpc = -1;
        public int selectedDiamond = -1;
        public int selectedEmerald = -1;
        public int selectedChest = -1;
        public boolean addChestTypeEnder = false;
        public NpcType addNpcType = NpcType.SHOP;
        public boolean markersVisible = true;
        public boolean dirty = false;
        public boolean dirtyBlocks = false;
        public int pendingBlockChanges = 0;
        public boolean exitWarned = false;
        public long exitWarnedAtMs = 0L;
        public boolean revertWarned = false;
        public long revertWarnedAtMs = 0L;
        public boolean dragConfirmPending = false;
        public long dragConfirmAtMs = 0L;
        public String dragConfirmKey = "";
        public String lastAction = "Editor abierto";

        Session(UUID adminId, String arenaId, List<NpcPoint> npcs, List<GenPoint> diamonds, List<GenPoint> emeralds) {
            this.adminId = adminId;
            this.arenaId = arenaId;
            this.npcs = copyNpcs(npcs);
            this.diamonds = copyGens(diamonds);
            this.emeralds = copyGens(emeralds);
            this.savedSnapshot = new Snapshot(this.npcs, this.diamonds, this.emeralds, this.chests);
        }

        Snapshot snapshotNow() {
            return new Snapshot(npcs, diamonds, emeralds, chests);
        }

        void applySnapshot(Snapshot snap) {
            npcs.clear();
            npcs.addAll(copyNpcs(snap.npcs));
            diamonds.clear();
            diamonds.addAll(copyGens(snap.diamonds));
            emeralds.clear();
            emeralds.addAll(copyGens(snap.emeralds));
            chests.clear();
            chests.addAll(copyChests(snap.chests));
        }

        void pushEntry(HistoryEntry entry) {
            if (undoStack.size() >= MAX_UNDO) undoStack.removeFirst();
            undoStack.addLast(entry);
            redoStack.clear();
            if (entry.type == ActionType.BLOCK_CHANGE || entry.type == ActionType.ADD_CHEST
                    || entry.type == ActionType.MOVE_CHEST || entry.type == ActionType.REMOVE_CHEST
                    || entry.type == ActionType.AUTO_CHESTS) {
                pendingBlockChanges++;
            }
            refreshDirty();
            exitWarned = false;
            revertWarned = false;
        }

        void refreshDirty() {
            boolean layoutDirty = savedSnapshot == null || !savedSnapshot.sameLayout(npcs, diamonds, emeralds, chests);
            dirtyBlocks = pendingBlockChanges > 0;
            dirty = layoutDirty || dirtyBlocks;
        }
    }

    private final Map<UUID, Session> activeByAdmin = new HashMap<>();
    private final Map<String, UUID> lockByArena = new HashMap<>();

    private static List<NpcPoint> copyNpcs(List<NpcPoint> src) {
        List<NpcPoint> out = new ArrayList<>();
        if (src != null) for (NpcPoint p : src) if (p != null) out.add(p.copy());
        return out;
    }

    private static List<GenPoint> copyGens(List<GenPoint> src) {
        List<GenPoint> out = new ArrayList<>();
        if (src != null) for (GenPoint g : src) if (g != null) out.add(g.copy());
        return out;
    }

    private static List<ChestPoint> copyChests(List<ChestPoint> src) {
        List<ChestPoint> out = new ArrayList<>();
        if (src != null) for (ChestPoint c : src) if (c != null) out.add(c.copy());
        return out;
    }

    private static String teamSuffix(int team) {
        if (team < 0) return "";
        String[] names = {"Rojo", "Azul", "Verde", "Amarillo", "Cian", "Blanco", "Rosa", "Gris"};
        if (team < names.length) return " (" + names[team] + ")";
        return " (Eq. " + (team + 1) + ")";
    }

    public static List<GenPoint> deduplicateGens(List<GenPoint> src, int[] removedOut) {
        List<GenPoint> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int removed = 0;
        if (src != null) {
            for (GenPoint g : src) {
                if (g == null) continue;
                if (seen.add(g.key())) out.add(g.copy());
                else removed++;
            }
        }
        if (removedOut != null && removedOut.length > 0) removedOut[0] = removed;
        return out;
    }

    public Session enter(UUID adminId, String arenaId, List<NpcPoint> npcs, List<GenPoint> diamonds, List<GenPoint> emeralds) {
        if (adminId == null || arenaId == null || arenaId.isEmpty()) return null;
        String key = arenaId.toLowerCase(Locale.ROOT);
        UUID owner = lockByArena.get(key);
        if (owner != null && !owner.equals(adminId)) return null;
        Session s = new Session(adminId, arenaId, npcs, diamonds, emeralds);
        activeByAdmin.put(adminId, s);
        lockByArena.put(key, adminId);
        return s;
    }

    public Session get(UUID adminId) {
        return adminId == null ? null : activeByAdmin.get(adminId);
    }

    public boolean isEditing(UUID adminId) {
        return adminId != null && activeByAdmin.containsKey(adminId);
    }

    public boolean isArenaLocked(String arenaId) {
        return arenaId != null && lockByArena.containsKey(arenaId.toLowerCase(Locale.ROOT));
    }

    public void deselectAll(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return;
        s.selectedNpc = -1;
        s.selectedDiamond = -1;
        s.selectedEmerald = -1;
        s.selectedChest = -1;
        s.dragConfirmPending = false;
        s.dragConfirmAtMs = 0L;
        s.dragConfirmKey = "";
    }

    public boolean hasSelection(UUID adminId) {
        Session s = get(adminId);
        return s != null && (s.selectedNpc >= 0 || s.selectedDiamond >= 0 || s.selectedEmerald >= 0 || s.selectedChest >= 0);
    }

    public boolean onSlotChange(UUID adminId, int newSlot) {
        Session s = get(adminId);
        if (s == null) return false;
        if (s.selectedNpc >= 0 && newSlot != 0) {
            deselectAll(adminId);
            s.lastAction = "Selecci\u00f3n soltada";
            return true;
        }
        if (s.selectedChest >= 0 && newSlot != 2) {
            deselectAll(adminId);
            s.lastAction = "Selecci\u00f3n soltada";
            return true;
        }
        if (s.selectedDiamond >= 0 && newSlot != 3) {
            deselectAll(adminId);
            s.lastAction = "Selecci\u00f3n soltada";
            return true;
        }
        if (s.selectedEmerald >= 0 && newSlot != 4) {
            deselectAll(adminId);
            s.lastAction = "Selecci\u00f3n soltada";
            return true;
        }
        return false;
    }

    public String activeSelectionLabel(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return null;
        if (s.selectedNpc >= 0 && s.selectedNpc < s.npcs.size()) {
            NpcPoint p = s.npcs.get(s.selectedNpc);
            return p.type.label + teamSuffix(p.team);
        }
        if (s.selectedChest >= 0 && s.selectedChest < s.chests.size()) {
            ChestPoint c = s.chests.get(s.selectedChest);
            return (c.ender ? "Ender Chest" : "Cofre Normal") + teamSuffix(c.team);
        }
        if (s.selectedDiamond >= 0 && s.selectedDiamond < s.diamonds.size()) {
            return "Gen. Diamante #" + (s.selectedDiamond + 1);
        }
        if (s.selectedEmerald >= 0 && s.selectedEmerald < s.emeralds.size()) {
            return "Gen. Esmeralda #" + (s.selectedEmerald + 1);
        }
        return null;
    }

    public double[] activeSelectionOrigin(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return null;
        if (s.selectedNpc >= 0 && s.selectedNpc < s.npcs.size()) {
            NpcPoint p = s.npcs.get(s.selectedNpc);
            return new double[]{p.x, p.y, p.z};
        }
        if (s.selectedChest >= 0 && s.selectedChest < s.chests.size()) {
            ChestPoint c = s.chests.get(s.selectedChest);
            return new double[]{c.x + 0.5, c.y, c.z + 0.5};
        }
        if (s.selectedDiamond >= 0 && s.selectedDiamond < s.diamonds.size()) {
            GenPoint g = s.diamonds.get(s.selectedDiamond);
            return new double[]{g.x + 0.5, g.y, g.z + 0.5};
        }
        if (s.selectedEmerald >= 0 && s.selectedEmerald < s.emeralds.size()) {
            GenPoint g = s.emeralds.get(s.selectedEmerald);
            return new double[]{g.x + 0.5, g.y, g.z + 0.5};
        }
        return null;
    }

    public int findChestIndexAt(UUID adminId, int bx, int by, int bz) {
        Session s = get(adminId);
        if (s == null) return -1;
        for (int i = 0; i < s.chests.size(); i++) {
            ChestPoint c = s.chests.get(i);
            if (c.x == bx && c.y == by && c.z == bz) return i;
        }
        return -1;
    }

    public String placeOrSelectChest(UUID adminId, int team, int bx, int by, int bz, boolean ender, String facing) {
        Session s = get(adminId);
        if (s == null) return "Sin sesi\u00f3n";
        int hit = findChestIndexAt(adminId, bx, by, bz);
        if (s.selectedChest < 0) {
            if (hit >= 0) {
                deselectAll(adminId);
                s.selectedChest = hit;
                ChestPoint c = s.chests.get(hit);
                s.lastAction = "Seleccionado: " + (c.ender ? "Ender Chest" : "Cofre Normal") + teamSuffix(c.team);
                return s.lastAction;
            }
            Snapshot before = s.snapshotNow();
            ChestPoint added = new ChestPoint(team, bx, by, bz, ender, facing);
            s.chests.add(added);
            Snapshot after = s.snapshotNow();
            String desc = "Colocar " + (ender ? "Ender Chest" : "Cofre") + teamSuffix(team);
            s.pushEntry(new HistoryEntry(ActionType.ADD_CHEST, desc, before, after, null));
            s.lastAction = desc + " (" + bx + ", " + by + ", " + bz + ")";
            return s.lastAction;
        }
        if (hit >= 0 && hit != s.selectedChest) {
            deselectAll(adminId);
            s.selectedChest = hit;
            ChestPoint c = s.chests.get(hit);
            s.lastAction = "Seleccionado: " + (c.ender ? "Ender Chest" : "Cofre Normal") + teamSuffix(c.team);
            return s.lastAction;
        }
        if (hit == s.selectedChest) {
            s.lastAction = "Cofre ya seleccionado";
            return s.lastAction;
        }
        if (s.selectedChest < s.chests.size()) {
            Snapshot before = s.snapshotNow();
            ChestPoint c = s.chests.get(s.selectedChest);
            c.x = bx; c.y = by; c.z = bz; c.facing = facing == null ? c.facing : facing;
            if (team >= 0) c.team = team;
            String lbl = (c.ender ? "Ender Chest" : "Cofre Normal") + teamSuffix(c.team);
            deselectAll(adminId);
            Snapshot after = s.snapshotNow();
            s.pushEntry(new HistoryEntry(ActionType.MOVE_CHEST, "Mover " + lbl, before, after, null));
            s.lastAction = "Movido y deseleccionado: " + lbl;
            return s.lastAction;
        }
        deselectAll(adminId);
        return "Selecci\u00f3n reiniciada";
    }

    public boolean removeChestAt(UUID adminId, int index) {
        Session s = get(adminId);
        if (s == null || index < 0 || index >= s.chests.size()) return false;
        Snapshot before = s.snapshotNow();
        ChestPoint rem = s.chests.remove(index);
        deselectAll(adminId);
        Snapshot after = s.snapshotNow();
        String desc = "Quitar " + (rem.ender ? "Ender Chest" : "Cofre") + teamSuffix(rem.team);
        s.pushEntry(new HistoryEntry(ActionType.REMOVE_CHEST, desc, before, after, null));
        s.lastAction = desc;
        return true;
    }

    public int applyAutoChestsBatch(UUID adminId, List<ChestPoint> additions) {
        Session s = get(adminId);
        if (s == null || additions == null || additions.isEmpty()) return 0;
        Snapshot before = s.snapshotNow();
        for (ChestPoint cp : additions) s.chests.add(cp.copy());
        deselectAll(adminId);
        Snapshot after = s.snapshotNow();
        s.pushEntry(new HistoryEntry(ActionType.AUTO_CHESTS, "Auto-colocar cofres (" + additions.size() + ")", before, after, null));
        s.lastAction = "Auto-colocados " + additions.size() + " cofres";
        return additions.size();
    }

    public double distanceToSelection(UUID adminId, double tx, double ty, double tz) {
        double[] o = activeSelectionOrigin(adminId);
        if (o == null) return 0.0;
        double dx = tx - o[0], dy = ty - o[1], dz = tz - o[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public String formatSelectionReminder(UUID adminId, double px, double py, double pz) {
        String label = activeSelectionLabel(adminId);
        if (label == null) return null;
        int dist = (int) Math.round(distanceToSelection(adminId, px, py, pz));
        return "\u00a7e\u25cf Seleccionado: " + label + " \u00a77\u00b7 " + dist + "m \u00a78(Izq: soltar)";
    }

    /**
     * Cross-island drag guard (> 24 blocks from current origin):
     * - <= 24 blocks OR sneaking: false (moves immediately in 1 click).
     * - > 24 blocks: 1st click returns true (ask confirmation); 2nd click to same block within 5s returns false.
     */
    public boolean needsCrossIslandConfirm(UUID adminId, double tx, double ty, double tz, long nowMs, boolean sneaking) {
        Session s = get(adminId);
        if (s == null || sneaking || !hasSelection(adminId)) return false;
        double dist = distanceToSelection(adminId, tx, ty, tz);
        if (dist <= CROSS_ISLAND_DRAG_LIMIT) {
            s.dragConfirmPending = false;
            return false;
        }
        String key = Math.round(tx) + "," + Math.round(ty) + "," + Math.round(tz);
        if (s.dragConfirmPending && (nowMs - s.dragConfirmAtMs) <= CONFIRM_WINDOW_MS && key.equals(s.dragConfirmKey)) {
            s.dragConfirmPending = false;
            s.dragConfirmKey = "";
            return false;
        }
        s.dragConfirmPending = true;
        s.dragConfirmAtMs = nowMs;
        s.dragConfirmKey = key;
        return true;
    }

    public List<UUID> activeAdminIds() {
        return new ArrayList<>(activeByAdmin.keySet());
    }

    public boolean selectNpc(UUID adminId, int index) {
        Session s = get(adminId);
        if (s == null || index < 0 || index >= s.npcs.size()) return false;
        deselectAll(adminId);
        s.selectedNpc = index;
        NpcPoint p = s.npcs.get(index);
        s.lastAction = "Seleccionado: " + p.type.label + teamSuffix(p.team);
        return true;
    }

    public boolean moveSelectedNpc(UUID adminId, int bx, int by, int bz, float yaw) {
        Session s = get(adminId);
        if (s == null || s.selectedNpc < 0 || s.selectedNpc >= s.npcs.size()) return false;
        Snapshot before = s.snapshotNow();
        NpcPoint p = s.npcs.get(s.selectedNpc);
        p.x = HologramLayout.centerCoord(bx);
        p.y = by;
        p.z = HologramLayout.centerCoord(bz);
        p.yaw = yaw;
        Snapshot after = s.snapshotNow();
        String label = p.type.label + teamSuffix(p.team);
        String desc = "Mover NPC " + label;
        s.pushEntry(new HistoryEntry(ActionType.MOVE_NPC, desc, before, after, null));
        // Auto-deselect after one-shot move!
        deselectAll(adminId);
        s.lastAction = "Movido y deseleccionado: " + label;
        return true;
    }

    public NpcPoint addNpc(UUID adminId, NpcType type, int team, int bx, int by, int bz, float yaw) {
        Session s = get(adminId);
        if (s == null || type == null) return null;
        Snapshot before = s.snapshotNow();
        NpcPoint p = new NpcPoint(type, team, HologramLayout.centerCoord(bx), by, HologramLayout.centerCoord(bz), yaw);
        s.npcs.add(p);
        Snapshot after = s.snapshotNow();
        String desc = "Añadir NPC " + type.label + teamSuffix(team);
        s.pushEntry(new HistoryEntry(ActionType.ADD_NPC, desc, before, after, null));
        s.lastAction = desc + " en (" + bx + ", " + by + ", " + bz + ")";
        return p;
    }

    public boolean removeNpc(UUID adminId, int index) {
        Session s = get(adminId);
        if (s == null || index < 0 || index >= s.npcs.size()) return false;
        Snapshot before = s.snapshotNow();
        NpcPoint rem = s.npcs.remove(index);
        s.selectedNpc = -1;
        Snapshot after = s.snapshotNow();
        String desc = "Quitar NPC " + rem.type.label + teamSuffix(rem.team);
        s.pushEntry(new HistoryEntry(ActionType.REMOVE_NPC, desc, before, after, null));
        s.lastAction = desc;
        return true;
    }

    public int findGenIndexNear(UUID adminId, boolean emerald, int bx, int by, int bz) {
        Session s = get(adminId);
        if (s == null) return -1;
        List<GenPoint> list = emerald ? s.emeralds : s.diamonds;
        for (int i = 0; i < list.size(); i++) {
            GenPoint g = list.get(i);
            int dx = g.x - bx, dy = g.y - by, dz = g.z - bz;
            if (dx * dx + dy * dy + dz * dz <= 4) return i;
        }
        return -1;
    }

    public String placeOrSelectGen(UUID adminId, boolean emerald, int bx, int by, int bz) {
        Session s = get(adminId);
        if (s == null) return "Sin sesión";
        List<GenPoint> list = emerald ? s.emeralds : s.diamonds;
        int sel = emerald ? s.selectedEmerald : s.selectedDiamond;
        String label = emerald ? "Esmeralda" : "Diamante";
        int hit = findGenIndexNear(adminId, emerald, bx, by, bz);
        if (sel < 0) {
            if (hit >= 0) {
                deselectAll(adminId);
                if (emerald) s.selectedEmerald = hit; else s.selectedDiamond = hit;
                s.lastAction = "Gen. " + label + " seleccionado #" + (hit + 1) + " (clic piso para mover)";
                return s.lastAction;
            }
            Snapshot before = s.snapshotNow();
            list.add(new GenPoint(bx, by, bz));
            Snapshot after = s.snapshotNow();
            String desc = "Añadir Gen. " + label;
            s.pushEntry(new HistoryEntry(ActionType.ADD_GEN, desc, before, after, null));
            s.lastAction = desc + " (" + bx + ", " + by + ", " + bz + ") · " + HologramLayout.formatHeightSummary(by);
            return s.lastAction;
        }
        // Already selected: clicking ANOTHER existing gen switches selection instead of dragging!
        if (hit >= 0 && hit != sel) {
            deselectAll(adminId);
            if (emerald) s.selectedEmerald = hit; else s.selectedDiamond = hit;
            s.lastAction = "Gen. " + label + " seleccionado #" + (hit + 1) + " (clic piso para mover)";
            return s.lastAction;
        }
        if (hit == sel) {
            GenPoint curG = list.get(sel);
            if (curG.x == bx && curG.y == by && curG.z == bz) {
                s.lastAction = "Gen. " + label + " #" + (sel + 1) + " ya seleccionado";
                return s.lastAction;
            }
        }
        if (sel < list.size()) {
            Snapshot before = s.snapshotNow();
            GenPoint g = list.get(sel);
            g.x = bx;
            g.y = by;
            g.z = bz;
            deselectAll(adminId);
            Snapshot after = s.snapshotNow();
            String desc = "Mover Gen. " + label;
            s.pushEntry(new HistoryEntry(ActionType.MOVE_GEN, desc, before, after, null));
            s.lastAction = "Movido y deseleccionado: Gen. " + label + " (" + bx + ", " + by + ", " + bz + ")";
            return s.lastAction;
        }
        deselectAll(adminId);
        return "Selección reiniciada";
    }

    public boolean removeGenNear(UUID adminId, boolean emerald, int bx, int by, int bz, double maxDistSq) {
        Session s = get(adminId);
        if (s == null) return false;
        List<GenPoint> list = emerald ? s.emeralds : s.diamonds;
        int best = -1;
        double bestD = maxDistSq;
        for (int i = 0; i < list.size(); i++) {
            GenPoint g = list.get(i);
            double dx = g.x - bx, dy = g.y - by, dz = g.z - bz;
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= bestD) { bestD = d; best = i; }
        }
        if (best < 0) return false;
        Snapshot before = s.snapshotNow();
        GenPoint rem = list.remove(best);
        deselectAll(adminId);
        Snapshot after = s.snapshotNow();
        String desc = "Quitar Gen. " + (emerald ? "Esmeralda" : "Diamante");
        s.pushEntry(new HistoryEntry(ActionType.REMOVE_GEN, desc, before, after, null));
        s.lastAction = desc + " (" + rem.x + ", " + rem.y + ", " + rem.z + ")";
        return true;
    }

    public void recordBlockChange(UUID adminId, BlockDelta delta, String description) {
        Session s = get(adminId);
        if (s == null || delta == null) return;
        Snapshot snap = s.snapshotNow();
        String desc = (description == null || description.isEmpty()) ? "Bloque editado" : description;
        s.pushEntry(new HistoryEntry(ActionType.BLOCK_CHANGE, desc, snap, snap, delta));
        s.lastAction = desc + " (" + delta.x + ", " + delta.y + ", " + delta.z + ")";
    }

    /**
     * Centers NPC coords and deduplicates exact Diamond/Emerald coordinates as ONE reversible step.
     * Returns total number of adjusted/deduplicated entries (0 if already clean).
     */
    public int realignAndNormalize(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return 0;
        Snapshot before = s.snapshotNow();
        int changed = 0;
        for (NpcPoint np : s.npcs) {
            double cx = HologramLayout.centerCoord((int) Math.floor(np.x));
            double cz = HologramLayout.centerCoord((int) Math.floor(np.z));
            if (Math.abs(np.x - cx) > 1e-4 || Math.abs(np.z - cz) > 1e-4) {
                np.x = cx;
                np.z = cz;
                changed++;
            }
        }
        int[] remD = new int[1], remE = new int[1];
        List<GenPoint> uniqD = deduplicateGens(s.diamonds, remD);
        List<GenPoint> uniqE = deduplicateGens(s.emeralds, remE);
        if (remD[0] > 0) { s.diamonds.clear(); s.diamonds.addAll(uniqD); changed += remD[0]; }
        if (remE[0] > 0) { s.emeralds.clear(); s.emeralds.addAll(uniqE); changed += remE[0]; }
        if (changed > 0) {
            Snapshot after = s.snapshotNow();
            s.pushEntry(new HistoryEntry(ActionType.REALIGN_HOLOS, "Realinear hologramas", before, after, null));
            s.lastAction = "Realinear hologramas (" + changed + " ajustes)";
        } else {
            s.lastAction = "Hologramas ya alineados (0 cambios)";
        }
        return changed;
    }

    public HistoryEntry undoEntry(UUID adminId) {
        Session s = get(adminId);
        if (s == null || s.undoStack.isEmpty()) return null;
        HistoryEntry entry = s.undoStack.removeLast();
        if (entry.type == ActionType.BLOCK_CHANGE) {
            s.pendingBlockChanges = Math.max(0, s.pendingBlockChanges - 1);
        } else {
            s.applySnapshot(entry.before);
        }
        s.redoStack.addLast(entry);
        deselectAll(adminId);
        s.refreshDirty();
        s.exitWarned = false;
        s.revertWarned = false;
        s.lastAction = "\u21a9 Deshecho: " + entry.description + " | Undo: " + s.undoStack.size() + " \u00b7 Redo: " + s.redoStack.size();
        return entry;
    }

    public boolean undo(UUID adminId) {
        return undoEntry(adminId) != null;
    }

    public List<HistoryEntry> undoMany(UUID adminId, int count) {
        int lim = Math.max(1, Math.min(MAX_BATCH_STEPS, count));
        List<HistoryEntry> out = new ArrayList<>();
        for (int i = 0; i < lim; i++) {
            HistoryEntry e = undoEntry(adminId);
            if (e == null) break;
            out.add(e);
        }
        return out;
    }

    public HistoryEntry redoEntry(UUID adminId) {
        Session s = get(adminId);
        if (s == null || s.redoStack.isEmpty()) return null;
        HistoryEntry entry = s.redoStack.removeLast();
        if (entry.type == ActionType.BLOCK_CHANGE) {
            s.pendingBlockChanges++;
        } else {
            s.applySnapshot(entry.after);
        }
        s.undoStack.addLast(entry);
        deselectAll(adminId);
        s.refreshDirty();
        s.exitWarned = false;
        s.revertWarned = false;
        s.lastAction = "\u21aa Rehecho: " + entry.description + " | Undo: " + s.undoStack.size() + " \u00b7 Redo: " + s.redoStack.size();
        return entry;
    }

    public boolean redo(UUID adminId) {
        return redoEntry(adminId) != null;
    }

    public List<HistoryEntry> redoMany(UUID adminId, int count) {
        int lim = Math.max(1, Math.min(MAX_BATCH_STEPS, count));
        List<HistoryEntry> out = new ArrayList<>();
        for (int i = 0; i < lim; i++) {
            HistoryEntry e = redoEntry(adminId);
            if (e == null) break;
            out.add(e);
        }
        return out;
    }

    public boolean needsRevertConfirm(UUID adminId, long nowMs) {
        Session s = get(adminId);
        if (s == null) return true;
        if (s.revertWarned && (nowMs - s.revertWarnedAtMs) <= CONFIRM_WINDOW_MS) {
            s.revertWarned = false;
            return false;
        }
        s.revertWarned = true;
        s.revertWarnedAtMs = nowMs;
        return true;
    }

    public boolean needsExitConfirm(UUID adminId, long nowMs, boolean sneaking) {
        Session s = get(adminId);
        if (s == null || !s.dirty || sneaking) return false;
        if (s.exitWarned && (nowMs - s.exitWarnedAtMs) <= CONFIRM_WINDOW_MS) {
            s.exitWarned = false;
            return false;
        }
        s.exitWarned = true;
        s.exitWarnedAtMs = nowMs;
        return true;
    }

    /**
     * Reverts all unsaved layout & block edits back to savedSnapshot.
     * Returns the list of BlockDeltas to revert in REVERSE application order.
     */
    public List<BlockDelta> revert(UUID adminId) {
        List<BlockDelta> blocksToRevert = new ArrayList<>();
        Session s = get(adminId);
        if (s == null) return blocksToRevert;
        // Collect pending BLOCK_CHANGE entries in reverse chronological order
        List<HistoryEntry> rev = new ArrayList<>(s.undoStack);
        for (int i = rev.size() - 1; i >= 0; i--) {
            HistoryEntry e = rev.get(i);
            if (e.type == ActionType.BLOCK_CHANGE && e.blockDelta != null) {
                blocksToRevert.add(e.blockDelta.reversed());
            }
        }
        if (s.savedSnapshot != null) s.applySnapshot(s.savedSnapshot);
        s.undoStack.clear();
        s.redoStack.clear();
        s.pendingBlockChanges = 0;
        s.dirtyBlocks = false;
        s.dirty = false;
        s.exitWarned = false;
        s.revertWarned = false;
        deselectAll(adminId);
        s.lastAction = "Revertido al último guardado (" + blocksToRevert.size() + " bloques restaurados)";
        return blocksToRevert;
    }

    /** Marks current state as saved, updates savedSnapshot, and clears unsaved block tracking. */
    public void markSaved(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return;
        s.savedSnapshot = s.snapshotNow();
        s.pendingBlockChanges = 0;
        s.dirtyBlocks = false;
        s.dirty = false;
        s.exitWarned = false;
        s.revertWarned = false;
        deselectAll(adminId);
        s.lastAction = "Cambios guardados y validados";
    }

    public List<String> historyLines(UUID adminId, int maxItems) {
        List<String> lines = new ArrayList<>();
        Session s = get(adminId);
        if (s == null) {
            lines.add("\u00a7cNo est\u00e1s editando ninguna arena.");
            return lines;
        }
        lines.add("\u00a76=== Historial de Editor: \u00a7e" + s.arenaId + " \u00a76===");
        int lim = Math.max(1, maxItems);
        List<HistoryEntry> all = new ArrayList<>(s.undoStack);
        if (all.isEmpty()) {
            lines.add("\u00a77(Sin acciones registradas para deshacer)");
        } else {
            int start = Math.max(0, all.size() - lim);
            int num = 1;
            for (int i = all.size() - 1; i >= start; i--) {
                HistoryEntry e = all.get(i);
                lines.add("\u00a7e" + num + ". \u00a7f" + e.description + " \u00a78(" + e.type.name() + ")");
                num++;
            }
        }
        lines.add("\u00a77Undo: \u00a7e" + s.undoStack.size() + " \u00a78| \u00a77Redo: \u00a7b" + s.redoStack.size()
                + " \u00a78| \u00a77Bloques pendientes: \u00a7" + (s.pendingBlockChanges > 0 ? "e" : "a") + s.pendingBlockChanges
                + " \u00a78| \u00a77Sin guardar: \u00a7" + (s.dirty ? "eS\u00ed" : "aNO"));
        return lines;
    }

    public String nextUndoLabel(UUID adminId) {
        Session s = get(adminId);
        if (s == null || s.undoStack.isEmpty()) return "Nada";
        return s.undoStack.peekLast().description;
    }

    public String nextRedoLabel(UUID adminId) {
        Session s = get(adminId);
        if (s == null || s.redoStack.isEmpty()) return "Nada";
        return s.redoStack.peekLast().description;
    }

    /** Formats post-save chat output in the STRICT required order. */
    public static List<String> formatSaveMessages(SaveValidationReport r) {
        List<String> out = new ArrayList<>();
        if (r == null) {
            out.add("\u00a7c\u2716 Error interno al validar el guardado.");
            return out;
        }
        if (!r.saveOk || !r.activatedOk) {
            String cause = (r.errorCause == null || r.errorCause.trim().isEmpty()) ? "fallo desconocido" : r.errorCause.trim();
            out.add("\u00a7c\u2716 Error al guardar/iniciar " + r.arenaId + ": " + cause);
            return out;
        }
        // FIRST: unmistakable confirmation that map is saved and active
        out.add("\u00a7a\u00a7l\u2714 \u00a1" + r.arenaId + " GUARDADO Y EN FUNCIONAMIENTO!");
        out.add(r.exitToSpawn
                ? "\u00a77Te llev\u00e9 al spawn de BedWars; los cambios ya est\u00e1n activos en espera."
                : "\u00a77Ya est\u00e1 activo en espera (sigues en el editor).");
        // IMMEDIATELY BELOW: real disk + live validation block
        out.add("\u00a78\u2014 \u00a7fValidaci\u00f3n post-guardado:");
        out.add("\u00a7a\u2714 \u00a77Disco (YAML re-le\u00eddo): \u00a7fOK \u00a78(" + r.yamlBytes + " B, " + r.yamlMtime + ")");
        if (r.dirtyBlocksSynced) {
            out.add((r.templateSynced ? "\u00a7a\u2714" : "\u00a7e\u26a0") + " \u00a77Plantilla de bloques: \u00a7f" + (r.templateSynced ? "Sincronizada" : "Error al sincronizar"));
        } else {
            out.add("\u00a7a\u2714 \u00a77Plantilla de bloques: \u00a7fSin cambios de bloques");
        }
        out.add("\u00a7a\u2714 \u00a77Estado en vivo: \u00a7e" + r.liveState
                + " \u00a78| \u00a7fAbierta: \u00a7" + (r.published ? "aS\u00ed" : "eNo")
                + " \u00a78| \u00a7fEditing: \u00a7" + (r.editingActive ? "cON" : "aOFF"));
        if (r.chestsExpected > 0 || r.endersExpected > 0) {
            boolean chOk = r.chestsActual == r.chestsExpected && r.endersActual == r.endersExpected;
            out.add((chOk ? "\u00a7a\u2714" : "\u00a7e\u26a0") + " \u00a77Cofres: \u00a7f" + r.chestsActual + "/" + r.chestsExpected
                    + " \u00a78| \u00a7fEnderChests: \u00a7f" + r.endersActual + "/" + r.endersExpected);
        }
        boolean countsOk = r.npcsActual == r.npcsExpected && r.diamondsActual == r.diamondsExpected && r.emeraldsActual == r.emeraldsExpected;
        out.add((countsOk ? "\u00a7a\u2714" : "\u00a7e\u26a0") + " \u00a77NPCs vivos: \u00a7f" + r.npcsActual + "/" + r.npcsExpected
                + " \u00a78| \u00a7fDiamantes: \u00a7f" + r.diamondsActual + "/" + r.diamondsExpected
                + " \u00a78| \u00a7fEsmeraldas: \u00a7f" + r.emeraldsActual + "/" + r.emeraldsExpected);
        boolean holosOk = r.holosActual == r.holosExpected && r.holosDuplicate == 0;
        out.add((holosOk ? "\u00a7a\u2714" : "\u00a7e\u26a0") + " \u00a77Hologramas: \u00a7f" + r.holosActual + "/" + r.holosExpected
                + " \u00a78(" + r.holosDuplicate + " duplicados)");
        if (r.dedupedDiamonds > 0 || r.dedupedEmeralds > 0) {
            out.add("\u00a7a\u2714 \u00a77Normalizados: \u00a7f" + r.dedupedDiamonds + " diam. \u00a78/ \u00a7f" + r.dedupedEmeralds + " esm. duplicados");
        }
        for (String w : r.warnings) {
            out.add("\u00a7e\u26a0 " + w);
        }
        return out;
    }

    public Session exit(UUID adminId) {
        Session s = activeByAdmin.remove(adminId);
        if (s != null) {
            lockByArena.remove(s.arenaId.toLowerCase(Locale.ROOT));
        }
        return s;
    }

    public void clearAll() {
        activeByAdmin.clear();
        lockByArena.clear();
    }

    /** Writes YAML content atomically via sibling .tmp file and move. */
    public static void writeAtomic(Path target, String content) throws IOException {
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
        Files.write(tmp, content.getBytes(StandardCharsets.UTF_8));
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public static String[] hotbarLabelAndLore(int slot) {
        return hotbarLabelAndLore(slot, null);
    }

    public static String[] hotbarLabelAndLore(int slot, Session s) {
        switch (slot) {
            case 0: return new String[]{"\u00a7e\u2726 Selector / Mover / Quitar NPC", "\u00a77Der. NPC: seleccionar | Piso: mover | Shift+der.: quitar"};
            case 1: return new String[]{"\u00a7a+ A\u00f1adir NPC", "\u00a77Shift/Izq: alternar tipo | Clic der.: colocar"};
            case 2: {
                boolean ec = s != null && s.addChestTypeEnder;
                return new String[]{
                        ec ? "\u00a7d\u2726 Ender Chest (Equipo)" : "\u00a76\u2726 Cofre Normal (Equipo)",
                        "\u00a77Izq: alternar tipo | Der.: poner/mover | Shift+der.: quitar"
                };
            }
            case 3: return new String[]{"\u00b7 \u00a7bGen. Diamante", "\u00a77Clic der.: poner/mover | Shift+der.: quitar"};
            case 4: return new String[]{"\u00b7 \u00a7aGen. Esmeralda", "\u00a77Clic der.: poner/mover | Shift+der.: quitar"};
            case 5: {
                String u = (s == null || s.undoStack.isEmpty()) ? "Nada" : s.undoStack.peekLast().description;
                String r = (s == null || s.redoStack.isEmpty()) ? "Nada" : s.redoStack.peekLast().description;
                int uc = s == null ? 0 : s.undoStack.size();
                int rc = s == null ? 0 : s.redoStack.size();
                return new String[]{
                        "\u00a76\u21a9 Deshacer / Rehacer",
                        "\u00a77Clic: deshacer \u00a78(" + uc + ") \u00a7f" + u + " \u00a78| \u00a77Shift+der.: rehacer \u00a78(" + rc + ") \u00a7f" + r
                };
            }
            case 6: return new String[]{"\u00a7d\u25c9 Vista y Utilidades", "\u00a77Clic der.: marcadores/bloques | Shift+der.: realinear holos"};
            case 7: return new String[]{"\u00a7a\u2714 Guardar, Spawn y Abrir", "\u00a77Clic der.: Guardar, ir al spawn y abrir | Shift+der.: Guardar y seguir aqu\u00ed"};
            default: return new String[]{"\u00a7c\u2718 Salir del Editor", "\u00a77Shift+der. o doble clic para descartar cambios"};
        }
    }
}

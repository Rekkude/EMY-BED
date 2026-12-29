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
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java session manager and undo stack for the simple 9-slot in-game /bed editor.
 * Zero Bukkit dependencies so full edit/move/add/remove/undo/atomic-save flows are unit-tested.
 */
public final class MapEditorSession {
    public static final int MAX_UNDO = 40;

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
    }

    private static final class Snapshot {
        final List<NpcPoint> npcs;
        final List<GenPoint> diamonds;
        final List<GenPoint> emeralds;

        Snapshot(List<NpcPoint> npcs, List<GenPoint> diamonds, List<GenPoint> emeralds) {
            this.npcs = copyNpcs(npcs);
            this.diamonds = copyGens(diamonds);
            this.emeralds = copyGens(emeralds);
        }
    }

    public static final class Session {
        public final UUID adminId;
        public final String arenaId;
        public final List<NpcPoint> npcs;
        public final List<GenPoint> diamonds;
        public final List<GenPoint> emeralds;
        public final Deque<Snapshot> undoStack = new ArrayDeque<>();
        public int selectedNpc = -1;
        public int selectedDiamond = -1;
        public int selectedEmerald = -1;
        public NpcType addNpcType = NpcType.SHOP;
        public boolean markersVisible = true;
        public boolean dirty = false;
        public boolean exitWarned = false;
        public String lastAction = "Editor abierto";

        Session(UUID adminId, String arenaId, List<NpcPoint> npcs, List<GenPoint> diamonds, List<GenPoint> emeralds) {
            this.adminId = adminId;
            this.arenaId = arenaId;
            this.npcs = copyNpcs(npcs);
            this.diamonds = copyGens(diamonds);
            this.emeralds = copyGens(emeralds);
        }

        void pushUndo() {
            if (undoStack.size() >= MAX_UNDO) undoStack.removeFirst();
            undoStack.addLast(new Snapshot(npcs, diamonds, emeralds));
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

    public Session enter(UUID adminId, String arenaId, List<NpcPoint> npcs, List<GenPoint> diamonds, List<GenPoint> emeralds) {
        if (adminId == null || arenaId == null || arenaId.isEmpty()) return null;
        String key = arenaId.toLowerCase();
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
        return arenaId != null && lockByArena.containsKey(arenaId.toLowerCase());
    }

    public void deselectAll(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return;
        s.selectedNpc = -1;
        s.selectedDiamond = -1;
        s.selectedEmerald = -1;
    }

    public boolean selectNpc(UUID adminId, int index) {
        Session s = get(adminId);
        if (s == null || index < 0 || index >= s.npcs.size()) return false;
        deselectAll(adminId);
        s.selectedNpc = index;
        NpcPoint p = s.npcs.get(index);
        s.lastAction = "NPC seleccionado: " + p.type.label + (p.team >= 0 ? " (Eq. " + (p.team + 1) + ")" : "");
        return true;
    }

    public boolean moveSelectedNpc(UUID adminId, int bx, int by, int bz, float yaw) {
        Session s = get(adminId);
        if (s == null || s.selectedNpc < 0 || s.selectedNpc >= s.npcs.size()) return false;
        s.pushUndo();
        NpcPoint p = s.npcs.get(s.selectedNpc);
        p.x = HologramLayout.centerCoord(bx);
        p.y = by;
        p.z = HologramLayout.centerCoord(bz);
        p.yaw = yaw;
        s.dirty = true;
        s.exitWarned = false;
        s.lastAction = "NPC movido: " + p.type.label + " -> (" + bx + ", " + by + ", " + bz + ")";
        return true;
    }

    public NpcPoint addNpc(UUID adminId, NpcType type, int team, int bx, int by, int bz, float yaw) {
        Session s = get(adminId);
        if (s == null || type == null) return null;
        s.pushUndo();
        NpcPoint p = new NpcPoint(type, team, HologramLayout.centerCoord(bx), by, HologramLayout.centerCoord(bz), yaw);
        s.npcs.add(p);
        s.dirty = true;
        s.exitWarned = false;
        s.lastAction = "NPC añadido: " + type.label + " en (" + bx + ", " + by + ", " + bz + ")";
        return p;
    }

    public boolean removeNpc(UUID adminId, int index) {
        Session s = get(adminId);
        if (s == null || index < 0 || index >= s.npcs.size()) return false;
        s.pushUndo();
        NpcPoint rem = s.npcs.remove(index);
        s.selectedNpc = -1;
        s.dirty = true;
        s.exitWarned = false;
        s.lastAction = "NPC eliminado: " + rem.type.label;
        return true;
    }

    public String placeOrSelectGen(UUID adminId, boolean emerald, int bx, int by, int bz) {
        Session s = get(adminId);
        if (s == null) return "Sin sesión";
        List<GenPoint> list = emerald ? s.emeralds : s.diamonds;
        int sel = emerald ? s.selectedEmerald : s.selectedDiamond;
        String label = emerald ? "Esmeralda" : "Diamante";
        // If clicking near an existing gen when nothing selected, select it for move
        if (sel < 0) {
            for (int i = 0; i < list.size(); i++) {
                GenPoint g = list.get(i);
                int dx = g.x - bx, dy = g.y - by, dz = g.z - bz;
                if (dx * dx + dy * dy + dz * dz <= 4) {
                    deselectAll(adminId);
                    if (emerald) s.selectedEmerald = i; else s.selectedDiamond = i;
                    s.lastAction = "Gen " + label + " seleccionado #" + (i + 1) + " (clic en piso para mover)";
                    return s.lastAction;
                }
            }
            s.pushUndo();
            list.add(new GenPoint(bx, by, bz));
            s.dirty = true;
            s.exitWarned = false;
            s.lastAction = "Gen " + label + " añadido en (" + bx + ", " + by + ", " + bz + ") · " + HologramLayout.formatHeightSummary(by);
            return s.lastAction;
        }
        // Move selected gen
        if (sel < list.size()) {
            s.pushUndo();
            GenPoint g = list.get(sel);
            g.x = bx; g.y = by; g.z = bz;
            deselectAll(adminId);
            s.dirty = true;
            s.exitWarned = false;
            s.lastAction = "Gen " + label + " movido a (" + bx + ", " + by + ", " + bz + ") · " + HologramLayout.formatHeightSummary(by);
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
        s.pushUndo();
        GenPoint rem = list.remove(best);
        deselectAll(adminId);
        s.dirty = true;
        s.exitWarned = false;
        s.lastAction = "Gen " + (emerald ? "Esmeralda" : "Diamante") + " quitado de (" + rem.x + ", " + rem.y + ", " + rem.z + ")";
        return true;
    }

    public boolean undo(UUID adminId) {
        Session s = get(adminId);
        if (s == null || s.undoStack.isEmpty()) return false;
        Snapshot snap = s.undoStack.removeLast();
        s.npcs.clear(); s.npcs.addAll(snap.npcs);
        s.diamonds.clear(); s.diamonds.addAll(snap.diamonds);
        s.emeralds.clear(); s.emeralds.addAll(snap.emeralds);
        deselectAll(adminId);
        s.dirty = !s.undoStack.isEmpty();
        s.lastAction = "Acción deshecha (undo restante: " + s.undoStack.size() + ")";
        return true;
    }

    public void markSaved(UUID adminId) {
        Session s = get(adminId);
        if (s == null) return;
        s.dirty = false;
        s.exitWarned = false;
        s.lastAction = "Cambios guardados en YAML";
    }

    public Session exit(UUID adminId) {
        Session s = activeByAdmin.remove(adminId);
        if (s != null) {
            lockByArena.remove(s.arenaId.toLowerCase());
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
        switch (slot) {
            case 0: return new String[]{"\u00a7e\u2726 Selector / Mover NPC", "\u00a77Clic der. NPC: seleccionar | Clic piso: mover"};
            case 1: return new String[]{"\u00a7a+ A\u00f1adir NPC", "\u00a77Shift/Izq: alternar tipo | Clic der.: colocar"};
            case 2: return new String[]{"\u00a7c\u2716 Quitar NPC", "\u00a77Shift + Clic der. sobre NPC para borrar"};
            case 3: return new String[]{"\u00b7 \u00a7bGen. Diamante", "\u00a77Clic der.: poner/mover | Shift+der.: quitar"};
            case 4: return new String[]{"\u00b7 \u00a7aGen. Esmeralda", "\u00a77Clic der.: poner/mover | Shift+der.: quitar"};
            case 5: return new String[]{"\u00a76\u2699 Re-alinear Hologramas", "\u00a77Clic der.: recalcula alturas y muestra conteo"};
            case 6: return new String[]{"\u00a7d\u25c9 Marcadores ON/OFF", "\u00a77Alterna part\u00edculas gu\u00eda y edici\u00f3n de bloques"};
            case 7: return new String[]{"\u00a7a\u2714 Guardar Cambios", "\u00a77Guardado at\u00f3mico en YAML + valida arena"};
            default: return new String[]{"\u00a7c\u2718 Salir del Editor", "\u00a77Shift+der. para salir sin guardar"};
        }
    }
}

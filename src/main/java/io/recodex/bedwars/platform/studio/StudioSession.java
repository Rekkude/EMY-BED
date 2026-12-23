package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Isolated per-administrator state for EMY STUDIO PRO live editing (MIT Clean-Room).
 * Tracks active arena, team, tool, reversible undo/redo history (<= 25 steps),
 * dirty flag, and opaque player restoration snapshot for PlayerQuitEvent / onDisable.
 */
public final class StudioSession {
    public static final int MAX_HISTORY_STEPS = 25;

    public enum Tool {
        TEAMS("Equipos"),
        GENERATORS("Generadores"),
        PRELOBBY("Prelobby y Limites"),
        AUTODETECT("Auto-Detectar"),
        CAMERA("Camaras"),
        UNDO("Deshacer/Rehacer"),
        CHECKLIST("Checklist"),
        EXIT("Guardar y Salir");

        public final String label;
        Tool(String label) { this.label = label; }
    }

    public enum SubTool {
        SPAWN("Spawn"),
        BED("Cama"),
        SHOP("NPC Tienda"),
        UPGRADES("NPC Mejoras"),
        FORGE("Forja de Isla"),
        TEAM_CHEST("Cofre de Equipo"),
        ENDER_CHEST("Ender Chest"),
        DIAMOND("Gen. Diamante"),
        EMERALD("Gen. Esmeralda");

        public final String label;
        SubTool(String label) { this.label = label; }
    }

    private final UUID owner;
    private final String arenaId;
    private int activeTeam;
    private Tool activeTool = Tool.TEAMS;
    private SubTool subTool = SubTool.SPAWN;
    private StudioCameraEditor.Track activeTrack = StudioCameraEditor.Track.INTRO;
    private boolean dirty;
    private Object savedPlayerState;
    private final Deque<StudioArenaState> undoStack = new ArrayDeque<>();
    private final Deque<StudioArenaState> redoStack = new ArrayDeque<>();
    private StudioArenaState currentState;
    private StudioAutoDetector.DetectionProposal pendingProposal;

    public StudioSession(UUID owner, String arenaId, StudioArenaState initialState, Object savedPlayerState) {
        this.owner = Objects.requireNonNull(owner, "owner");
        if (arenaId == null || !arenaId.matches("[a-z0-9][a-z0-9_-]{0,23}")) {
            throw new IllegalArgumentException("Arena ID invalido: " + arenaId);
        }
        this.arenaId = arenaId;
        this.currentState = Objects.requireNonNull(initialState, "initialState").copy();
        this.savedPlayerState = savedPlayerState;
    }

    public UUID owner() { return owner; }
    public String arenaId() { return arenaId; }
    public int activeTeam() { return activeTeam; }
    public void setActiveTeam(int team) { this.activeTeam = Math.max(0, Math.min(7, team)); }
    public Tool activeTool() { return activeTool; }
    public void setActiveTool(Tool tool) { if (tool != null) this.activeTool = tool; }
    public SubTool subTool() { return subTool; }
    public void setSubTool(SubTool sub) { if (sub != null) this.subTool = sub; }
    public StudioCameraEditor.Track activeTrack() { return activeTrack; }
    public void setActiveTrack(StudioCameraEditor.Track track) { if (track != null) this.activeTrack = track; }
    public boolean isDirty() { return dirty; }
    public void markSaved() { this.dirty = false; }
    public Object savedPlayerState() { return savedPlayerState; }
    public void clearSavedPlayerState() { this.savedPlayerState = null; }
    public StudioArenaState state() { return currentState; }
    public StudioAutoDetector.DetectionProposal pendingProposal() { return pendingProposal; }
    public void setPendingProposal(StudioAutoDetector.DetectionProposal proposal) { this.pendingProposal = proposal; }

    /** Push current state to undoStack before applying a mutation. */
    public void checkpoint() {
        undoStack.push(currentState.copy());
        while (undoStack.size() > MAX_HISTORY_STEPS) {
            undoStack.removeLast();
        }
        redoStack.clear();
        dirty = true;
    }

    public boolean canUndo() { return !undoStack.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }
    public int undoCount() { return undoStack.size(); }
    public int redoCount() { return redoStack.size(); }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        redoStack.push(currentState.copy());
        currentState = undoStack.pop();
        dirty = true;
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        undoStack.push(currentState.copy());
        currentState = redoStack.pop();
        dirty = true;
        return true;
    }

    /** Thread-safe (main-thread) registry locking one admin per arena. */
    public static final class Registry {
        private final Map<UUID, StudioSession> byOwner = new HashMap<>();
        private final Map<String, UUID> locks = new HashMap<>();

        public StudioSession open(UUID owner, String arenaId, StudioArenaState state, Object savedPlayerState) {
            Objects.requireNonNull(owner, "owner");
            UUID holder = locks.get(arenaId);
            if (holder != null && !holder.equals(owner)) {
                throw new IllegalStateException("Arena '" + arenaId + "' en edicion por otro administrador");
            }
            StudioSession prev = byOwner.get(owner);
            StudioSession created = new StudioSession(owner, arenaId, state,
                    prev != null ? prev.savedPlayerState() : savedPlayerState);
            if (prev != null) {
                locks.remove(prev.arenaId(), owner);
            }
            byOwner.put(owner, created);
            locks.put(arenaId, owner);
            return created;
        }

        public StudioSession get(UUID owner) { return byOwner.get(owner); }
        public boolean isEditing(UUID owner) { return byOwner.containsKey(owner); }
        public boolean isLocked(String arenaId) { return locks.containsKey(arenaId); }
        public boolean isEmpty() { return byOwner.isEmpty(); }
        public int size() { return byOwner.size(); }
        public Collection<StudioSession> all() { return Collections.unmodifiableCollection(new ArrayList<>(byOwner.values())); }

        public StudioSession close(UUID owner) {
            StudioSession removed = byOwner.remove(owner);
            if (removed != null) locks.remove(removed.arenaId(), owner);
            return removed;
        }

        /** Remove and return all active sessions (used in onDisable for safe restoration). */
        public List<StudioSession> drainAll() {
            List<StudioSession> drained = new ArrayList<>(byOwner.values());
            byOwner.clear();
            locks.clear();
            return drained;
        }
    }
}

package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Per-administrator Arena Studio editing session with conflict locking.
 * Prevents two editors from mutating the same arena simultaneously.
 */
public final class EditorSession {
    private final UUID owner;
    private final String arenaId;
    private RegionSelection selection = new RegionSelection(null, null);
    private EditHistory<ArenaBlueprint> history;
    private StudioPreview.Diff pendingPreview;

    public EditorSession(UUID owner, String arenaId) {
        this.owner = Objects.requireNonNull(owner, "owner");
        if (arenaId == null || !arenaId.matches("[a-z0-9][a-z0-9_-]{0,23}")) {
            throw new IllegalArgumentException("Arena ID invalido: " + arenaId);
        }
        this.arenaId = arenaId;
    }

    public UUID owner() { return owner; }
    public String arenaId() { return arenaId; }
    public RegionSelection selection() { return selection; }
    public void setPos1(Vec3i p) { selection = selection.withPos1(p); }
    public void setPos2(Vec3i p) { selection = selection.withPos2(p); }
    public void clearSelection() { selection = new RegionSelection(null, null); }

    public EditHistory<ArenaBlueprint> history() { return history; }
    public void attachBlueprint(ArenaBlueprint bp, int maxHistory) {
        this.history = new EditHistory<>(Objects.requireNonNull(bp, "bp"), maxHistory);
        this.pendingPreview = null;
    }

    public StudioPreview.Diff pendingPreview() { return pendingPreview; }
    public void setPendingPreview(StudioPreview.Diff diff) { this.pendingPreview = diff; }
    public void clearPreview() { this.pendingPreview = null; }

    /** Thread-safe (main-thread) registry enforcing one active editor per arena. */
    public static final class Registry {
        private final Map<UUID, EditorSession> byOwner = new HashMap<>();
        private final Map<String, UUID> locksByArena = new HashMap<>();

        public EditorSession acquire(UUID owner, String arenaId) {
            Objects.requireNonNull(owner, "owner");
            UUID currentLock = locksByArena.get(arenaId);
            if (currentLock != null && !currentLock.equals(owner)) {
                throw new IllegalStateException("Arena '" + arenaId + "' bloqueada por otro editor");
            }
            EditorSession existing = byOwner.get(owner);
            if (existing != null && existing.arenaId().equals(arenaId)) {
                return existing;
            }
            // Construct and validate the new session BEFORE releasing any existing lock (transactional switch).
            EditorSession created = new EditorSession(owner, arenaId);
            if (existing != null) {
                locksByArena.remove(existing.arenaId(), owner);
            }
            byOwner.put(owner, created);
            locksByArena.put(arenaId, owner);
            return created;
        }

        public EditorSession get(UUID owner) {
            return byOwner.get(owner);
        }

        public boolean isLockedByOther(UUID owner, String arenaId) {
            UUID lock = locksByArena.get(arenaId);
            return lock != null && !lock.equals(owner);
        }

        public void release(UUID owner) {
            EditorSession removed = byOwner.remove(owner);
            if (removed != null) {
                locksByArena.remove(removed.arenaId(), owner);
            }
        }

        public int activeCount() {
            return byOwner.size();
        }
    }
}

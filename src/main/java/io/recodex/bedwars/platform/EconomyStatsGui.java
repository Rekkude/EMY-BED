package io.recodex.bedwars.platform;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java model, security gate (isSuperOp), draft editor, and audit formatter
 * for the unified Economy & Stats GUI (/bed gestion) and Critical OP Editor.
 * Zero Bukkit dependencies: 1.8.8 (<= 32 char titles), 1.21.4, and Bedrock/Geyser safe.
 */
public final class EconomyStatsGui {
    public static final int MAX_TITLE_LEN_1_8 = 32;
    public static final long DOUBLE_CLICK_COOLDOWN_MS = 200L;
    public static final long MAX_STAT_VALUE = 999_999_999L;

    public static final String TITLE_HOME = safeTitle("\u00a78EMY \u2022 Econom\u00eda y Stats");
    public static final String TITLE_MATCH_GOLD = safeTitle("\u00a76EMY \u2022 Oro de Partida");
    public static final String TITLE_CRITICAL_OP = safeTitle("\u00a74\u00a7lOP \u2022 Editar Stats");
    public static final String TITLE_CONFIRM = safeTitle("\u00a7cOP \u2022 Confirmar cambio");

    public static final DateTimeFormatter AUDIT_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public enum Screen {
        HOME,
        PLAYER,
        MATCH_GOLD,
        CRITICAL_OP,
        CONFIRM
    }

    public enum StatField {
        WINS("Victorias"),
        KILLS("Eliminaciones"),
        COINS("Monedas");

        public final String label;

        StatField(String label) {
            this.label = label;
        }
    }

    public static final class Session {
        public Screen screen = Screen.HOME;
        public UUID targetId = null;
        public String targetName = "";
        public StatField activeField = StatField.WINS;
        public long currentValue = 0L;
        public long draftValue = 0L;
        public long lastClickMs = 0L;
        public boolean awaitingConfirm = false;
    }

    private final Map<UUID, Session> sessions = new HashMap<>();

    public static String safeTitle(String title) {
        if (title == null) return "EMY Stats";
        return title.length() <= MAX_TITLE_LEN_1_8 ? title : title.substring(0, MAX_TITLE_LEN_1_8);
    }

    public static String playerTitle(String playerName) {
        String safe = (playerName == null || playerName.isEmpty()) ? "Jugador" : playerName;
        if (safe.length() > 14) safe = safe.substring(0, 14);
        return safeTitle("\u00a78EMY \u2022 " + safe);
    }

    /**
     * Strict Super-OP gate:
     * - Console is always allowed.
     * - Players MUST be OP (never granted via emybed.admin / emybed.staff / '*').
     * - If security.owner-uuids is non-empty, the player's UUID must also be listed.
     */
    public static boolean isSuperOp(boolean isConsole, boolean isOp, UUID playerId, Set<UUID> ownerUuids) {
        if (isConsole) return true;
        if (!isOp || playerId == null) return false;
        if (ownerUuids != null && !ownerUuids.isEmpty()) {
            return ownerUuids.contains(playerId);
        }
        return true;
    }

    public static Set<UUID> parseOwnerUuids(Collection<String> raw) {
        Set<UUID> out = new HashSet<>();
        if (raw == null) return out;
        for (String s : raw) {
            if (s == null || s.trim().isEmpty()) continue;
            try {
                out.add(UUID.fromString(s.trim()));
            } catch (IllegalArgumentException ignored) {}
        }
        return out;
    }

    public static long clampStat(long value) {
        if (value < 0L) return 0L;
        return Math.min(MAX_STAT_VALUE, value);
    }

    public static long safeAdd(long current, long delta) {
        long res;
        try {
            res = Math.addExact(current, delta);
        } catch (ArithmeticException overflow) {
            res = delta > 0 ? MAX_STAT_VALUE : 0L;
        }
        return clampStat(res);
    }

    public static int[] homeSlots() {
        return new int[]{4, 10, 12, 14, 16, 18, 22, 26};
    }

    public static int[] playerSlots() {
        return new int[]{4, 11, 13, 15, 18, 22, 26};
    }

    public static int[] matchGoldSlots() {
        return new int[]{4, 10, 11, 12, 13, 14, 15, 16, 18, 20, 21, 24, 26};
    }

    public static int[] criticalOpSlots() {
        return new int[]{4, 11, 13, 15, 18, 19, 20, 22, 24, 25, 26, 27, 29, 31, 33, 35};
    }

    public static int[] confirmSlots() {
        return new int[]{4, 11, 15};
    }

    public static boolean allSlotsUnique(int[] slots) {
        if (slots == null) return true;
        Set<Integer> seen = new HashSet<>();
        for (int s : slots) {
            if (!seen.add(s)) return false;
        }
        return true;
    }

    public static String formatAuditLine(String actor, String targetName, UUID targetId,
                                         String field, long before, long after, String origin) {
        String ts = LocalDateTime.now().format(AUDIT_TS);
        String tid = targetId == null ? "?" : targetId.toString();
        return ts + " | " + safe(actor) + " | " + safe(targetName) + "(" + tid + ") | "
            + safe(field) + " | " + before + " -> " + after + " | " + safe(origin);
    }

    private static String safe(String s) {
        return (s == null || s.trim().isEmpty()) ? "?" : s.replace('\n', ' ').replace('\r', ' ').trim();
    }

    public Session session(UUID id) {
        return sessions.computeIfAbsent(id, k -> new Session());
    }

    public boolean allowClick(UUID id, long nowMs) {
        if (id == null) return false;
        Session s = session(id);
        if ((nowMs - s.lastClickMs) < DOUBLE_CLICK_COOLDOWN_MS) return false;
        s.lastClickMs = nowMs;
        return true;
    }

    public void startDraft(UUID actorId, UUID targetId, String targetName, StatField field, long currentVal) {
        Session s = session(actorId);
        s.targetId = targetId;
        s.targetName = targetName == null ? "" : targetName;
        s.activeField = field == null ? StatField.WINS : field;
        s.currentValue = clampStat(currentVal);
        s.draftValue = s.currentValue;
        s.awaitingConfirm = false;
        s.screen = Screen.CRITICAL_OP;
    }

    public long stepDraft(UUID actorId, long delta) {
        Session s = session(actorId);
        s.draftValue = safeAdd(s.draftValue, delta);
        return s.draftValue;
    }

    public void discardDraft(UUID actorId) {
        Session s = session(actorId);
        s.draftValue = s.currentValue;
        s.awaitingConfirm = false;
    }

    public void requestConfirm(UUID actorId) {
        Session s = session(actorId);
        s.awaitingConfirm = true;
        s.screen = Screen.CONFIRM;
    }

    public boolean hasSession(UUID id) {
        return id != null && sessions.containsKey(id);
    }

    public void clearPlayer(UUID id) {
        if (id != null) sessions.remove(id);
    }

    public void clearAll() {
        sessions.clear();
    }
}

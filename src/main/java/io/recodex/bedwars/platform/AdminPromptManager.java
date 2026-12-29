package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java manager for typed chat prompts triggered from /bed admin GUIs.
 * Zero Bukkit dependencies for deterministic testing.
 */
public final class AdminPromptManager {
    public static final long DEFAULT_TIMEOUT_MS = 30_000L;
    public static final long HIGH_VALUE_CONFIRM_THRESHOLD = 50_000L;

    public enum PromptKind {
        ECONOMY_PARAM,
        PLAYER_COINS_DELTA,
        PLAYER_COINS_SET,
        PLAYER_STAT_SET,
        SEARCH_PLAYER,
        SEARCH_AUDIT,
        BALLOON_PRICE
    }

    public static final class Prompt {
        public final UUID adminId;
        public final PromptKind kind;
        public final String targetKey;
        public final UUID targetUuid;
        public final String targetName;
        public final long currentValue;
        public final long minValue;
        public final long maxValue;
        public final long expiresAtMs;
        public final String label;

        public Prompt(UUID adminId, PromptKind kind, String targetKey, UUID targetUuid, String targetName,
                      long currentValue, long minValue, long maxValue, long expiresAtMs, String label) {
            this.adminId = adminId;
            this.kind = kind;
            this.targetKey = targetKey == null ? "" : targetKey;
            this.targetUuid = targetUuid;
            this.targetName = targetName == null ? "" : targetName;
            this.currentValue = currentValue;
            this.minValue = minValue;
            this.maxValue = maxValue;
            this.expiresAtMs = expiresAtMs;
            this.label = label == null ? kind.name() : label;
        }

        public boolean isExpired(long nowMs) {
            return nowMs >= expiresAtMs;
        }
    }

    public static final class ParseResult {
        public final boolean ok;
        public final boolean cancelled;
        public final long value;
        public final String error;

        private ParseResult(boolean ok, boolean cancelled, long value, String error) {
            this.ok = ok;
            this.cancelled = cancelled;
            this.value = value;
            this.error = error;
        }

        public static ParseResult ok(long val) { return new ParseResult(true, false, val, null); }
        public static ParseResult cancelled() { return new ParseResult(false, true, 0L, null); }
        public static ParseResult error(String msg) { return new ParseResult(false, false, 0L, msg); }
    }

    private final Map<UUID, Prompt> pending = new HashMap<>();

    public void setPrompt(Prompt prompt) {
        if (prompt == null || prompt.adminId == null) return;
        pending.put(prompt.adminId, prompt);
    }

    public Prompt getActive(UUID adminId, long nowMs) {
        if (adminId == null) return null;
        Prompt p = pending.get(adminId);
        if (p == null) return null;
        if (p.isExpired(nowMs)) {
            pending.remove(adminId);
            return null;
        }
        return p;
    }

    public Prompt pop(UUID adminId, long nowMs) {
        Prompt p = getActive(adminId, nowMs);
        if (p != null) pending.remove(adminId);
        return p;
    }

    public void clearPlayer(UUID adminId) {
        if (adminId != null) pending.remove(adminId);
    }

    public void clearAll() {
        pending.clear();
    }

    public int activeCount() {
        return pending.size();
    }

    public static boolean isCancelWord(String raw) {
        if (raw == null) return false;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        return s.equals("cancelar") || s.equals("cancel") || s.equals("salir") || s.equals("exit");
    }

    /**
     * Parses typed numeric input supporting:
     * - "cancelar" / "cancel"
     * - "+N" / "-N" (delta from currentVal when allowDelta is true)
     * - "=N" (explicit exact value)
     * - "N" (plain non-negative integer; exact value unless deltaMode is true)
     * Safely prevents overflow and clamps/rejects out-of-range values.
     */
    public static ParseResult parseAmount(String raw, long currentVal, long minVal, long maxVal,
                                          boolean allowDelta, boolean plainIsDelta) {
        if (raw == null || raw.trim().isEmpty()) {
            return ParseResult.error("Valor vac\u00edo. Escribe un n\u00famero o 'cancelar'.");
        }
        String t = raw.trim().replace(",", "").replace("_", "");
        if (isCancelWord(t)) return ParseResult.cancelled();

        long next;
        try {
            if (t.startsWith("+")) {
                if (!allowDelta) return ParseResult.error("Usa un valor exacto sin '+'.");
                long delta = Long.parseLong(t.substring(1));
                if (delta < 0) return ParseResult.error("Formato inv\u00e1lido.");
                next = safeAdd(currentVal, delta);
            } else if (t.startsWith("-")) {
                if (!allowDelta) return ParseResult.error("No se permiten valores negativos.");
                long delta = Long.parseLong(t.substring(1));
                if (delta < 0) return ParseResult.error("Formato inv\u00e1lido.");
                next = safeAdd(currentVal, -delta);
            } else if (t.startsWith("=")) {
                next = Long.parseLong(t.substring(1));
            } else {
                long num = Long.parseLong(t);
                if (num < 0 && !allowDelta) return ParseResult.error("No se permiten valores negativos.");
                next = plainIsDelta ? safeAdd(currentVal, num) : num;
            }
        } catch (NumberFormatException ex) {
            return ParseResult.error("N\u00famero inv\u00e1lido o fuera de rango.");
        }

        if (next < minVal) {
            return ParseResult.error("El m\u00ednimo permitido es " + minVal + ".");
        }
        if (next > maxVal) {
            return ParseResult.error("El m\u00e1ximo permitido es " + maxVal + ".");
        }
        return ParseResult.ok(next);
    }

    public static boolean needsHighValueConfirm(long before, long after) {
        long delta = before > after ? (before - after) : (after - before);
        return delta >= HIGH_VALUE_CONFIRM_THRESHOLD || after >= HIGH_VALUE_CONFIRM_THRESHOLD;
    }

    private static long safeAdd(long base, long delta) {
        if (delta > 0 && base > Long.MAX_VALUE - delta) return Long.MAX_VALUE;
        if (delta < 0 && base < Long.MIN_VALUE - delta) return Long.MIN_VALUE;
        return base + delta;
    }
}

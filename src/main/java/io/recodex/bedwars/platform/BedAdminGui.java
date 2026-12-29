package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java model, layout, validation, and UUID-only session tracker for the unified /bed admin GUI.
 * Zero Bukkit dependencies: 1.8.8 (<= 32 char titles), 1.21.4, and Bedrock/Geyser friendly
 * (no shift-click or middle-click required; explicit -10 / -1 / [Val] / +1 / +10 steppers).
 */
public final class BedAdminGui {
    public static final int MAX_TITLE_LENGTH_1_8 = 32;
    public static final long DOUBLE_CLICK_COOLDOWN_MS = 200L;

    public static final int SLOT_MAIN_SUMMARY = 4;
    public static final int SLOT_MAIN_ARENAS = 10;
    public static final int SLOT_MAIN_LIVE = 11;
    public static final int SLOT_MAIN_RADIATION = 12;
    public static final int SLOT_MAIN_FRACTURE = 14;
    public static final int SLOT_MAIN_BLITZ = 15;
    public static final int SLOT_MAIN_SYSTEM = 16;
    public static final int SLOT_MAIN_RELOAD = 20;
    public static final int SLOT_MAIN_STATUS_CHAT = 22;
    public static final int SLOT_MAIN_CLOSE = 24;

    public static final int SLOT_BACK = 18;
    public static final int SLOT_SAVE = 22;
    public static final int SLOT_SUB_CLOSE = 26;

    public static final int SLOT_STEP_M10 = 10;
    public static final int SLOT_STEP_M1 = 11;
    public static final int SLOT_STEP_VALUE = 13;
    public static final int SLOT_STEP_P1 = 15;
    public static final int SLOT_STEP_P10 = 16;

    public static final int SLOT_CONFIRM_YES = 11;
    public static final int SLOT_CONFIRM_NO = 15;

    public enum Screen {
        MAIN("\u00a76EMY Admin \u00a78\u00b7 \u00a7fPanel"),
        ARENAS("\u00a76Admin \u00a78\u00b7 \u00a7eArenas"),
        LIVE("\u00a76Admin \u00a78\u00b7 \u00a7bEn Vivo"),
        RADIATION("\u00a76Admin \u00a78\u00b7 \u00a7cRadiaci\u00f3n"),
        FRACTURE("\u00a76Admin \u00a78\u00b7 \u00a7dFRACTURE"),
        BLITZ("\u00a76Admin \u00a78\u00b7 \u00a76BLITZ"),
        SYSTEM("\u00a76Admin \u00a78\u00b7 \u00a7aLobby"),
        CONFIRM("\u00a7cConfirmar acci\u00f3n");

        public final String rawTitle;

        Screen(String rawTitle) {
            this.rawTitle = safeTitle(rawTitle);
        }
    }

    public enum DestructiveAction {
        RESET_ARENA("Resetear arena"),
        END_MATCH("Terminar partida"),
        REBUILD_LOBBY("Reconstruir lobby"),
        EMPTY_POOL("Vaciar Pozo de La Banca"),
        DISABLE_LIVE_ARENA("Deshabilitar arena en uso");

        public final String label;

        DestructiveAction(String label) {
            this.label = label;
        }
    }

    public enum NumericParam {
        RAD_BASE_RADIUS(30, 180, (int) RadialRadiation.DEFAULT_BASE_RADIUS),
        RAD_MIN_RADIUS(12, 100, (int) RadialRadiation.DEFAULT_MIN_RADIUS),
        RAD_CEILING_OFFSET(10, 80, (int) RadialRadiation.DEFAULT_CEILING_OFFSET),
        RAD_GRACE_SEC(1, 15, RadialRadiation.DEFAULT_GRACE_SECONDS),
        RAD_BLITZ_TAX(1, 20, RadialRadiation.DEFAULT_BLITZ_GOLD_TAX),
        MIL_START_SEC(15, 180, BlitzMillionaire.START_DELAY_SEC),
        MIL_COOLDOWN_SEC(5, 120, BlitzMillionaire.RESELECTION_COOLDOWN_SEC),
        MIL_CYCLE_SEC(30, 300, BlitzMillionaire.CYCLE_SECONDS),
        MIL_GRACE_SEC(3, 30, BlitzMillionaire.GRACE_SECONDS),
        MIL_FRAGILITY_PCT(0, 50, 10),
        MIL_MAX_POT(30, 300, BlitzMillionaire.BASE_BOUNTY_GOLD * BlitzMillionaire.MAX_POT_MULT),
        MIL_SIEGE_BONUS(5, 50, BlitzMillionaire.SIEGE_BONUS_PER_CHARGE),
        MIL_DIVIDEND_MAX(5, 100, BlitzMillionaire.MAX_DIVIDEND_GOLD);

        public final int min;
        public final int max;
        public final int defaultValue;

        NumericParam(int min, int max, int defaultValue) {
            this.min = min;
            this.max = max;
            this.defaultValue = defaultValue;
        }
    }

    public static final class Session {
        public Screen screen = Screen.MAIN;
        public DestructiveAction pendingConfirm = null;
        public String targetArena = null;
        public int page = 0;
        public long lastClickMs = 0L;
    }

    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<NumericParam, Integer> values = new HashMap<>();
    private final Set<String> dirtyKeys = new HashSet<>();
    private boolean radiationClassic = true;
    private boolean radiationBlitz = true;
    private boolean radiationFracture = true;
    private boolean millionaireEnabled = true;

    public BedAdminGui() {
        for (NumericParam p : NumericParam.values()) {
            values.put(p, p.defaultValue);
        }
    }

    public static String safeTitle(String title) {
        if (title == null) return "EMY Admin";
        if (title.length() <= MAX_TITLE_LENGTH_1_8) return title;
        return title.substring(0, MAX_TITLE_LENGTH_1_8);
    }

    public static int[] mainInteractiveSlots() {
        return new int[]{
            SLOT_MAIN_SUMMARY,
            SLOT_MAIN_ARENAS, SLOT_MAIN_LIVE, SLOT_MAIN_RADIATION,
            SLOT_MAIN_FRACTURE, SLOT_MAIN_BLITZ, SLOT_MAIN_SYSTEM,
            SLOT_MAIN_RELOAD, SLOT_MAIN_STATUS_CHAT, SLOT_MAIN_CLOSE
        };
    }

    public static int[] stepperSlots() {
        return new int[]{
            SLOT_STEP_M10, SLOT_STEP_M1, SLOT_STEP_VALUE, SLOT_STEP_P1, SLOT_STEP_P10,
            SLOT_BACK, SLOT_SAVE, SLOT_SUB_CLOSE
        };
    }

    public static int[] confirmSlots() {
        return new int[]{SLOT_CONFIRM_YES, SLOT_CONFIRM_NO};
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

    public void open(UUID id, Screen screen) {
        if (id == null || screen == null) return;
        Session s = session(id);
        s.screen = screen;
        if (screen != Screen.CONFIRM) s.pendingConfirm = null;
    }

    public void requestConfirm(UUID id, DestructiveAction action, String arenaId) {
        if (id == null || action == null) return;
        Session s = session(id);
        s.pendingConfirm = action;
        s.targetArena = arenaId;
        s.screen = Screen.CONFIRM;
    }

    public DestructiveAction consumeConfirm(UUID id) {
        if (id == null) return null;
        Session s = sessions.get(id);
        if (s == null || s.screen != Screen.CONFIRM) return null;
        DestructiveAction act = s.pendingConfirm;
        s.pendingConfirm = null;
        s.screen = Screen.MAIN;
        return act;
    }

    public int getParam(NumericParam p) {
        return p == null ? 0 : values.getOrDefault(p, p.defaultValue);
    }

    public int stepParam(NumericParam p, int delta) {
        if (p == null) return 0;
        int cur = getParam(p);
        int next = Math.max(p.min, Math.min(p.max, cur + delta));
        if (p == NumericParam.RAD_MIN_RADIUS) {
            next = Math.min(next, getParam(NumericParam.RAD_BASE_RADIUS));
        } else if (p == NumericParam.RAD_BASE_RADIUS) {
            next = Math.max(next, getParam(NumericParam.RAD_MIN_RADIUS));
        }
        if (next != cur) {
            values.put(p, next);
            dirtyKeys.add(p.name());
        }
        return next;
    }

    public boolean isRadiationEnabled(RadialRadiation.Mode mode) {
        if (mode == null) return false;
        switch (mode) {
            case CLASSIC: return radiationClassic;
            case BLITZ: return radiationBlitz;
            case FRACTURE: return radiationFracture;
            default: return false;
        }
    }

    public boolean toggleRadiation(RadialRadiation.Mode mode) {
        if (mode == null) return false;
        dirtyKeys.add("RAD_" + mode.name());
        switch (mode) {
            case CLASSIC: radiationClassic = !radiationClassic; return radiationClassic;
            case BLITZ: radiationBlitz = !radiationBlitz; return radiationBlitz;
            case FRACTURE: radiationFracture = !radiationFracture; return radiationFracture;
            default: return false;
        }
    }

    public boolean isMillionaireEnabled() {
        return millionaireEnabled;
    }

    public boolean toggleMillionaire() {
        millionaireEnabled = !millionaireEnabled;
        dirtyKeys.add("MIL_ENABLED");
        return millionaireEnabled;
    }

    public boolean hasUnsavedChanges() {
        return !dirtyKeys.isEmpty();
    }

    public Set<String> dirtyKeys() {
        return Collections.unmodifiableSet(dirtyKeys);
    }

    public void markSaved() {
        dirtyKeys.clear();
    }

    public static Set<DestructiveAction> allDestructiveActions() {
        return EnumSet.allOf(DestructiveAction.class);
    }

    public void clearPlayer(UUID id) {
        if (id != null) sessions.remove(id);
    }

    public void clearAll() {
        sessions.clear();
    }

    public boolean hasSession(UUID id) {
        return id != null && sessions.containsKey(id);
    }

    public static boolean allSlotsUnique(int[] slots) {
        if (slots == null) return true;
        Set<Integer> seen = new HashSet<>();
        for (int s : slots) {
            if (!seen.add(s)) return false;
        }
        return true;
    }

    public static String unsavedBadge(boolean dirty) {
        return dirty ? " \u00a7e\u2022 Sin guardar" : "";
    }
}

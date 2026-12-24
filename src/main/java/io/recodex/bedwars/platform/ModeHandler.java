package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;

/**
 * Clean separation of shared core infrastructure vs. 3 independent mode specs:
 * CLASSIC (Bed), BLITZ (Nexus / Flow), and FRACTURE (Living Core).
 * Pure Java — zero Bukkit linkage so it stays 1.8.8-safe and directly unit-testable.
 */
public final class ModeHandler {
    public enum IntroBeat {
        MID_OVERVIEW,
        ISLAND_OBJECTIVE,
        SPAWN_DESCENT
    }

    public static final class Spec {
        public final Match.Mode mode;
        public final String displayName;
        public final String prelobbyBadge;
        public final String objectiveLabel;
        public final String defendPrompt;
        public final String setupPrompt;
        public final String introTitle;
        public final String introSubtitle1;
        public final String introSubtitle2;

        Spec(Match.Mode mode, String displayName, String prelobbyBadge, String objectiveLabel,
             String defendPrompt, String setupPrompt, String introTitle,
             String introSubtitle1, String introSubtitle2) {
            this.mode = mode;
            this.displayName = displayName;
            this.prelobbyBadge = prelobbyBadge;
            this.objectiveLabel = objectiveLabel;
            this.defendPrompt = defendPrompt;
            this.setupPrompt = setupPrompt;
            this.introTitle = introTitle;
            this.introSubtitle1 = introSubtitle1;
            this.introSubtitle2 = introSubtitle2;
        }
    }

    public static final Spec CLASSIC = new Spec(
            Match.Mode.CLASSIC,
            "Cl\u00e1sico",
            "Cl\u00e1sico \u00b7 Cama",
            "Cama",
            "\u2717 Ac\u00e9rcate a tu cama activa",
            "Marca la Cama de cada equipo",
            "\u00a7b\u00a7lCL\u00c1SICO",
            "\u00a7fProtege tu \u00a7eCama \u00a7fy destruye rivales",
            "\u00a77Reapareces con tu cama activa"
    );

    public static final Spec BLITZ = new Spec(
            Match.Mode.BLITZ,
            "Blitz",
            "Blitz \u00b7 Nexo",
            "Nexo (faro)",
            "\u2717 Ac\u00e9rcate a tu Nexo activo",
            "Marca el Nexo (faro) de cada equipo",
            "\u00a7e\u00a7lBLITZ",
            "\u00a7fProtege tu \u00a7bNexo (faro) \u00a7fy el flujo",
            "\u00a77Calma \u2192 Relevo \u2192 Ascenso \u2192 Ruptura"
    );

    public static final Spec FRACTURE = new Spec(
            Match.Mode.FRACTURE,
            "Fracture",
            "Fracture \u00b7 N\u00facleo",
            "N\u00facleo",
            "\u2717 Ac\u00e9rcate a tu n\u00facleo activo",
            "Marca el N\u00facleo de cada equipo",
            "\u00a7d\u00a7lFRACTURE",
            "\u00a7fControla el mapa y domina la partida",
            "\u00a77Elimina rivales para ganar"
    );

    private ModeHandler() {}

    public static Spec forMode(Match.Mode mode) {
        if (mode == Match.Mode.BLITZ) return BLITZ;
        if (mode == Match.Mode.FRACTURE) return FRACTURE;
        return CLASSIC;
    }

    /** Parses CLI/YAML mode name, safely defaulting to CLASSIC when omitted or unknown. */
    public static Match.Mode parseMode(String raw) {
        if (raw == null) return Match.Mode.CLASSIC;
        String k = raw.trim().toUpperCase();
        if ("BLITZ".equals(k)) return Match.Mode.BLITZ;
        if ("FRACTURE".equals(k)) return Match.Mode.FRACTURE;
        return Match.Mode.CLASSIC;
    }

    /** 3 deterministic cinematic beats scaled to durationSec (default 8.0s: 0-2.5, 2.5-5.5, 5.5-8.0). */
    public static IntroBeat beatAt(double elapsedSec, double durationSec) {
        double dur = Math.max(0.1, durationSec);
        double frac = elapsedSec / dur;
        if (frac < 2.5 / 8.0) return IntroBeat.MID_OVERVIEW;
        if (frac < 5.5 / 8.0) return IntroBeat.ISLAND_OBJECTIVE;
        return IntroBeat.SPAWN_DESCENT;
    }
}

package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java dedicated copy & notifications for BLITZ 2.0 "El Precio del Oro".
 * Contains zero references to classic generators, physical currencies, or "Cre:/Créditos".
 */
public final class BlitzMessages {
    private BlitzMessages() {}

    // On-start messages
    public static final String START_TITLE = "\u00a76\u00a7lBLITZ \u00b7 El Precio del Oro";
    public static final String START_SUBTITLE = "\u00a7eTu Oro es tu vida \u2022 Si llega a 0, mueres";
    public static final String START_CHAT = "\u00a76\u2726 \u00a7fProtege tu cama (3 cargas). En 30 s empieza el drenaje de Oro.";

    // Respawn messages
    public static final String RESPAWN_TITLE = "\u00a7cHas ca\u00eddo";
    public static final String RESPAWN_SUBTITLE = "\u00a77Cama activa \u2022 Reapareciendo";
    public static final String RESPAWN_ACTION = "\u00a7eReapareciendo \u2022 Pierdes la mitad de tu Oro";

    // Rotating tips (every 45 s during LIVE BLITZ)
    public static final List<String> TIPS = Collections.unmodifiableList(Arrays.asList(
            "Tu Oro baja cada 2 s tras el tiempo de gracia. \u00a1Mata o pisa el centro!",
            "En el centro (La B\u00f3veda) se congela tu drenaje y ganas +4 Oro.",
            "Visita a La Banca en el centro para apostar o ir por el Jackpot.",
            "Las camas tienen 3 cargas: romper una te da +20 Oro y 10 s sin drenaje.",
            "Usa P\u00edldora de Tiempo, Seguro o Tienda Express desde la pesta\u00f1a Reloj & Casino."
    ));

    // State alerts (ActionBar / BossBar)
    public static final String DRAIN_ACTIVE = "\u00a76\u26a1 Drenaje de Oro activo (0:30) \u2022 \u00a7f\u00a1Mata o pisa el centro!";
    public static final String BANKRUPTCY_GRACE = "\u00a74\u26a0 QUIEBRA (5 s) \u2022 \u00a7f\u00a1Consigue Oro antes de caer!";
    public static final String BANKRUPTCY_DEAD = "\u00a74\u2716 QUIEBRA";
    public static final String LOAN_ACTIVE = "\u00a76\u26a0 Pr\u00e9stamo activo (drenaje x2)";
    public static final String BOUNTY_ALERT = "\u00a76\u2605 Bounty [\u2605] \u2022 \u00a7fObjetivo prioritario";

    public static String lowGoldWarning(int gold) {
        return "\u00a7c\u26a0 Oro bajo (" + gold + " Oro)";
    }

    public static String insuranceSaved(int savedGold) {
        return "\u00a7a\u2713 Seguro activado (+" + savedGold + " Oro)";
    }

    public static String tipAt(int index) {
        if (TIPS.isEmpty()) return "";
        int i = Math.floorMod(index, TIPS.size());
        return "\u00a76\u25b8 \u00a7f" + TIPS.get(i);
    }

    // Phase display & effects (Blitz2Rules.Phase)
    public static String phaseDisplay(Blitz2Rules.Phase phase) {
        if (phase == null) return "CALMA";
        switch (phase) {
            case BOVEDA_ABIERTA: return "B\u00d3VEDA ABIERTA";
            case CAZA: return "CAZA";
            case MUERTE_SUBITA: return "MUERTE S\u00daBITA";
            default: return "CALMA";
        }
    }

    public static String phaseColor(Blitz2Rules.Phase phase) {
        if (phase == null) return "\u00a7a";
        switch (phase) {
            case BOVEDA_ABIERTA: return "\u00a7e";
            case CAZA: return "\u00a76";
            case MUERTE_SUBITA: return "\u00a7c";
            default: return "\u00a7a";
        }
    }

    public static String phaseEffect(Blitz2Rules.Phase phase) {
        if (phase == null) return "30 s de gracia antes del drenaje de Oro";
        switch (phase) {
            case BOVEDA_ABIERTA: return "El centro congela el drenaje y da +4 Oro";
            case CAZA: return "Drenaje aumentado (2 Oro cada 2 s)";
            case MUERTE_SUBITA: return "Drenaje m\u00e1ximo y camas expuestas";
            default: return "30 s de gracia antes del drenaje de Oro";
        }
    }

    public static int secondsToNextPhase(int matchSeconds) {
        Blitz2Rules.Phase p = Blitz2Rules.phaseAt(Math.max(0, matchSeconds));
        if (p == Blitz2Rules.Phase.MUERTE_SUBITA) return 0;
        return Math.max(0, p.endSec - Math.max(0, matchSeconds));
    }

    public static double phaseProgress(int matchSeconds) {
        Blitz2Rules.Phase p = Blitz2Rules.phaseAt(Math.max(0, matchSeconds));
        if (p == Blitz2Rules.Phase.MUERTE_SUBITA) return 1.0;
        double span = Math.max(1.0, p.endSec - p.startSec);
        return Math.max(0.0, Math.min(1.0, secondsToNextPhase(matchSeconds) / span));
    }

    // Mini-event alerts
    public static String miniEventAlert(BlitzMiniEvents.MiniEvent ev) {
        if (ev == null) return "";
        switch (ev) {
            case TAILWIND:
                return "\u00a7b\u26a1 Viento a Favor \u2022 \u00a7fVelocidad extra por 20 s";
            case FREE_BLOCKS:
                return "\u00a7a\u26a1 Bloques Gratis \u2022 \u00a7fProbabilidad de no gastar lana por 15 s";
            case CENTER_SPARKS:
                return "\u00a76\u26a1 Apuesta Doble \u2022 \u00a7fChispas del Centro (+3 Oro)";
            case NIGHT_GOLD:
                return "\u00a76\u2726 Night Gold -35% \u2022 \u00a7fDescuentos por 10 s";
            default:
                return "\u00a7b\u26a1 " + ev.displayName;
        }
    }

    public static String nightGoldEndAlert() {
        return "\u00a77Night Gold finalizado \u2022 Precios de Oro restaurados";
    }

    public static String jackpotAlert(String winnerName, int amount) {
        String who = winnerName == null ? "Alguien" : winnerName;
        return "\u00a76\u2726 JACKPOT \u2022 \u00a7f" + who + " gan\u00f3 +" + Math.max(0, amount) + " Oro en La Banca";
    }

    public static String hardCloseMessage(String formattedTime) {
        return "\u00a7c\u00a1Tiempo l\u00edmite alcanzado (" + formattedTime + ")! Cerrando partida BLITZ.";
    }
}

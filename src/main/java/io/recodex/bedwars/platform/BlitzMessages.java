package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java minimalist copy & notifications for BLITZ 2.0 "El Precio del Oro".
 * Uses "Cama (3 cargas)" and "Oro" exclusively — zero references to nexo, faro,
 * generators, physical currencies, RELAY, ASCENSION, COLAPSO, PAUSA, or "Cre:/Créditos".
 */
public final class BlitzMessages {
    private BlitzMessages() {}

    // On-start messages (minimalist)
    public static final String START_TITLE = "\u00a76\u00a7lBLITZ \u00b7 El Precio del Oro";
    public static final String START_SUBTITLE = "\u00a7eTu Oro es tu vida \u2022 Si llega a 0, mueres";
    public static final String START_CHAT = "\u00a76\u2726 BLITZ \u00a78\u25b8 \u00a7fCama: \u00a7b3 cargas \u00a78\u2022 \u00a7fDrenaje en \u00a7e35s";
    public static final String VAULT_START_CHAT = "\u00a76\u2726 B\u00d3VEDA \u00a78\u25b8 \u00a7fPisa el centro para congelar tu Oro \u00a7e(+4/3s)";
    public static final String VAULT_ACTION = "\u00a76\u2726 B\u00d3VEDA \u00a78\u2022 \u00a7bOro fijo \u00a78| \u00a7e+4 Oro/3s";
    public static final String VAULT_BOSSBAR = "\u00a76\u2726 B\u00d3VEDA ABIERTA \u00a78\u25b8 \u00a7fEl centro da \u00a7edoble Oro";
    public static final String VAULT_HOLO = "\u00a76\u2726 LA B\u00d3VEDA \u00a78\u2022 \u00a7bOro fijo \u00a77(+4 Oro/3s)";

    // Respawn, finish & bed alerts
    public static final String RESPAWN_TITLE = "\u00a7cHas ca\u00eddo";
    public static final String RESPAWN_SUBTITLE = "\u00a7aCama activa \u2022 Reapareciendo";
    public static final String RESPAWN_ACTION = "\u00a7aCama activa \u2022 Reapareciendo";
    public static final String FINISH_DRAW = "\u00a77\u2726 Partida terminada sin ganador";
    public static final String BED_PROTECTED = "\u00a7c\u2717 No puedes da\u00f1ar esta Cama";
    public static final String FIRST_BED_HIT = "\u00a76Primera carga de Cama (+20 Oro)";

    // Intro camera messages
    public static final String INTRO_BED = "\u00a7e\u25b8 \u00a7fProtege tu Cama (3 cargas)";
    public static final String INTRO_GOLD = "\u00a7e\u25b8 \u00a7fTu Oro es tu vida (drena tras 35 s)";
    public static final String INTRO_CENTER = "\u00a7e\u25b8 \u00a7fUsa el centro: La B\u00f3veda y La Banca";

    // Rotating tips (every 45 s during LIVE BLITZ)
    public static final List<String> TIPS = Collections.unmodifiableList(Arrays.asList(
            "Tu Oro baja tras los 35 s de gracia. \u00a1Mata o pisa el centro!",
            "\u00bfSin Oro? Pisa el centro (La B\u00f3veda) para frenar el drenaje.",
            "Visita a La Banca en el centro para apostar o ir por el Jackpot.",
            "Cada Cama tiene 3 cargas: golpearla te da +20 Oro y 10 s fijo.",
            "Usa P\u00edldora de Tiempo, Seguro o Tienda Express desde Reloj & Casino."
    ));

    // State alerts (ActionBar / BossBar)
    public static final String ANTI_CAMPER_WARN = "\u00a7c\u26a0 Sal de tu base: drenaje aumentado";
    public static final String HIGH_POOL_ALERT = "\u00a76\u2726 POZO ALTO \u00a78\u25b8 \u00a7eLa Banca super\u00f3 120 Oro";
    public static final String DRAIN_ACTIVE = "\u00a76\u26a1 Drenaje de Oro activo (0:35) \u2022 \u00a7f\u00a1Mata o pisa el centro!";
    public static final String BANKRUPTCY_GRACE = "\u00a74\u26a0 QUIEBRA (5 s) \u2022 \u00a7f\u00a1Consigue Oro antes de caer!";
    public static final String BANKRUPTCY_DEAD = "\u00a74\u2716 QUIEBRA";
    public static final String LOAN_ACTIVE = "\u00a76\u26a0 Pr\u00e9stamo activo (drenaje x2)";
    public static final String BOUNTY_ALERT = "\u00a76\u2605 Bounty [\u2605] \u2022 \u00a7fObjetivo prioritario";

    public static String debtFallWarning(int count) {
        return "\u00a7c\u2717 Ca\u00edda en quiebra \u00a78(\u00a7e" + count + "/3\u00a78) \u00a77\u2022 Cama en riesgo";
    }

    public static String debtBedPenalty(String teamName, String chargesVisual) {
        return "\u00a7c\u2726 DEUDA \u00a78\u25b8 \u00a7fCama " + teamName + " pierde 1 carga " + chargesVisual;
    }

    public static String bedCooldown(long remainMs) {
        double secs = Math.max(0.1, Math.ceil(remainMs / 100.0) / 10.0);
        return "\u00a7e\u231b Cama en enfriamiento (" + String.format(java.util.Locale.ROOT, "%.1f", secs) + "s)";
    }

    public static String bedHitAttacker(String teamName, String chargesVisual, int bonusGold) {
        return "\u00a76Cama " + teamName + " \u00a78\u2022 " + chargesVisual + " \u00a7a(+" + (20 + Math.max(0, bonusGold)) + " Oro \u2022 10s fijo)";
    }

    public static String bedHitDefender(String chargesVisual) {
        return "\u00a7c\u26a0 \u00a1Tu Cama est\u00e1 en peligro! " + chargesVisual;
    }

    public static String bedDestroyed(String teamName, String attackerName) {
        return "\u00a7c\u2726 Cama de " + teamName + " destruida por " + attackerName;
    }

    public static String bankCooldown(int secs) {
        return "\u00a77\u23f3 Espera \u00a7e" + Math.max(1, secs) + "s \u00a77para volver a apostar";
    }

    public static String bankWin(int gained) {
        return "\u00a7a\u2714 \u00a1Ganaste! \u00a7e+" + gained + " Oro";
    }

    public static String bankLose(int lost, int poolAfter) {
        return "\u00a7c\u2717 Perdiste \u00a7e" + lost + " Oro \u00a77\u2022 Pozo: " + poolAfter;
    }

    public static String jackpotChat(String winnerName, int amount) {
        String who = winnerName == null ? "Alguien" : winnerName;
        return "\u00a76\u2726 JACKPOT \u00a78\u25b8 \u00a7e" + who + " \u00a7fse llev\u00f3 \u00a76" + Math.max(0, amount) + " Oro";
    }

    public static String lowGoldWarning(int gold) {
        return "\u00a7c\u26a0 Oro bajo (" + gold + " Oro)";
    }

    public static String insuranceSaved(int savedGold) {
        return "\u00a7a\u2713 Seguro activado (+" + savedGold + " Oro)";
    }

    public static String tipAt(int index) {
        if (TIPS.isEmpty()) return "";
        int i = Math.floorMod(index, TIPS.size());
        return "\u00a76\u2726 \u00a7f" + TIPS.get(i);
    }

    public static String phaseDisplay(Blitz2Rules.Phase phase) {
        if (phase == null) return "CALMA";
        switch (phase) {
            case BOVEDA_ABIERTA: return "B\u00d3VEDA ABIERTA";
            case CAZA: return "CAZA";
            case MUERTE_SUBITA: return "MUERTE S\u00daBITA";
            default: return "CALMA";
        }
    }

    public static String phaseShort(Blitz2Rules.Phase phase) {
        if (phase == null) return "Caza en:";
        switch (phase) {
            case BOVEDA_ABIERTA: return "\u00a1CAZA!";
            case CAZA: return "\u00a1CAZA!";
            case MUERTE_SUBITA: return "\u00a1ALL-IN!";
            default: return "Caza en:";
        }
    }

    public static String phaseColor(Blitz2Rules.Phase phase) {
        if (phase == null) return "\u00a7f";
        switch (phase) {
            case BOVEDA_ABIERTA: return "\u00a7c";
            case CAZA: return "\u00a7c";
            case MUERTE_SUBITA: return "\u00a7c\u00a7l";
            default: return "\u00a7f";
        }
    }

    public static String phaseEffect(Blitz2Rules.Phase phase) {
        if (phase == null) return "35 s de gracia";
        switch (phase) {
            case BOVEDA_ABIERTA: return "El centro da doble Oro";
            case CAZA: return "Drenaje -1 Oro / 2.5 s";
            case MUERTE_SUBITA: return "Camas destruidas";
            default: return "35 s de gracia";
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

    public static String miniEventAlert(BlitzMiniEvents.MiniEvent ev) {
        if (ev == null) return "";
        switch (ev) {
            case TAILWIND:
                return "\u00a7b\u2726 VIENTO A FAVOR \u00a78\u25b8 \u00a7fVelocidad extra \u00a7b20 s";
            case FREE_BLOCKS:
                return "\u00a7a\u2726 BLOQUES GRATIS \u00a78\u25b8 \u00a7fLana y madera \u00a7a0 Oro";
            case CENTER_SPARKS:
                return "\u00a76\u2726 APUESTA DOBLE \u00a78\u25b8 \u00a7fCentro: \u00a7e+3 Oro";
            case NIGHT_GOLD:
                return "\u00a76\u2726 NIGHT GOLD -35% \u00a78\u25b8 \u00a7fDescuentos \u00a7e10 s";
            default:
                return "\u00a7b\u2726 " + ev.displayName;
        }
    }

    public static String nightGoldEndAlert() {
        return "\u00a77Night Gold finalizado \u2022 Precios de Oro restaurados";
    }

    public static String jackpotAlert(String winnerName, int amount) {
        return jackpotChat(winnerName, amount);
    }

    public static String hardCloseMessage(String formattedTime) {
        return "\u00a7c\u2726 TIEMPO L\u00cdMITE \u00a78\u25b8 \u00a7fCierre (" + formattedTime + ")";
    }

    public static String introActionBar(double progress) {
        if (progress < 0.34) return INTRO_BED;
        if (progress < 0.67) return INTRO_GOLD;
        return INTRO_CENTER;
    }
}

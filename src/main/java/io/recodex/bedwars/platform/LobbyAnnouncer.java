package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java Lobby rotating announcer (3 tips : 1 announcement).
 * Focuses exclusively on game modes, mechanics, cosmetics, crossplay and rankings —
 * zero hardcoded map names so it scales cleanly as new arenas are added.
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class LobbyAnnouncer {
    public static final int DEFAULT_INTERVAL_SECONDS = 105;
    public static final String SEPARATOR = "\u00a78\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac\u25ac";

    public enum Kind { TIP, ANNOUNCEMENT }

    public static final class Message {
        public final Kind kind;
        public final List<String> lines;

        public Message(Kind kind, List<String> lines) {
            this.kind = kind;
            this.lines = Collections.unmodifiableList(lines);
        }
    }

    public static final List<String> TIPS = Collections.unmodifiableList(Arrays.asList(
        "En \u00a7dFRACTURE\u00a7f, sin cama y con un aliado vivo entras en \u00a7d\u00daltimo Aliento\u00a7f: \u00a1pueden reanimarte con \u00a7eShift\u00a7f!",
        "En \u00a7dFRACTURE\u00a7f compra la \u00a7bCa\u00f1a de Pescar\u00a7f por \u00a765 Oro\u00a7f y aprovecha los eventos del centro.",
        "En \u00a76BLITZ\u00a7f tu \u00a76Oro\u00a7f es tu vida: visita \u00a7eLa Banca\u00a7f y evita caer en quiebra durante \u00a7c\u00a1CAZA!\u00a7f.",
        "Personaliza tus \u00a7eGlobos de Isla\u00a7f y \u00a7dEfectos de Cama\u00a7f desde el men\u00fa de \u00a7aCosm\u00e9ticos\u00a7f del Lobby.",
        "En el Prelobby usa la hoja del \u00a7eslot 4\u00a7f para votar el horario y el modificador de la partida."
    ));

    private static final String[][] ANNOUNCEMENTS = {
        {
            "MODOS DISPONIBLES",
            "\u00a7fElige entre \u00a7bCLASSIC\u00a7f, \u00a76BLITZ\u00a7f y \u00a7dFRACTURE\u00a7f desde los NPCs del Lobby.",
            "\u00a77Partida r\u00e1pida o selector de salas disponibles en todo momento."
        },
        {
            "SAL\u00d3N DE LEYENDAS",
            "\u00a7fCompite por el primer lugar en los tops \u00a7eDiario\u00a7f, \u00a7bMensual\u00a7f y \u00a7aGlobal\u00a7f.",
            "\u00a77Tus victorias, bajas y camas destruidas se actualizan en tiempo real."
        },
        {
            "CROSSPLAY ACTIVO",
            "\u00a7fJuega desde \u00a7eJava 1.8.8 / 1.21.4\u00a7f o \u00a7bBedrock\u00a7f en \u00a7eplay.emy.lat\u00a7f.",
            "\u00a77Sin paquetes de recursos obligatorios ni mods necesarios."
        }
    };

    private int step = 0;

    public static Kind kindForStep(int step) {
        return (Math.floorMod(step, 4) == 3) ? Kind.ANNOUNCEMENT : Kind.TIP;
    }

    public Message nextMessage() {
        Message m = messageForStep(step);
        step++;
        return m;
    }

    public static Message messageForStep(int step) {
        int s = Math.max(0, step);
        if (kindForStep(s) == Kind.ANNOUNCEMENT) {
            int idx = (s / 4) % ANNOUNCEMENTS.length;
            String[] a = ANNOUNCEMENTS[idx];
            return new Message(Kind.ANNOUNCEMENT, Arrays.asList(
                SEPARATOR,
                " \u00a7b\u2726 ANUNCIO \u00a77\u00b7 \u00a7f" + a[0],
                " " + a[1],
                " " + a[2],
                SEPARATOR
            ));
        }
        int tipIndex = ((s / 4) * 3 + (s % 4)) % TIPS.size();
        return new Message(Kind.TIP, Collections.singletonList(
            "  \u00a7e\u2726 \u00a76CONSEJO \u00a77\u00bb \u00a7f" + TIPS.get(tipIndex)
        ));
    }

    public void reset() { step = 0; }
}

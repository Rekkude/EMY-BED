package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.*;

public final class UxAndLobbyAnnouncerTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. Blitz2Rules (Neutral Xs) & phase labels (Caza en:, ¡CAZA!, ¡ALL-IN!)
        String neutral = Blitz2Rules.drainLabel(10, 50, false, false, false);
        check(neutral.contains("(Neutral") && neutral.contains("25s"), "drainLabel shows (Neutral Xs): " + neutral);
        check("Caza en:".equals(BlitzMessages.phaseShort(Blitz2Rules.Phase.CALMA)), "CALMA -> Caza en:");
        check("\u00a1CAZA!".equals(BlitzMessages.phaseShort(Blitz2Rules.Phase.CAZA)), "CAZA -> ¡CAZA!");
        check("\u00a1ALL-IN!".equals(BlitzMessages.phaseShort(Blitz2Rules.Phase.MUERTE_SUBITA)), "MUERTE_SUBITA -> ¡ALL-IN!");

        // 2. Unified scoreboard header & Fin: across CLASSIC, BLITZ, FRACTURE
        UUID p1 = new UUID(9, 1), p2 = new UUID(9, 2);
        Match cm = new Match(2, 1, Match.Mode.CLASSIC, 1L);
        cm.join(p1); cm.join(p2); cm.start();
        List<String> cLines = ExperienceService.sidebar(cm, cm.member(p1), 2, "backrooms_4t", null, null, 2, false);
        check(cLines.stream().anyMatch(l -> l.contains("CL\u00c1SICO")), "CLASSIC mode tag");
        check(cLines.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "CLASSIC uses Fin:");

        Match bm = new Match(4, 2, Match.Mode.BLITZ, 2L);
        bm.join(p1); bm.join(p2); bm.start();
        List<String> bLines = ExperienceService.blitz2Sidebar(bm, bm.member(p1), 4, 80, neutral, new int[]{3, 2, 1, 0}, 0, false, "blitz_casino_4t");
        check(bLines.stream().anyMatch(l -> l.contains("BLITZ") && !l.contains("EMY \u00b7 BLITZ")), "BLITZ header without repeating EMY");
        check(bLines.stream().anyMatch(l -> l.contains("Mapa:") && l.contains("Casino")), "BLITZ shows Mapa: Casino");
        check(bLines.stream().anyMatch(l -> l.contains("(Neutral")), "BLITZ shows (Neutral");
        check(bLines.stream().anyMatch(l -> l.contains("Caza en:")), "BLITZ shows Caza en:");
        check(bLines.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "BLITZ uses Fin:");

        Match fm = new Match(4, 2, Match.Mode.FRACTURE, 3L, true);
        fm.useBedAnchors();
        fm.join(p1); fm.join(p2); fm.start();
        List<String> fLines = ExperienceService.sidebar(fm, fm.member(p1), 4, "fracture_rift_4t", null, null, 8, false, "\u00a77Evento: \u00a7e01:10");
        check(fLines.stream().anyMatch(l -> l.contains("FRACTURE")), "FRACTURE mode tag");
        check(fLines.stream().anyMatch(l -> l.contains("Mapa:") && l.contains("Grieta")), "FRACTURE shows Mapa: Grieta");
        check(fLines.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "FRACTURE uses Fin:");

        // 3. FRACTURE Fishing Rod (5 Gold) & El Último Aliento constants
        check(FractureCards.FISHING_ROD_GOLD_COST == 5, "fishing rod 5 Gold");
        check(Match.LAST_BREATH_REVIVE_HEALTH == 2.0 && Match.LAST_BREATH_REVIVE_FOOD == 2 && Match.LAST_BREATH_SLOW_SECONDS == 60, "El Último Aliento penalty exact");

        // 4. LobbyAnnouncer: exact 3 tips : 1 announcement ratio & NO hardcoded map names
        LobbyAnnouncer ann = new LobbyAnnouncer();
        int tips = 0, anns = 0;
        String[] forbiddenMaps = {"casino", "fracture_rift", "backrooms", "laberinto", "hex_citadel", "cyber_4t", "celestial"};
        for (int i = 0; i < 12; i++) {
            LobbyAnnouncer.Message m = ann.nextMessage();
            if (m.kind == LobbyAnnouncer.Kind.TIP) {
                tips++;
                check(m.lines.size() == 1 && m.lines.get(0).contains("CONSEJO"), "tip format clean");
            } else {
                anns++;
                check(m.lines.size() >= 4 && m.lines.stream().anyMatch(l -> l.contains("ANUNCIO")), "announcement format clean");
            }
            for (String line : m.lines) {
                String low = line.toLowerCase(Locale.ROOT);
                for (String fmName : forbiddenMaps) {
                    check(!low.contains(fmName), "no hardcoded map name '" + fmName + "' in lobby message");
                }
                check(!low.contains("last breath"), "no English Last Breath");
                check(!low.contains("cr\u00e9ditos") && !low.contains("creditos"), "no creditos mention");
            }
        }
        check(tips == 9 && anns == 3, "exact 3:1 ratio (9 tips, 3 announcements)");

        System.out.println("PASS UxAndLobbyAnnouncerTest " + assertions + " assertions");
    }
}

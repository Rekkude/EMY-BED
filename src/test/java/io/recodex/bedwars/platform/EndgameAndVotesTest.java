package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.*;

public final class EndgameAndVotesTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. BLITZ grantBlitzGold ALWAYS works (even at 0 Oro / bankrupt OR after anchorsExpired)
        Match bm = new Match(2, 2, Match.Mode.BLITZ, 77L);
        UUID a1 = new UUID(1, 1), a2 = new UUID(1, 2), b1 = new UUID(1, 3), b2 = new UUID(1, 4);
        bm.join(a1); bm.join(b1); bm.join(a2); bm.join(b2);
        bm.start();
        // Force a1 into bankruptcy (0 Oro)
        bm.spend(a1, bm.member(a1).credits());
        check(bm.member(a1).credits() == 0, "a1 starts bankrupt (0 Oro)");
        int added = bm.grantBlitzGold(a1, 25);
        check(added == 25 && bm.member(a1).credits() == 25, "grantBlitzGold adds +25 Oro from 0 Oro");

        // Advance match past bed expiration (anchorsExpired == true)
        int target = bm.duration() - 10;
        for (int s = 0; s < target; s++) bm.tick(Collections.emptySet(), -1);
        check(bm.anchorsExpired(), "anchorsExpired is true in late game");
        check(bm.rewardIncursion(a1, 40) == 0, "legacy rewardIncursion blocked after collapse");
        int jack = bm.grantBlitzGold(a1, 40);
        check(jack == 40 && bm.member(a1).credits() == 65, "grantBlitzGold STILL adds +40 Oro after anchorsExpired");

        // 2. BLITZ Caja Fuerte: Solo vs Teams + single-use guarantee
        BlitzChests bc = new BlitzChests();
        bc.unlock(a1, BlitzChests.BlitzChestType.GOLD_VAULT);
        check(bc.voteForTeam("blitz_casino_4t", 0, a1, BlitzChests.BlitzChestType.GOLD_VAULT) == BlitzChests.VoteResult.OK, "unlocked vote OK");
        bc.freezeArenaWinners("blitz_casino_4t", 2);
        check(bc.activeTypeForTeam("blitz_casino_4t", 0) == BlitzChests.BlitzChestType.GOLD_VAULT, "team 0 wins GOLD_VAULT");
        check(bc.claim("blitz_casino_4t", "10:64:10"), "first claim succeeds");
        check(!bc.claim("blitz_casino_4t", "10:64:10"), "second claim blocked (1-shot)");
        // Team reparto: both alive teammates get +25 Oro
        int beforeA1 = bm.member(a1).credits();
        int beforeA2 = bm.member(a2).credits();
        BlitzChests.Reward rw = BlitzChests.rollReward(BlitzChests.BlitzChestType.GOLD_VAULT, 0);
        bm.grantBlitzGold(a1, rw.gold);
        bm.grantBlitzGold(a2, rw.gold);
        check(bm.member(a1).credits() == beforeA1 + 25, "team member a1 got +25 Oro");
        check(bm.member(a2).credits() == beforeA2 + 25, "team member a2 got +25 Oro");
        check(EndgameAndTieBreak.formatSafeChestTeamMsg("Alex", "+25 Oro").contains("(para todo el equipo)"), "team msg format");

        // 3. Sudden Death timing + Center Pressure Zone (r <= 22, 10s grace, 1.0 HP / 2s)
        check(!EndgameAndTieBreak.isSuddenDeathTime(269, 360), "not sudden death at 269/360");
        check(EndgameAndTieBreak.isSuddenDeathTime(270, 360), "sudden death at 270/360 (last 90s)");
        check(EndgameAndTieBreak.SUDDEN_DEATH_CHAT.contains("Muerte S\u00fabita"), "sudden death chat text");
        EndgameAndTieBreak.OutsideZoneTracker ot = new EndgameAndTieBreak.OutsideZoneTracker();
        UUID pu = new UUID(9, 9);
        for (int i = 1; i <= 10; i++) check(!ot.tickPlayer(pu, true), "grace second " + i + " no damage");
        check(!ot.tickPlayer(pu, true), "second 11 no damage (interval=2)");
        check(ot.tickPlayer(pu, true), "second 12 deals 1.0 HP damage");
        check(!ot.tickPlayer(pu, true), "second 13 no damage");
        check(ot.tickPlayer(pu, true), "second 14 deals 1.0 HP damage");
        check(!ot.tickPlayer(pu, false) && ot.secondsOutside(pu) == 0, "returning inside resets timer");

        // 4. Deterministic Tie-Breaker hierarchy (ZERO draws possible)
        // 4a. Bed lives (BLITZ)
        List<EndgameAndTieBreak.TeamSnapshot> s1 = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(0, true, 1, 2, 100, 0, 0, 40.0),
            new EndgameAndTieBreak.TeamSnapshot(1, true, 3, 1, 10, 0, 0, 20.0)
        );
        EndgameAndTieBreak.TieBreakResult r1 = EndgameAndTieBreak.resolveTieBreak(Match.Mode.BLITZ, s1);
        check(r1.winnerTeam == 1 && r1.reason.contains("vidas de cama"), "BLITZ bed lives win");

        // 4b. Alive players
        List<EndgameAndTieBreak.TeamSnapshot> s2 = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(0, false, 0, 2, 50, 0, 0, 20.0),
            new EndgameAndTieBreak.TeamSnapshot(1, false, 0, 1, 90, 5, 5, 20.0)
        );
        EndgameAndTieBreak.TieBreakResult r2 = EndgameAndTieBreak.resolveTieBreak(Match.Mode.CLASSIC, s2);
        check(r2.winnerTeam == 0 && r2.reason.contains("jugadores vivos"), "alive players win");

        // 4c. BLITZ totalGold vs CLASSIC finalKills -> totalKills
        List<EndgameAndTieBreak.TeamSnapshot> s3b = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(0, false, 0, 1, 40, 2, 3, 20.0),
            new EndgameAndTieBreak.TeamSnapshot(1, false, 0, 1, 120, 0, 0, 10.0)
        );
        check(EndgameAndTieBreak.resolveTieBreak(Match.Mode.BLITZ, s3b).winnerTeam == 1, "BLITZ totalGold wins");

        List<EndgameAndTieBreak.TeamSnapshot> s3c = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(0, false, 0, 1, 0, 2, 3, 10.0),
            new EndgameAndTieBreak.TeamSnapshot(1, false, 0, 1, 0, 1, 9, 20.0)
        );
        check(EndgameAndTieBreak.resolveTieBreak(Match.Mode.CLASSIC, s3c).winnerTeam == 0, "CLASSIC finalKills wins");

        List<EndgameAndTieBreak.TeamSnapshot> s3k = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(0, false, 0, 1, 0, 1, 3, 20.0),
            new EndgameAndTieBreak.TeamSnapshot(1, false, 0, 1, 0, 1, 7, 10.0)
        );
        check(EndgameAndTieBreak.resolveTieBreak(Match.Mode.FRACTURE, s3k).winnerTeam == 1, "FRACTURE totalKills wins");

        // 4d. Total HP fallback + absolute lowest-teamId guard (0 draws ever)
        List<EndgameAndTieBreak.TeamSnapshot> s4 = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(0, false, 0, 1, 0, 1, 1, 12.0),
            new EndgameAndTieBreak.TeamSnapshot(1, false, 0, 1, 0, 1, 1, 18.5)
        );
        EndgameAndTieBreak.TieBreakResult r4 = EndgameAndTieBreak.resolveTieBreak(Match.Mode.CLASSIC, s4);
        check(r4.winnerTeam == 1 && r4.reason.contains("vida"), "HP tie-breaker wins");

        List<EndgameAndTieBreak.TeamSnapshot> s5 = Arrays.asList(
            new EndgameAndTieBreak.TeamSnapshot(2, false, 0, 1, 0, 0, 0, 10.0),
            new EndgameAndTieBreak.TeamSnapshot(0, false, 0, 1, 0, 0, 0, 10.0)
        );
        check(EndgameAndTieBreak.resolveTieBreak(Match.Mode.CLASSIC, s5).winnerTeam == 0, "identical stats still deterministically pick 0 (zero draws)");

        // 5. Normal solo team -> immediate Victory; TEST mode -> stays LIVE for solo testing
        Match norm = new Match(2, 2, Match.Mode.CLASSIC, 1L);
        UUID n1 = new UUID(2, 1), n2 = new UUID(2, 2);
        norm.join(n1); norm.join(n2); norm.start();
        norm.leave(n2);
        check(norm.state() == Match.State.FINISHED && norm.winner() == 0, "normal mode single remaining team wins immediately");

        Match tst = new Match(2, 2, Match.Mode.CLASSIC, 2L);
        tst.join(n1); tst.startTest();
        tst.leave(n2); // no-op
        check(tst.state() == Match.State.LIVE, "TEST mode allows solo testing without auto-finish");

        // 6. Mode-specific Grand Final, Win and Loss templates (CLASSIC §a, BLITZ §6, FRACTURE §d)
        EndgameAndTieBreak.EndMessages cm = EndgameAndTieBreak.messagesFor(Match.Mode.CLASSIC);
        EndgameAndTieBreak.EndMessages bmm = EndgameAndTieBreak.messagesFor(Match.Mode.BLITZ);
        EndgameAndTieBreak.EndMessages fm = EndgameAndTieBreak.messagesFor(Match.Mode.FRACTURE);
        check(cm.grandFinalTitle.startsWith("\u00a7a") && cm.winTitle.startsWith("\u00a7a") && cm.winSubtitle.contains("CLASSIC"), "CLASSIC §a theme");
        check(bmm.grandFinalTitle.contains("MESA FINAL") && bmm.winTitle.startsWith("\u00a76") && bmm.winSubtitle.contains("Banca"), "BLITZ §6 theme");
        check(fm.grandFinalTitle.contains("DUELO DE LA GRIETA") && fm.winTitle.startsWith("\u00a7d") && fm.winSubtitle.contains("Grieta"), "FRACTURE §d theme");
        check(cm.loseSubtitle("Azul").contains("Azul") && bmm.loseSubtitle("Rojo").contains("Rojo") && fm.loseSubtitle("Verde").contains("Verde"), "lose subtitles include winner");

        // 7. FRACTURE Mazo de Cartas default card check
        PassiveRiftCards prc = new PassiveRiftCards();
        check(prc.activeCard(new UUID(3, 1)) == PassiveRiftCards.Card.SUPPLY_FAST, "default FRACTURE card is SUPPLY_FAST");

        System.out.println("PASS EndgameAndVotesTest " + assertions + " assertions");
    }
}

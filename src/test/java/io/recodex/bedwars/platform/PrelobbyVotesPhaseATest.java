package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import io.recodex.bedwars.platform.shop.PrelobbyState;
import java.util.List;
import java.util.UUID;

public final class PrelobbyVotesPhaseATest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        UUID u1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID u2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID u3 = UUID.fromString("00000000-0000-0000-0000-000000000003");

        // 1. Deterministic Phase A resolver (defaults, ties, switching, 3s lock, summary)
        PrelobbyState st = new PrelobbyState(4, 2);
        check(st.winningPace() == PrelobbyState.MatchPace.NORMAL, "default pace NORMAL");
        check(st.winningFragile() == PrelobbyState.FragileBridges.OFF, "default fragile OFF");
        check(st.winningAtmosphere() == PrelobbyState.VisualAtmosphere.MAP_DEFAULT, "default atm MAP_DEFAULT");

        check(st.votePace(u1, PrelobbyState.MatchPace.FRENETIC, 15) == PrelobbyState.VoteResult.OK, "u1 votes FRENETIC");
        check(st.votePace(u2, PrelobbyState.MatchPace.NORMAL, 15) == PrelobbyState.VoteResult.OK, "u2 votes NORMAL");
        check(st.winningPace() == PrelobbyState.MatchPace.NORMAL, "tie breaks to NORMAL");
        check(st.votePace(u3, PrelobbyState.MatchPace.FAST, 3) == PrelobbyState.VoteResult.LOCKED, "pace locked <= 3s");
        check(st.votePace(u3, PrelobbyState.MatchPace.FRENETIC, 10) == PrelobbyState.VoteResult.OK, "u3 votes FRENETIC");
        check(st.winningPace() == PrelobbyState.MatchPace.FRENETIC, "FRENETIC wins 2-1");

        check(st.voteFragile(u1, PrelobbyState.FragileBridges.ON, 15) == PrelobbyState.VoteResult.OK, "u1 fragile ON");
        check(st.voteFragile(u2, PrelobbyState.FragileBridges.OFF, 15) == PrelobbyState.VoteResult.OK, "u2 fragile OFF");
        check(st.winningFragile() == PrelobbyState.FragileBridges.OFF, "tie breaks fragile OFF");
        check(st.voteFragile(u3, PrelobbyState.FragileBridges.ON, 10) == PrelobbyState.VoteResult.OK, "u3 fragile ON");
        check(st.winningFragile() == PrelobbyState.FragileBridges.ON, "ON wins 2-1");

        check(st.voteAtmosphere(u1, PrelobbyState.VisualAtmosphere.NIGHT, 15) == PrelobbyState.VoteResult.OK, "u1 atm NIGHT");
        check(st.voteAtmosphere(u2, PrelobbyState.VisualAtmosphere.DAY, 15) == PrelobbyState.VoteResult.OK, "u2 atm DAY");
        check(st.winningAtmosphere() == PrelobbyState.VisualAtmosphere.DAY, "tie breaks DAY over NIGHT deterministically");
        check(st.voteAtmosphere(u3, PrelobbyState.VisualAtmosphere.STORM, 2) == PrelobbyState.VoteResult.LOCKED, "atm locked <= 3s");
        check(st.voteAtmosphere(u3, PrelobbyState.VisualAtmosphere.NIGHT, 10) == PrelobbyState.VoteResult.OK, "u3 atm NIGHT");
        check(st.winningAtmosphere() == PrelobbyState.VisualAtmosphere.NIGHT, "NIGHT wins 2-1");

        String summary = PrelobbyState.summaryLine(st.winningPace(), st.winningFragile(), st.winningAtmosphere());
        check(summary.contains("Fren\u00e9tico") && summary.contains("Activado") && summary.contains("Noche"), "summary contains winners");

        st.removePlayer(u1);
        check(st.countPace(PrelobbyState.MatchPace.FRENETIC) == 1, "removePlayer clears pace vote");
        check(st.countFragile(PrelobbyState.FragileBridges.ON) == 1, "removePlayer clears fragile vote");
        check(st.countAtmosphere(PrelobbyState.VisualAtmosphere.NIGHT) == 1, "removePlayer clears atm vote");
        st.clearAll();
        check(st.winningPace() == PrelobbyState.MatchPace.NORMAL, "clearAll resets pace");

        // 2. MatchPace multipliers & Match global duration scaling
        check(PrelobbyState.MatchPace.NORMAL.forgeSpeedMult == 1.0, "NORMAL forge 1.0x");
        check(PrelobbyState.MatchPace.NORMAL.midDropFactor == 1.0, "NORMAL mid 1.0x");
        check(PrelobbyState.MatchPace.NORMAL.phaseTimeFactor == 1.0, "NORMAL phase 1.0x");

        check(PrelobbyState.MatchPace.FAST.forgeSpeedMult == 1.5, "FAST forge 1.5x");
        check(PrelobbyState.MatchPace.FAST.midDropFactor == 0.75, "FAST mid -25%");
        check(PrelobbyState.MatchPace.FAST.phaseTimeFactor == 0.70, "FAST phase -30%");

        check(PrelobbyState.MatchPace.FRENETIC.forgeSpeedMult == 2.0, "FRENETIC forge 2.0x");
        check(PrelobbyState.MatchPace.FRENETIC.midDropFactor == 0.55, "FRENETIC mid -45%");
        check(PrelobbyState.MatchPace.FRENETIC.phaseTimeFactor == 0.55, "FRENETIC phase -45%");

        Match match = new Match(2, 1, Match.Mode.CLASSIC, 42L);
        check(match.duration() == 1500, "CLASSIC base duration 1500s");
        match.setClassicPaceFactor(PrelobbyState.MatchPace.FAST.phaseTimeFactor);
        check(match.duration() == 1050, "FAST scaled duration 1050s");
        match.setClassicPaceFactor(PrelobbyState.MatchPace.FRENETIC.phaseTimeFactor);
        check(match.duration() == 825, "FRENETIC scaled duration 825s");

        // 3. FragileBridgeTracker: 14s / 10s, exclusions, warning window, FIFO expiry, reset cleanup
        check(FragileBridgeTracker.ttlMsForPace(false) == 14_000L, "normal/fast TTL 14s");
        check(FragileBridgeTracker.ttlMsForPace(true) == 10_000L, "frenetic TTL 10s");
        check(FragileBridgeTracker.isExcludedMaterial("OBSIDIAN"), "obsidian excluded");
        check(FragileBridgeTracker.isExcludedMaterial("GLASS"), "glass excluded");
        check(FragileBridgeTracker.isExcludedMaterial("RED_STAINED_GLASS"), "stained glass excluded");
        check(FragileBridgeTracker.isExcludedMaterial("RED_BED"), "bed excluded");
        check(!FragileBridgeTracker.isExcludedMaterial("WHITE_WOOL"), "wool tracked");
        check(!FragileBridgeTracker.isExcludedMaterial("OAK_PLANKS"), "planks tracked");
        check(FragileBridgeTracker.isWithinRadius(2, 64, 0, 0.5, 64.5, 0.5, 3.0), "block within bed radius 3 excluded");
        check(!FragileBridgeTracker.isWithinRadius(5, 64, 0, 0.5, 64.5, 0.5, 3.0), "block outside bed radius 3 allowed");

        FragileBridgeTracker fb = new FragileBridgeTracker();
        fb.track("a1", 10, 64, 10, "OBSIDIAN", 1000L, 14_000L);
        fb.track("a1", 10, 64, 11, "GLASS", 1000L, 14_000L);
        check(fb.trackedCount("a1") == 0, "excluded materials not queued");

        fb.track("a1", 10, 64, 12, "WHITE_WOOL", 1000L, 14_000L);
        fb.track("a1", 11, 64, 12, "OAK_PLANKS", 3000L, 14_000L);
        check(fb.trackedCount("a1") == 2, "2 eligible blocks queued");

        check(fb.pollWarnings("a1", 11_000L).isEmpty(), "no warn before last 3s");
        List<FragileBridgeTracker.BlockEntry> w1 = fb.pollWarnings("a1", 12_500L);
        check(w1.size() == 1 && w1.get(0).x == 10, "first block warned inside 3s window");
        check(fb.pollWarnings("a1", 12_800L).isEmpty(), "warn emitted only once per block");

        check(fb.pollExpired("a1", 14_999L).isEmpty(), "not expired before 14s");
        List<FragileBridgeTracker.BlockEntry> ex1 = fb.pollExpired("a1", 15_000L);
        check(ex1.size() == 1 && ex1.get(0).x == 10, "FIFO expires first block at 14s");
        check(fb.trackedCount("a1") == 1, "second block still alive");

        fb.clearArena("a1");
        check(fb.isEmpty(), "clearArena empties queue completely");

        // 4. VisualAtmosphere tick/storm metadata
        check(PrelobbyState.VisualAtmosphere.MAP_DEFAULT.timeTick == -1L && !PrelobbyState.VisualAtmosphere.MAP_DEFAULT.storm, "MAP_DEFAULT native");
        check(PrelobbyState.VisualAtmosphere.DAY.timeTick == 6000L && !PrelobbyState.VisualAtmosphere.DAY.storm, "DAY 6000");
        check(PrelobbyState.VisualAtmosphere.SUNSET.timeTick == 12500L && !PrelobbyState.VisualAtmosphere.SUNSET.storm, "SUNSET 12500");
        check(PrelobbyState.VisualAtmosphere.NIGHT.timeTick == 18000L && !PrelobbyState.VisualAtmosphere.NIGHT.storm, "NIGHT 18000");
        check(PrelobbyState.VisualAtmosphere.STORM.storm, "STORM cosmetic rain enabled");

        System.out.println("PASS PrelobbyVotesPhaseATest " + assertions + " assertions");
    }
}

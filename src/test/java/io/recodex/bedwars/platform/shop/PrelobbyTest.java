package io.recodex.bedwars.platform.shop;

import java.util.*;

/** Unit tests for PrelobbyState (team balancing, anti-stacking, voting, countdown, 1.8.8 title limits). */
public final class PrelobbyTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. GUI title limits <= 30 chars for 1.8.8
        check(PrelobbyState.TEAMS_TITLE.length() <= 30, "TEAMS_TITLE <= 30 chars: " + PrelobbyState.TEAMS_TITLE.length());
        check(PrelobbyState.VOTES_TITLE.length() <= 30, "VOTES_TITLE <= 30 chars: " + PrelobbyState.VOTES_TITLE.length());

        // 2. Manual anti-stacking & teamSize limit
        PrelobbyState st = new PrelobbyState(2, 2);
        UUID a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID c = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID d = UUID.fromString("00000000-0000-0000-0000-000000000004");
        check(st.trySelectTeam(a, 0) == PrelobbyState.SelectResult.OK, "a joins team 0");
        check(st.trySelectTeam(a, 0) == PrelobbyState.SelectResult.ALREADY_IN_TEAM, "a already in team 0");
        check(st.trySelectTeam(b, 0) == PrelobbyState.SelectResult.UNBALANCED, "b blocked from stacking 2v0");
        check(st.trySelectTeam(b, 1) == PrelobbyState.SelectResult.OK, "b joins team 1 (1v1)");
        check(st.trySelectTeam(c, 0) == PrelobbyState.SelectResult.OK, "c joins team 0 (2v1)");
        check(st.trySelectTeam(d, 0) == PrelobbyState.SelectResult.TEAM_FULL, "d blocked from full team 0");
        st.selectRandom(c);
        check(st.selectedTeam(c) == null, "c back to random");

        // 3. Deterministic balancing for 2, 3, 4, 5, 8 players & abort if 1 team left
        for (int n : new int[]{2, 3, 4, 5, 8}) {
            PrelobbyState bal = new PrelobbyState(n >= 5 ? 4 : 2, 4);
            List<UUID> ps = new ArrayList<>();
            for (int i = 0; i < n; i++) ps.add(UUID.randomUUID());
            Map<UUID, Integer> res = bal.resolveFinalTeams(ps);
            check(res != null && res.size() == n, "balanced assignment for " + n + " players");
            int[] cnt = new int[bal.teamCount()];
            for (int t : res.values()) cnt[t]++;
            int min = Integer.MAX_VALUE, max = 0;
            for (int x : cnt) { min = Math.min(min, x); max = Math.max(max, x); }
            check(max - min <= 1, "even spread for " + n + " players");
        }
        PrelobbyState solo = new PrelobbyState(2, 2);
        check(solo.resolveFinalTeams(Collections.singletonList(a)) == null, "abort when only 1 player / 1 team");

        // 4. Voting: 1 vote per category, switch without duplicate, lock <= 3s, deterministic ties
        PrelobbyState v = new PrelobbyState(2, 2);
        check(v.voteMode(a, ClassicMechanics.ClassicProfile.PLUS, 15) == PrelobbyState.VoteResult.OK, "a votes PLUS");
        check(v.voteMode(a, ClassicMechanics.ClassicProfile.PURO, 15) == PrelobbyState.VoteResult.OK, "a switches to PURO");
        check(v.countMode(ClassicMechanics.ClassicProfile.PLUS) == 0 && v.countMode(ClassicMechanics.ClassicProfile.PURO) == 1, "no duplicate vote");
        check(v.voteMode(b, ClassicMechanics.ClassicProfile.PLUS, 10) == PrelobbyState.VoteResult.OK, "b votes PLUS");
        check(v.winningMode() == ClassicMechanics.ClassicProfile.PURO, "tie breaks deterministically to PURO");
        check(v.voteMode(c, ClassicMechanics.ClassicProfile.PLUS, 3) == PrelobbyState.VoteResult.LOCKED, "mode vote locked at 3s");
        check(v.voteCombat(a, AlmaEmy.CombatProfile.TACTICAL, 10) == PrelobbyState.VoteResult.OK, "a votes TACTICAL");
        check(v.voteCombat(b, AlmaEmy.CombatProfile.FAST, 10) == PrelobbyState.VoteResult.OK, "b votes FAST");
        check(v.winningCombat() == AlmaEmy.CombatProfile.FAST, "tie breaks deterministically to FAST");
        check(v.voteCombat(c, AlmaEmy.CombatProfile.TACTICAL, 2) == PrelobbyState.VoteResult.LOCKED, "combat vote locked at 2s");
        v.removePlayer(a);
        check(v.countMode(ClassicMechanics.ClassicProfile.PURO) == 0 && v.countCombat(AlmaEmy.CombatProfile.TACTICAL) == 0, "votes cleared on leave");
        v.clearAll();
        check(v.countMode(ClassicMechanics.ClassicProfile.PLUS) == 0, "votes cleared on abort");

        // 5. Countdown transitions
        check(PrelobbyState.nextCountdown(15, 1, 2, 4) == -1, "< minPlayers pauses in WAITING");
        check(PrelobbyState.nextCountdown(-1, 2, 2, 4) == 20, ">= minPlayers starts 20s countdown");
        check(PrelobbyState.nextCountdown(18, 4, 2, 4) == 10, "full accelerates to 10s");
        check(PrelobbyState.nextCountdown(6, 4, 2, 4) == 6, "full does not extend countdown below 10s");

        System.out.println("PASS PrelobbyTest " + assertions + " assertions");
    }
}

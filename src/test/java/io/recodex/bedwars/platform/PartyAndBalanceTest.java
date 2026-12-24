package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

public final class PartyAndBalanceTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        PartyService ps = new PartyService();
        UUID leader = UUID.randomUUID(), p2 = UUID.randomUUID(), s1 = UUID.randomUUID(), s2 = UUID.randomUUID();

        check(!ps.invite(leader, leader, 1000L), "cannot invite self");
        check(ps.invite(leader, p2, 1000L), "leader invites p2");
        check(ps.accept(p2, 2000L), "p2 accepts invite");
        check(ps.partyOf(p2) != null && ps.partyOf(p2).members.size() == 2, "party has 2 members");

        // Balance: party stays together on same team, solos balanced fairly
        Map<UUID, Integer> teams = ps.balanceTeams(Arrays.asList(leader, p2, s1, s2), 2, 2);
        check(teams.get(leader).equals(teams.get(p2)), "party assigned to same team");
        check(teams.get(s1).equals(teams.get(s2)) && !teams.get(s1).equals(teams.get(leader)), "solos fill opposite team fairly");

        // Kick & leave
        check(ps.kick(leader, p2) && ps.partyOf(p2) == null, "leader kicks p2");
        check(ps.leave(leader) && ps.partyOf(leader) == null, "leader leaves empty party");

        System.out.println("PASS PartyAndBalanceTest " + assertions + " assertions");
    }
}

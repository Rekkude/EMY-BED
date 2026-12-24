package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Integrated lightweight party system + fair team auto-balancer (1.8.8-safe, pure Java).
 */
public final class PartyService {
    public static final long INVITE_TTL_MS = 60_000L;

    public static final class Party {
        public final UUID leader;
        public final List<UUID> members = new ArrayList<>();

        Party(UUID leader) {
            this.leader = leader;
            this.members.add(leader);
        }

        public List<UUID> snapshot() {
            return new ArrayList<>(members);
        }
    }

    private final Map<UUID, Party> partyByMember = new HashMap<>();
    private final Map<UUID, UUID> pendingInvites = new HashMap<>(); // target -> leader
    private final Map<UUID, Long> inviteExpires = new HashMap<>();

    public Party getOrCreate(UUID leader) {
        Party p = partyByMember.get(leader);
        if (p != null) return p;
        p = new Party(leader);
        partyByMember.put(leader, p);
        return p;
    }

    public Party partyOf(UUID playerId) {
        return partyByMember.get(playerId);
    }

    public boolean invite(UUID leader, UUID target, long nowMs) {
        if (leader == null || target == null || leader.equals(target)) return false;
        getOrCreate(leader);
        pendingInvites.put(target, leader);
        inviteExpires.put(target, nowMs + INVITE_TTL_MS);
        return true;
    }

    public boolean accept(UUID target, long nowMs) {
        UUID leader = pendingInvites.remove(target);
        Long exp = inviteExpires.remove(target);
        if (leader == null || exp == null || nowMs > exp) return false;
        Party existing = partyByMember.get(target);
        if (existing != null) leave(target);
        Party p = getOrCreate(leader);
        if (!p.members.contains(target)) p.members.add(target);
        partyByMember.put(target, p);
        return true;
    }

    public boolean leave(UUID playerId) {
        Party p = partyByMember.remove(playerId);
        if (p == null) return false;
        p.members.remove(playerId);
        if (p.members.isEmpty()) return true;
        if (p.leader.equals(playerId)) {
            Party next = new Party(p.members.get(0));
            next.members.clear();
            next.members.addAll(p.members);
            for (UUID m : next.members) partyByMember.put(m, next);
        }
        return true;
    }

    public boolean kick(UUID leader, UUID target) {
        Party p = partyByMember.get(leader);
        if (p == null || !p.leader.equals(leader) || leader.equals(target)) return false;
        if (!p.members.remove(target)) return false;
        partyByMember.remove(target);
        return true;
    }

    /** Assigns parties together where team capacity allows, then fairly balances solo players. */
    public Map<UUID, Integer> balanceTeams(List<UUID> players, int teamCount, int capacity) {
        Map<UUID, Integer> assigned = new LinkedHashMap<>();
        int[] counts = new int[Math.max(1, teamCount)];
        Set<UUID> placed = new HashSet<>();

        // 1. Place whole parties first
        Set<Party> seenParties = new HashSet<>();
        for (UUID id : players) {
            Party p = partyByMember.get(id);
            if (p == null || !seenParties.add(p)) continue;
            List<UUID> group = new ArrayList<>();
            for (UUID m : p.members) if (players.contains(m) && !placed.contains(m)) group.add(m);
            if (group.isEmpty()) continue;
            int best = findSmallestTeamFitting(counts, capacity, group.size());
            if (best >= 0) {
                for (UUID m : group) {
                    assigned.put(m, best);
                    placed.add(m);
                    counts[best]++;
                }
            }
        }

        // 2. Fairly balance remaining solo players
        for (UUID id : players) {
            if (placed.contains(id)) continue;
            int best = findSmallestTeamFitting(counts, capacity, 1);
            if (best < 0) best = 0;
            assigned.put(id, best);
            placed.add(id);
            counts[best]++;
        }
        return assigned;
    }

    private static int findSmallestTeamFitting(int[] counts, int capacity, int needed) {
        int best = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] + needed > capacity) continue;
            if (best < 0 || counts[i] < counts[best]) best = i;
        }
        return best;
    }

    public void clearAll() {
        partyByMember.clear();
        pendingInvites.clear();
        inviteExpires.clear();
    }
}

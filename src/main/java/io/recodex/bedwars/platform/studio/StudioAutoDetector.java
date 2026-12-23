package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Bounded auto-detection proposal builder for EMY STUDIO PRO (MIT Clean-Room).
 * Scans loaded-chunk block snapshots and proposes beds, diamond/emerald generators,
 * team chests and ender chests (linked to nearest bed <= 15 blocks).
 * NEVER overwrites arena state automatically — requires explicit apply().
 */
public final class StudioAutoDetector {
    public static final int MAX_SCAN_RADIUS = 80;
    public static final int MAX_CHEST_BED_DISTANCE = 15;

    public enum BlockKind {
        BED,
        DIAMOND_BLOCK,
        EMERALD_BLOCK,
        CHEST,
        ENDER_CHEST
    }

    public static final class ScannedBlock {
        public final Vec3i pos;
        public final BlockKind kind;
        public final int colorTeamHint; // -1 if unknown (e.g. 1.8.8)

        public ScannedBlock(Vec3i pos, BlockKind kind, int colorTeamHint) {
            this.pos = Objects.requireNonNull(pos, "pos");
            this.kind = Objects.requireNonNull(kind, "kind");
            this.colorTeamHint = colorTeamHint;
        }
    }

    public static final class DetectionProposal {
        public final Map<Integer, Vec3i> beds;
        public final List<Vec3i> diamondGenerators;
        public final List<Vec3i> emeraldGenerators;
        public final Map<Integer, Vec3i> teamChests;
        public final Map<Integer, Vec3i> enderChests;
        public final int skippedDuplicates;
        private boolean applied;

        public DetectionProposal(
                Map<Integer, Vec3i> beds,
                List<Vec3i> diamondGenerators,
                List<Vec3i> emeraldGenerators,
                Map<Integer, Vec3i> teamChests,
                Map<Integer, Vec3i> enderChests,
                int skippedDuplicates) {
            this.beds = Collections.unmodifiableMap(new LinkedHashMap<>(beds));
            this.diamondGenerators = Collections.unmodifiableList(new ArrayList<>(diamondGenerators));
            this.emeraldGenerators = Collections.unmodifiableList(new ArrayList<>(emeraldGenerators));
            this.teamChests = Collections.unmodifiableMap(new LinkedHashMap<>(teamChests));
            this.enderChests = Collections.unmodifiableMap(new LinkedHashMap<>(enderChests));
            this.skippedDuplicates = skippedDuplicates;
        }

        public boolean isApplied() { return applied; }
        public boolean isEmpty() {
            return beds.isEmpty() && diamondGenerators.isEmpty() && emeraldGenerators.isEmpty()
                    && teamChests.isEmpty() && enderChests.isEmpty();
        }

        public String summary() {
            return "Camas: " + beds.size()
                    + " | Diam.: " + diamondGenerators.size()
                    + " | Esm.: " + emeraldGenerators.size()
                    + " | Cofres: " + teamChests.size()
                    + " | Ender: " + enderChests.size();
        }

        /** Apply the proposal to the target StudioArenaState only after explicit confirmation. */
        public void apply(StudioArenaState target) {
            if (applied) return;
            for (Map.Entry<Integer, Vec3i> e : beds.entrySet()) {
                target.ensureTeam(e.getKey()).bedHead = e.getValue();
            }
            for (Vec3i d : diamondGenerators) {
                if (!target.diamondGenerators.contains(d)) target.diamondGenerators.add(d);
            }
            for (Vec3i em : emeraldGenerators) {
                if (!target.emeraldGenerators.contains(em)) target.emeraldGenerators.add(em);
            }
            for (Map.Entry<Integer, Vec3i> e : teamChests.entrySet()) {
                target.assignTeamChest(e.getKey(), e.getValue());
            }
            for (Map.Entry<Integer, Vec3i> e : enderChests.entrySet()) {
                target.assignEnderChest(e.getKey(), e.getValue());
            }
            applied = true;
        }
    }

    private StudioAutoDetector() {}

    /** Build a safe confirmation proposal from scanned blocks without mutating the arena. */
    public static DetectionProposal analyze(List<ScannedBlock> scanned, int maxTeams, Map<Integer, Vec3i> existingBeds) {
        int teamLimit = Math.max(2, Math.min(8, maxTeams));
        Map<Integer, Vec3i> beds = new LinkedHashMap<>();
        if (existingBeds != null) {
            beds.putAll(existingBeds);
        }
        List<Vec3i> diamonds = new ArrayList<>();
        List<Vec3i> emeralds = new ArrayList<>();
        List<Vec3i> chests = new ArrayList<>();
        List<Vec3i> enderChests = new ArrayList<>();
        List<ScannedBlock> uncoloredBeds = new ArrayList<>();

        for (ScannedBlock b : scanned) {
            switch (b.kind) {
                case BED:
                    if (b.colorTeamHint >= 0 && b.colorTeamHint < teamLimit && !beds.containsKey(b.colorTeamHint)) {
                        beds.put(b.colorTeamHint, b.pos);
                    } else if (!beds.containsValue(b.pos)) {
                        uncoloredBeds.add(b);
                    }
                    break;
                case DIAMOND_BLOCK:
                    if (!diamonds.contains(b.pos)) diamonds.add(b.pos);
                    break;
                case EMERALD_BLOCK:
                    if (!emeralds.contains(b.pos)) emeralds.add(b.pos);
                    break;
                case CHEST:
                    if (!chests.contains(b.pos)) chests.add(b.pos);
                    break;
                case ENDER_CHEST:
                    if (!enderChests.contains(b.pos)) enderChests.add(b.pos);
                    break;
            }
        }

        // Assign uncolored beds (e.g. 1.8.8) to first free team slots deterministically.
        for (ScannedBlock b : uncoloredBeds) {
            for (int t = 0; t < teamLimit; t++) {
                if (!beds.containsKey(t)) {
                    beds.put(t, b.pos);
                    break;
                }
            }
        }

        // Link CHEST / ENDER_CHEST to the nearest bed within <= 15 blocks (no duplicates across teams).
        int maxDistSq = MAX_CHEST_BED_DISTANCE * MAX_CHEST_BED_DISTANCE;
        Map<Integer, Vec3i> teamChests = new LinkedHashMap<>();
        Map<Integer, Vec3i> linkedEnders = new LinkedHashMap<>();
        Set<Vec3i> usedChests = new HashSet<>();
        Set<Vec3i> usedEnders = new HashSet<>();
        int skipped = 0;

        for (Vec3i pos : chests) {
            int nearest = findNearestTeam(pos, beds, maxDistSq);
            if (nearest >= 0) {
                if (!teamChests.containsKey(nearest) && usedChests.add(pos)) {
                    teamChests.put(nearest, pos);
                } else {
                    skipped++;
                }
            }
        }
        for (Vec3i pos : enderChests) {
            int nearest = findNearestTeam(pos, beds, maxDistSq);
            if (nearest >= 0) {
                if (!linkedEnders.containsKey(nearest) && usedEnders.add(pos)) {
                    linkedEnders.put(nearest, pos);
                } else {
                    skipped++;
                }
            }
        }

        return new DetectionProposal(beds, diamonds, emeralds, teamChests, linkedEnders, skipped);
    }

    private static int findNearestTeam(Vec3i pos, Map<Integer, Vec3i> beds, long maxDistSq) {
        int bestTeam = -1;
        long bestDistSq = maxDistSq + 1;
        for (Map.Entry<Integer, Vec3i> e : beds.entrySet()) {
            long d2 = pos.distanceSquared(e.getValue());
            if (d2 <= maxDistSq && d2 < bestDistSq) {
                bestDistSq = d2;
                bestTeam = e.getKey();
            }
        }
        return bestTeam;
    }
}

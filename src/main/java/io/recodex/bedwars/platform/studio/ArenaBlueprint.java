package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Mode-reusable Arena Studio 2.0 blueprint supporting island placement,
 * symmetric radial generation, FRACTURE sockets/bridges, and immutable snapshots
 * for Undo/Redo history and dry-run previews.
 */
public final class ArenaBlueprint {
    public static final class TeamLayout {
        public final int teamIndex;
        public final Vec3i origin;
        public final int rotationQuarterTurns;
        public final boolean mirroredX;
        public final Vec3i spawn;
        public final Vec3i anchor;
        public final Vec3i generator;
        public final Vec3i alternateSocket;
        public final Vec3i shop;

        public TeamLayout(
                int teamIndex,
                Vec3i origin,
                int rotationQuarterTurns,
                boolean mirroredX,
                Vec3i spawn,
                Vec3i anchor,
                Vec3i generator,
                Vec3i alternateSocket,
                Vec3i shop) {
            this.teamIndex = teamIndex;
            this.origin = Objects.requireNonNull(origin, "origin");
            this.rotationQuarterTurns = ((rotationQuarterTurns % 4) + 4) % 4;
            this.mirroredX = mirroredX;
            this.spawn = spawn;
            this.anchor = anchor;
            this.generator = generator;
            this.alternateSocket = alternateSocket;
            this.shop = shop;
        }
    }

    private static final Set<String> ALLOWED_MODES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("EVOLUTION", "BLITZ", "CLASSIC", "FRACTURE")));

    private final String id;
    private final String mode;
    private final int radius;
    private final int floorY;
    private final int maxHeight;
    private final Vec3i relay;
    private final List<TeamLayout> teams;
    private final Set<Vec3i> bridgeCells;
    private final Map<Vec3i, String> blocks;

    public ArenaBlueprint(
            String id,
            String mode,
            int radius,
            int floorY,
            int maxHeight,
            Vec3i relay,
            List<TeamLayout> teams,
            Set<Vec3i> bridgeCells,
            Map<Vec3i, String> blocks) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_-]{0,23}")) {
            throw new IllegalArgumentException("Arena ID invalido: " + id);
        }
        if (radius < 16 || radius > 256) {
            throw new IllegalArgumentException("Radio fuera de rango (16-256): " + radius);
        }
        this.id = id;
        String normalizedMode = mode == null ? "EVOLUTION" : mode.toUpperCase(Locale.ROOT);
        if (!ALLOWED_MODES.contains(normalizedMode)) {
            throw new IllegalArgumentException("Modalidad desconocida: " + mode);
        }
        this.mode = normalizedMode;
        this.radius = radius;
        this.floorY = floorY;
        this.maxHeight = maxHeight;
        this.relay = relay;
        this.teams = Collections.unmodifiableList(new ArrayList<>(teams));
        this.bridgeCells = Collections.unmodifiableSet(new LinkedHashSet<>(bridgeCells));
        this.blocks = Collections.unmodifiableMap(new LinkedHashMap<>(blocks));
    }

    public String id() { return id; }
    public String mode() { return mode; }
    public int radius() { return radius; }
    public int floorY() { return floorY; }
    public int maxHeight() { return maxHeight; }
    public Vec3i relay() { return relay; }
    public List<TeamLayout> teams() { return teams; }
    public Set<Vec3i> bridgeCells() { return bridgeCells; }
    public Map<Vec3i, String> blocks() { return blocks; }

    public ArenaBlueprint withMode(String newMode) {
        return new ArenaBlueprint(id, newMode, radius, floorY, maxHeight, relay, teams, bridgeCells, blocks);
    }

    /**
     * Duplicate one reusable island template symmetrically around a central relay.
     * Supports 2, 4, or 8 teams using exact integer quarter-turn alignment for 2/4 teams
     * and radial placement for 8 teams.
     */
    public static ArenaBlueprint generateSymmetric(
            String id,
            String mode,
            IslandTemplate template,
            int teamCount,
            int distanceFromRelay,
            Vec3i relay,
            int radius,
            int floorY,
            int maxHeight) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(relay, "relay");
        if (teamCount != 2 && teamCount != 4 && teamCount != 8) {
            throw new IllegalArgumentException("generateSymmetric soporta 2, 4 u 8 equipos");
        }
        if (distanceFromRelay < 12 || distanceFromRelay > radius - 4) {
            throw new IllegalArgumentException("Distancia desde relevo fuera de limites");
        }

        List<TeamLayout> layouts = new ArrayList<>(teamCount);
        Map<Vec3i, String> worldBlocks = new LinkedHashMap<>();

        for (int i = 0; i < teamCount; i++) {
            double angle = 2.0 * Math.PI * i / teamCount;
            int ox = relay.x + (int) Math.round(Math.cos(angle) * distanceFromRelay);
            int oz = relay.z + (int) Math.round(Math.sin(angle) * distanceFromRelay);
            Vec3i origin = new Vec3i(ox, relay.y, oz);
            int quarterTurns = (int) Math.round((angle * 2.0) / Math.PI) % 4;
            IslandTemplate oriented = template.rotateY(quarterTurns);
            for (Map.Entry<Vec3i, String> entry : oriented.placeAt(origin).entrySet()) {
                if (worldBlocks.put(entry.getKey(), entry.getValue()) != null) {
                    throw new IllegalArgumentException("Superposicion de bloques entre islas en " + entry.getKey());
                }
            }

            layouts.add(new TeamLayout(
                    i,
                    origin,
                    quarterTurns,
                    false,
                    oriented.spawn() == null ? null : origin.add(oriented.spawn()),
                    oriented.anchor() == null ? null : origin.add(oriented.anchor()),
                    oriented.generator() == null ? null : origin.add(oriented.generator()),
                    oriented.alternateSocket() == null ? null : origin.add(oriented.alternateSocket()),
                    oriented.shop() == null ? null : origin.add(oriented.shop())));
        }

        return new ArenaBlueprint(
                id,
                mode,
                radius,
                floorY,
                maxHeight,
                relay,
                layouts,
                Collections.<Vec3i>emptySet(),
                worldBlocks);
    }

    /** Create a new blueprint with one extra FRACTURE dynamic bridge cell. */
    public ArenaBlueprint addBridgeCell(Vec3i cell) {
        Set<Vec3i> next = new LinkedHashSet<>(bridgeCells);
        next.add(Objects.requireNonNull(cell, "cell"));
        return new ArenaBlueprint(id, mode, radius, floorY, maxHeight, relay, teams, next, blocks);
    }

    /** Create a new blueprint with an alternate island layout (e.g. after mirror/rotate). */
    public ArenaBlueprint replaceTeam(int teamIndex, TeamLayout updated, Map<Vec3i, String> updatedBlocks) {
        List<TeamLayout> next = new ArrayList<>(teams);
        next.set(teamIndex, Objects.requireNonNull(updated, "updated"));
        return new ArenaBlueprint(id, mode, radius, floorY, maxHeight, relay, next, bridgeCells, updatedBlocks);
    }
}

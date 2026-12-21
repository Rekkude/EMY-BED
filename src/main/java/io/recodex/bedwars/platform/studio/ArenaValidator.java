package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Spatial, symmetry, socket, bridge, and balance validator for Arena Studio 2.0.
 * Never mutates the world; returns structured diagnostics.
 */
public final class ArenaValidator {
    public enum Severity { ERROR, WARNING }

    public static final class Issue {
        public final Severity severity;
        public final String code;
        public final String message;

        public Issue(Severity severity, String code, String message) {
            this.severity = severity;
            this.code = code;
            this.message = message;
        }

        @Override
        public String toString() {
            return "[" + severity + "] " + code + ": " + message;
        }
    }

    public static final class Report {
        public final List<Issue> issues;

        public Report(List<Issue> issues) {
            this.issues = Collections.unmodifiableList(new ArrayList<>(issues));
        }

        public boolean valid() {
            for (Issue i : issues) {
                if (i.severity == Severity.ERROR) return false;
            }
            return true;
        }

        public int errorCount() {
            int c = 0;
            for (Issue i : issues) if (i.severity == Severity.ERROR) c++;
            return c;
        }

        public int warningCount() {
            int c = 0;
            for (Issue i : issues) if (i.severity == Severity.WARNING) c++;
            return c;
        }
    }

    private ArenaValidator() {}

    public static Report validate(ArenaBlueprint bp) {
        List<Issue> issues = new ArrayList<>();
        if (bp.relay() == null) {
            issues.add(new Issue(Severity.ERROR, "RELAY_MISSING", "Falta relevo central"));
            return new Report(issues);
        }
        if (!inside(bp, bp.relay())) {
            issues.add(new Issue(Severity.ERROR, "RELAY_BOUNDS", "Relevo central fuera de limites verticales"));
        }
        if (bp.teams().size() < 2 || bp.teams().size() > 8) {
            issues.add(new Issue(Severity.ERROR, "TEAM_COUNT", "Se requieren entre 2 y 8 equipos"));
        }
        if (bp.blocks().isEmpty()) {
            issues.add(new Issue(Severity.ERROR, "EMPTY_TERRAIN", "La arena no contiene bloques de terreno"));
        }
        for (Vec3i blockPos : bp.blocks().keySet()) {
            if (!inside(bp, blockPos)) {
                issues.add(new Issue(Severity.ERROR, "BLOCK_OUT_OF_BOUNDS", "Bloque fuera de los limites de la arena: " + blockPos));
                break;
            }
        }

        Set<Integer> seenTeams = new HashSet<>();
        Set<Vec3i> sockets = new HashSet<>();
        Set<Vec3i> spawns = new HashSet<>();
        double minRelayDist = Double.MAX_VALUE;
        double maxRelayDist = 0;

        for (ArenaBlueprint.TeamLayout t : bp.teams()) {
            int num = t.teamIndex + 1;
            if (!seenTeams.add(t.teamIndex)) {
                issues.add(new Issue(Severity.ERROR, "TEAM_INDEX_DUPLICATE", "Indice de equipo duplicado: " + num));
                continue;
            }
            if (t.spawn == null || t.anchor == null || t.generator == null) {
                issues.add(new Issue(Severity.ERROR, "TEAM_MARKER_MISSING", "Faltan marcadores obligatorios en equipo " + num));
                continue;
            }
            if (!inside(bp, t.spawn) || !inside(bp, t.anchor) || !inside(bp, t.generator)) {
                issues.add(new Issue(Severity.ERROR, "TEAM_OUT_OF_BOUNDS", "Marcador fuera de limites en equipo " + num));
            }
            if (!sockets.add(t.anchor)) {
                issues.add(new Issue(Severity.ERROR, "ANCHOR_DUPLICATE", "Nexo duplicado en equipo " + num));
            }
            spawns.add(t.spawn);

            long spawnToAnchor = t.spawn.distanceSquared(t.anchor);
            if (spawnToAnchor > 196) {
                issues.add(new Issue(Severity.ERROR, "ANCHOR_TOO_FAR", "Nexo demasiado lejos del spawn en equipo " + num));
            }

            double dRelay = t.spawn.horizontalDistance(bp.relay());
            if (dRelay < 8.0) {
                issues.add(new Issue(Severity.ERROR, "SPAWN_TOO_CLOSE_RELAY", "Spawn demasiado cerca del relevo en equipo " + num));
            }
            minRelayDist = Math.min(minRelayDist, dRelay);
            maxRelayDist = Math.max(maxRelayDist, dRelay);

            for (ArenaBlueprint.TeamLayout other : bp.teams()) {
                if (other.teamIndex < t.teamIndex && other.spawn != null) {
                    if (t.spawn.distanceSquared(other.spawn) < 100) {
                        issues.add(new Issue(Severity.ERROR, "BASES_TOO_CLOSE",
                                "Bases demasiado juntas: equipos " + (other.teamIndex + 1) + " y " + num));
                    }
                }
            }

            if (t.shop == null) {
                issues.add(new Issue(Severity.WARNING, "SHOP_UNSET", "Equipo " + num + " sin marcador de tienda visual"));
            }
        }

        if (bp.teams().size() >= 2 && minRelayDist < Double.MAX_VALUE && (maxRelayDist - minRelayDist) > 2.5) {
            issues.add(new Issue(Severity.WARNING, "SYMMETRY_DRIFT",
                    String.format(Locale.ROOT, "Asimetria radial detectada: diferencia %.2f bloques desde el relevo", (maxRelayDist - minRelayDist))));
        }

        if ("FRACTURE".equals(bp.mode())) {
            validateFracture(bp, issues, sockets, spawns);
        }

        return new Report(issues);
    }

    private static void validateFracture(
            ArenaBlueprint bp,
            List<Issue> issues,
            Set<Vec3i> sockets,
            Set<Vec3i> spawns) {
        if (bp.teams().size() != 2) {
            issues.add(new Issue(Severity.ERROR, "FRACTURE_TEAMS", "FRACTURE v0.2/v0.3 requiere exactamente 2 equipos"));
        }
        for (ArenaBlueprint.TeamLayout t : bp.teams()) {
            int num = t.teamIndex + 1;
            if (t.alternateSocket == null) {
                issues.add(new Issue(Severity.ERROR, "FRACTURE_ALT_MISSING", "Falta socket alternativo en equipo " + num));
            } else {
                if (!inside(bp, t.alternateSocket)) {
                    issues.add(new Issue(Severity.ERROR, "FRACTURE_ALT_BOUNDS", "Socket alternativo fuera de limites en equipo " + num));
                }
                if (!sockets.add(t.alternateSocket)) {
                    issues.add(new Issue(Severity.ERROR, "FRACTURE_SOCKET_COLLISION", "Colision de socket en equipo " + num));
                }
            }
        }
        int bridges = bp.bridgeCells().size();
        if (bridges < 2 || bridges > 64) {
            issues.add(new Issue(Severity.ERROR, "FRACTURE_BRIDGE_COUNT", "FRACTURE requiere entre 2 y 64 celdas de puente dinamico"));
        }
        for (Vec3i cell : bp.bridgeCells()) {
            if (!inside(bp, cell)) {
                issues.add(new Issue(Severity.ERROR, "FRACTURE_BRIDGE_BOUNDS", "Celda de puente fuera de limites: " + cell));
            }
            if (sockets.contains(cell) || spawns.contains(cell)) {
                issues.add(new Issue(Severity.ERROR, "FRACTURE_BRIDGE_COLLISION", "Celda de puente colisiona con socket/spawn: " + cell));
            }
            String existing = bp.blocks().get(cell);
            if (existing != null && !"AIR".equals(existing)) {
                issues.add(new Issue(Severity.ERROR, "FRACTURE_BRIDGE_OCCUPIED", "Celda de puente sobre bloque solido (" + existing + "): " + cell));
            }
        }
    }

    private static boolean inside(ArenaBlueprint bp, Vec3i v) {
        Vec3i r = bp.relay();
        long dx = (long) v.x - r.x;
        long dz = (long) v.z - r.z;
        long rad = bp.radius();
        return dx >= -rad && dx <= rad
                && dz >= -rad && dz <= rad
                && v.y > bp.floorY()
                && v.y < bp.maxHeight() - 2;
    }
}

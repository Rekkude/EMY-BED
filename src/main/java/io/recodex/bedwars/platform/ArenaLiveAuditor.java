package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java fast map self-auditor (<1ms, 1.8.8 & 1.21.4 safe).
 * Reports LISTO, AVISO, or BLOQUEANTE with exact (x, y, z) and material.
 */
public final class ArenaLiveAuditor {
    public enum Status {
        LISTO,
        AVISO,
        BLOQUEANTE
    }

    public static final class Finding {
        public final Status status;
        public final String message;

        public Finding(Status status, String message) {
            this.status = status;
            this.message = message;
        }

        public String format() {
            String prefix = status == Status.BLOQUEANTE ? "\u00a7c\u2716 BLOQUEANTE: "
                    : (status == Status.AVISO ? "\u00a7e\u26a0 AVISO: " : "\u00a7a\u2713 LISTO: ");
            return prefix + message;
        }
    }

    public static final class Report {
        public final List<Finding> findings = new ArrayList<>();

        public void add(Status status, String message) {
            findings.add(new Finding(status, message));
        }

        public boolean hasBlockers() {
            for (Finding f : findings) if (f.status == Status.BLOQUEANTE) return true;
            return false;
        }

        public Status overall() {
            boolean warn = false;
            for (Finding f : findings) {
                if (f.status == Status.BLOQUEANTE) return Status.BLOQUEANTE;
                if (f.status == Status.AVISO) warn = true;
            }
            return warn ? Status.AVISO : Status.LISTO;
        }
    }

    private ArenaLiveAuditor() {}

    public static void checkSpawn(Report r, int team, int x, int y, int z, boolean groundSolid, String headMat, String feetMat) {
        if (!groundSolid) {
            r.add(Status.BLOQUEANTE, "Spawn equipo " + (team + 1) + " sin suelo s\u00f3lido en (" + x + "," + y + "," + z + ")");
        }
        if (feetMat != null && !"AIR".equals(feetMat)) {
            r.add(Status.BLOQUEANTE, "Spawn equipo " + (team + 1) + " obstruido en (" + x + "," + y + "," + z + ") [" + feetMat + "]");
        } else if (headMat != null && !"AIR".equals(headMat)) {
            r.add(Status.BLOQUEANTE, "Spawn equipo " + (team + 1) + " obstruido en (" + x + "," + (y + 1) + "," + z + ") [" + headMat + "]");
        }
    }

    public static void checkBed(Report r, int team, int x, int y, int z, String matName, boolean inBounds) {
        if (!inBounds) {
            r.add(Status.BLOQUEANTE, "Cama equipo " + (team + 1) + " fuera de l\u00edmites en (" + x + "," + y + "," + z + ")");
            return;
        }
        if (matName == null || (!matName.endsWith("_BED") && !"BED_BLOCK".equals(matName))) {
            r.add(Status.BLOQUEANTE, "Cama equipo " + (team + 1) + " inv\u00e1lida en (" + x + "," + y + "," + z + ") [" + matName + "]");
        }
    }

    public static void checkChestEmpty(Report r, int x, int y, int z, int nonEmptySlots) {
        if (nonEmptySlots > 0) {
            r.add(Status.AVISO, "Cofre con " + nonEmptySlots + " \u00edtems en (" + x + "," + y + "," + z + ")");
        }
    }

    public static void checkCenter(Report r, boolean hasCenter, int x, int y, int z) {
        if (!hasCenter) {
            r.add(Status.BLOQUEANTE, "Falta definir Centro del mapa (" + x + "," + y + "," + z + ")");
        }
    }

    public static void checkPrelobby(Report r, boolean hasPrelobby, boolean floorSolid, int x, int y, int z) {
        if (!hasPrelobby) {
            r.add(Status.AVISO, "Falta definir prelobby; se usar\u00e1 b\u00fasqueda autom\u00e1tica sobre el centro");
        } else if (!floorSolid) {
            r.add(Status.BLOQUEANTE, "Prelobby sin suelo s\u00f3lido en (" + x + "," + y + "," + z + ")");
        }
    }

    public static void checkNpcs(Report r, boolean isBlitz, boolean hasShop, boolean hasUpgrades, boolean hasBank) {
        if (!hasShop) r.add(Status.AVISO, "Falta NPC de tienda; se spawnear\u00e1 por defecto junto al spawn");
        if (!hasUpgrades) r.add(Status.AVISO, "Falta NPC de mejoras; se spawnear\u00e1 por defecto junto al spawn");
        if (isBlitz && !hasBank) r.add(Status.AVISO, "BLITZ: La Banca se spawnear\u00e1 en el centro de la arena");
    }
}

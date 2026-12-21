package io.recodex.bedwars.platform.defense;

import io.recodex.bedwars.platform.studio.Vec3i;
import java.util.*;

/**
 * EMY Smart Defense: hybrid manual + automatic 8-block classic bed protection.
 * Shell layout around a 2-block bed (foot + head along facing direction):
 *   - 2 top blocks (above foot and head)
 *   - 1 front block (beyond head)
 *   - 1 back block (behind foot)
 *   - 2 left blocks (beside foot and head)
 *   - 2 right blocks (beside foot and head)
 * Total = exactly 8 blocks. Never overwrites unauthorized blocks, never rebuilds
 * a destroyed bed, and never auto-repairs while under attack.
 */
public final class SmartDefense {
    public enum Facing {
        NORTH(0, -1),
        SOUTH(0, 1),
        EAST(1, 0),
        WEST(-1, 0);

        public final int dx;
        public final int dz;

        Facing(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }
    }

    public static final int CLASSIC_SHELL_SIZE = 8;

    private SmartDefense() {}

    /** Compute the exact 8-block classic protection shell oriented to the bed facing. */
    public static List<Vec3i> classicShell(Vec3i bedFoot, Facing facing) {
        Objects.requireNonNull(bedFoot, "bedFoot");
        Objects.requireNonNull(facing, "facing");
        int fx = facing.dx, fz = facing.dz;
        // Left perpendicular of (fx, fz) in Minecraft XZ plane
        int lx = -fz, lz = fx;

        Vec3i head = new Vec3i(bedFoot.x + fx, bedFoot.y, bedFoot.z + fz);
        List<Vec3i> shell = new ArrayList<>(CLASSIC_SHELL_SIZE);
        // 2 top
        shell.add(new Vec3i(bedFoot.x, bedFoot.y + 1, bedFoot.z));
        shell.add(new Vec3i(head.x, head.y + 1, head.z));
        // 1 front, 1 back
        shell.add(new Vec3i(head.x + fx, head.y, head.z + fz));
        shell.add(new Vec3i(bedFoot.x - fx, bedFoot.y, bedFoot.z - fz));
        // 2 left
        shell.add(new Vec3i(bedFoot.x + lx, bedFoot.y, bedFoot.z + lz));
        shell.add(new Vec3i(head.x + lx, head.y, head.z + lz));
        // 2 right
        shell.add(new Vec3i(bedFoot.x - lx, bedFoot.y, bedFoot.z - lz));
        shell.add(new Vec3i(head.x - lx, head.y, head.z - lz));
        return Collections.unmodifiableList(shell);
    }

    public static final class BuildPlan {
        public final List<Vec3i> missing;
        public final int alreadyProtected;
        public final int requiredMaterials;
        public final int reservedMaterials;
        public final int refundMaterials;
        public final String blockedReason;

        BuildPlan(List<Vec3i> missing, int alreadyProtected, int reserved, int refund, String blockedReason) {
            this.missing = Collections.unmodifiableList(missing);
            this.alreadyProtected = alreadyProtected;
            this.requiredMaterials = missing.size();
            this.reservedMaterials = reserved;
            this.refundMaterials = refund;
            this.blockedReason = blockedReason;
        }

        public boolean executable() {
            return blockedReason == null && !missing.isEmpty();
        }
    }

    /**
     * Plan only the missing blocks from the 8-block shell, respecting bed state,
     * under-attack lockout, already-placed manual blocks, and player material count.
     */
    public static BuildPlan planClassic(
            Vec3i bedFoot,
            Facing facing,
            Set<Vec3i> occupiedCells,
            boolean bedAlive,
            boolean underAttack,
            int availableMaterials) {
        if (!bedAlive) {
            return new BuildPlan(Collections.<Vec3i>emptyList(), 0, 0, availableMaterials, "Cama destruida");
        }
        if (underAttack) {
            return new BuildPlan(Collections.<Vec3i>emptyList(), 0, 0, availableMaterials, "Defensa bajo ataque");
        }
        List<Vec3i> shell = classicShell(bedFoot, facing);
        List<Vec3i> missing = new ArrayList<>();
        int present = 0;
        for (Vec3i pos : shell) {
            if (occupiedCells != null && occupiedCells.contains(pos)) {
                present++;
            } else {
                missing.add(pos);
            }
        }
        if (missing.isEmpty()) {
            return new BuildPlan(missing, present, 0, availableMaterials, null);
        }
        int needed = missing.size();
        if (availableMaterials < needed) {
            return new BuildPlan(missing, present, 0, availableMaterials,
                    "Materiales insuficientes: necesitas " + needed + ", tienes " + availableMaterials);
        }
        return new BuildPlan(missing, present, needed, availableMaterials - needed, null);
    }

    /** Execute up to {@code budget} blocks per tick from a mutable pending queue. */
    public static List<Vec3i> popSlice(Deque<Vec3i> queue, int budget) {
        if (queue == null || queue.isEmpty() || budget <= 0) {
            return Collections.emptyList();
        }
        List<Vec3i> slice = new ArrayList<>(Math.min(budget, queue.size()));
        for (int i = 0; i < budget && !queue.isEmpty(); i++) {
            slice.add(queue.pollFirst());
        }
        return slice;
    }
}

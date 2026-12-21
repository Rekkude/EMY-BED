package io.recodex.bedwars.studio;

import io.recodex.bedwars.platform.studio.*;
import java.util.*;

/** Standalone unit tests for Arena Studio 2.0 (zero Bukkit dependency). */
public final class ArenaStudio2Test {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    private static IslandTemplate sampleIsland() {
        Map<Vec3i, String> blocks = new LinkedHashMap<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                blocks.put(new Vec3i(dx, 0, dz), "PRISMARINE");
            }
        }
        blocks.put(new Vec3i(3, 1, 0), "BEACON");
        blocks.put(new Vec3i(-2, 1, 2), "SEA_LANTERN");
        return new IslandTemplate(
                "prism_base",
                "prismarine",
                blocks,
                new Vec3i(0, 1, 0),
                new Vec3i(3, 1, 0),
                new Vec3i(-1, 1, 0),
                new Vec3i(-2, 1, 2),
                new Vec3i(0, 1, -2));
    }

    public static void main(String[] args) {
        // 1. Vec3i transforms
        Vec3i v = new Vec3i(3, 5, 1);
        check(v.rotateY(0).equals(v), "rotateY 0 identity");
        check(v.rotateY(1).equals(new Vec3i(-1, 5, 3)), "rotateY 90");
        check(v.rotateY(2).equals(new Vec3i(-3, 5, -1)), "rotateY 180");
        check(v.rotateY(3).equals(new Vec3i(1, 5, -3)), "rotateY 270");
        check(v.rotateY(4).equals(v), "rotateY 360 full cycle");
        check(v.rotateY(-1).equals(v.rotateY(3)), "rotateY negative");
        check(v.mirrorX().equals(new Vec3i(-3, 5, 1)), "mirrorX");
        check(v.mirrorZ().equals(new Vec3i(3, 5, -1)), "mirrorZ");
        check(v.mirrorX().mirrorX().equals(v), "mirrorX involutive");
        check(v.mirrorZ().mirrorZ().equals(v), "mirrorZ involutive");

        // 2. IslandTemplate immutable rotation, mirroring, and placement
        IslandTemplate tpl = sampleIsland();
        int origBlocks = tpl.blocks().size();
        IslandTemplate rot90 = tpl.rotateY(1);
        check(rot90.blocks().size() == origBlocks, "rot90 preserves block count");
        check(rot90.anchor().equals(new Vec3i(0, 1, 3)), "rot90 rotates anchor marker");
        check(tpl.anchor().equals(new Vec3i(3, 1, 0)), "original template unchanged after rot90");
        IslandTemplate mirrored = tpl.mirrorX();
        check(mirrored.anchor().equals(new Vec3i(-3, 1, 0)), "mirrorX flips anchor marker");
        Map<Vec3i, String> placed = tpl.placeAt(new Vec3i(40, 120, 0));
        check("BEACON".equals(placed.get(new Vec3i(43, 121, 0))), "placeAt translates blocks");

        // 3. Symmetric radial generation for 2, 4, and 8 teams
        for (int teamCount : new int[]{2, 4, 8}) {
            ArenaBlueprint bp = ArenaBlueprint.generateSymmetric(
                    "arena_" + teamCount,
                    "EVOLUTION",
                    tpl,
                    teamCount,
                    40,
                    new Vec3i(0, 120, 0),
                    80,
                    90,
                    256);
            check(bp.teams().size() == teamCount, "symmetric team count " + teamCount);
            ArenaValidator.Report report = ArenaValidator.validate(bp);
            check(report.valid(), "symmetric arena valid for " + teamCount + " teams: " + report.issues);
            check(report.warningCount() == 0, "symmetric arena has zero symmetry/shop warnings for " + teamCount);
        }

        // 4. FRACTURE validation (missing bridges, valid bridges, collision detection)
        ArenaBlueprint fracMissing = ArenaBlueprint.generateSymmetric(
                "frac_test", "FRACTURE", tpl, 2, 40, new Vec3i(0, 120, 0), 80, 90, 256);
        ArenaValidator.Report rMissing = ArenaValidator.validate(fracMissing);
        check(!rMissing.valid(), "FRACTURE without bridges must fail");

        ArenaBlueprint fracValid = fracMissing
                .addBridgeCell(new Vec3i(10, 120, 0))
                .addBridgeCell(new Vec3i(11, 120, 0));
        ArenaValidator.Report rValid = ArenaValidator.validate(fracValid);
        check(rValid.valid(), "FRACTURE with 2 valid bridges must pass: " + rValid.issues);

        Vec3i collide = fracValid.teams().get(0).alternateSocket;
        ArenaBlueprint fracCollide = fracValid.addBridgeCell(collide);
        ArenaValidator.Report rCollide = ArenaValidator.validate(fracCollide);
        check(!rCollide.valid(), "FRACTURE bridge colliding with socket must fail");

        // 5. Asymmetry warning detection
        ArenaBlueprint.TeamLayout t0 = fracValid.teams().get(0);
        ArenaBlueprint.TeamLayout t1 = fracValid.teams().get(1);
        ArenaBlueprint.TeamLayout t1Drifted = new ArenaBlueprint.TeamLayout(
                1, t1.origin, t1.rotationQuarterTurns, false,
                t1.spawn.add(new Vec3i(-10, 0, 0)),
                t1.anchor.add(new Vec3i(-10, 0, 0)),
                t1.generator.add(new Vec3i(-10, 0, 0)),
                t1.alternateSocket.add(new Vec3i(-10, 0, 0)),
                t1.shop.add(new Vec3i(-10, 0, 0)));
        ArenaBlueprint asym = new ArenaBlueprint(
                "asym", "EVOLUTION", 80, 90, 256, new Vec3i(0, 120, 0),
                Arrays.asList(t0, t1Drifted), Collections.<Vec3i>emptySet(), fracValid.blocks());
        ArenaValidator.Report rAsym = ArenaValidator.validate(asym);
        check(rAsym.valid(), "asymmetry drift is warning, not fatal error");
        check(rAsym.warningCount() >= 1, "asymmetry drift emits warning");

        // 6. Undo / Redo EditHistory bounds and semantics
        EditHistory<ArenaBlueprint> history = new EditHistory<>(fracMissing, 2);
        check(!history.canUndo() && !history.canRedo(), "initial history empty");
        ArenaBlueprint b3 = fracValid.addBridgeCell(new Vec3i(12, 120, 0));
        ArenaBlueprint b4 = b3.addBridgeCell(new Vec3i(13, 120, 0));
        history.push(fracValid);
        history.push(b3);
        history.push(b4);
        check(history.undoSize() == 2, "history capped at maxEntries=2");
        ArenaBlueprint undone = history.undo();
        check(undone.bridgeCells().size() == 3, "undo restores previous snapshot");
        check(history.canRedo(), "redo available after undo");
        ArenaBlueprint redone = history.redo();
        check(redone.bridgeCells().size() == 4, "redo restores snapshot");

        // 7. Dry-run StudioPreview (never mutates snapshot)
        Map<Vec3i, String> snapshot = new LinkedHashMap<>();
        Vec3i samplePos = fracValid.blocks().keySet().iterator().next();
        String sampleMat = fracValid.blocks().get(samplePos);
        snapshot.put(samplePos, sampleMat);
        int snapSizeBefore = snapshot.size();
        StudioPreview.Diff diff = StudioPreview.compute(snapshot, fracValid);
        check(snapshot.size() == snapSizeBefore, "preview never mutates snapshot");
        check(diff.unchangedCount == 1, "preview skips unchanged block");
        check(diff.changeCount() == fracValid.blocks().size() - 1, "preview reports exact diff count");

        System.out.println("PASS ArenaStudio2Test " + assertions + " assertions");
    }
}

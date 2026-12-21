package io.recodex.bedwars.studio;

import io.recodex.bedwars.platform.studio.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Standalone unit tests for Arena Studio Interactive components. */
public final class StudioInteractiveTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    private static void expectIO(ThrowingRunnable r, String label) {
        try {
            r.run();
            throw new AssertionError("FAIL: expected IOException for " + label);
        } catch (IOException expected) {
            assertions++;
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable { void run() throws IOException; }

    public static void main(String[] args) throws Exception {
        // 1. RegionSelection bounds, volume, and contains
        RegionSelection sel = new RegionSelection(new Vec3i(10, 100, 10), new Vec3i(0, 90, -5));
        check(sel.complete(), "selection complete");
        check(sel.min().equals(new Vec3i(0, 90, -5)), "selection min");
        check(sel.max().equals(new Vec3i(10, 100, 10)), "selection max");
        check(sel.volume() == 11L * 11L * 16L, "selection volume");
        check(sel.withinLimit(), "selection within MAX_VOLUME");
        check(sel.contains(new Vec3i(5, 95, 0)), "selection contains interior");
        check(!sel.contains(new Vec3i(11, 95, 0)), "selection excludes outside");

        RegionSelection huge = new RegionSelection(new Vec3i(0, 0, 0), new Vec3i(100, 100, 100));
        check(!huge.withinLimit(), "oversized selection exceeds MAX_VOLUME");

        // Regression 1: RegionSelection volume overflow protection (2^96 > Long.MAX_VALUE)
        RegionSelection overflowSel = new RegionSelection(
                new Vec3i(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE),
                new Vec3i(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        check(overflowSel.volume() == Long.MAX_VALUE, "regression 1: overflow volume saturates to Long.MAX_VALUE");
        check(!overflowSel.withinLimit(), "regression 1: overflow selection rejected");

        // 2. PreviewRenderer budget cap + Regression 2: overflow-safe wireframe within selection
        List<Vec3i> wire = PreviewRenderer.wireframePoints(sel, PreviewRenderer.MAX_POINTS_PER_TICK);
        check(wire.size() >= 8 && wire.size() <= PreviewRenderer.MAX_POINTS_PER_TICK, "preview respects particle budget");
        for (Vec3i pt : wire) {
            check(sel.contains(pt), "regression 2: preview point inside selection");
        }
        List<Vec3i> bigWire = PreviewRenderer.wireframePoints(overflowSel, 32);
        check(bigWire.size() >= 8 && bigWire.size() <= 32, "regression 2: extreme coords preview bounded without overflow");

        // 3. EditorSession conflict locking
        EditorSession.Registry registry = new EditorSession.Registry();
        UUID adminA = UUID.randomUUID();
        UUID adminB = UUID.randomUUID();
        EditorSession sA = registry.acquire(adminA, "fracture");
        check(registry.activeCount() == 1, "one active session");
        check(registry.isLockedByOther(adminB, "fracture"), "arena locked against adminB");
        // Regression 3: transactional arena switch — invalid target must keep prior lock intact
        try {
            registry.acquire(adminA, "../invalid");
            throw new AssertionError("FAIL: invalid arena switch should throw");
        } catch (IllegalArgumentException expected) {
            assertions++;
        }
        check(registry.isLockedByOther(adminB, "fracture"), "regression 3: prior lock preserved after failed switch");
        try {
            registry.acquire(adminB, "fracture");
            throw new AssertionError("FAIL: adminB should not steal lock");
        } catch (IllegalStateException expected) {
            assertions++;
        }
        registry.release(adminA);
        check(!registry.isLockedByOther(adminB, "fracture"), "lock released");
        EditorSession sB = registry.acquire(adminB, "fracture");
        check(sB.owner().equals(adminB), "adminB acquires after release");
        registry.release(adminB);

        // 4. TemplateRepository persistent save/load/no-overwrite/traversal protection
        Path tmpDir = Files.createTempDirectory("emy-bed-tpl-test");
        try {
            TemplateRepository repo = new TemplateRepository(tmpDir);
            Map<Vec3i, String> blocks = new LinkedHashMap<>();
            blocks.put(new Vec3i(0, 0, 0), "PRISMARINE");
            blocks.put(new Vec3i(1, 0, 0), "BEACON");
            IslandTemplate tpl = new IslandTemplate("demo_isl", "ocean", blocks, new Vec3i(0, 1, 0), new Vec3i(1, 0, 0), new Vec3i(-1, 1, 0), null, null);
            repo.save(tpl, false);
            check(repo.listIds().equals(Collections.singletonList("demo_isl")), "repo lists saved template");
            expectIO(() -> repo.save(tpl, false), "refuse overwrite without flag");
            // Regression 4: no leftover .tmp files after save
            try (DirectoryStream<Path> tmpCheck = Files.newDirectoryStream(tmpDir, "*.tmp")) {
                check(!tmpCheck.iterator().hasNext(), "regression 4: no leftover temp files");
            }
            repo.save(tpl, true);
            IslandTemplate loaded = repo.load("demo_isl");
            check(loaded.id().equals("demo_isl") && loaded.blocks().size() == 2, "repo roundtrip load");
            expectIO(() -> repo.load("../escape"), "repo blocks path traversal");

            // 5. WorldEditAdapter graceful fallback
            check(!WorldEditAdapter.isAvailable(), "WorldEdit absent in standalone tests");
            check(WorldEditAdapter.statusDescription().contains("WorldEdit"), "WorldEdit status readable");

            // 6. StudioCommandRouter interactive flow
            StudioCommandRouter router = new StudioCommandRouter(registry, repo);
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"session", "cosmos"}).contains("cosmos"), "router opens session");
            check(router.dispatch(adminA, new Vec3i(1, 120, 1), new String[]{"pos1"}).contains("pos1=1,120,1"), "router sets pos1");
            check(router.dispatch(adminA, new Vec3i(5, 125, 5), new String[]{"pos2"}).contains("pos2=5,125,5"), "router sets pos2");
            check(router.dispatch(adminA, new Vec3i(5, 125, 5), new String[]{"selection"}).contains("limite=OK"), "router summarizes selection");
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"templates"}).contains("demo_isl"), "router lists templates");
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"worldedit"}).contains("WorldEdit"), "router reports worldedit status");
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"undo"}).contains("Nada"), "router empty undo");

            EditorSession active = registry.get(adminA);
            ArenaBlueprint bp0 = ArenaBlueprint.generateSymmetric("cosmos", "EVOLUTION", tpl, 2, 30, new Vec3i(0, 120, 0), 80, 90, 256);
            active.attachBlueprint(bp0, 10);
            active.history().push(bp0.withMode("BLITZ"));
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"undo"}).contains("Undo aplicado"), "router undo");
            check("EVOLUTION".equals(active.history().current().mode()), "undo restored EVOLUTION");
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"redo"}).contains("Redo aplicado"), "router redo");
            check("BLITZ".equals(active.history().current().mode()), "redo restored BLITZ");
            check(router.dispatch(adminA, new Vec3i(0, 120, 0), new String[]{"release"}).contains("liberada"), "router releases session");
            check(registry.activeCount() == 0, "no leaked sessions");
        } finally {
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(tmpDir)) {
                for (Path p : ds) Files.deleteIfExists(p);
            }
            Files.deleteIfExists(tmpDir);
        }

        System.out.println("PASS StudioInteractiveTest " + assertions + " assertions");
    }
}

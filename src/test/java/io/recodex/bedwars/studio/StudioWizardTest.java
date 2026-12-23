package io.recodex.bedwars.studio;

import io.recodex.bedwars.platform.lens.CameraPoint;
import io.recodex.bedwars.platform.studio.*;
import java.util.*;

/** Unit tests for StudioSession, StudioArenaState validator, AutoDetector, Team/Ender chests. */
public final class StudioWizardTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. All Studio menu titles <= 30 chars for 1.8.8 safety
        for (String title : StudioArenaState.allMenuTitles()) {
            check(title.length() <= StudioArenaState.MAX_MENU_TITLE_188,
                    "Studio title <= 30 chars (len=" + title.length() + "): " + title);
            check(title.startsWith("\u00a78"), "Studio title uses dark EMY header");
        }

        // 2. Validator blocks incomplete arena and enables publish when complete
        StudioArenaState st = new StudioArenaState("isla_test", "CLASSIC");
        StudioArenaState.ChecklistReport emptyRep = st.validate();
        check(!emptyRep.canPublish() && emptyRep.blockerCount >= 4, "incomplete arena blocked from publishing");

        st.prelobbySpawn = new Vec3i(0, 90, 0);
        st.minY = 40;
        st.maxBuildY = 120;
        st.pos1 = new Vec3i(-60, 40, -60);
        st.pos2 = new Vec3i(60, 120, 60);
        StudioArenaState.TeamMarkers t0 = st.ensureTeam(0);
        t0.spawn = new Vec3i(-30, 65, 0);
        t0.bedHead = new Vec3i(-34, 65, 0);
        t0.shopNpc = new Vec3i(-28, 65, 3);
        t0.upgradesNpc = new Vec3i(-28, 65, -3);
        t0.forge = new Vec3i(-32, 65, 0);

        StudioArenaState.TeamMarkers t1 = st.ensureTeam(1);
        t1.spawn = new Vec3i(30, 65, 0);
        t1.bedHead = new Vec3i(34, 65, 0);
        t1.shopNpc = new Vec3i(28, 65, 3);
        t1.upgradesNpc = new Vec3i(28, 65, -3);
        t1.forge = new Vec3i(32, 65, 0);

        st.diamondGenerators.add(new Vec3i(0, 65, 20));
        st.emeraldGenerators.add(new Vec3i(0, 65, 0));

        StudioArenaState.ChecklistReport readyRep = st.validate();
        check(readyRep.canPublish() && readyRep.blockerCount == 0, "complete arena can publish even without optional chests/camera");
        check(readyRep.warnCount >= 3, "missing camera/chests reported as WARN (not blocker)");

        // 3. Chest & EnderChest binding rejects duplicates across two teams
        Vec3i chestA = new Vec3i(-31, 65, 2);
        Vec3i echestA = new Vec3i(-31, 65, -2);
        check(st.assignTeamChest(0, chestA), "team 0 binds teamChest");
        check(!st.assignTeamChest(1, chestA), "rejects assigning same teamChest to team 1");
        check(st.assignEnderChest(0, echestA), "team 0 binds enderChest");
        check(!st.assignEnderChest(1, echestA), "rejects assigning same enderChest to team 1");

        // 4. Match chest & ender chest state cleared on reset/abort
        UUID p1 = UUID.randomUUID();
        st.recordTeamChestItem(0, "WOOL:16");
        st.recordEnderChestItem(p1, "DIAMOND:4");
        check(st.teamChestItemCount(0) == 1 && st.enderChestItemCount(p1) == 1, "items recorded in match chests");
        st.clearMatchChests();
        check(st.teamChestItemCount(0) == 0 && st.enderChestItemCount(p1) == 0, "reset/abort clears match chests & ender chests");

        // 5. StudioSession Undo/Redo (bounded 25 steps) + single-admin lock + restore drainAll
        StudioSession.Registry reg = new StudioSession.Registry();
        UUID admin1 = UUID.randomUUID(), admin2 = UUID.randomUUID();
        StudioSession s1 = reg.open(admin1, "isla_test", st, "SAVED_INV_TOKEN");
        boolean lockBlocked = false;
        try { reg.open(admin2, "isla_test", st, "INV2"); } catch (IllegalStateException ex) { lockBlocked = true; }
        check(lockBlocked, "arena locked against second simultaneous editor");

        s1.checkpoint();
        s1.state().minY = 50;
        check(s1.isDirty() && s1.undoCount() == 1, "checkpoint marks dirty and pushes undo");
        check(s1.undo() && s1.state().minY == 40, "undo restores minY");
        check(s1.redo() && s1.state().minY == 50, "redo reapplies minY");

        for (int i = 0; i < 35; i++) {
            s1.checkpoint();
            s1.state().maxBuildY = 120 + i;
        }
        check(s1.undoCount() == StudioSession.MAX_HISTORY_STEPS, "undo stack capped at 25 steps");

        List<StudioSession> drained = reg.drainAll();
        check(drained.size() == 1 && "SAVED_INV_TOKEN".equals(drained.get(0).savedPlayerState()), "drainAll preserves saved player snapshot for onDisable restore");
        check(reg.isEmpty(), "registry empty after drainAll");

        // 6. Auto-detector confirmation proposal: never overwrites until apply()
        List<StudioAutoDetector.ScannedBlock> scan = Arrays.asList(
                new StudioAutoDetector.ScannedBlock(new Vec3i(-34, 65, 0), StudioAutoDetector.BlockKind.BED, 0),
                new StudioAutoDetector.ScannedBlock(new Vec3i(34, 65, 0), StudioAutoDetector.BlockKind.BED, 1),
                new StudioAutoDetector.ScannedBlock(new Vec3i(0, 65, 22), StudioAutoDetector.BlockKind.DIAMOND_BLOCK, -1),
                new StudioAutoDetector.ScannedBlock(new Vec3i(0, 65, -22), StudioAutoDetector.BlockKind.EMERALD_BLOCK, -1),
                new StudioAutoDetector.ScannedBlock(new Vec3i(-30, 65, 1), StudioAutoDetector.BlockKind.CHEST, -1),
                new StudioAutoDetector.ScannedBlock(new Vec3i(30, 65, 1), StudioAutoDetector.BlockKind.ENDER_CHEST, -1),
                new StudioAutoDetector.ScannedBlock(new Vec3i(0, 65, 0), StudioAutoDetector.BlockKind.CHEST, -1) // > 15 blq from both beds -> ignored
        );
        StudioArenaState fresh = new StudioArenaState("auto_map", "CLASSIC");
        StudioAutoDetector.DetectionProposal prop = StudioAutoDetector.analyze(scan, 2, null);
        check(!prop.isApplied() && fresh.teams.isEmpty() && fresh.diamondGenerators.isEmpty(), "auto-detector never overwrites before confirmation");
        check(prop.beds.size() == 2, "auto-detected 2 beds");
        check(prop.diamondGenerators.size() == 1 && prop.emeraldGenerators.size() == 1, "auto-detected diamond & emerald blocks");
        check(prop.teamChests.size() == 1 && prop.teamChests.containsKey(0), "chest within 15 blq linked to team 0; far chest ignored");
        check(prop.enderChests.size() == 1 && prop.enderChests.containsKey(1), "ender chest within 15 blq linked to team 1");

        prop.apply(fresh);
        check(prop.isApplied() && fresh.diamondGenerators.size() == 1 && fresh.ensureTeam(0).teamChest != null, "apply() commits proposal cleanly");

        // 7. Mode separation check
        StudioArenaState invalidMode = new StudioArenaState("bad_mode", "RPG");
        check(!invalidMode.validate().canPublish(), "invalid mode blocked from publishing");
        st.cameras.addPoint(StudioCameraEditor.Track.INTRO, new CameraPoint(0, 75, 0, 0f, 15f, 40));
        st.cameras.addPoint(StudioCameraEditor.Track.INTRO, new CameraPoint(10, 75, 10, 45f, 15f, 40));
        check(st.validate().items.stream().noneMatch(i -> i.code.equals("CAM_INTRO")), "INTRO camera clears CAM_INTRO warning");

        System.out.println("PASS StudioWizardTest " + assertions + " assertions");
    }
}

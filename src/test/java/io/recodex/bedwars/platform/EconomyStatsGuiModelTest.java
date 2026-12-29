package io.recodex.bedwars.platform;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Deterministic unit tests for EconomyStatsGui (titles, slots, isSuperOp, draft editor, audit log, cleanup). */
public final class EconomyStatsGuiModelTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        UUID owner = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID otherOp = UUID.fromString("00000000-0000-0000-0000-000000000002");

        // 1. Titles <= 32 chars (1.8.8 safety)
        ok(EconomyStatsGui.TITLE_HOME.length() <= 32, "TITLE_HOME <= 32");
        ok(EconomyStatsGui.TITLE_MATCH_GOLD.length() <= 32, "TITLE_MATCH_GOLD <= 32");
        ok(EconomyStatsGui.TITLE_CRITICAL_OP.length() <= 32, "TITLE_CRITICAL_OP <= 32");
        ok(EconomyStatsGui.TITLE_CONFIRM.length() <= 32, "TITLE_CONFIRM <= 32");
        ok(EconomyStatsGui.playerTitle("SuperLongPlayerName12345").length() <= 32, "playerTitle <= 32");

        // 2. Zero slot collisions
        ok(EconomyStatsGui.allSlotsUnique(EconomyStatsGui.homeSlots()), "home slots unique");
        ok(EconomyStatsGui.allSlotsUnique(EconomyStatsGui.playerSlots()), "player slots unique");
        ok(EconomyStatsGui.allSlotsUnique(EconomyStatsGui.matchGoldSlots()), "match gold slots unique");
        ok(EconomyStatsGui.allSlotsUnique(EconomyStatsGui.criticalOpSlots()), "critical op slots unique");
        ok(EconomyStatsGui.allSlotsUnique(EconomyStatsGui.confirmSlots()), "confirm slots unique");

        // 3. Strict isSuperOp security gate
        ok(EconomyStatsGui.isSuperOp(true, false, null, Collections.emptySet()), "console always allowed");
        ok(!EconomyStatsGui.isSuperOp(false, false, owner, Collections.emptySet()), "non-OP denied");
        ok(EconomyStatsGui.isSuperOp(false, true, owner, Collections.emptySet()), "OP allowed when owner-uuids empty");
        Set<UUID> owners = new HashSet<>(Collections.singletonList(owner));
        ok(EconomyStatsGui.isSuperOp(false, true, owner, owners), "listed owner OP allowed");
        ok(!EconomyStatsGui.isSuperOp(false, true, otherOp, owners), "unlisted OP denied when owner-uuids set");
        ok(EconomyStatsGui.parseOwnerUuids(Collections.singletonList("invalid-uuid")).isEmpty(), "ignores invalid uuid");

        // 4. Draft editor bounds, discard, overflow & confirm
        EconomyStatsGui gui = new EconomyStatsGui();
        ok(gui.allowClick(owner, 1000L), "first click allowed");
        ok(!gui.allowClick(owner, 1100L), "double click < 200ms blocked");
        gui.startDraft(owner, otherOp, "RKWORK", EconomyStatsGui.StatField.WINS, 10L);
        ok(gui.stepDraft(owner, -50L) == 0L, "draft floors at 0");
        ok(gui.stepDraft(owner, 25L) == 25L, "draft steps positive");
        ok(gui.stepDraft(owner, Long.MAX_VALUE) == EconomyStatsGui.MAX_STAT_VALUE, "draft caps overflow safely");
        gui.discardDraft(owner);
        ok(gui.session(owner).draftValue == 10L, "discard restores currentValue");
        gui.requestConfirm(owner);
        ok(gui.session(owner).awaitingConfirm && gui.session(owner).screen == EconomyStatsGui.Screen.CONFIRM, "confirm required");

        // 5. REFUND never triggers x2 in BlitzMillionaire
        BlitzMillionaire bm = new BlitzMillionaire();
        bm.crown(owner, 0, 40);
        ok(bm.applyMultiplier(owner, BlitzMillionaire.GoldSource.REFUND, 50) == 50, "admin REFUND grant never x2");

        // 6. Audit log format & UUID cleanup
        String line = EconomyStatsGui.formatAuditLine("RKWORK", "ElRecode", otherOp, "wins", 10L, 25L, "GUI");
        ok(line.contains("RKWORK") && line.contains("ElRecode") && line.contains("10 -> 25") && line.contains("GUI"), "audit line formatted");
        gui.clearPlayer(owner);
        ok(!gui.hasSession(owner), "clearPlayer removes session");

        System.out.println("PASS EconomyStatsGuiModelTest " + checks + " assertions");
    }
}

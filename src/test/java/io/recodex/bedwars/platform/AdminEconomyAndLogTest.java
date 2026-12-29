package io.recodex.bedwars.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Deterministic unit tests for AdminPromptManager, AdminAuditLog, PlayerRegistry,
 * typed input validation (+N, -N, =N, cancelar, negatives/overflow), isSuperOp, and cleanup.
 */
public final class AdminEconomyAndLogTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) throws Exception {
        UUID admin = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
        UUID p1 = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
        UUID p2 = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
        UUID p3 = UUID.fromString("00000000-0000-0000-0000-0000000000b3");

        // 1. AdminPromptManager numeric parsing (+N, -N, =N, plain, cancel, negative, overflow)
        AdminPromptManager.ParseResult r1 = AdminPromptManager.parseAmount("+500", 1000L, 0L, 100_000L, true, false);
        ok(r1.ok && r1.value == 1500L, "+500 adds delta");
        AdminPromptManager.ParseResult r2 = AdminPromptManager.parseAmount("-250", 1000L, 0L, 100_000L, true, false);
        ok(r2.ok && r2.value == 750L, "-250 subtracts delta");
        AdminPromptManager.ParseResult r3 = AdminPromptManager.parseAmount("=2400", 1000L, 0L, 100_000L, true, false);
        ok(r3.ok && r3.value == 2400L, "=2400 sets exact value");
        AdminPromptManager.ParseResult r4 = AdminPromptManager.parseAmount("300", 1000L, 0L, 100_000L, true, true);
        ok(r4.ok && r4.value == 1300L, "plain delta mode adds");
        AdminPromptManager.ParseResult r5 = AdminPromptManager.parseAmount("cancelar", 1000L, 0L, 100_000L, true, false);
        ok(!r5.ok && r5.cancelled, "cancelar detected");
        AdminPromptManager.ParseResult r6 = AdminPromptManager.parseAmount("-10", 5L, 0L, 100_000L, true, false);
        ok(!r6.ok && !r6.cancelled, "below min rejected");
        AdminPromptManager.ParseResult r7 = AdminPromptManager.parseAmount("-10", 5L, 0L, 100_000L, false, false);
        ok(!r7.ok, "negative rejected when delta disabled");
        AdminPromptManager.ParseResult r8 = AdminPromptManager.parseAmount("99999999999999999999999999", 0L, 0L, 100_000L, false, false);
        ok(!r8.ok, "overflow safely rejected");
        ok(AdminPromptManager.needsHighValueConfirm(0L, 50_000L), "high value threshold >= 50k");
        ok(!AdminPromptManager.needsHighValueConfirm(1000L, 2500L), "normal adjustment skips high confirm");

        // 2. Prompt timeout & cleanup on quit/onDisable
        AdminPromptManager pm = new AdminPromptManager();
        pm.setPrompt(new AdminPromptManager.Prompt(admin, AdminPromptManager.PromptKind.BALLOON_PRICE, "GOLD", null, "Gold", 800L, 0L, 100_000L, 5000L, "Gold"));
        ok(pm.getActive(admin, 1000L) != null, "prompt active before expiry");
        ok(pm.getActive(admin, 6000L) == null && pm.activeCount() == 0, "prompt expires after timeout");
        pm.setPrompt(new AdminPromptManager.Prompt(admin, AdminPromptManager.PromptKind.SEARCH_PLAYER, "nick", null, "", 0L, 0L, 0L, 30_000L, "Buscar"));
        pm.clearPlayer(admin);
        ok(pm.activeCount() == 0, "clearPlayer removes pending prompt");
        pm.setPrompt(new AdminPromptManager.Prompt(admin, AdminPromptManager.PromptKind.SEARCH_AUDIT, "audit", null, "", 0L, 0L, 0L, 30_000L, "Audit"));
        pm.clearAll();
        ok(pm.activeCount() == 0, "clearAll clears prompts on onDisable");

        // 3. PlayerRegistry online/offline sorting, search, bounded history & atomic persistence
        PlayerRegistry reg = new PlayerRegistry();
        reg.recordJoin(p1, "Alice", 1000L);
        reg.recordJoin(p2, "Bob", 5000L);
        reg.recordJoin(p3, "Charlie", 3000L);
        for (int i = 0; i < 20; i++) {
            reg.recordMatch(p1, "Alice", "classic_seasons_8t", "CLASSIC", i % 2 == 0 ? "VICTORIA" : "DERROTA", 120L, 6000L + i * 1000L);
        }
        ok(reg.get(p1).history.size() == PlayerRegistry.MAX_HISTORY_PER_PLAYER, "history capped at " + PlayerRegistry.MAX_HISTORY_PER_PLAYER);
        Set<UUID> online = new HashSet<>(Arrays.asList(p3));
        List<PlayerRegistry.PlayerEntry> onOnly = reg.listSorted(online, true, "");
        ok(onOnly.size() == 1 && onOnly.get(0).uuid.equals(p3), "onlineOnly filters correctly");
        List<PlayerRegistry.PlayerEntry> allSorted = reg.listSorted(online, false, "");
        ok(allSorted.size() == 3 && allSorted.get(0).uuid.equals(p3) && allSorted.get(1).uuid.equals(p1), "online first, then most recent offline");
        ok(reg.listSorted(online, false, "bo").size() == 1, "search by nick substring works");
        ok(PlayerRegistry.formatTimeAgo(1000L, 121_000L).equals("hace 2m"), "timeAgo formats minutes");

        Path tmpReg = Files.createTempFile("emy_reg_", ".properties");
        try {
            reg.saveAtomic(tmpReg);
            PlayerRegistry loaded = new PlayerRegistry();
            loaded.load(tmpReg);
            ok(loaded.totalCount() == 3 && loaded.get(p1).history.size() == PlayerRegistry.MAX_HISTORY_PER_PLAYER, "atomic PlayerRegistry persistence ok");
        } finally {
            Files.deleteIfExists(tmpReg);
        }

        // 4. AdminAuditLog structured + legacy parsers, filters, pagination
        String structured = AdminAuditLog.formatStructured("RKWORK", AdminAuditLog.CAT_COSMETICS, "PLAYER_HEAD", "PRICE", "4000", "3000");
        AdminAuditLog.Entry eNew = AdminAuditLog.parseLine(structured);
        ok(eNew != null && eNew.category.equals(AdminAuditLog.CAT_COSMETICS) && eNew.target.equals("PLAYER_HEAD") && eNew.change.equals("4000 -> 3000"), "structured line parsed");

        AdminAuditLog.Entry eLegEco = AdminAuditLog.parseLine("2026-12-29 16:52:56 | RKWORK | RKWORK(3c18) | coins | 500 -> 2900 | GUI");
        ok(eLegEco != null && eLegEco.category.equals(AdminAuditLog.CAT_ECONOMY) && eLegEco.change.equals("500 -> 2900"), "legacy economy line parsed");

        AdminAuditLog.Entry eLegEd = AdminAuditLog.parseLine("[2026-12-29T16:48:45.121] EDITOR RKWORK (3c18): SAVE classic_seasons_8t exit=true");
        ok(eLegEd != null && eLegEd.category.equals(AdminAuditLog.CAT_MAPS) && eLegEd.target.equals("classic_seasons_8t"), "legacy editor line parsed");

        Path tmpLog = Files.createTempFile("emy_audit_", ".log");
        try {
            AdminAuditLog.append(tmpLog, eLegEd.raw);
            AdminAuditLog.append(tmpLog, eLegEco.raw);
            AdminAuditLog.append(tmpLog, structured);
            List<AdminAuditLog.Entry> newest = AdminAuditLog.readNewestFirst(tmpLog, 100);
            ok(newest.size() == 3 && newest.get(0).category.equals(AdminAuditLog.CAT_COSMETICS), "audit readNewestFirst newest on top");
            ok(AdminAuditLog.filter(newest, AdminAuditLog.CAT_MAPS, "").size() == 1, "filter MAPS works");
            ok(AdminAuditLog.filter(newest, AdminAuditLog.CAT_ALL, "player_head").size() == 1, "filter query works");
            ok(AdminAuditLog.page(newest, 0, 2).size() == 2 && AdminAuditLog.page(newest, 1, 2).size() == 1, "pagination slices cleanly");
        } finally {
            Files.deleteIfExists(tmpLog);
        }

        // 5. Strict isSuperOp check reused across admin panels
        ok(!EconomyStatsGui.isSuperOp(false, false, p1, Collections.emptySet()), "non-op blocked");
        ok(EconomyStatsGui.isSuperOp(true, false, null, Collections.emptySet()), "console allowed");

        System.out.println("PASS AdminEconomyAndLogTest " + checks + " assertions");
    }
}

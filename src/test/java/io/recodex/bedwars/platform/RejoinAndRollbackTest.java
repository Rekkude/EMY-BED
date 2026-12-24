package io.recodex.bedwars.platform;

import java.util.List;
import java.util.UUID;

public final class RejoinAndRollbackTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        RejoinAndSpectatorService rs = new RejoinAndSpectatorService();
        UUID u = UUID.randomUUID();
        rs.recordDisconnect(u, "hex_citadel_6", 0, 1000L, 45);
        check(rs.canRejoin(u, "hex_citadel_6", true, 30_000L), "can rejoin within 45s with active objective");
        check(!rs.canRejoin(u, "hex_citadel_6", false, 30_000L), "cannot rejoin if objective destroyed");
        check(!rs.canRejoin(u, "hex_citadel_6", true, 50_000L), "cannot rejoin after 45s expired");
        check(rs.consumeRejoin(u, true, 20_000L) != null && !rs.canRejoin(u, "hex_citadel_6", true, 21_000L), "consumeRejoin is one-shot");

        // Spectator flight speed cycle
        float s1 = RejoinAndSpectatorService.nextFlySpeed(RejoinAndSpectatorService.SPEED_NORMAL);
        float s2 = RejoinAndSpectatorService.nextFlySpeed(s1);
        float s3 = RejoinAndSpectatorService.nextFlySpeed(s2);
        check(s1 == RejoinAndSpectatorService.SPEED_FAST && s2 == RejoinAndSpectatorService.SPEED_TURBO && s3 == RejoinAndSpectatorService.SPEED_NORMAL, "fly speed cycles Normal->Fast->Turbo->Normal");

        // DeltaRollbackService bounded batches (0 residuals)
        DeltaRollbackService rb = new DeltaRollbackService();
        for (int i = 0; i < 600; i++) rb.recordBlock("arena1", i, 64, 0, "AIR");
        rb.recordEntity("arena1", UUID.randomUUID());
        List<DeltaRollbackService.BlockDelta> b1 = rb.pollBatch("arena1", 250);
        List<DeltaRollbackService.BlockDelta> b2 = rb.pollBatch("arena1", 250);
        List<DeltaRollbackService.BlockDelta> b3 = rb.pollBatch("arena1", 250);
        check(b1.size() == 250 && b2.size() == 250 && b3.size() == 100, "bounded batches 250/250/100");
        check(rb.pendingBlocks("arena1") == 0, "zero residual blocks after rollback");
        check(rb.drainEntities("arena1").size() == 1 && rb.drainEntities("arena1").isEmpty(), "entities drained cleanly");

        System.out.println("PASS RejoinAndRollbackTest " + assertions + " assertions");
    }
}

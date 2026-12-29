package io.recodex.bedwars.platform;

import java.util.UUID;

/** Deterministic unit tests for BedAdminGui (titles <= 32, slot collisions, steppers, confirms, UUID cleanup). */
public final class BedAdminGuiModelTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. All menu titles <= 32 chars (1.8.8 safety)
        for (BedAdminGui.Screen sc : BedAdminGui.Screen.values()) {
            ok(sc.rawTitle != null && sc.rawTitle.length() <= BedAdminGui.MAX_TITLE_LENGTH_1_8,
                "title <= 32 for " + sc.name() + " (" + sc.rawTitle.length() + ")");
        }
        ok(BedAdminGui.safeTitle("12345678901234567890123456789012345").length() == 32, "safeTitle truncates");

        // 2. Zero slot collisions
        ok(BedAdminGui.allSlotsUnique(BedAdminGui.mainInteractiveSlots()), "main slots unique");
        ok(BedAdminGui.allSlotsUnique(BedAdminGui.stepperSlots()), "stepper slots unique");
        ok(BedAdminGui.allSlotsUnique(BedAdminGui.confirmSlots()), "confirm slots unique");

        // 3. Anti-double-click + UUID session lifecycle
        BedAdminGui gui = new BedAdminGui();
        UUID u1 = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        ok(gui.allowClick(u1, 1000L), "first click allowed");
        ok(!gui.allowClick(u1, 1100L), "double click < 200ms blocked");
        ok(gui.allowClick(u1, 1250L), "click >= 200ms allowed");

        // 4. Destructive confirmations required
        ok(BedAdminGui.allDestructiveActions().size() == 5, "5 destructive actions guarded");
        gui.requestConfirm(u1, BedAdminGui.DestructiveAction.RESET_ARENA, "rx_demo_blitz");
        ok(gui.session(u1).screen == BedAdminGui.Screen.CONFIRM, "confirm screen opened");
        ok(gui.consumeConfirm(u1) == BedAdminGui.DestructiveAction.RESET_ARENA, "confirm returns pending action");
        ok(gui.session(u1).screen == BedAdminGui.Screen.MAIN, "returns to MAIN after confirm");
        ok(gui.consumeConfirm(u1) == null, "cannot double-consume confirm");

        // 5. Numeric steppers, bounds & min <= max invariant
        ok(!gui.hasUnsavedChanges(), "starts clean");
        gui.stepParam(BedAdminGui.NumericParam.RAD_GRACE_SEC, -100);
        ok(gui.getParam(BedAdminGui.NumericParam.RAD_GRACE_SEC) == BedAdminGui.NumericParam.RAD_GRACE_SEC.min, "clamps to min");
        gui.stepParam(BedAdminGui.NumericParam.RAD_GRACE_SEC, 100);
        ok(gui.getParam(BedAdminGui.NumericParam.RAD_GRACE_SEC) == BedAdminGui.NumericParam.RAD_GRACE_SEC.max, "clamps to max");
        gui.stepParam(BedAdminGui.NumericParam.RAD_MIN_RADIUS, 200);
        ok(gui.getParam(BedAdminGui.NumericParam.RAD_MIN_RADIUS) <= gui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS), "min radius <= base radius");
        ok(gui.hasUnsavedChanges(), "marks dirty on change");
        gui.markSaved();
        ok(!gui.hasUnsavedChanges(), "markSaved clears dirty flag");

        // 6. Toggles & cleanup
        ok(gui.isRadiationEnabled(RadialRadiation.Mode.CLASSIC), "classic radiation starts ON");
        ok(!gui.toggleRadiation(RadialRadiation.Mode.CLASSIC), "classic radiation toggles OFF");
        ok(!gui.toggleMillionaire(), "millionaire toggles OFF");
        ok(gui.hasUnsavedChanges(), "toggles mark dirty");
        gui.clearPlayer(u1);
        ok(!gui.hasSession(u1), "clearPlayer removes UUID session");

        System.out.println("PASS BedAdminGuiModelTest " + checks + " assertions");
    }
}

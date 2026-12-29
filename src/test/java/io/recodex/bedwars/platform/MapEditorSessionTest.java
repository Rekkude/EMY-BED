package io.recodex.bedwars.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Deterministic unit test for the enhanced 9-slot /bed editor session:
 * - Enter/lock, select/move/add/remove NPC & Diamond/Emerald gens
 * - Dual Undo/Redo stacks (max 50), batch undo/redo, clear redoStack on new edit
 * - dirty accurately reverts to false when undoing back to savedSnapshot
 * - BLOCK_CHANGE delta tracking + reverse-order revert() + 5s confirm windows
 * - realignAndNormalize() as one reversible step + generator deduplication
 * - Exact formatSaveMessages() order on success vs honest failure
 * - Atomic YAML write (.tmp -> rename) and clean exit
 */
public final class MapEditorSessionTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) throws Exception {
        MapEditorSession mgr = new MapEditorSession();
        UUID a1 = UUID.fromString("00000000-0000-0000-0000-000000000a01");
        UUID a2 = UUID.fromString("00000000-0000-0000-0000-000000000a02");

        MapEditorSession.Session s = mgr.enter(a1, "classic_seasons_8t",
                Collections.singletonList(new MapEditorSession.NpcPoint(MapEditorSession.NpcType.SHOP, 0, -16.5, 65.0, 63.5, 180f)),
                Collections.emptyList(), Collections.emptyList());
        ok(s != null && mgr.isEditing(a1) && mgr.isArenaLocked("classic_seasons_8t"), "editor entered & locked");
        ok(mgr.enter(a2, "classic_seasons_8t", null, null, null) == null, "second admin blocked from same arena");
        ok(!s.dirty && !s.dirtyBlocks, "clean on enter");

        // Hotbar has 9 labeled slots (including dynamic Slot 5)
        for (int i = 0; i < 9; i++) {
            String[] ll = MapEditorSession.hotbarLabelAndLore(i, s);
            ok(ll.length == 2 && !ll[0].isEmpty() && !ll[1].isEmpty(), "hotbar slot " + i + " labeled");
        }
        ok(MapEditorSession.hotbarLabelAndLore(5, s)[0].contains("Deshacer"), "slot 5 is undo/redo");
        ok(MapEditorSession.hotbarLabelAndLore(7, s)[0].contains("Guardar"), "slot 7 is save & spawn");

        // 1. Move NPC -> AUTO-DESELECTS, then add NPC, add diamond -> undo 3 -> dirty returns to FALSE!
        ok(mgr.selectNpc(a1, 0), "NPC selected");
        ok(mgr.hasSelection(a1), "hasSelection true after selectNpc");
        String remNpc = mgr.formatSelectionReminder(a1, -16.5, 65.0, 73.5);
        ok(remNpc != null && remNpc.contains("TIENDA") && remNpc.contains("10m"), "selection reminder shows type and distance");
        // Local move (<= 24 blocks) does NOT require cross-island confirm
        ok(!mgr.needsCrossIslandConfirm(a1, -23.5, 65.0, 63.5, 1000L, false), "local move <=24m moves directly");
        ok(mgr.moveSelectedNpc(a1, -24, 65, 63, 90f), "NPC moved");
        ok(!mgr.hasSelection(a1) && s.selectedNpc == -1, "NPC auto-deselected after move!");
        ok(s.lastAction.contains("Movido y deseleccionado"), "lastAction confirms auto-deselect");
        ok(Math.abs(s.npcs.get(0).x - (-23.5)) < 1e-6 && s.npcs.get(0).y == 65.0, "NPC centered at -23.5,65.0");
        ok(s.dirty, "dirty after move");

        // Cross-island drag guard (> 24 blocks)
        ok(mgr.selectNpc(a1, 0), "NPC re-selected for drag guard");
        ok(mgr.needsCrossIslandConfirm(a1, 40.5, 65.0, 63.5, 1000L, false), "drag >24m asks confirm on 1st click");
        ok(mgr.needsCrossIslandConfirm(a1, 60.5, 65.0, 63.5, 2000L, false), "drag >24m to DIFFERENT block asks confirm again");
        ok(!mgr.needsCrossIslandConfirm(a1, 60.5, 65.0, 63.5, 3000L, false), "drag >24m 2nd click same block within 5s allowed");
        ok(mgr.needsCrossIslandConfirm(a1, 60.5, 65.0, 63.5, 9500L, false), "expired drag confirm (>5s) asks again");
        ok(!mgr.needsCrossIslandConfirm(a1, 60.5, 65.0, 63.5, 9500L, true), "sneak bypasses drag guard");
        // Switching selection to another NPC instead of dragging
        mgr.addNpc(a1, MapEditorSession.NpcType.UPGRADES, 0, 10, 65, 10, 0f);
        ok(mgr.selectNpc(a1, 0), "selected NPC 0");
        ok(mgr.selectNpc(a1, 1) && s.selectedNpc == 1 && Math.abs(s.npcs.get(0).x - (-23.5)) < 1e-6, "selecting NPC 1 switches selection without moving NPC 0");
        // Slot change clears selection
        ok(mgr.onSlotChange(a1, 3) && !mgr.hasSelection(a1), "changing away from slot 0 clears NPC selection");
        mgr.selectNpc(a1, 1);
        ok(!mgr.onSlotChange(a1, 0) && mgr.hasSelection(a1), "staying on slot 0 keeps NPC selection");
        mgr.deselectAll(a1);
        mgr.placeOrSelectGen(a1, false, 30, 65, 30);
        ok(s.undoStack.size() == 3 && s.redoStack.isEmpty(), "3 undo steps, 0 redo");
        ok(mgr.nextUndoLabel(a1).contains("Diamante"), "next undo label matches");

        List<MapEditorSession.HistoryEntry> u3 = mgr.undoMany(a1, 3);
        ok(u3.size() == 3, "undoMany(3) undid 3 steps");
        ok(!s.dirty, "dirty returns to FALSE when undone back to savedSnapshot");
        ok(s.npcs.size() == 1 && Math.abs(s.npcs.get(0).x - (-16.5)) < 1e-6 && s.diamonds.isEmpty(), "layout exact match to initial snapshot");
        ok(s.redoStack.size() == 3, "redoStack holds 3 undone entries");

        // 2. Redo 2 -> verify state and Slot 5 lore
        List<MapEditorSession.HistoryEntry> r2 = mgr.redoMany(a1, 2);
        ok(r2.size() == 2 && s.undoStack.size() == 2 && s.redoStack.size() == 1, "redoMany(2) applied cleanly");
        ok(s.dirty && s.npcs.size() == 2, "dirty true and 2 NPCs after redo 2");
        ok(MapEditorSession.hotbarLabelAndLore(5, s)[1].contains("Diamante"), "slot 5 lore shows next redo");

        // 3. New edit clears redoStack
        mgr.removeNpc(a1, 1);
        ok(s.redoStack.isEmpty(), "new edit clears redoStack");
        ok(mgr.undo(a1) && s.npcs.size() == 2, "undo restores removed NPC");

        // 4. Diamond select/move/remove + Emerald add/remove + deduplication + auto-deselect + gen switching + slot clear
        mgr.placeOrSelectGen(a1, false, 30, 65, 30);
        mgr.placeOrSelectGen(a1, false, -30, 65, 30);
        String selMsg = mgr.placeOrSelectGen(a1, false, 30, 65, 30);
        ok(selMsg.contains("seleccionado") && s.selectedDiamond == 0, "clicking near diamond selects #1");
        String switchMsg = mgr.placeOrSelectGen(a1, false, -30, 65, 30);
        ok(switchMsg.contains("seleccionado") && s.selectedDiamond == 1 && s.diamonds.get(0).x == 30, "clicking second diamond switches selection without moving #1");
        ok(mgr.onSlotChange(a1, 4) && !mgr.hasSelection(a1), "leaving slot 3 clears diamond selection");
        mgr.placeOrSelectGen(a1, false, 30, 65, 30); // select #1 again
        String moveGenMsg = mgr.placeOrSelectGen(a1, false, 32, 66, 30);
        ok(moveGenMsg.contains("Movido y deseleccionado") && !mgr.hasSelection(a1), "diamond auto-deselected after move");
        ok(s.diamonds.get(0).x == 32 && s.diamonds.get(0).y == 66, "diamond moved");
        ok(mgr.removeGenNear(a1, false, -30, 65, 30, 4.0) && s.diamonds.size() == 1, "second diamond removed");
        ok(mgr.removeGenNear(a1, false, 32, 66, 30, 4.0) && s.diamonds.isEmpty(), "diamond removed");
        ok(mgr.undo(a1) && s.diamonds.size() == 1, "undo restores diamond");
        // Emerald auto-deselect & slot 4 clear
        mgr.placeOrSelectGen(a1, true, 14, 66, 14);
        mgr.placeOrSelectGen(a1, true, 14, 66, 14); // select
        ok(s.selectedEmerald == 0 && !mgr.onSlotChange(a1, 4), "staying on slot 4 keeps emerald selection");
        ok(mgr.onSlotChange(a1, 0) && !mgr.hasSelection(a1), "leaving slot 4 clears emerald selection");
        mgr.placeOrSelectGen(a1, true, 14, 66, 14); // select
        mgr.placeOrSelectGen(a1, true, 16, 66, 14); // move
        ok(!mgr.hasSelection(a1) && s.emeralds.get(0).x == 16, "emerald auto-deselected after move");
        mgr.removeGenNear(a1, true, 16, 66, 14, 4.0);
        // Selection cleared on undo, redo, revert, save
        mgr.selectNpc(a1, 0);
        mgr.undo(a1);
        ok(!mgr.hasSelection(a1), "undo clears selection");
        mgr.selectNpc(a1, 0);
        mgr.redo(a1);
        ok(!mgr.hasSelection(a1), "redo clears selection");
        mgr.selectNpc(a1, 0);
        mgr.revert(a1);
        ok(!mgr.hasSelection(a1), "revert clears selection");
        mgr.selectNpc(a1, 0);
        mgr.markSaved(a1);
        ok(!mgr.hasSelection(a1), "markSaved clears selection");
        // Re-create state expected by section 5
        mgr.addNpc(a1, MapEditorSession.NpcType.UPGRADES, 0, 10, 65, 10, 0f);
        mgr.placeOrSelectGen(a1, false, 32, 66, 30);

        int[] remD = new int[1];
        List<MapEditorSession.GenPoint> uniq = MapEditorSession.deduplicateGens(Arrays.asList(
                new MapEditorSession.GenPoint(30, 65, 30),
                new MapEditorSession.GenPoint(30, 65, 30),
                new MapEditorSession.GenPoint(-30, 65, 30)
        ), remD);
        ok(uniq.size() == 2 && remD[0] == 1, "deduplicateGens removed 1 exact duplicate");

        // 5. realignAndNormalize as ONE reversible step
        s.diamonds.add(new MapEditorSession.GenPoint(32, 66, 30)); // duplicate of existing
        s.npcs.get(0).x = -23.1; // off-center
        int beforeRealignUndo = s.undoStack.size();
        int adj = mgr.realignAndNormalize(a1);
        ok(adj == 2 && s.undoStack.size() == beforeRealignUndo + 1, "realign pushed exactly 1 undo step for 2 adjustments");
        ok(s.diamonds.size() == 1 && Math.abs(s.npcs.get(0).x - (-23.5)) < 1e-6, "realign centered NPC and deduped diamond");
        ok(mgr.undo(a1) && s.diamonds.size() == 2, "undo reverts entire realign batch");

        // 6. Save baseline, then test BLOCK_CHANGE undo/redo & revert() reverse order
        mgr.markSaved(a1);
        ok(!s.dirty && !s.dirtyBlocks, "markSaved clears dirty & dirtyBlocks");

        mgr.recordBlockChange(a1, new MapEditorSession.BlockDelta(1, 65, 1, "OAK_LEAVES", null, (byte) 0, "AIR", null, (byte) 0), "Romper hoja");
        mgr.recordBlockChange(a1, new MapEditorSession.BlockDelta(2, 65, 2, "AIR", null, (byte) 0, "STONE", null, (byte) 0), "Poner piedra");
        ok(s.dirty && s.dirtyBlocks && s.pendingBlockChanges == 2, "block changes mark dirtyBlocks=true");

        MapEditorSession.HistoryEntry undoneBlk = mgr.undoEntry(a1);
        ok(undoneBlk != null && undoneBlk.type == MapEditorSession.ActionType.BLOCK_CHANGE && s.pendingBlockChanges == 1, "undo block change decrements pending");
        MapEditorSession.HistoryEntry redoneBlk = mgr.redoEntry(a1);
        ok(redoneBlk != null && redoneBlk.type == MapEditorSession.ActionType.BLOCK_CHANGE && s.pendingBlockChanges == 2, "redo block change restores pending");

        // Double confirm windows (5s)
        ok(mgr.needsRevertConfirm(a1, 1000L), "first revert asks confirm");
        ok(!mgr.needsRevertConfirm(a1, 3000L), "second revert within 5s confirmed");
        ok(mgr.needsRevertConfirm(a1, 9000L), "expired revert asks confirm again");
        ok(mgr.needsExitConfirm(a1, 1000L, false), "dirty exit asks confirm");
        ok(!mgr.needsExitConfirm(a1, 2000L, false), "second dirty exit within 5s confirmed");
        ok(!mgr.needsExitConfirm(a1, 2000L, true), "sneak bypasses exit confirm");

        // revert() returns blocks in REVERSE order & clears stacks + dirty
        List<MapEditorSession.BlockDelta> revBlocks = mgr.revert(a1);
        ok(revBlocks.size() == 2 && revBlocks.get(0).x == 2 && revBlocks.get(1).x == 1, "revert returns blocks in reverse order");
        ok(revBlocks.get(0).newMat.equals("AIR") && revBlocks.get(1).newMat.equals("OAK_LEAVES"), "revert deltas restore original mats");
        ok(!s.dirty && !s.dirtyBlocks && s.undoStack.isEmpty() && s.redoStack.isEmpty(), "revert resets dirty and clears stacks");

        // 7. historyLines() shows readable info
        mgr.addNpc(a1, MapEditorSession.NpcType.BANK, -99, 0, 65, 0, 0f);
        List<String> hist = mgr.historyLines(a1, 8);
        ok(hist.size() >= 3 && hist.get(1).contains("LA BANCA"), "historyLines includes recent entry");

        // 8. Max stack bound = 50
        for (int i = 0; i < 65; i++) mgr.addNpc(a1, MapEditorSession.NpcType.SHOP, 0, i, 65, 0, 0f);
        ok(s.undoStack.size() == MapEditorSession.MAX_UNDO, "undoStack capped at " + MapEditorSession.MAX_UNDO);

        // 9. Exact formatSaveMessages() ordering: success
        MapEditorSession.SaveValidationReport okRep = new MapEditorSession.SaveValidationReport(
                "classic_seasons_8t", true, true, null, true, 2410L, "16:30:05",
                true, true, "WAITING", true, false,
                16, 16, 4, 4, 4, 4, 56, 56, 0, 4, 0, Collections.emptyList()
        );
        okRep.chestsActual = 8; okRep.chestsExpected = 8;
        okRep.endersActual = 8; okRep.endersExpected = 8;
        List<String> okMsgs = MapEditorSession.formatSaveMessages(okRep);
        ok(okMsgs.get(0).contains("GUARDADO Y EN FUNCIONAMIENTO"), "first line confirms saved & active");
        ok(okMsgs.get(1).contains("spawn de BedWars"), "second line confirms spawn exit");
        ok(okMsgs.get(2).contains("Validación post-guardado"), "third line begins validation block");
        ok(okMsgs.stream().anyMatch(l -> l.contains("WAITING") && l.contains("OFF")), "validation includes WAITING and Editing OFF");
        ok(okMsgs.stream().anyMatch(l -> l.contains("Cofres:") && l.contains("8/8") && l.contains("EnderChests:")), "validation includes chest counts");
        ok(okMsgs.stream().anyMatch(l -> l.contains("16/16") && l.contains("4/4")), "validation includes exact live counts");

        // 10b. Slot 2 chests (place/select/move/remove + 1-step reversible autochests batch)
        String chAdd = mgr.placeOrSelectChest(a1, 0, 10, 64, 10, false, "SOUTH");
        ok(chAdd.contains("Colocar Cofre") && mgr.get(a1).chests.size() == 1, "slot 2 places normal chest");
        String chSel = mgr.placeOrSelectChest(a1, 0, 10, 64, 10, false, "SOUTH");
        ok(chSel.contains("Seleccionado") && mgr.get(a1).selectedChest == 0, "slot 2 selects existing chest");
        ok(mgr.onSlotChange(a1, 0) && mgr.get(a1).selectedChest == -1, "slot change releases chest selection");
        mgr.placeOrSelectChest(a1, 0, 10, 64, 10, false, "SOUTH");
        String chMov = mgr.placeOrSelectChest(a1, 0, 12, 64, 10, false, "WEST");
        ok(chMov.contains("Movido y deseleccionado") && mgr.get(a1).selectedChest == -1, "slot 2 one-shot moves chest");
        ok(mgr.get(a1).chests.get(0).x == 12 && "WEST".equals(mgr.get(a1).chests.get(0).facing), "moved chest updates coords and facing");
        List<MapEditorSession.ChestPoint> batch = Arrays.asList(
                new MapEditorSession.ChestPoint(0, 13, 64, 10, true, "WEST"),
                new MapEditorSession.ChestPoint(1, -12, 64, -10, false, "EAST")
        );
        ok(mgr.applyAutoChestsBatch(a1, batch) == 2 && mgr.get(a1).chests.size() == 3, "autochests batch adds 2 chests");
        mgr.undoMany(a1, 1);
        ok(mgr.get(a1).chests.size() == 1, "1-step undo reverses entire autochests batch");
        mgr.redoMany(a1, 1);
        ok(mgr.get(a1).chests.size() == 3, "1-step redo restores entire autochests batch");
        ok(mgr.removeChestAt(a1, 2) && mgr.get(a1).chests.size() == 2, "removeChestAt removes chest");
        String[] h0 = MapEditorSession.hotbarLabelAndLore(0, mgr.get(a1));
        String[] h2 = MapEditorSession.hotbarLabelAndLore(2, mgr.get(a1));
        String[] h7 = MapEditorSession.hotbarLabelAndLore(7, mgr.get(a1));
        ok(h0[1].contains("Shift+der.: quitar"), "slot 0 documents Shift+right remove NPC");
        ok(h2[0].contains("Cofre Normal"), "slot 2 displays normal chest mode");
        ok(h7[0].contains("Spawn"), "slot 7 confirms save + spawn exit");

        // 10. Exact formatSaveMessages(): honest failure (NEVER says "en funcionamiento")
        MapEditorSession.SaveValidationReport failRep = new MapEditorSession.SaveValidationReport(
                "classic_seasons_8t", false, false, "Disco lleno", true, 0L, "",
                false, false, "WAITING", true, true,
                0, 16, 0, 4, 0, 4, 0, 56, 0, 0, 0, Collections.emptyList()
        );
        List<String> failMsgs = MapEditorSession.formatSaveMessages(failRep);
        ok(failMsgs.size() == 1 && failMsgs.get(0).contains("Error al guardar/iniciar") && !failMsgs.get(0).contains("FUNCIONAMIENTO"),
                "failure message is honest and never emits 'en funcionamiento'");

        // 11. Atomic write (.tmp -> rename)
        Path tmpFile = Files.createTempFile("emy_editor_test_", ".yml");
        try {
            MapEditorSession.writeAtomic(tmpFile, "schema: 1\ndisplay-name: Estaciones\n");
            String read = new String(Files.readAllBytes(tmpFile), "UTF-8");
            ok(read.contains("Estaciones"), "atomic YAML save persisted");
        } finally {
            Files.deleteIfExists(tmpFile);
        }

        // 12. Clean exit releases arena lock
        mgr.exit(a1);
        ok(!mgr.isEditing(a1) && !mgr.isArenaLocked("classic_seasons_8t"), "exit releases lock");

        System.out.println("PASS MapEditorSessionTest " + checks + " assertions");
    }
}

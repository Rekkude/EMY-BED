package io.recodex.bedwars.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.UUID;

/**
 * Deterministic unit test for the simple 9-slot /bed editor session:
 * enter/lock, select/move/add/remove NPC, place/move/remove Diamond & Emerald gens,
 * undo stack, atomic YAML write (.tmp -> rename), and clean exit.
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

        // Hotbar has 9 labeled slots
        for (int i = 0; i < 9; i++) {
            String[] ll = MapEditorSession.hotbarLabelAndLore(i);
            ok(ll.length == 2 && !ll[0].isEmpty() && !ll[1].isEmpty(), "hotbar slot " + i + " labeled");
        }

        // Select & move NPC
        ok(mgr.selectNpc(a1, 0), "NPC selected");
        ok(mgr.moveSelectedNpc(a1, -24, 65, 63, 90f), "NPC moved");
        ok(Math.abs(s.npcs.get(0).x - (-23.5)) < 1e-6 && s.npcs.get(0).y == 65.0, "NPC centered at -23.5,65.0");
        ok(s.dirty, "dirty after move");

        // Add & remove NPC + undo
        mgr.addNpc(a1, MapEditorSession.NpcType.UPGRADES, 0, 10, 65, 10, 0f);
        ok(s.npcs.size() == 2, "NPC added");
        ok(mgr.removeNpc(a1, 1) && s.npcs.size() == 1, "NPC removed");
        ok(mgr.undo(a1) && s.npcs.size() == 2, "undo restores removed NPC");

        // Diamond & Emerald gens: place, select/move, remove, undo
        mgr.placeOrSelectGen(a1, false, 30, 65, 30);
        ok(s.diamonds.size() == 1, "diamond added");
        String selMsg = mgr.placeOrSelectGen(a1, false, 30, 65, 30);
        ok(selMsg.contains("seleccionado"), "clicking near diamond selects it");
        mgr.placeOrSelectGen(a1, false, 32, 66, 30);
        ok(s.diamonds.get(0).x == 32 && s.diamonds.get(0).y == 66, "diamond moved");
        ok(mgr.removeGenNear(a1, false, 32, 66, 30, 4.0) && s.diamonds.isEmpty(), "diamond removed");
        ok(mgr.undo(a1) && s.diamonds.size() == 1, "undo restores diamond");

        mgr.placeOrSelectGen(a1, true, 14, 66, 14);
        ok(s.emeralds.size() == 1, "emerald added");
        ok(mgr.removeGenNear(a1, true, 14, 66, 14, 4.0) && s.emeralds.isEmpty(), "emerald removed");

        // Atomic write (.tmp -> rename)
        Path tmpFile = Files.createTempFile("emy_editor_test_", ".yml");
        try {
            MapEditorSession.writeAtomic(tmpFile, "schema: 1\ndisplay-name: Estaciones\n");
            String read = new String(Files.readAllBytes(tmpFile), "UTF-8");
            ok(read.contains("Estaciones"), "atomic YAML save persisted");
        } finally {
            Files.deleteIfExists(tmpFile);
        }

        // Save clears dirty & exit releases arena lock
        mgr.markSaved(a1);
        ok(!s.dirty, "dirty cleared on save");
        mgr.exit(a1);
        ok(!mgr.isEditing(a1) && !mgr.isArenaLocked("classic_seasons_8t"), "exit releases lock");

        System.out.println("PASS MapEditorSessionTest " + checks + " assertions");
    }
}

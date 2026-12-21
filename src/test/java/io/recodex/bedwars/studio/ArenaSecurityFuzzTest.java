package io.recodex.bedwars.studio;

import io.recodex.bedwars.platform.studio.*;
import java.io.IOException;
import java.util.*;

/**
 * Security Lab & fuzz regression tests for Arena Studio 2.0.
 * Verifies fail-closed rejection of malformed, oversized, duplicate,
 * and path-traversal-like inputs plus roundtrip serialization integrity.
 */
public final class ArenaSecurityFuzzTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    private static void expectIO(String raw, String label) {
        try {
            TemplateCodec.decode(raw);
            throw new AssertionError("FAIL: expected IOException for " + label);
        } catch (IOException expected) {
            assertions++;
        }
    }

    private static void expectIAE(Runnable r, String label) {
        try {
            r.run();
            throw new AssertionError("FAIL: expected IllegalArgumentException for " + label);
        } catch (IllegalArgumentException expected) {
            assertions++;
        }
    }

    public static void main(String[] args) throws Exception {
        // 1. Valid roundtrip encoding/decoding
        Map<Vec3i, String> blocks = new LinkedHashMap<>();
        blocks.put(new Vec3i(0, 0, 0), "PRISMARINE");
        blocks.put(new Vec3i(1, 0, 0), "SEA_LANTERN");
        blocks.put(new Vec3i(0, 1, 0), "BEACON");
        IslandTemplate tpl = new IslandTemplate(
                "sec_island", "ocean_1", blocks,
                new Vec3i(0, 1, 0), new Vec3i(1, 1, 0), new Vec3i(-1, 1, 0),
                new Vec3i(2, 1, 0), new Vec3i(0, 1, -2));
        String encoded = TemplateCodec.encode(tpl);
        IslandTemplate decoded = TemplateCodec.decode(encoded);
        check(decoded.id().equals("sec_island"), "roundtrip id");
        check(decoded.biomeTag().equals("ocean_1"), "roundtrip biome");
        check(decoded.blocks().size() == 3, "roundtrip blocks size");
        check(decoded.anchor().equals(new Vec3i(1, 1, 0)), "roundtrip anchor");
        check(decoded.alternateSocket().equals(new Vec3i(2, 1, 0)), "roundtrip alternateSocket");

        // 2. Fail-closed rejection of malformed/malicious inputs
        expectIO("", "empty");
        expectIO("id=test\n", "missing schema");
        expectIO("schema=99\nid=test\n", "unsupported schema");
        expectIO("schema=1\nid=../evil\n", "path traversal id");
        expectIO("schema=1\nid=bad id\n", "space in id");
        expectIO("schema=1\nid=ok\nb=0,0,0:lowercase_bad\n", "invalid material");
        expectIO("schema=1\nid=ok\nb=0,0,0:STONE\nb=0,0,0:DIRT\n", "duplicate block coord");
        expectIO("schema=1\nid=ok\nunknown=123\n", "unknown key");
        expectIO("schema=1\nid=ok\nb=999999,0,0:STONE\n", "coord overflow bound");
        expectIO("schema=1\nid=ok\nspawn=1,2\n", "truncated marker coord");

        // 3. Oversized block count rejected
        StringBuilder huge = new StringBuilder("schema=1\nid=huge\n");
        for (int i = 0; i < IslandTemplate.MAX_BLOCKS + 5; i++) {
            huge.append("b=").append(i % 100).append(',').append(i / 100).append(",0:STONE\n");
        }
        expectIO(huge.toString(), "oversized template > MAX_BLOCKS");

        // 4. Arena ID / radius / team count guards
        expectIAE(() -> new IslandTemplate("../x", "a", Collections.<Vec3i, String>emptyMap(), null, null, null, null, null), "traversal template id");
        expectIAE(() -> ArenaBlueprint.generateSymmetric("bad/id", "EVOLUTION", tpl, 2, 40, new Vec3i(0, 120, 0), 80, 90, 256), "slash in arena id");
        expectIAE(() -> ArenaBlueprint.generateSymmetric("ok", "EVOLUTION", tpl, 3, 40, new Vec3i(0, 120, 0), 80, 90, 256), "unsupported symmetric team count 3");
        expectIAE(() -> ArenaBlueprint.generateSymmetric("ok", "EVOLUTION", tpl, 2, 40, new Vec3i(0, 120, 0), 512, 90, 256), "radius > 256");

        // 5. History cap guard
        expectIAE(() -> new EditHistory<>(tpl, 0), "history maxEntries 0");
        expectIAE(() -> new EditHistory<>(tpl, 500), "history maxEntries 500");

        // 6. Regression tests for all 10 audit findings
        // Finding 1: silent island overlap in generateSymmetric
        Map<Vec3i, String> wide = new LinkedHashMap<>();
        wide.put(new Vec3i(15, 0, 0), "STONE");
        wide.put(new Vec3i(-15, 0, 0), "STONE");
        IslandTemplate wideTpl = new IslandTemplate("wide", "t", wide, new Vec3i(0,1,0), new Vec3i(1,1,0), new Vec3i(-1,1,0), null, null);
        expectIAE(() -> ArenaBlueprint.generateSymmetric("ov", "EVOLUTION", wideTpl, 2, 15, new Vec3i(0,120,0), 80, 90, 256), "finding 1: overlapping islands");

        // Finding 2: blocks out of arena bounds
        Map<Vec3i, String> oobBlocks = new LinkedHashMap<>(blocks);
        oobBlocks.put(new Vec3i(500, 120, 0), "STONE");
        ArenaBlueprint.TeamLayout a0 = new ArenaBlueprint.TeamLayout(0, new Vec3i(30,120,0), 0, false, new Vec3i(30,121,0), new Vec3i(31,121,0), new Vec3i(29,121,0), null, new Vec3i(30,121,1));
        ArenaBlueprint.TeamLayout a1 = new ArenaBlueprint.TeamLayout(1, new Vec3i(-30,120,0), 0, false, new Vec3i(-30,121,0), new Vec3i(-31,121,0), new Vec3i(-29,121,0), null, new Vec3i(-30,121,1));
        ArenaBlueprint oobBp = new ArenaBlueprint("oob", "EVOLUTION", 80, 90, 256, new Vec3i(0,120,0), Arrays.asList(a0, a1), Collections.<Vec3i>emptySet(), oobBlocks);
        check(!ArenaValidator.validate(oobBp).valid(), "finding 2: block out of bounds rejected");

        // Finding 3: unknown mode rejected
        expectIAE(() -> new ArenaBlueprint("badm", "NOT_A_MODE", 80, 90, 256, new Vec3i(0,120,0), Arrays.asList(a0, a1), Collections.<Vec3i>emptySet(), blocks), "finding 3: unknown mode rejected");

        // Finding 4: duplicate team indices rejected
        ArenaBlueprint.TeamLayout a1Dup = new ArenaBlueprint.TeamLayout(0, new Vec3i(-30,120,0), 0, false, new Vec3i(-30,121,0), new Vec3i(-31,121,0), new Vec3i(-29,121,0), null, null);
        ArenaBlueprint dupTeamBp = new ArenaBlueprint("dupt", "EVOLUTION", 80, 90, 256, new Vec3i(0,120,0), Arrays.asList(a0, a1Dup), Collections.<Vec3i>emptySet(), blocks);
        check(!ArenaValidator.validate(dupTeamBp).valid(), "finding 4: duplicate team index rejected");

        // Finding 5: FRACTURE dynamic bridge over solid block rejected
        Map<Vec3i, String> bridgeBlockMap = new LinkedHashMap<>();
        bridgeBlockMap.put(new Vec3i(10, 120, 0), "STONE");
        bridgeBlockMap.put(new Vec3i(11, 120, 0), "AIR");
        ArenaBlueprint.TeamLayout f0 = new ArenaBlueprint.TeamLayout(0, new Vec3i(30,120,0), 0, false, new Vec3i(30,121,0), new Vec3i(31,121,0), new Vec3i(29,121,0), new Vec3i(20,121,0), null);
        ArenaBlueprint.TeamLayout f1 = new ArenaBlueprint.TeamLayout(1, new Vec3i(-30,120,0), 0, false, new Vec3i(-30,121,0), new Vec3i(-31,121,0), new Vec3i(-29,121,0), new Vec3i(-20,121,0), null);
        Set<Vec3i> bCells = new LinkedHashSet<>(Arrays.asList(new Vec3i(10,120,0), new Vec3i(11,120,0)));
        ArenaBlueprint solidBridgeBp = new ArenaBlueprint("sbr", "FRACTURE", 80, 90, 256, new Vec3i(0,120,0), Arrays.asList(f0, f1), bCells, bridgeBlockMap);
        check(!ArenaValidator.validate(solidBridgeBp).valid(), "finding 5: bridge over solid block rejected");

        // Finding 6: empty terrain arena rejected
        ArenaBlueprint emptyBp = new ArenaBlueprint("empty", "EVOLUTION", 80, 90, 256, new Vec3i(0,120,0), Arrays.asList(a0, a1), Collections.<Vec3i>emptySet(), Collections.<Vec3i, String>emptyMap());
        check(!ArenaValidator.validate(emptyBp).valid(), "finding 6: empty terrain rejected");

        // Finding 7: Integer.MIN_VALUE overflow safety in TemplateCodec
        expectIO("schema=1\nid=ok\nb=" + Integer.MIN_VALUE + ",0,0:STONE\n", "finding 7: Integer.MIN_VALUE coord rejected safely");

        // Finding 8: duplicate unique keys in TemplateCodec rejected
        expectIO("schema=1\nid=ok\nid=dup\n", "finding 8: duplicate unique key rejected");

        // Finding 9: trailing comma separators in coordinates rejected
        expectIO("schema=1\nid=ok\nspawn=1,2,3,\n", "finding 9: trailing comma in coord rejected");

        // Finding 10: strict input length cap before processing
        StringBuilder tooBig = new StringBuilder(TemplateCodec.MAX_INPUT_CHARS + 10);
        for (int i = 0; i < TemplateCodec.MAX_INPUT_CHARS + 10; i++) tooBig.append('a');
        expectIO(tooBig.toString(), "finding 10: oversized input rejected before split");

        System.out.println("PASS ArenaSecurityFuzzTest " + assertions + " assertions");
    }
}

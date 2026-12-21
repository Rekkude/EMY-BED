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

        System.out.println("PASS ArenaSecurityFuzzTest " + assertions + " assertions");
    }
}

package io.recodex.bedwars.platform;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ArenaWorldResetterTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("emy-reset-test");
        Path world = root.resolve("rx_demo");
        Path tpl = root.resolve("tpl_demo");
        Files.createDirectories(world.resolve("region"));
        Files.createDirectories(world.resolve("playerdata"));
        Files.createDirectories(world.resolve("stats"));
        Files.createDirectories(world.resolve("advancements"));
        Files.write(world.resolve("level.dat"), new byte[]{1, 2, 3});
        Files.write(world.resolve("session.lock"), new byte[]{9});
        Files.write(world.resolve("uid.dat"), new byte[]{8});
        Files.write(world.resolve("region").resolve("r.0.0.mca"), new byte[]{4, 5});
        Files.write(world.resolve("playerdata").resolve("abc.dat"), new byte[]{7});

        check(ArenaWorldResetter.ensureTemplate(world, tpl), "creates initial template");
        check(!ArenaWorldResetter.ensureTemplate(world, tpl), "never overwrites existing template");
        check(Files.exists(tpl.resolve("level.dat")), "copies level.dat");
        check(Files.exists(tpl.resolve("region").resolve("r.0.0.mca")), "copies region");
        check(!Files.exists(tpl.resolve("session.lock")), "excludes session.lock");
        check(!Files.exists(tpl.resolve("uid.dat")), "excludes uid.dat");
        check(!Files.exists(tpl.resolve("playerdata")), "excludes playerdata/");
        check(!Files.exists(tpl.resolve("stats")), "excludes stats/");
        check(!Files.exists(tpl.resolve("advancements")), "excludes advancements/");

        // Dirty world then restore
        Files.write(world.resolve("dirty.bin"), new byte[]{1});
        long ms = ArenaWorldResetter.restoreFromTemplate(tpl, world);
        check(ms >= 0L, "restore returns non-negative elapsed ms");
        check(!Files.exists(world.resolve("dirty.bin")), "restore removes dirty file");
        check(Files.exists(world.resolve("level.dat")), "restore keeps level.dat");
        check(ArenaWorldResetter.formatResetLog("rx_demo", 12L).equals("[ArenaReset] rx_demo restaurada en 12 ms"), "log format exact");

        System.out.println("PASS ArenaWorldResetterTest " + assertions + " assertions");
    }
}

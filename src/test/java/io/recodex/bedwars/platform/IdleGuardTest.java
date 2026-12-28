package io.recodex.bedwars.platform;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public final class IdleGuardTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws Exception {
        Path plugin = Paths.get("src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java");
        check(Files.isRegularFile(plugin), "RecodexPlugin.java exists");
        String src = new String(Files.readAllBytes(plugin), StandardCharsets.UTF_8);

        // Verify early-return idle guards on main schedulers
        check(src.contains("private void update(){\r\n        ticks++;\r\n        if(Bukkit.getOnlinePlayers().isEmpty())return;")
                || src.contains("private void update(){\n        ticks++;\n        if(Bukkit.getOnlinePlayers().isEmpty())return;"),
                "update() has early-return when no online players");
        check(src.contains("private void tickIpShine(){\r\n        if(Bukkit.getOnlinePlayers().isEmpty())return;")
                || src.contains("private void tickIpShine(){\n        if(Bukkit.getOnlinePlayers().isEmpty())return;"),
                "tickIpShine() has early-return when no online players");
        check(src.contains("getServer().getScheduler().cancelTasks(this);"), "onDisable cancels all scheduler tasks");
        check(src.contains("bossBarService.clearAll();"), "onDisable clears bossbars");
        System.out.println("PASS IdleGuardTest " + assertions + " assertions");
    }
}

package io.recodex.bedwars.platform;

import java.util.List;

public final class CommandSurfaceTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        check(CommandSurface.OFFICIAL_COMMANDS.size() == 5, "exactly 5 official commands");
        check(CommandSurface.OFFICIAL_COMMANDS.contains("/bed"), "has /bed");
        check(CommandSurface.OFFICIAL_COMMANDS.contains("/leave"), "has /leave");
        check(CommandSurface.OFFICIAL_COMMANDS.contains("/bed admin"), "has /bed admin");
        check(CommandSurface.OFFICIAL_COMMANDS.contains("/bed setup <arena>"), "has /bed setup <arena>");
        check(CommandSurface.OFFICIAL_COMMANDS.contains("/bed reload"), "has /bed reload");

        List<String> userTabs = CommandSurface.rootCompletions(false);
        List<String> adminTabs = CommandSurface.rootCompletions(true);
        check(!userTabs.contains("admin") && !userTabs.contains("setup") && !userTabs.contains("reload"), "non-admin hides admin commands");
        check(adminTabs.contains("admin") && adminTabs.contains("setup") && adminTabs.contains("reload"), "admin sees admin commands");
        check(adminTabs.contains("banca") && adminTabs.contains("pvp") && adminTabs.contains("jump"), "admin sees banca/pvp/jump completions");
        check(!userTabs.contains("banca") && !userTabs.contains("pvp") && !userTabs.contains("jump"), "non-admin hides banca/pvp/jump");
        check(CommandSurface.filterPrefix(adminTabs, "se").equals(java.util.Collections.singletonList("setup")), "prefix filter matches setup");

        check(CommandSurface.helpLines(false).size() == 3, "player help concise (header + 2 commands)");
        check(CommandSurface.helpLines(true).size() == 6, "admin help shows all 5 official commands");

        CommandSurface.ReloadResult ok = new CommandSurface.ReloadResult(true, "", "config.yml, pvp.yml");
        CommandSurface.ReloadResult bad = new CommandSurface.ReloadResult(false, "pvp.yml", "line 4: bad indent");
        check(ok.format().contains("\u2713") && ok.format().contains("pvp.yml"), "reload OK format");
        check(bad.format().contains("\u2717") && bad.format().contains("pvp.yml") && bad.format().contains("line 4"), "reload error preserves active config and reports file/line");

        // Verify mode-aware setup objective prompts (CLASSIC / BLITZ / FRACTURE)
        check(ModeHandler.forMode(io.recodex.bedwars.core.Match.Mode.CLASSIC).setupPrompt.contains("Cama"), "CLASSIC setup requires Cama");
        check(ModeHandler.forMode(io.recodex.bedwars.core.Match.Mode.BLITZ).setupPrompt.contains("Nexo"), "BLITZ setup requires Nexo");
        check(ModeHandler.forMode(io.recodex.bedwars.core.Match.Mode.FRACTURE).setupPrompt.contains("N\u00facleo"), "FRACTURE setup requires Nucleo");

        System.out.println("PASS CommandSurfaceTest " + assertions + " assertions");
    }
}

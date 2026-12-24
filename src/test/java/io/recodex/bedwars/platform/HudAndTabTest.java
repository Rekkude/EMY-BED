package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HudAndTabTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        Map<String, String> vars = new HashMap<>();
        vars.put("date", "24/12/26");
        vars.put("mode", "\u00a7bCl\u00e1sico");
        vars.put("arena", "Aurelia");
        vars.put("players", "4");
        vars.put("max_players", "6");
        vars.put("countdown", "8");
        vars.put("event_name", "Diam. II");
        vars.put("event_time", "03:42");
        vars.put("kills", "2");
        vars.put("beds", "1");
        vars.put("credits", "120");
        vars.put("wins", "5");
        vars.put("streak", "3");
        vars.put("server_ip", "emy-bed.local");
        vars.put("team_color", "\u00a7c");
        vars.put("team_initial", "R");
        vars.put("player", "ElRecode");

        List<String> templates = Arrays.asList(
                "&7{date} &8\u2022 {mode}",
                "&e\u25b8 {event_name}  &f{event_time}",
                "{teams_list}",
                "&fBajas: &a{kills}  &fCamas: &e{beds}",
                "&e{server_ip}"
        );
        List<String> teams = Arrays.asList("\u00a7cR Rojo \u00a7a\u2713", "\u00a79A Azul \u00a7c\u2717");
        List<String> out = HudAndTabEngine.renderLines(templates, vars, teams);
        check(out.size() == 6, "teams_list expanded cleanly");
        check(out.get(1).contains("Diam. II") && out.get(1).contains("03:42"), "placeholders replaced");
        for (String line : out) {
            String[] sp = HudAndTabEngine.split188(line);
            check(sp[0].length() <= 16 && sp[1].length() <= 16, "prefix/suffix <= 16: " + line);
        }

        // Dirty-checking
        HudAndTabEngine.DirtyTracker dt = new HudAndTabEngine.DirtyTracker();
        check(dt.hasChanged(0, "abc"), "first write is dirty");
        check(!dt.hasChanged(0, "abc"), "identical write skipped");
        check(dt.hasChanged(0, "xyz"), "changed write is dirty");
        dt.reset();
        check(dt.hasChanged(0, "xyz"), "reset marks dirty again");

        // Team sort keys
        check("01_RED".equals(HudAndTabEngine.teamSortKey(0, "RED")), "team 0 sort key 01_RED");
        check("02_BLUE".equals(HudAndTabEngine.teamSortKey(1, "BLUE")), "team 1 sort key 02_BLUE");

        // respect-external-tab
        String custom = HudAndTabEngine.formatTabEntry(false, "{team_color}{team_initial} {player}", vars, "ElRecode");
        String ext = HudAndTabEngine.formatTabEntry(true, "{team_color}{team_initial} {player}", vars, "ElRecode");
        check(custom.equals("\u00a7cR ElRecode"), "custom tab format applied");
        check(ext.equals("ElRecode"), "respect-external-tab keeps raw player name");

        System.out.println("PASS HudAndTabTest " + assertions + " assertions");
    }
}

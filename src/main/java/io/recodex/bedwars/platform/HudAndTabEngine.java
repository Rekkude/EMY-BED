package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java Scoreboard & TAB template engine with placeholders, team sort keys,
 * strict 1.8.8 splitLegacy188 (<=16 prefix/suffix), and dirty-checking.
 */
public final class HudAndTabEngine {
    public static final class DirtyTracker {
        private final String[] last = new String[15];

        public boolean hasChanged(int index, String value) {
            if (index < 0 || index >= last.length) return false;
            String v = value == null ? "" : value;
            if (v.equals(last[index])) return false;
            last[index] = v;
            return true;
        }

        public void reset() {
            for (int i = 0; i < last.length; i++) last[i] = null;
        }
    }

    private HudAndTabEngine() {}

    public static String colorize(String raw) {
        return raw == null ? "" : raw.replace('&', '\u00a7');
    }

    public static String applyPlaceholders(String template, Map<String, String> vars) {
        if (template == null) return "";
        String out = template;
        if (vars != null) {
            for (Map.Entry<String, String> en : vars.entrySet()) {
                out = out.replace("{" + en.getKey() + "}", en.getValue() == null ? "" : en.getValue());
            }
        }
        return colorize(out);
    }

    public static List<String> renderLines(List<String> templates, Map<String, String> vars, List<String> teamsList) {
        List<String> out = new ArrayList<>();
        if (templates == null) return out;
        for (String t : templates) {
            if ("{teams_list}".equals(t == null ? "" : t.trim())) {
                if (teamsList != null) out.addAll(teamsList);
            } else {
                out.add(applyPlaceholders(t, vars));
            }
        }
        return out;
    }

    public static String[] split188(String line) {
        return ExperienceService.splitLegacy188(line);
    }

    public static String teamSortKey(int teamIndex, String colorName) {
        String c = BedMaterialAdapter.normalizeColor(colorName);
        int num = Math.max(1, teamIndex + 1);
        return (num < 10 ? "0" : "") + num + "_" + c;
    }

    public static String formatTabEntry(boolean respectExternalTab, String template, Map<String, String> vars, String fallbackPlayer) {
        if (respectExternalTab) return fallbackPlayer == null ? "" : fallbackPlayer;
        return applyPlaceholders(template, vars);
    }
}

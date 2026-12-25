package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java surface definition for the 5 official EMY-BED commands
 * and atomic YAML reload reporting (1.8.8-safe, zero Bukkit linkage).
 */
public final class CommandSurface {
    public static final List<String> OFFICIAL_COMMANDS = Collections.unmodifiableList(Arrays.asList(
            "/bed",
            "/leave",
            "/bed admin",
            "/bed setup <arena>",
            "/bed reload"
    ));

    public static final class ReloadResult {
        public final boolean ok;
        public final String file;
        public final String detail;

        public ReloadResult(boolean ok, String file, String detail) {
            this.ok = ok;
            this.file = file == null ? "" : file;
            this.detail = detail == null ? "" : detail;
        }

        public String format() {
            return ok
                    ? "\u00a7a\u2713 Recarga at\u00f3mica OK: \u00a7f" + detail
                    : "\u00a7c\u2717 Error en \u00a7f" + file + "\u00a7c (se mantiene config activa): \u00a77" + detail;
        }
    }

    private CommandSurface() {}

    public static List<String> rootCompletions(boolean isAdmin) {
        if (isAdmin) {
            return Arrays.asList("help", "admin", "setup", "reload", "list", "menu", "join", "leave", "shop", "draft", "status", "stats", "studio", "test", "banca", "pvp", "jump", "permisos");
        }
        return Arrays.asList("help", "list", "menu", "join", "leave", "shop", "draft", "status", "stats");
    }

    public static List<String> filterPrefix(List<String> options, String prefix) {
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase(Locale.ROOT).startsWith(p)) out.add(opt);
        }
        return out;
    }

    public static List<String> helpLines(boolean isAdmin) {
        List<String> lines = new ArrayList<>();
        lines.add("\u00a7b\u00a7lEMY-BED \u00a77\u2014 Comandos principales:");
        lines.add("\u00a7f/bed \u00a77\u2014 Men\u00fa de modos, salas y estad\u00edsticas");
        lines.add("\u00a7f/leave \u00a77\u2014 Salir al Lobby principal");
        if (isAdmin) {
            lines.add("\u00a7e/bed admin \u00a77\u2014 Panel Maestro GUI");
            lines.add("\u00a7e/bed setup <arena> \u00a77\u2014 Hotbar interactiva de setup");
            lines.add("\u00a7e/bed reload \u00a77\u2014 Recarga at\u00f3mica de YAMLs");
        }
        return lines;
    }
}

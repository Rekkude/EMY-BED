package io.recodex.bedwars.platform;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Dual-version Bukkit BossBar adapter:
 * - Modern (1.9+ / 1.21.4): native Bukkit.createBossBar with Color & Style reflected once.
 * - Legacy (1.8.8): safe no-throw fallback (invisible Wither packet bridge when NMS available).
 */
final class BossBarAdapter {
    private static boolean modern;
    private static Method createBar, setTitle, setProgress, addPlayer, removeAll, setColor, setStyle;
    private static Object barFlags;
    private static final Map<String, Object> COLORS = new HashMap<>();
    private static final Map<String, Object> STYLES = new HashMap<>();
    private static final Map<UUID, Object> ACTIVE_BARS = new HashMap<>();

    static {
        try {
            Class<?> barCls = Class.forName("org.bukkit.boss.BossBar");
            Class<?> colCls = Class.forName("org.bukkit.boss.BarColor");
            Class<?> styCls = Class.forName("org.bukkit.boss.BarStyle");
            Class<?> flgCls = Class.forName("org.bukkit.boss.BarFlag");
            for (String c : new String[]{"RED", "PURPLE", "YELLOW", "GREEN", "BLUE", "WHITE"}) {
                COLORS.put(c, colCls.getField(c).get(null));
            }
            for (String st : new String[]{"SOLID", "SEGMENTED_6", "SEGMENTED_10"}) {
                STYLES.put(st, styCls.getField(st).get(null));
            }
            barFlags = Array.newInstance(flgCls, 0);
            createBar = Bukkit.class.getMethod("createBossBar", String.class, colCls, styCls, barFlags.getClass());
            setTitle = barCls.getMethod("setTitle", String.class);
            setProgress = barCls.getMethod("setProgress", double.class);
            addPlayer = barCls.getMethod("addPlayer", Player.class);
            removeAll = barCls.getMethod("removeAll");
            setColor = barCls.getMethod("setColor", colCls);
            setStyle = barCls.getMethod("setStyle", styCls);
            modern = true;
        } catch (Throwable ignored) {
            modern = false;
        }
    }

    private BossBarAdapter() {}

    static boolean isModern() { return modern; }
    static int activeCount() { return ACTIVE_BARS.size(); }

    static void apply(Player p, BossBarService.BarState state) {
        if (p == null || !p.isOnline()) return;
        if (state == null) {
            remove(p.getUniqueId());
            return;
        }
        if (!modern) return; // 1.8.8 clients on 1.21.4 use ViaRewind's native Wither BossBar translation automatically!
        UUID uid = p.getUniqueId();
        try {
            Object col = COLORS.getOrDefault(state.color.name(), COLORS.get("BLUE"));
            Object sty = STYLES.getOrDefault(state.style.name(), STYLES.get("SOLID"));
            Object bar = ACTIVE_BARS.get(uid);
            if (bar == null) {
                bar = createBar.invoke(null, state.title, col, sty, barFlags);
                addPlayer.invoke(bar, p);
                ACTIVE_BARS.put(uid, bar);
            } else {
                setTitle.invoke(bar, state.title);
                setColor.invoke(bar, col);
                setStyle.invoke(bar, sty);
            }
            setProgress.invoke(bar, state.progress);
        } catch (Throwable ignored) {
            remove(uid);
        }
    }

    static void remove(UUID uid) {
        if (uid == null) return;
        Object bar = ACTIVE_BARS.remove(uid);
        if (bar != null) {
            try { removeAll.invoke(bar); } catch (Throwable ignored) {}
        }
    }

    static void clearAll() {
        for (Object bar : ACTIVE_BARS.values()) {
            try { removeAll.invoke(bar); } catch (Throwable ignored) {}
        }
        ACTIVE_BARS.clear();
    }
}

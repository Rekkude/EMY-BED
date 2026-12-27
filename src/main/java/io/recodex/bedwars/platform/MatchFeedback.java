package io.recodex.bedwars.platform;

import java.lang.reflect.Method;
import org.bukkit.entity.Player;

/** Optional modern HUD cues. Gameplay remains available on older Bukkit APIs. */
final class MatchFeedback {
    private static final Method TITLE = method("sendTitle", String.class, String.class, int.class, int.class, int.class);
    private static final Method ACTION_BAR = method("sendActionBar", String.class);

    private static Method method(String name, Class<?>... args) {
        try {
            return Player.class.getMethod(name, args);
        } catch (NoSuchMethodException error) {
            return null;
        }
    }

    static void title(Player player, String title, String subtitle) {
        send(TITLE, player, title, subtitle, 5, 30, 10);
    }

    static void titleDuration(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        send(TITLE, player, title, subtitle, fadeIn, stay, fadeOut);
    }

    static void action(Player player, String text) {
        if (player != null && text != null && !text.isEmpty() && player.getWorld() != null) {
            String wn = player.getWorld().getName();
            if ("hub_spawn".equalsIgnoreCase(wn) || "auth_lobby".equalsIgnoreCase(wn)) return;
        }
        send(ACTION_BAR, player, text);
    }

    private static void send(Method method, Player player, Object... args) {
        if (method == null) return;
        try {
            method.invoke(player, args);
        } catch (ReflectiveOperationException ignored) {
            // Chat and the sidebar still report the underlying match event.
        }
    }
}

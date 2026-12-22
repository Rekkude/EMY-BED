package io.recodex.bedwars.platform;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;

/** Per-player presentation. The arena's server-side boundary remains authoritative. */
final class ClassicBorderView {
    private static final Method CREATE = method(Bukkit.class, "createWorldBorder");
    private static final Method GET = method(Player.class, "getWorldBorder");
    private static final Method SET = method(Player.class, "setWorldBorder", WorldBorder.class);
    private final Map<UUID, WorldBorder> previous = new HashMap<>();
    private WorldBorder border;

    private static Method method(Class<?> type, String name, Class<?>... args) {
        try { return type.getMethod(name, args); }
        catch (NoSuchMethodException unsupported) { return null; }
    }

    void update(Arena arena, double diameter) {
        if (CREATE == null || GET == null || SET == null) return;
        try {
            if (border == null) {
                border = (WorldBorder) CREATE.invoke(null);
                border.setCenter(arena.relay.getX(), arena.relay.getZ());
                border.setWarningDistance(4);
            }
            if (border.getSize() != diameter) border.setSize(diameter);
            for (io.recodex.bedwars.core.Match.Member member : arena.match.members()) {
                Player player = Bukkit.getPlayer(member.id);
                if (player == null || previous.containsKey(member.id)) continue;
                WorldBorder old = (WorldBorder) GET.invoke(player);
                SET.invoke(player, border);
                previous.put(member.id, old);
            }
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("No se pudo mostrar el borde CLASSIC", failure);
        }
    }

    void detach(Player player) {
        UUID id = player.getUniqueId();
        if (!previous.containsKey(id)) return;
        WorldBorder old = previous.remove(id);
        try {
            if (GET.invoke(player) == border) SET.invoke(player, old);
        } catch (ReflectiveOperationException failure) {
            Bukkit.getLogger().warning("No se pudo retirar el borde CLASSIC de " + id + ": " + failure);
        }
    }

    void reset() {
        previous.clear();
        border = null;
    }
}

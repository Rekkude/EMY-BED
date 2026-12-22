package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;

/**
 * Lightweight, zero-dependency persistent lobby NPC manager (1.8.8 & 1.21.4 compatible).
 * Uses native Villager entities with AI disabled, invulnerability, deduplication,
 * and atomic Properties persistence in lobby-npcs.properties.
 */
final class LobbyNpc {
    enum Role {
        MODES(ChatColor.AQUA + "" + ChatColor.BOLD + "EMY " + ChatColor.WHITE + "Modalidades"),
        ARENAS(ChatColor.GREEN + "" + ChatColor.BOLD + "EMY " + ChatColor.WHITE + "Arenas"),
        TOP(ChatColor.GOLD + "" + ChatColor.BOLD + "EMY " + ChatColor.WHITE + "Rankings");

        final String displayName;
        Role(String displayName) { this.displayName = displayName; }

        static Role parse(String s) {
            if (s == null) return null;
            switch (s.toLowerCase(Locale.ROOT)) {
                case "modes": case "modalidades": return MODES;
                case "arenas": return ARENAS;
                case "top": case "rankings": return TOP;
                default: return null;
            }
        }
    }

    private final File file;
    private final Map<Role, UUID> entityIds = new EnumMap<>(Role.class);
    private final Properties saved = new Properties();

    LobbyNpc(File file) {
        this.file = file;
        load();
    }

    Role roleOf(Entity e) {
        if (e == null) return null;
        UUID id = e.getUniqueId();
        for (Map.Entry<Role, UUID> entry : entityIds.entrySet()) {
            if (entry.getValue().equals(id)) return entry.getKey();
        }
        String name = e.getCustomName();
        if (name != null) {
            for (Role r : Role.values()) {
                if (r.displayName.equals(name)) return r;
            }
        }
        return null;
    }

    boolean isNpc(Entity e) {
        return roleOf(e) != null;
    }

    void spawn(Role role, Location loc) throws IOException {
        if (role == null || loc == null || loc.getWorld() == null) {
            throw new IllegalArgumentException("Rol o ubicacion invalida");
        }
        // Remove any previous NPC for this role in the world to avoid duplicates.
        removeRole(role, loc.getWorld());
        Villager v = loc.getWorld().spawn(loc, Villager.class);
        v.setCustomName(role.displayName);
        v.setCustomNameVisible(true);
        v.setRemoveWhenFarAway(false);
        disableAiAndGravity(v);
        entityIds.put(role, v.getUniqueId());
        saved.setProperty(role.name(), loc.getWorld().getName() + "," + loc.getX() + "," + loc.getY() + "," + loc.getZ() + "," + loc.getYaw());
        save();
    }

    int clearAll(Collection<World> worlds) {
        int removed = 0;
        for (World w : worlds) {
            for (Entity e : new ArrayList<>(w.getEntities())) {
                if (isNpc(e)) {
                    e.remove();
                    removed++;
                }
            }
        }
        entityIds.clear();
        saved.clear();
        try { save(); } catch (IOException ignored) {}
        return removed;
    }

    void restoreMissing() {
        for (Role r : Role.values()) {
            String raw = saved.getProperty(r.name());
            if (raw == null || raw.isEmpty()) continue;
            String[] p = raw.split(",");
            if (p.length != 5) continue;
            World w = Bukkit.getWorld(p[0]);
            if (w == null) continue;
            boolean present = false;
            for (Entity e : w.getEntities()) {
                if (r.displayName.equals(e.getCustomName())) {
                    if (!present) {
                        entityIds.put(r, e.getUniqueId());
                        disableAiAndGravity(e);
                        present = true;
                    } else {
                        e.remove(); // deduplicate
                    }
                }
            }
            if (!present) {
                try {
                    Location loc = new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]), Float.parseFloat(p[4]), 0f);
                    Villager v = w.spawn(loc, Villager.class);
                    v.setCustomName(r.displayName);
                    v.setCustomNameVisible(true);
                    v.setRemoveWhenFarAway(false);
                    disableAiAndGravity(v);
                    entityIds.put(r, v.getUniqueId());
                } catch (RuntimeException ignored) {}
            }
        }
    }

    private void removeRole(Role role, World w) {
        UUID old = entityIds.remove(role);
        for (Entity e : new ArrayList<>(w.getEntities())) {
            if ((old != null && old.equals(e.getUniqueId())) || role.displayName.equals(e.getCustomName())) {
                e.remove();
            }
        }
    }

    private static void disableAiAndGravity(Entity e) {
        try { e.getClass().getMethod("setAI", boolean.class).invoke(e, Boolean.FALSE); } catch (Exception ignored) {}
        try { e.getClass().getMethod("setInvulnerable", boolean.class).invoke(e, Boolean.TRUE); } catch (Exception ignored) {}
        try { e.getClass().getMethod("setSilent", boolean.class).invoke(e, Boolean.TRUE); } catch (Exception ignored) {}
        try { e.getClass().getMethod("setCollidable", boolean.class).invoke(e, Boolean.FALSE); } catch (Exception ignored) {}
    }

    private void load() {
        if (!file.isFile()) return;
        try (FileInputStream in = new FileInputStream(file)) {
            saved.load(in);
        } catch (IOException ignored) {}
    }

    private void save() throws IOException {
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, file.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            saved.store(out, "EMY-BED Persistent Lobby NPCs");
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}

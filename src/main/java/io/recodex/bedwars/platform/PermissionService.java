package io.recodex.bedwars.platform;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Hybrid permission resolver. External providers (LuckPerms or any Bukkit
 * permission plugin) are always consulted first through Player#hasPermission.
 * The native grant store is used only when no external provider is installed,
 * so EMY-BED never duplicates or overrides external administration.
 */
final class PermissionService {
    static final String PLAY = "recodex.bedwars.play";
    static final String ADMIN = "recodex.bedwars.admin";
    static final String SETUP = "recodex.bedwars.setup";
    static final String ARENA = "recodex.bedwars.arena";
    static final String TEST = "recodex.bedwars.test";
    static final String BYPASS = "recodex.bedwars.bypass";
    static final String STATS = "recodex.bedwars.stats";
    static final String TOP = "recodex.bedwars.top";
    static final String RELOAD = "recodex.bedwars.reload";
    static final List<String> KNOWN = Collections.unmodifiableList(Arrays.asList(
            PLAY, ADMIN, SETUP, ARENA, TEST, BYPASS, STATS, TOP, RELOAD));
    private static final String NATIVE = "EMY-BED nativo";
    // Presence only: the effective decision always comes from Bukkit's permission API.
    private static final String[] PROVIDERS = {
            "LuckPerms", "PermissionsEx", "GroupManager", "zPermissions", "UltraPermissions", "Vault"};

    private final File file;
    private final String provider;
    private final Map<UUID, Set<String>> grants = new HashMap<>();

    PermissionService(File file) {
        this.file = file;
        this.provider = detectProvider();
        load();
    }

    static String detectProvider() {
        for (String name : PROVIDERS) {
            if (Bukkit.getPluginManager().getPlugin(name) != null) return name;
        }
        return NATIVE;
    }

    String provider() {
        return provider;
    }

    boolean external() {
        return !NATIVE.equals(provider);
    }

    /** Effective permission: provider/op/defaults first, native grants only without provider. */
    boolean has(CommandSender sender, String permission) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;
        if (player.hasPermission(permission)) return true;
        // ADMIN is the documented superuser node for management commands.
        if (!permission.equals(ADMIN) && player.hasPermission(ADMIN)) return true;
        if (external()) return false;
        Set<String> own = grants.get(player.getUniqueId());
        return own != null && (own.contains(permission) || own.contains("recodex.bedwars.*"));
    }

    Set<String> granted(UUID id) {
        return Collections.unmodifiableSet(grants.getOrDefault(id, Collections.emptySet()));
    }

    int grantCount() {
        int count = 0;
        for (Set<String> own : grants.values()) count += own.size();
        return count;
    }

    void grant(Player target, String permission) {
        String node = normalize(permission);
        if (external()) {
            throw new IllegalStateException("Proveedor externo activo (" + provider + "): gestiona permisos alli");
        }
        grants.computeIfAbsent(target.getUniqueId(), ignored -> new LinkedHashSet<>()).add(node);
        if (!save()) throw new IllegalStateException("No se pudo guardar el permiso nativo");
    }

    boolean revoke(Player target, String permission) {
        if (external()) {
            throw new IllegalStateException("Proveedor externo activo (" + provider + "): gestiona permisos alli");
        }
        Set<String> own = grants.get(target.getUniqueId());
        if (own == null || !own.remove(normalize(permission))) return false;
        if (own.isEmpty()) grants.remove(target.getUniqueId());
        if (!save()) throw new IllegalStateException("No se pudo guardar el permiso nativo");
        return true;
    }

    private String normalize(String permission) {
        String node = permission == null ? "" : permission.trim().toLowerCase(Locale.ROOT);
        if (!node.equals("recodex.bedwars.*") && !KNOWN.contains(node)) {
            throw new IllegalArgumentException("Permiso desconocido: " + node);
        }
        return node;
    }

    private void load() {
        if (!file.isFile()) return;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file.toPath())) {
            properties.load(input);
        } catch (IOException invalid) {
            return;
        }
        for (String key : properties.stringPropertyNames()) {
            try {
                UUID id = UUID.fromString(key);
                Set<String> own = new LinkedHashSet<>();
                for (String node : properties.getProperty(key, "").split(",")) {
                    String normalized = node.trim().toLowerCase(Locale.ROOT);
                    if (KNOWN.contains(normalized) || normalized.equals("recodex.bedwars.*")) own.add(normalized);
                }
                if (!own.isEmpty()) grants.put(id, own);
            } catch (IllegalArgumentException ignored) {
                // Invalid UUID or node: skip the entry instead of failing startup.
            }
        }
    }

    private boolean save() {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) return false;
        Properties properties = new Properties();
        for (Map.Entry<UUID, Set<String>> entry : grants.entrySet()) {
            properties.setProperty(entry.getKey().toString(), String.join(",", new ArrayList<>(entry.getValue())));
        }
        File temporary = new File(file.getPath() + ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary.toPath())) {
                properties.store(output, "EMY-BED native permissions (used only without an external provider)");
            }
            try {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException failure) {
            temporary.delete();
            return false;
        }
    }
}

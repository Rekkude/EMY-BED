package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Pure-Java minimal world template snapshot & atomic restore helper (1.8.8 & 1.21.4 safe).
 * Excludes session.lock, uid.dat, playerdata/, stats/, and advancements/ for minimal I/O.
 */
public final class ArenaWorldResetter {
    private static final Set<String> EXCLUDED_NAMES = new HashSet<>(Arrays.asList(
            "session.lock", "uid.dat", "playerdata", "stats", "advancements"
    ));

    private ArenaWorldResetter() {}

    public static boolean isExcluded(Path path) {
        if (path == null || path.getFileName() == null) return false;
        String name = path.getFileName().toString().toLowerCase();
        return EXCLUDED_NAMES.contains(name) || name.endsWith(".backup") || name.endsWith(".tmp") || name.endsWith(".log");
    }

    /** Creates template snapshot only if it does not exist yet (never overwrites during live match). */
    public static boolean ensureTemplate(Path worldDir, Path templateDir) throws IOException {
        if (worldDir == null || templateDir == null || !Files.isDirectory(worldDir)) return false;
        if (Files.isDirectory(templateDir)) return false;
        copyTreeFiltered(worldDir, templateDir);
        return true;
    }

    /**
     * Atomically updates an existing template from a saved world directory.
     * Copies to a sibling temporary folder, validates level.dat + region/, then swaps.
     * Returns false and preserves the existing template intact if source is invalid or copy fails.
     */
    public static boolean updateTemplate(Path worldDir, Path templateDir) throws IOException {
        if (worldDir == null || templateDir == null || !Files.isDirectory(worldDir)) return false;
        if (!Files.isRegularFile(worldDir.resolve("level.dat")) || !Files.isDirectory(worldDir.resolve("region"))) return false;
        Path parent = templateDir.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path tmp = templateDir.resolveSibling(templateDir.getFileName().toString() + ".tmp-" + System.nanoTime());
        Path bak = templateDir.resolveSibling(templateDir.getFileName().toString() + ".bak-" + System.nanoTime());
        try {
            copyTreeFiltered(worldDir, tmp);
            if (!Files.isRegularFile(tmp.resolve("level.dat")) || !Files.isDirectory(tmp.resolve("region"))) {
                deleteTree(tmp);
                return false;
            }
            if (Files.exists(templateDir)) {
                Files.move(templateDir, bak, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(tmp, templateDir, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveEx) {
                if (Files.exists(bak) && !Files.exists(templateDir)) {
                    Files.move(bak, templateDir, StandardCopyOption.REPLACE_EXISTING);
                }
                throw moveEx;
            }
            if (Files.exists(bak)) deleteTree(bak);
            return true;
        } catch (IOException ex) {
            if (Files.exists(tmp)) try { deleteTree(tmp); } catch (IOException ignored) {}
            throw ex;
        }
    }

    /** Deletes target world directory and restores clean template copy. Returns elapsed ms. */
    public static long restoreFromTemplate(Path templateDir, Path worldDir) throws IOException {
        if (templateDir == null || worldDir == null || !Files.isDirectory(templateDir)) return -1L;
        if (!Files.isRegularFile(templateDir.resolve("level.dat")) || !Files.isDirectory(templateDir.resolve("region"))) return -1L;
        long t0 = System.currentTimeMillis();
        if (Files.exists(worldDir)) deleteTree(worldDir);
        copyTreeFiltered(templateDir, worldDir);
        return Math.max(0L, System.currentTimeMillis() - t0);
    }

    public static String formatResetLog(String arenaId, long elapsedMs) {
        String id = arenaId == null ? "arena" : arenaId;
        return "[ArenaReset] " + id + " restaurada en " + Math.max(0L, elapsedMs) + " ms";
    }

    private static void copyTreeFiltered(final Path src, final Path dst) throws IOException {
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (!dir.equals(src) && isExcluded(dir)) return FileVisitResult.SKIP_SUBTREE;
                Path target = dst.resolve(src.relativize(dir));
                Files.createDirectories(target);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (isExcluded(file)) return FileVisitResult.CONTINUE;
                Path target = dst.resolve(src.relativize(file));
                try (java.io.InputStream in = new java.io.BufferedInputStream(Files.newInputStream(file), 65536);
                     java.io.OutputStream out = new java.io.BufferedOutputStream(Files.newOutputStream(target), 65536)) {
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteTree(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.deleteIfExists(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}

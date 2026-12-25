package io.recodex.bedwars.platform.studio;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Hardened map importer for EMY STUDIO PRO (MIT Clean-Room).
 * Supports .zip archives (root or 1-level nested folder) and directories.
 * Enforces anti Zip-Slip, zip-bomb caps, level.dat check, and strips
 * uid.dat, session.lock, playerdata/, advancements/ and stats/.
 */
public final class MapImporter {
    public static final long DEFAULT_MAX_BYTES = 256L * 1024L * 1024L; // 256 MB
    public static final int DEFAULT_MAX_ENTRIES = 10_000;

    private static final Set<String> SKIPPED_FILES = new HashSet<>(Arrays.asList(
            "uid.dat", "session.lock"
    ));
    private static final Set<String> SKIPPED_DIRS = new HashSet<>(Arrays.asList(
            "playerdata", "advancements", "stats"
    ));

    public static final class Candidate {
        public final String name;
        public final Path path;
        public final boolean zip;
        public final long sizeBytes;
        public final boolean hasLevelDat;

        public Candidate(String name, Path path, boolean zip, long sizeBytes, boolean hasLevelDat) {
            this.name = name;
            this.path = path;
            this.zip = zip;
            this.sizeBytes = sizeBytes;
            this.hasLevelDat = hasLevelDat;
        }
    }

    public static final class ImportResult {
        public final boolean ok;
        public final String message;
        public final int filesCopied;
        public final long bytesCopied;

        public ImportResult(boolean ok, String message, int filesCopied, long bytesCopied) {
            this.ok = ok;
            this.message = message;
            this.filesCopied = filesCopied;
            this.bytesCopied = bytesCopied;
        }
    }

    private MapImporter() {}

    /** Ensure plugins/RECODEX_BedWars/imports/ exists with a short README_IMPORTS.txt. */
    public static void ensureImportsDir(Path importsDir) throws IOException {
        Files.createDirectories(importsDir);
        Path readme = importsDir.resolve("README_IMPORTS.txt");
        if (!Files.exists(readme)) {
            String text = "EMY STUDIO PRO - Carpeta de importacion (plugins/RECODEX_BedWars/imports/)\r\n"
                    + "1. Coloca aqui tu mapa como archivo .zip o carpeta con level.dat.\r\n"
                    + "2. Ejecuta /bed studio -> Importar / Crear Mapa.\r\n"
                    + "3. El importador limpia automaticamente uid.dat, session.lock y playerdata/.\r\n";
            Files.write(readme, text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Sanitize an arbitrary map name into a safe arena ID ([a-z0-9][a-z0-9_-]{0,23}). */
    public static String safeArenaId(String raw) {
        if (raw == null) return "mapa_import";
        String base = raw.toLowerCase(Locale.ROOT);
        if (base.endsWith(".zip")) base = base.substring(0, base.length() - 4);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < base.length() && sb.length() < 24; i++) {
            char c = base.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c == ' ' || c == '.') {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '_') sb.append('_');
            }
        }
        String out = sb.toString();
        while (!out.isEmpty() && (out.charAt(0) == '_' || out.charAt(0) == '-')) out = out.substring(1);
        if (out.isEmpty()) return "mapa_import";
        return out.length() > 24 ? out.substring(0, 24) : out;
    }

    /** List importable .zip and directory candidates inside importsDir. */
    public static List<Candidate> listCandidates(Path importsDir) throws IOException {
        if (!Files.isDirectory(importsDir)) return Collections.emptyList();
        List<Candidate> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(importsDir)) {
            for (Path p : ds) {
                if (Files.isSymbolicLink(p)) continue;
                String name = p.getFileName().toString();
                if (Files.isRegularFile(p) && name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    long size = Files.size(p);
                    boolean hasLevel = false;
                    try {
                        hasLevel = detectZipRootPrefix(p) != null;
                    } catch (IOException | IllegalArgumentException ignored) {
                        hasLevel = false;
                    }
                    out.add(new Candidate(name, p, true, size, hasLevel));
                } else if (Files.isDirectory(p)) {
                    boolean hasLevel = Files.isRegularFile(p.resolve("level.dat"));
                    long size = estimateDirSize(p, 5000);
                    out.add(new Candidate(name, p, false, size, hasLevel));
                }
            }
        }
        out.sort(Comparator.comparing(c -> c.name.toLowerCase(Locale.ROOT)));
        return out;
    }

    private static long estimateDirSize(Path dir, int maxFiles) {
        final long[] total = {0L};
        final int[] count = {0};
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (++count[0] > maxFiles) return FileVisitResult.TERMINATE;
                    if (!attrs.isSymbolicLink()) total[0] += attrs.size();
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {}
        return total[0];
    }

    /** Validate a zip entry name against Zip-Slip / path traversal. */
    public static String validateEntryPath(String rawName) {
        if (rawName == null || rawName.isEmpty()) throw new IllegalArgumentException("Entrada zip vacia");
        if (rawName.indexOf('\0') >= 0) throw new IllegalArgumentException("Entrada zip con caracter nulo");
        String norm = rawName.replace('\\', '/');
        if (norm.startsWith("/") || norm.matches("^[a-zA-Z]:.*")) {
            throw new IllegalArgumentException("Ruta absoluta no permitida en zip: " + rawName);
        }
        String[] parts = norm.split("/");
        for (String part : parts) {
            if ("..".equals(part)) {
                throw new IllegalArgumentException("Path traversal (..) bloqueado en zip: " + rawName);
            }
        }
        return norm;
    }

    private static boolean shouldSkip(String relativePath) {
        String lower = relativePath.toLowerCase(Locale.ROOT);
        String[] parts = lower.split("/");
        if (parts.length == 0) return true;
        String fileName = parts[parts.length - 1];
        if (SKIPPED_FILES.contains(fileName)) return true;
        for (int i = 0; i < parts.length - 1; i++) {
            if (SKIPPED_DIRS.contains(parts[i])) return true;
        }
        if (parts.length == 1 && SKIPPED_DIRS.contains(parts[0])) return true;
        return false;
    }

    /** Return "" if level.dat is at root, "folder/" if nested 1 level, or null if missing. */
    private static String detectZipRootPrefix(Path zipPath) throws IOException {
        try (ZipFile zf = new ZipFile(zipPath.toFile())) {
            Enumeration<? extends ZipEntry> entries = zf.entries();
            String nestedPrefix = null;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String norm = validateEntryPath(entry.getName());
                if (entry.isDirectory()) continue;
                if (norm.equals("level.dat")) return "";
                int slash = norm.indexOf('/');
                if (slash > 0 && norm.indexOf('/', slash + 1) < 0 && norm.endsWith("/level.dat")) {
                    if (nestedPrefix == null) nestedPrefix = norm.substring(0, slash + 1);
                }
            }
            return nestedPrefix;
        }
    }

    /** Import a .zip safely into targetDir (which will be created cleanly). */
    public static ImportResult importZip(Path zipPath, Path targetDir, long maxUncompressedBytes, int maxEntries) throws IOException {
        if (!Files.isRegularFile(zipPath)) {
            return new ImportResult(false, "Archivo zip no encontrado", 0, 0);
        }
        if (Files.isSymbolicLink(zipPath)) {
            return new ImportResult(false, "Enlace simbolico rechazado", 0, 0);
        }
        String rootPrefix;
        try {
            rootPrefix = detectZipRootPrefix(zipPath);
        } catch (IllegalArgumentException ex) {
            return new ImportResult(false, ex.getMessage(), 0, 0);
        }
        if (rootPrefix == null) {
            return new ImportResult(false, "El archivo zip no contiene level.dat en raiz ni subcarpeta nivel 1", 0, 0);
        }

        Path resolvedTarget = targetDir.toAbsolutePath().normalize();
        Files.createDirectories(resolvedTarget);
        byte[] buf = new byte[8192];
        int entriesCount = 0;
        int copiedFiles = 0;
        long totalBytes = 0L;

        try (ZipFile zf = new ZipFile(zipPath.toFile())) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry entry = en.nextElement();
                if (++entriesCount > maxEntries) {
                    deleteRecursively(resolvedTarget);
                    return new ImportResult(false, "Limite anti zip-bomb excedido (entradas > " + maxEntries + ")", copiedFiles, totalBytes);
                }
                String norm;
                try {
                    norm = validateEntryPath(entry.getName());
                } catch (IllegalArgumentException ex) {
                    deleteRecursively(resolvedTarget);
                    return new ImportResult(false, ex.getMessage(), copiedFiles, totalBytes);
                }
                if (!rootPrefix.isEmpty()) {
                    if (!norm.startsWith(rootPrefix)) continue;
                    norm = norm.substring(rootPrefix.length());
                }
                if (norm.isEmpty() || shouldSkip(norm)) continue;

                Path outPath = resolvedTarget.resolve(norm).normalize();
                if (!outPath.startsWith(resolvedTarget)) {
                    deleteRecursively(resolvedTarget);
                    return new ImportResult(false, "Escape de directorio detectado: " + entry.getName(), copiedFiles, totalBytes);
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(outPath);
                    continue;
                }
                Path parent = outPath.getParent();
                if (parent != null) Files.createDirectories(parent);

                try (InputStream in = zf.getInputStream(entry);
                     OutputStream out = Files.newOutputStream(outPath)) {
                    int n;
                    while ((n = in.read(buf)) >= 0) {
                        totalBytes += n;
                        if (totalBytes > maxUncompressedBytes) {
                            deleteRecursively(resolvedTarget);
                            return new ImportResult(false, "Limite anti zip-bomb excedido (bytes > " + maxUncompressedBytes + ")", copiedFiles, totalBytes);
                        }
                        out.write(buf, 0, n);
                    }
                }
                copiedFiles++;
            }
        }
        return new ImportResult(true, "Importado OK (" + copiedFiles + " archivos)", copiedFiles, totalBytes);
    }

    /** Import a world folder safely into targetDir, stripping runtime/player files. */
    public static ImportResult importDirectory(Path sourceDir, Path targetDir, long maxBytes, int maxEntries) throws IOException {
        if (!Files.isDirectory(sourceDir) || Files.isSymbolicLink(sourceDir)) {
            return new ImportResult(false, "Carpeta fuente invalida o enlace simbolico", 0, 0);
        }
        if (!Files.isRegularFile(sourceDir.resolve("level.dat"))) {
            return new ImportResult(false, "La carpeta no contiene level.dat", 0, 0);
        }
        Path srcRoot = sourceDir.toAbsolutePath().normalize();
        Path dstRoot = targetDir.toAbsolutePath().normalize();
        Files.createDirectories(dstRoot);
        final int[] count = {0};
        final int[] copied = {0};
        final long[] bytes = {0L};
        final String[] error = {null};

        Files.walkFileTree(srcRoot, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (attrs.isSymbolicLink()) return FileVisitResult.SKIP_SUBTREE;
                if (dir.equals(srcRoot)) return FileVisitResult.CONTINUE;
                String rel = srcRoot.relativize(dir).toString().replace('\\', '/');
                if (shouldSkip(rel + "/")) return FileVisitResult.SKIP_SUBTREE;
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isSymbolicLink()) return FileVisitResult.CONTINUE;
                if (++count[0] > maxEntries) {
                    error[0] = "Limite de archivos excedido (> " + maxEntries + ")";
                    return FileVisitResult.TERMINATE;
                }
                String rel = srcRoot.relativize(file).toString().replace('\\', '/');
                if (shouldSkip(rel)) return FileVisitResult.CONTINUE;
                bytes[0] += attrs.size();
                if (bytes[0] > maxBytes) {
                    error[0] = "Limite de tamano excedido (> " + maxBytes + ")";
                    return FileVisitResult.TERMINATE;
                }
                Path dest = dstRoot.resolve(rel).normalize();
                if (!dest.startsWith(dstRoot)) {
                    error[0] = "Escape de directorio detectado: " + rel;
                    return FileVisitResult.TERMINATE;
                }
                if (dest.getParent() != null) Files.createDirectories(dest.getParent());
                Files.copy(file, dest, StandardCopyOption.REPLACE_EXISTING);
                copied[0]++;
                return FileVisitResult.CONTINUE;
            }
        });
        if (error[0] != null) {
            deleteRecursively(dstRoot);
            return new ImportResult(false, error[0], copied[0], bytes[0]);
        }
        return new ImportResult(true, "Carpeta importada OK (" + copied[0] + " archivos)", copied[0], bytes[0]);
    }

    /** Rotate existing templateDir to .bak and copy editedDir into templateDir. */
    public static void backupAndReplace(Path templateDir, Path editedDir) throws IOException {
        Path bak = templateDir.resolveSibling(templateDir.getFileName().toString() + ".bak");
        if (Files.exists(bak)) deleteRecursively(bak);
        if (Files.exists(templateDir)) {
            Files.move(templateDir, bak, StandardCopyOption.REPLACE_EXISTING);
        }
        ImportResult res = importDirectory(editedDir, templateDir, DEFAULT_MAX_BYTES, DEFAULT_MAX_ENTRIES);
        if (!res.ok) {
            if (Files.exists(bak) && !Files.exists(templateDir)) {
                Files.move(bak, templateDir, StandardCopyOption.REPLACE_EXISTING);
            }
            throw new IOException("Fallo actualizando plantilla: " + res.message);
        }
    }

    public static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) return;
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

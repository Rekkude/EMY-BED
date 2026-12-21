package io.recodex.bedwars.platform.studio;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Persistent fail-closed repository for reusable {@link IslandTemplate} files.
 * Protects against path traversal, symlinks, and accidental overwrites.
 */
public final class TemplateRepository {
    public static final String EXTENSION = ".rxtpl";
    private final Path root;

    public TemplateRepository(Path root) throws IOException {
        Path normalized = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
        if (Files.isSymbolicLink(normalized)) {
            throw new IOException("No se permiten enlaces simbolicos como raiz de plantillas");
        }
        this.root = normalized;
        Files.createDirectories(this.root);
    }

    public Path root() { return root; }

    public Path resolveSafe(String id) throws IOException {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_-]{0,31}")) {
            throw new IOException("ID de plantilla invalido: " + id);
        }
        Path target = root.resolve(id + EXTENSION).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("Ruta fuera del repositorio de plantillas");
        }
        if (Files.isSymbolicLink(target)) {
            throw new IOException("No se permiten enlaces simbolicos: " + id);
        }
        return target;
    }

    public void save(IslandTemplate template, boolean overwrite) throws IOException {
        Objects.requireNonNull(template, "template");
        Path target = resolveSafe(template.id());
        if (!overwrite && Files.exists(target)) {
            throw new IOException("La plantilla ya existe: " + template.id() + " (usa confirmacion para sobrescribir)");
        }
        byte[] bytes = TemplateCodec.encode(template).getBytes(StandardCharsets.UTF_8);
        Path tmp = Files.createTempFile(root, template.id() + "-", ".tmp");
        try {
            Files.write(tmp, bytes);
            if (overwrite) {
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } else {
                try {
                    Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, target);
                }
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public IslandTemplate load(String id) throws IOException {
        Path target = resolveSafe(id);
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Plantilla no encontrada: " + id);
        }
        long size = Files.size(target);
        if (size > TemplateCodec.MAX_INPUT_CHARS * 2L) {
            throw new IOException("Archivo de plantilla demasiado grande: " + size);
        }
        String raw = new String(Files.readAllBytes(target), StandardCharsets.UTF_8);
        return TemplateCodec.decode(raw);
    }

    public List<String> listIds() throws IOException {
        List<String> ids = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root, "*" + EXTENSION)) {
            for (Path p : stream) {
                if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
                    String name = p.getFileName().toString();
                    ids.add(name.substring(0, name.length() - EXTENSION.length()));
                }
            }
        }
        Collections.sort(ids);
        return ids;
    }
}

package io.recodex.bedwars.platform.hud;

import io.recodex.bedwars.platform.audio.SoundDirector;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;

/**
 * Tiny per-player HUD/sound preference store (java.util.Properties, no Bukkit).
 * Invalid or missing values fall back to defaults instead of failing.
 */
public final class PreferenceStore {
    public static final class Settings {
        public final VisualProfile visual;
        public final SoundDirector.Profile sound;

        public Settings(VisualProfile visual, SoundDirector.Profile sound) {
            this.visual = Objects.requireNonNull(visual, "visual");
            this.sound = Objects.requireNonNull(sound, "sound");
        }
    }

    private final File directory;

    public PreferenceStore(File directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    public Settings defaults() {
        return new Settings(VisualProfile.FULL, SoundDirector.Profile.NORMAL);
    }

    private File file(UUID id) {
        return new File(directory, id + ".properties");
    }

    /** Returns saved preferences or the defaults when absent/invalid. */
    public Settings load(UUID id) {
        Settings fallback = defaults();
        File source = file(id);
        if (!source.isFile()) return fallback;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(source.toPath())) {
            properties.load(input);
        } catch (IOException invalid) {
            return fallback;
        }
        VisualProfile visual = parseVisual(properties.getProperty("visual"));
        SoundDirector.Profile sound = parseSound(properties.getProperty("sound"));
        return new Settings(visual == null ? fallback.visual : visual,
                sound == null ? fallback.sound : sound);
    }

    /** Atomic write; silent false on I/O failure so gameplay is never interrupted. */
    public boolean save(UUID id, VisualProfile visual, SoundDirector.Profile sound) {
        if (!directory.isDirectory() && !directory.mkdirs()) return false;
        Properties properties = new Properties();
        properties.setProperty("visual", visual.name());
        properties.setProperty("sound", sound.name());
        File target = file(id);
        File temporary = new File(directory, id + ".properties.tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary.toPath())) {
                properties.store(output, "EMY-BED preferences");
            }
            try {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException failure) {
            temporary.delete();
            return false;
        }
    }

    private static VisualProfile parseVisual(String raw) {
        if (raw == null) return null;
        try {
            return VisualProfile.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static SoundDirector.Profile parseSound(String raw) {
        if (raw == null) return null;
        try {
            return SoundDirector.Profile.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}

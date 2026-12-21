package io.recodex.bedwars.platform.audio;

import java.util.*;

/**
 * Cooldown, deduplication, and profile controller for EMY Sound Engine.
 * Zero Bukkit dependency; tested deterministically.
 */
public final class SoundDirector {
    public enum Profile { NORMAL(1.0f, 1), REDUCED(0.6f, 3), MUTED(0.0f, Integer.MAX_VALUE);
        public final float volumeScale;
        public final int minPriority;
        Profile(float volumeScale, int minPriority) {
            this.volumeScale = volumeScale;
            this.minPriority = minPriority;
        }
    }

    private final Map<SoundCue, Long> lastPlayed = new EnumMap<>(SoundCue.class);
    private Profile profile;

    public SoundDirector(Profile initialProfile) {
        this.profile = Objects.requireNonNull(initialProfile, "initialProfile");
    }

    public Profile profile() { return profile; }
    public void setProfile(Profile profile) { this.profile = Objects.requireNonNull(profile, "profile"); }

    /** Return true if {@code cue} is allowed to play at {@code nowMs} and record its cooldown. */
    public boolean allow(SoundCue cue, long nowMs) {
        Objects.requireNonNull(cue, "cue");
        if (profile == Profile.MUTED || cue.priority < profile.minPriority) {
            return false;
        }
        Long prev = lastPlayed.get(cue);
        if (prev != null && nowMs - prev < cue.cooldownMs) {
            return false;
        }
        lastPlayed.put(cue, nowMs);
        return true;
    }

    public float effectiveVolume(SoundCue cue) {
        return Math.max(0.0f, Math.min(1.0f, cue.volume * profile.volumeScale));
    }

    public void reset() {
        lastPlayed.clear();
    }
}

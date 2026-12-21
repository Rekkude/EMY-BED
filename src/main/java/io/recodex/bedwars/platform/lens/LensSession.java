package io.recodex.bedwars.platform.lens;

import io.recodex.bedwars.platform.hud.VisualProfile;
import java.util.*;

/**
 * Single-owner cinematic session state machine for EMY Lens Engine.
 * Guarantees idempotent restoration on finish, cancel, error, or disconnect.
 * Zero scheduler tasks remain active when IDLE or RESTORED.
 */
public final class LensSession {
    public enum State { IDLE, PLAYING, RESTORED }

    private final UUID viewer;
    private final CameraPath path;
    private final VisualProfile profile;
    private State state = State.IDLE;
    private int tick;

    public LensSession(UUID viewer, CameraPath path, VisualProfile profile) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.path = Objects.requireNonNull(path, "path");
        this.profile = Objects.requireNonNull(profile, "profile");
    }

    public UUID viewer() { return viewer; }
    public CameraPath path() { return path; }
    public State state() { return state; }
    public int tick() { return tick; }

    /** Start playback; immediately restores if player opted out (COMPETITIVE / scale=0). */
    public boolean start() {
        if (state != State.IDLE) return false;
        if (profile.cinematicScale <= 0.0) {
            state = State.RESTORED;
            return false;
        }
        state = State.PLAYING;
        tick = 0;
        return true;
    }

    public CameraPoint step() {
        if (state != State.PLAYING) return null;
        int scaledTotal = Math.max(1, (int) Math.round(path.totalTicks() * profile.cinematicScale));
        int mappedTick = (int) Math.round(((double) tick / scaledTotal) * path.totalTicks());
        CameraPoint sample = path.sampleAt(mappedTick);
        tick++;
        if (tick > scaledTotal) {
            restore();
        }
        return sample;
    }

    /** Idempotent fail-closed restoration. Safe to call multiple times. */
    public void restore() {
        state = State.RESTORED;
    }
}

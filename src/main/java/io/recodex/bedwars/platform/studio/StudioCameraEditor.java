package io.recodex.bedwars.platform.studio;

import io.recodex.bedwars.platform.lens.CameraPath;
import io.recodex.bedwars.platform.lens.CameraPoint;
import java.util.*;

/**
 * Wrapper around EMY Lens Engine CameraPath / CameraPoint for EMY STUDIO PRO.
 * Manages named tracks (INTRO, ESPECTADOR, LOBBY_ORBIT, KILLCAM_FRACTURE) with
 * duration (3-15 s), easing mode (LINEAR/SMOOTH), add/remove/reverse/clear.
 */
public final class StudioCameraEditor {
    public static final int MIN_DURATION_SEC = 3;
    public static final int MAX_DURATION_SEC = 15;

    public enum Track {
        INTRO("Intro"),
        ESPECTADOR("Espectador"),
        LOBBY_ORBIT("Lobby Orbit"),
        KILLCAM_FRACTURE("Killcam Fracture");

        public final String label;
        Track(String label) { this.label = label; }
    }

    public enum Easing {
        LINEAL,
        SUAVE
    }

    public static final class TrackData {
        private final List<CameraPoint> points = new ArrayList<>();
        private int durationSeconds = 6;
        private Easing easing = Easing.SUAVE;

        public List<CameraPoint> points() { return Collections.unmodifiableList(points); }
        public int durationSeconds() { return durationSeconds; }
        public void setDurationSeconds(int seconds) {
            this.durationSeconds = Math.max(MIN_DURATION_SEC, Math.min(MAX_DURATION_SEC, seconds));
        }
        public Easing easing() { return easing; }
        public void setEasing(Easing easing) { if (easing != null) this.easing = easing; }

        public TrackData copy() {
            TrackData c = new TrackData();
            c.points.addAll(this.points);
            c.durationSeconds = this.durationSeconds;
            c.easing = this.easing;
            return c;
        }
    }

    private final EnumMap<Track, TrackData> tracks = new EnumMap<>(Track.class);

    public StudioCameraEditor() {
        for (Track t : Track.values()) tracks.put(t, new TrackData());
    }

    public TrackData track(Track t) {
        return tracks.get(Objects.requireNonNull(t, "track"));
    }

    public boolean addPoint(Track t, CameraPoint pt) {
        Objects.requireNonNull(pt, "point");
        TrackData td = track(t);
        if (td.points.size() >= CameraPath.MAX_WAYPOINTS) return false;
        td.points.add(pt);
        return true;
    }

    public boolean removeLast(Track t) {
        TrackData td = track(t);
        if (td.points.isEmpty()) return false;
        td.points.remove(td.points.size() - 1);
        return true;
    }

    public void reverse(Track t) {
        Collections.reverse(track(t).points);
    }

    public void clear(Track t) {
        track(t).points.clear();
    }

    public boolean hasPath(Track t) {
        return track(t).points.size() >= 2;
    }

    /** Compile a validated Lens Engine CameraPath using the track's total duration and easing. */
    public CameraPath buildPath(String arenaId, Track t) {
        TrackData td = track(t);
        if (td.points.size() < 2) {
            throw new IllegalStateException("La pista " + t.label + " requiere al menos 2 keyframes");
        }
        int totalTicks = td.durationSeconds * 20;
        int segs = td.points.size() - 1;
        int perSeg = Math.max(1, totalTicks / segs);
        List<CameraPoint> compiled = new ArrayList<>(td.points.size());
        for (int i = 0; i < td.points.size(); i++) {
            CameraPoint p = td.points.get(i);
            int dur = (i == segs) ? 0 : Math.min(600, perSeg);
            compiled.add(new CameraPoint(p.x, p.y, p.z, p.yaw, p.pitch, dur));
        }
        String pathId = (arenaId == null ? "arena" : arenaId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_"))
                + "_" + t.name().toLowerCase(Locale.ROOT);
        if (pathId.length() > 32) pathId = pathId.substring(0, 32);
        return new CameraPath(pathId, compiled);
    }

    public StudioCameraEditor copy() {
        StudioCameraEditor c = new StudioCameraEditor();
        for (Track t : Track.values()) c.tracks.put(t, this.tracks.get(t).copy());
        return c;
    }
}

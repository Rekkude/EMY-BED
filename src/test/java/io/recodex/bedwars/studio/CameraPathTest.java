package io.recodex.bedwars.studio;

import io.recodex.bedwars.platform.lens.CameraPath;
import io.recodex.bedwars.platform.lens.CameraPoint;
import io.recodex.bedwars.platform.studio.StudioCameraEditor;

/** Unit tests for StudioCameraEditor (4 tracks, duration 3-15s, easing, reverse, limits). */
public final class CameraPathTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        StudioCameraEditor editor = new StudioCameraEditor();

        // 1. All 4 tracks exist and start empty
        check(StudioCameraEditor.Track.values().length == 4, "4 camera tracks defined");
        for (StudioCameraEditor.Track t : StudioCameraEditor.Track.values()) {
            check(!editor.hasPath(t), "track starts without full path: " + t);
        }

        // 2. Duration clamping (3-15s) and easing toggle
        StudioCameraEditor.TrackData intro = editor.track(StudioCameraEditor.Track.INTRO);
        intro.setDurationSeconds(1);
        check(intro.durationSeconds() == 3, "duration clamped to min 3s");
        intro.setDurationSeconds(99);
        check(intro.durationSeconds() == 15, "duration clamped to max 15s");
        intro.setDurationSeconds(8);
        intro.setEasing(StudioCameraEditor.Easing.LINEAL);
        check(intro.easing() == StudioCameraEditor.Easing.LINEAL, "easing updated to LINEAL");

        // 3. Add, removeLast, reverse, clear
        CameraPoint p1 = new CameraPoint(0, 70, 0, 0f, 10f, 40);
        CameraPoint p2 = new CameraPoint(20, 75, 0, 90f, 15f, 40);
        CameraPoint p3 = new CameraPoint(20, 80, 20, 180f, 20f, 40);
        check(editor.addPoint(StudioCameraEditor.Track.INTRO, p1), "add p1");
        check(editor.addPoint(StudioCameraEditor.Track.INTRO, p2), "add p2");
        check(editor.addPoint(StudioCameraEditor.Track.INTRO, p3), "add p3");
        check(editor.hasPath(StudioCameraEditor.Track.INTRO), "hasPath true with 3 points");

        editor.reverse(StudioCameraEditor.Track.INTRO);
        check(editor.track(StudioCameraEditor.Track.INTRO).points().get(0).z == 20.0, "reverse places p3 first");

        check(editor.removeLast(StudioCameraEditor.Track.INTRO), "removeLast removes 1 point");
        check(editor.track(StudioCameraEditor.Track.INTRO).points().size() == 2, "2 points remain after removeLast");

        // 4. buildPath compiles valid Lens Engine CameraPath
        CameraPath path = editor.buildPath("demo_classic", StudioCameraEditor.Track.INTRO);
        check(path.points().size() == 2 && path.totalTicks() > 0, "compiled CameraPath valid");

        // 5. Enforces MAX_WAYPOINTS = 32
        StudioCameraEditor capped = new StudioCameraEditor();
        for (int i = 0; i < CameraPath.MAX_WAYPOINTS; i++) {
            check(capped.addPoint(StudioCameraEditor.Track.ESPECTADOR, new CameraPoint(i, 70, 0, 0f, 0f, 20)), "add point " + i);
        }
        check(!capped.addPoint(StudioCameraEditor.Track.ESPECTADOR, p1), "rejects point beyond MAX_WAYPOINTS=32");

        // 6. Clear track
        editor.clear(StudioCameraEditor.Track.INTRO);
        check(!editor.hasPath(StudioCameraEditor.Track.INTRO), "clear empties track");
        boolean failedBuild = false;
        try { editor.buildPath("demo_classic", StudioCameraEditor.Track.INTRO); } catch (IllegalStateException ex) { failedBuild = true; }
        check(failedBuild, "buildPath fails with < 2 points");

        System.out.println("PASS CameraPathTest " + assertions + " assertions");
    }
}

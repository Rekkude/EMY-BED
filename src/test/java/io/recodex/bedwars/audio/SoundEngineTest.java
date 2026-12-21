package io.recodex.bedwars.audio;

import io.recodex.bedwars.platform.audio.*;

/** Standalone unit tests for EMY Sound Engine. */
public final class SoundEngineTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        SoundDirector dir = new SoundDirector(SoundDirector.Profile.NORMAL);
        check(dir.allow(SoundCue.SHOP_BUY, 1000L), "first play allowed");
        check(!dir.allow(SoundCue.SHOP_BUY, 1050L), "cooldown blocks rapid repeat");
        check(dir.allow(SoundCue.SHOP_BUY, 1200L), "play allowed after cooldown");

        dir.setProfile(SoundDirector.Profile.REDUCED);
        check(!dir.allow(SoundCue.DEFENSE_PLACE, 2000L), "REDUCED filters low-priority cue");
        check(dir.allow(SoundCue.BED_DESTROYED, 2000L), "REDUCED allows critical alert");
        check(dir.effectiveVolume(SoundCue.BED_DESTROYED) < SoundCue.BED_DESTROYED.volume, "REDUCED lowers volume");

        dir.setProfile(SoundDirector.Profile.MUTED);
        check(!dir.allow(SoundCue.VICTORY, 9000L), "MUTED blocks all cues");
        check(dir.effectiveVolume(SoundCue.VICTORY) == 0.0f, "MUTED volume is zero");

        System.out.println("PASS SoundEngineTest " + assertions + " assertions");
    }
}

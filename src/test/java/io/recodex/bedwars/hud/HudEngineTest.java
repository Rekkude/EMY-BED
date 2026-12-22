package io.recodex.bedwars.hud;

import io.recodex.bedwars.platform.hud.*;
import java.util.*;

/** Standalone unit tests for EMY HUD Engine. */
public final class HudEngineTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) throws Exception {
        // 1. AudiencePolicy prevents team info leakage
        check(AudiencePolicy.canView(AudiencePolicy.Scope.PUBLIC, 0, 1, false, false), "public visible");
        check(AudiencePolicy.canView(AudiencePolicy.Scope.TEAM_ONLY, 0, 0, false, false), "same team visible");
        check(!AudiencePolicy.canView(AudiencePolicy.Scope.TEAM_ONLY, 0, 1, false, false), "enemy team hidden");
        check(!AudiencePolicy.canView(AudiencePolicy.Scope.TEAM_ONLY, 0, 0, true, false), "spectator cannot see team-only");
        check(AudiencePolicy.canView(AudiencePolicy.Scope.SPECTATOR_ONLY, -1, -1, true, false), "spectator sees spectator scope");
        check(AudiencePolicy.canView(AudiencePolicy.Scope.SELF_ONLY, 0, 0, false, true), "self visible");
        check(!AudiencePolicy.canView(AudiencePolicy.Scope.SELF_ONLY, 0, 0, false, false), "other hidden for self-only");

        // 2. BossBarArbiter priority & deterministic fallback
        BossBarArbiter arbiter = new BossBarArbiter();
        check(arbiter.active() == null, "empty arbiter");
        arbiter.put(new BossBarArbiter.Entry("phase", 10, "Fase FRACTURE", 0.5));
        arbiter.put(new BossBarArbiter.Entry("carrier", 50, "Nucleo en traslado", 1.5));
        check("carrier".equals(arbiter.active().channel), "highest priority wins");
        check(arbiter.active().progress == 1.0, "progress clamped to 1.0");
        arbiter.clear("carrier");
        check("phase".equals(arbiter.active().channel), "fallback to lower priority");
        arbiter.clearAll();
        check(arbiter.active() == null, "clearAll empties arbiter");

        // 2b. TTL expiry restores the previous channel deterministically
        BossBarArbiter timed = new BossBarArbiter();
        long now = 1_000_000L;
        timed.put(new BossBarArbiter.Entry("timer", 10, "Tiempo", 0.5));
        timed.put(new BossBarArbiter.Entry("alert", 90, "Alerta", 1.0, now + 500));
        check("alert".equals(timed.active(now).channel), "fresh alert wins");
        check("timer".equals(timed.active(now + 600).channel), "expired alert restores timer");
        check(timed.channelCount() == 1, "expired channel removed");
        timed.put("flash", 99, "Aviso", 1.0, 50);
        check("flash".equals(timed.active(System.currentTimeMillis()).channel), "ttl overload enqueues entry");
        check(timed.active(System.currentTimeMillis() + 10_000).channel.equals("timer"), "ttl overload expires");

        // 3. SidebarRenderer deduplication, safe truncation, and differential count
        SidebarRenderer renderer = new SidebarRenderer(16);
        List<String> lines = Arrays.asList("Dup", "Dup", "123456789012345\u00a7aExtra");
        SidebarRenderer.Diff d1 = renderer.render(lines);
        check(d1.lines.size() == 3, "sidebar size 3");
        check(!d1.lines.get(0).equals(d1.lines.get(1)), "duplicate entries disambiguated");
        check(!d1.lines.get(2).endsWith("\u00a7"), "no dangling color code");
        check(d1.changedCount == 3, "initial render counts all changes");
        SidebarRenderer.Diff d2 = renderer.render(lines);
        check(d2.changedCount == 0, "identical update emits zero diffs");

        // 4. HudDirector respects VisualProfile.COMPETITIVE cap
        HudDirector director = new HudDirector(16, VisualProfile.COMPETITIVE);
        List<String> many = Arrays.asList("1", "2", "3", "4", "5", "6", "7", "8");
        check(director.updateSidebar(many).lines.size() == 6, "COMPETITIVE caps sidebar at 6");
        director.setProfile(VisualProfile.FULL);
        check(director.updateSidebar(many).lines.size() == 8, "FULL allows all 8 lines");

        // 5. NotificationQueue: priorities, TTL, restoration and dedup
        NotificationQueue notes = new NotificationQueue();
        long t0 = 1_000_000L;
        check(notes.offer("info", NotificationQueue.Priority.INFO, "Base segura", 0, t0), "info accepted");
        check(notes.offer("alert", NotificationQueue.Priority.ALERT, "Bajo ataque", 1000, t0), "alert accepted");
        check(notes.active(t0 + 1).text.equals("Bajo ataque"), "alert outranks info");
        check(!notes.offer("alert", NotificationQueue.Priority.ALERT, "Bajo ataque", 1000, t0 + 10), "duplicate suppressed");
        check(notes.active(t0 + 1500).text.equals("Base segura"), "expired alert restores info");
        check(notes.offer("alert", NotificationQueue.Priority.ALERT, "Bajo ataque", 1000, t0 + 1600), "same text re-arms after expiry");
        notes.clearAll();
        check(notes.active(t0 + 1700) == null, "clearAll empties notifications");

        // 6. GeneratorHud: pure progress math and bounded summary
        check(GeneratorHud.secondsToNext(0, 2) == 0, "drop due at scheduled second");
        check(GeneratorHud.secondsToNext(1, 2) == 1, "one second to iron");
        check(GeneratorHud.secondsToNext(7, 8) == 1, "one second to gold");
        check(GeneratorHud.percent(16, 32) == 50, "half full");
        check(GeneratorHud.percent(40, 32) == 100, "clamped to cap");
        check(GeneratorHud.percent(5, 0) == 0, "invalid cap");
        check(GeneratorHud.meter(50, 4).equals("[##..]"), "ascii meter");
        check(GeneratorHud.compact(Arrays.asList("H12", "O3", "D1", "E0")).equals("H12 O3 D1 E0"), "compact summary");
        List<String> longTokens = new ArrayList<>();
        for (int i = 0; i < 12; i++) longTokens.add("H123456789");
        check(GeneratorHud.compact(longTokens).length() <= GeneratorHud.MAX_SUMMARY, "summary bounded");

        // 7. PreferenceStore: round-trip, defaults and invalid data recovery
        java.nio.file.Path temp = java.nio.file.Files.createTempDirectory("emy-prefs");
        java.util.UUID player = java.util.UUID.randomUUID();
        try {
            io.recodex.bedwars.platform.hud.PreferenceStore store =
                new io.recodex.bedwars.platform.hud.PreferenceStore(temp.toFile());
            check(store.load(player).visual == VisualProfile.FULL, "default visual");
            check(store.load(player).sound == io.recodex.bedwars.platform.audio.SoundDirector.Profile.NORMAL, "default sound");
            check(store.save(player, VisualProfile.COMPETITIVE, io.recodex.bedwars.platform.audio.SoundDirector.Profile.MUTED), "preferences saved");
            check(store.load(player).visual == VisualProfile.COMPETITIVE, "visual round-trip");
            check(store.load(player).sound == io.recodex.bedwars.platform.audio.SoundDirector.Profile.MUTED, "sound round-trip");
            java.nio.file.Files.write(temp.resolve(player + ".properties"),
                "visual=BROKEN\nsound=ALSO_BROKEN\n".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
            check(store.load(player).visual == VisualProfile.FULL, "invalid visual falls back");
            check(store.load(player).sound == io.recodex.bedwars.platform.audio.SoundDirector.Profile.NORMAL, "invalid sound falls back");
        } finally {
            java.nio.file.Files.deleteIfExists(temp.resolve(player + ".properties"));
            java.nio.file.Files.deleteIfExists(temp);
        }

        System.out.println("PASS HudEngineTest " + assertions + " assertions");
    }
}

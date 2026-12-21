package io.recodex.bedwars.platform.hud;

import java.util.*;

/**
 * Centralized HUD snapshot coordinator combining VisualProfile, BossBarArbiter,
 * and differential SidebarRenderer without per-player scheduler tasks.
 */
public final class HudDirector {
    private final BossBarArbiter bossBars = new BossBarArbiter();
    private final SidebarRenderer sidebar;
    private VisualProfile profile;

    public HudDirector(int sidebarMaxLength, VisualProfile initialProfile) {
        this.sidebar = new SidebarRenderer(sidebarMaxLength);
        this.profile = Objects.requireNonNull(initialProfile, "initialProfile");
    }

    public VisualProfile profile() { return profile; }
    public void setProfile(VisualProfile profile) { this.profile = Objects.requireNonNull(profile, "profile"); }
    public BossBarArbiter bossBars() { return bossBars; }

    public SidebarRenderer.Diff updateSidebar(List<String> lines) {
        if (profile == VisualProfile.COMPETITIVE && lines != null && lines.size() > 6) {
            return sidebar.render(lines.subList(0, 6));
        }
        return sidebar.render(lines);
    }

    public BossBarArbiter.Entry activeBossBar() {
        return bossBars.active();
    }
}

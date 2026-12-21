package io.recodex.bedwars.platform.hud;

/**
 * Per-player visual intensity profile controlling HUD density,
 * particles, and optional camera effects.
 */
public enum VisualProfile {
    FULL(true, true, 1.0),
    REDUCED(true, false, 0.5),
    COMPETITIVE(false, false, 0.0);

    public final boolean showSecondaryAlerts;
    public final boolean allowDecorativeParticles;
    public final double cinematicScale;

    VisualProfile(boolean showSecondaryAlerts, boolean allowDecorativeParticles, double cinematicScale) {
        this.showSecondaryAlerts = showSecondaryAlerts;
        this.allowDecorativeParticles = allowDecorativeParticles;
        this.cinematicScale = cinematicScale;
    }
}

package io.recodex.bedwars.platform.hud;

/**
 * Audience visibility policy preventing private team information from leaking
 * to enemies or spectators during live matches.
 */
public final class AudiencePolicy {
    public enum Scope { PUBLIC, TEAM_ONLY, SPECTATOR_ONLY, SELF_ONLY }

    private AudiencePolicy() {}

    public static boolean canView(
            Scope scope,
            int viewerTeam,
            int targetTeam,
            boolean viewerSpectator,
            boolean samePlayer) {
        if (scope == null) return false;
        switch (scope) {
            case PUBLIC:
                return true;
            case TEAM_ONLY:
                return !viewerSpectator && viewerTeam >= 0 && viewerTeam == targetTeam;
            case SPECTATOR_ONLY:
                return viewerSpectator;
            case SELF_ONLY:
                return samePlayer;
            default:
                return false;
        }
    }
}

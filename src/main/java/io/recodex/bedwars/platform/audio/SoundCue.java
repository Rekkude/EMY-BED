package io.recodex.bedwars.platform.audio;

/**
 * Sound identity cues for EMY-BED using native Minecraft sounds (no resource pack required).
 */
public enum SoundCue {
    COUNTDOWN_TICK(1, 900L, 0.4f, 1.0f, "UI_BUTTON_CLICK", "CLICK"),
    MATCH_START(4, 2000L, 0.8f, 1.2f, "ENTITY_PLAYER_LEVELUP", "LEVEL_UP"),
    SHOP_BUY(2, 150L, 0.6f, 1.3f, "ENTITY_EXPERIENCE_ORB_PICKUP", "ORB_PICKUP"),
    SHOP_DENY(2, 250L, 0.5f, 0.7f, "ENTITY_VILLAGER_NO", "VILLAGER_NO"),
    DEFENSE_PLACE(1, 80L, 0.5f, 1.1f, "BLOCK_WOOL_PLACE", "STEP_WOOL"),
    DEFENSE_COMPLETE(3, 800L, 0.7f, 1.4f, "BLOCK_NOTE_BLOCK_CHIME", "NOTE_PLING"),
    BED_BREACH(5, 1500L, 0.9f, 0.8f, "BLOCK_ANVIL_LAND", "ANVIL_LAND"),
    BED_DESTROYED(5, 1500L, 0.9f, 0.6f, "ENTITY_WITHER_SPAWN", "WITHER_SPAWN"),
    FINAL_ELIM(4, 800L, 0.7f, 1.0f, "ENTITY_LIGHTNING_BOLT_THUNDER", "AMBIENCE_THUNDER"),
    PHASE_CHANGE(3, 1200L, 0.6f, 1.0f, "BLOCK_NOTE_BLOCK_PLING", "NOTE_PLING"),
    VICTORY(5, 3000L, 0.9f, 1.2f, "UI_TOAST_CHALLENGE_COMPLETE", "LEVEL_UP"),
    DEFEAT(4, 3000L, 0.7f, 0.7f, "ENTITY_ELDER_GUARDIAN_CURSE", "ENDERDRAGON_GROWL");

    public final int priority;
    public final long cooldownMs;
    public final float volume;
    public final float pitch;
    public final String modernKey;
    public final String legacyKey;

    SoundCue(int priority, long cooldownMs, float volume, float pitch, String modernKey, String legacyKey) {
        this.priority = priority;
        this.cooldownMs = cooldownMs;
        this.volume = volume;
        this.pitch = pitch;
        this.modernKey = modernKey;
        this.legacyKey = legacyKey;
    }
}

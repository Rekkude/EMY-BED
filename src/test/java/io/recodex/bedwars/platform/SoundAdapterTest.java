package io.recodex.bedwars.platform;

public final class SoundAdapterTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        check("LEVEL_UP".equals(SoundAdapter.toLegacy("ENTITY_PLAYER_LEVELUP")), "modern LEVELUP -> legacy");
        check("ENTITY_PLAYER_LEVELUP".equals(SoundAdapter.toModern("LEVEL_UP")), "legacy LEVEL_UP -> modern");
        check("FIREWORK_BLAST".equals(SoundAdapter.toLegacy("ENTITY_FIREWORK_ROCKET_BLAST")), "modern firework -> legacy");
        check("NOTE_PLING".equals(SoundAdapter.toLegacy("BLOCK_NOTE_BLOCK_PLING")), "modern pling -> legacy");
        check("FUSE".equals(SoundAdapter.toLegacy("ENTITY_TNT_PRIMED")), "modern TNT -> legacy FUSE");
        check("WITHER_DEATH".equals(SoundAdapter.toLegacy("ENTITY_WITHER_DEATH")), "modern wither -> legacy");

        String[] mod = SoundAdapter.candidates("LEVEL_UP", true);
        String[] leg = SoundAdapter.candidates("ENTITY_PLAYER_LEVELUP", false);
        check(mod.length == 2 && "ENTITY_PLAYER_LEVELUP".equals(mod[0]) && "LEVEL_UP".equals(mod[1]), "modern candidates order");
        check(leg.length == 2 && "LEVEL_UP".equals(leg[0]) && "ENTITY_PLAYER_LEVELUP".equals(leg[1]), "legacy candidates order");
        check(SoundAdapter.candidates("", true).length == 0, "empty sound returns empty candidates");
        check("CUSTOM_SOUND".equals(SoundAdapter.toModern("custom_sound")), "unknown sound preserved uppercase");

        System.out.println("PASS SoundAdapterTest " + assertions + " assertions");
    }
}

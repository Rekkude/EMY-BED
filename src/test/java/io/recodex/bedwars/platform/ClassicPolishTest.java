package io.recodex.bedwars.platform;

import java.util.ArrayDeque;
import java.util.Queue;

public final class ClassicPolishTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. Tool downgrade (min Tier 1 if bought, 0 stays 0) & permanent gear
        check(ClassicPolishRules.downgradeToolTier(0) == 0, "unbought tool stays 0");
        check(ClassicPolishRules.downgradeToolTier(1) == 1, "tier 1 never disappears");
        check(ClassicPolishRules.downgradeToolTier(3) == 2, "tier 3 drops to 2");
        check(ClassicPolishRules.isPermanentGear("SHEARS"), "shears are permanent");
        check(ClassicPolishRules.isPermanentGear("IRON_BOOTS") && ClassicPolishRules.isPermanentGear("DIAMOND_LEGGINGS"), "purchased armor is permanent");

        // 2. Blast-proof glass & self-damage cap
        check(ClassicPolishRules.isBlastProofGlass("GLASS") && ClassicPolishRules.isBlastProofGlass("RED_STAINED_GLASS"), "blast-proof glass recognized");
        check(!ClassicPolishRules.isBlastProofGlass("WOOL"), "wool is not blast-proof");
        check(ClassicPolishRules.capSelfExplosionDamage(12.0) == ClassicPolishRules.MAX_SELF_EXPLOSION_DAMAGE, "self-damage capped at 2.5 HP");
        check(ClassicPolishRules.capSelfExplosionDamage(Double.NaN) == 0.0, "NaN explosion damage sanitized");

        // 3. Invisibility reveal on enemy damage
        check(ClassicPolishRules.shouldRevealInvisibilityOnDamage(true, true), "enemy hit reveals invisibility");
        check(!ClassicPolishRules.shouldRevealInvisibilityOnDamage(true, false), "non-enemy does not reveal");
        check(!ClassicPolishRules.shouldRevealInvisibilityOnDamage(false, true), "visible player stays visible");

        // 4. FIFO island traps with cooldown
        Queue<String> traps = new ArrayDeque<>();
        traps.add("Trampa");
        traps.add("Alarma");
        check("Trampa".equals(ClassicPolishRules.consumeTrapFifo(traps, 10_000L, 0L, 3000L)), "FIFO consumes first trap");
        check(ClassicPolishRules.consumeTrapFifo(traps, 11_000L, 10_000L, 3000L) == null, "cooldown blocks rapid second trap");
        check("Alarma".equals(ClassicPolishRules.consumeTrapFifo(traps, 14_000L, 10_000L, 3000L)), "FIFO consumes second trap after cooldown");
        check(traps.isEmpty(), "queue empty after both traps triggered");

        System.out.println("PASS ClassicPolishTest " + assertions + " assertions");
    }
}

package io.recodex.bedwars.platform;

import java.util.UUID;

/**
 * Deterministic unit tests for BlitzAbilityVote ("El Precio del Oro" live prelobby voting).
 */
public final class BlitzAbilityVoteTest {
    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        passed++;
    }

    public static void main(String[] args) {
        BlitzAbilityVote v = new BlitzAbilityVote();
        String arena = "blitz_casino_4t";
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();

        // 1. 0 votes -> PURE default
        check(v.resolveWinner(arena) == BlitzAbilityVote.Ability.PURE, "0 votes defaults to PURE");
        check(v.totalVotes(arena) == 0, "0 total votes");
        check(v.percentFor(arena, BlitzAbilityVote.Ability.GOLD_RUSH) == 0, "0% when empty");

        // 2. 1 vote per UUID, changeable until start
        check(v.vote(arena, p1, BlitzAbilityVote.Ability.GOLD_RUSH), "p1 votes GOLD_RUSH");
        check(v.countFor(arena, BlitzAbilityVote.Ability.GOLD_RUSH) == 1, "GOLD_RUSH count=1");
        check(v.vote(arena, p1, BlitzAbilityVote.Ability.LIGHT_STEP), "p1 changes vote to LIGHT_STEP");
        check(v.countFor(arena, BlitzAbilityVote.Ability.GOLD_RUSH) == 0, "old vote removed");
        check(v.countFor(arena, BlitzAbilityVote.Ability.LIGHT_STEP) == 1, "new vote applied");
        check(v.totalVotes(arena) == 1, "total still 1 after vote change");

        // 3. Majority wins & percentages
        v.vote(arena, p2, BlitzAbilityVote.Ability.LIGHT_STEP);
        v.vote(arena, p3, BlitzAbilityVote.Ability.SAFE_VAULT);
        check(v.resolveWinner(arena) == BlitzAbilityVote.Ability.LIGHT_STEP, "majority wins");
        check(v.percentFor(arena, BlitzAbilityVote.Ability.LIGHT_STEP) == 67, "2/3 rounds to 67%");
        check(v.percentFor(arena, BlitzAbilityVote.Ability.SAFE_VAULT) == 33, "1/3 rounds to 33%");

        // 4. Remove vote on quit/leave -> tie broken deterministically by enum order (GOLD_RUSH < SAFE_VAULT < LIGHT_STEP)
        check(v.removeVote(arena, p2), "p2 removed on leave");
        check(v.totalVotes(arena) == 2, "total drops to 2");
        check(v.resolveWinner(arena) == BlitzAbilityVote.Ability.SAFE_VAULT, "tie SAFE_VAULT vs LIGHT_STEP breaks by enum order");

        // 5. Real gameplay modifiers per ability
        v.forceAbility(arena, BlitzAbilityVote.Ability.GOLD_RUSH);
        check(v.freezeWinner(arena) == BlitzAbilityVote.Ability.GOLD_RUSH, "GOLD_RUSH forced");
        check(v.applyGoldBonus(arena, 10) == 14, "GOLD_RUSH +35% on 10 -> 14");
        check(v.applyGoldBonus(arena, 20) == 27, "GOLD_RUSH +35% on 20 -> 27");

        v.forceAbility(arena, BlitzAbilityVote.Ability.SAFE_VAULT);
        v.freezeWinner(arena);
        check(v.applyDeathLoss(arena, 20) == 10, "SAFE_VAULT -50% death loss");
        check(v.applyGoldBonus(arena, 10) == 10, "SAFE_VAULT does not boost gold");

        v.forceAbility(arena, BlitzAbilityVote.Ability.ARENA_SURGE);
        v.freezeWinner(arena);
        check(v.killGoldBonus(arena) == 8, "ARENA_SURGE +8 kill bonus");
        check(v.bedChargeGoldBonus(arena) == 15, "ARENA_SURGE +15 bed charge bonus");

        v.forceAbility(arena, BlitzAbilityVote.Ability.VIGOR);
        v.freezeWinner(arena);
        check(v.isActive(arena, BlitzAbilityVote.Ability.VIGOR), "VIGOR active");
        check(v.killGoldBonus(arena) == 0, "VIGOR kill gold bonus 0");

        v.forceAbility(arena, BlitzAbilityVote.Ability.PURE);
        v.freezeWinner(arena);
        check(v.applyGoldBonus(arena, 15) == 15, "PURE neutral gold");
        check(v.applyDeathLoss(arena, 16) == 16, "PURE neutral death loss");

        // 6. Toggle voting off blocks new votes
        v.setVotingEnabled(false);
        check(!v.vote("demo_blitz", p1, BlitzAbilityVote.Ability.GOLD_RUSH), "voting off rejects votes");
        v.setVotingEnabled(true);

        // 7. Parse helper supports modern/alias names
        check(BlitzAbilityVote.Ability.parse("fiebre") == BlitzAbilityVote.Ability.GOLD_RUSH, "parse fiebre");
        check(BlitzAbilityVote.Ability.parse("boveda") == BlitzAbilityVote.Ability.SAFE_VAULT, "parse boveda");
        check(BlitzAbilityVote.Ability.parse("pasos") == BlitzAbilityVote.Ability.LIGHT_STEP, "parse pasos");
        check(BlitzAbilityVote.Ability.parse("impulso") == BlitzAbilityVote.Ability.ARENA_SURGE, "parse impulso");
        check(BlitzAbilityVote.Ability.parse("vigor") == BlitzAbilityVote.Ability.VIGOR, "parse vigor");
        check(BlitzAbilityVote.Ability.parse("puro") == BlitzAbilityVote.Ability.PURE, "parse puro");
        check(BlitzAbilityVote.Ability.parse("invalid_xyz") == null, "parse invalid -> null");

        // 8. Clear arena cleans votes and active ability
        v.clearArena(arena);
        check(v.totalVotes(arena) == 0 && v.activeOf(arena) == BlitzAbilityVote.Ability.PURE, "clearArena resets state");

        // 9. Catalog has 6 distinct abilities with non-empty dual icons & descriptions
        check(BlitzAbilityVote.Ability.values().length == 6, "6 abilities in catalog");
        check(BlitzAbilityVote.GUI_SLOTS.length == 6, "6 GUI slots mapped");
        for (BlitzAbilityVote.Ability ab : BlitzAbilityVote.Ability.values()) {
            check(ab.modernIcon != null && !ab.modernIcon.isEmpty(), ab.name() + " modern icon");
            check(ab.legacyIcon != null && !ab.legacyIcon.isEmpty(), ab.name() + " legacy icon");
            check(ab.line1 != null && !ab.line1.isEmpty() && ab.line2 != null && !ab.line2.isEmpty(), ab.name() + " 2-line lore");
        }

        System.out.println("PASS BlitzAbilityVoteTest " + passed + " assertions");
    }
}

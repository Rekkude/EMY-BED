package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.UUID;

public final class StatsAndCosmeticsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws IOException {
        StatsRepository repo = new StatsRepository();
        UUID id = UUID.randomUUID();
        repo.recordKill(id, false);
        repo.recordKill(id, true);
        repo.recordBedBreak(id);
        repo.recordWin(id);
        repo.recordWin(id);
        check("2".equals(repo.resolvePlaceholder(id, "wins", "Aurelia", "CLASSIC")), "placeholder wins=2");
        check("2".equals(repo.resolvePlaceholder(id, "kills", "Aurelia", "CLASSIC")), "placeholder kills=2");
        check("1".equals(repo.resolvePlaceholder(id, "final_kills", "Aurelia", "CLASSIC")), "placeholder final_kills=1");
        check("1".equals(repo.resolvePlaceholder(id, "beds", "Aurelia", "CLASSIC")), "placeholder beds=1");
        check("2".equals(repo.resolvePlaceholder(id, "streak", "Aurelia", "CLASSIC")), "placeholder streak=2");
        check("Aurelia".equals(repo.resolvePlaceholder(id, "arena", "Aurelia", "CLASSIC")), "placeholder arena");
        check("CLASSIC".equals(repo.resolvePlaceholder(id, "mode", "Aurelia", "CLASSIC")), "placeholder mode");
        repo.recordLoss(id);
        check("0".equals(repo.resolvePlaceholder(id, "streak", "Aurelia", "CLASSIC"))
                && "2".equals(repo.resolvePlaceholder(id, "best_streak", "Aurelia", "CLASSIC")), "loss resets current streak, keeps best streak");

        // cosmetics.yml present & valid
        String cos = new String(Files.readAllBytes(Paths.get("src/main/resources/cosmetics.yml")), StandardCharsets.UTF_8);
        check(cos.contains("fireworks-enabled: true") && cos.contains("bed-break:") && cos.contains("elimination:"), "cosmetics.yml contains all sections");

        System.out.println("PASS StatsAndCosmeticsTest " + assertions + " assertions");
    }
}

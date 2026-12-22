package io.recodex.bedwars.platform;

import java.lang.reflect.Method;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

/**
 * Resource-tinted generator cues. Fully reflective so the same class links on
 * 1.8.8 (Effect) and 1.21.4 (Particle); failures degrade to no-op.
 */
final class GeneratorFx {
    private static Method spawnParticle;
    private static Method particleValueOf;
    private static Method playEffect;
    private static Method effectValueOf;

    static {
        try {
            Class<?> particle = Class.forName("org.bukkit.Particle");
            particleValueOf = particle.getMethod("valueOf", String.class);
            spawnParticle = World.class.getMethod("spawnParticle", particle, Location.class,
                    int.class, double.class, double.class, double.class, double.class);
        } catch (ReflectiveOperationException | LinkageError modern) {
            spawnParticle = null;
        }
        try {
            Class<?> effect = Class.forName("org.bukkit.Effect");
            effectValueOf = effect.getMethod("valueOf", String.class);
            playEffect = World.class.getMethod("playEffect", Location.class, effect, int.class);
        } catch (ReflectiveOperationException | LinkageError legacy) {
            playEffect = null;
        }
    }

    private GeneratorFx() {}

    static void cue(Location location, Material material) {
        if (location == null || location.getWorld() == null) return;
        String modern = "CRIT", legacy = "CRIT";
        String name = material.name();
        if (name.startsWith("GOLD")) { modern = "FLAME"; legacy = "MOBSPAWNER_FLAMES"; }
        else if (name.startsWith("DIAMOND")) { modern = "FIREWORK"; legacy = "FIREWORKS_SPARK"; }
        else if (name.startsWith("EMERALD")) { modern = "HAPPY_VILLAGER"; legacy = "HAPPY_VILLAGER"; }
        if (spawnParticle != null) {
            try {
                Object particle = particleValueOf.invoke(null, modern);
                spawnParticle.invoke(location.getWorld(), particle, location.clone().add(0, .35, 0),
                        3, .2, .2, .2, 0.01);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                spawnParticle = null;
            }
        }
        if (playEffect != null) {
            try {
                Object effect = effectValueOf.invoke(null, legacy);
                playEffect.invoke(location.getWorld(), location, effect, 0);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                playEffect = null;
            }
        }
    }
}

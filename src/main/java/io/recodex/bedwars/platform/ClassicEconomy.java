package io.recodex.bedwars.platform;

import io.recodex.bedwars.platform.hud.GeneratorHud;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

/** Each source accrues into one bounded physical stack. No world-wide scans on ticks. */
final class ClassicEconomy {
    private final Method setPersistent;
    private final List<Source> sources = new ArrayList<>();

    ClassicEconomy(Arena arena) {
        try {
            setPersistent = Entity.class.getMethod("setPersistent", boolean.class);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("La API no permite generadores descartables", e);
        }
        for (int team = 0; team < arena.generator.length; team++) {
            Location base = arena.generator[team];
            sources.add(new Source(base, Material.IRON_INGOT, 2, 32, team, "H"));
            sources.add(new Source(base, Material.GOLD_INGOT, 8, 8, team, "O"));
            sources.add(new Source(arena.diamonds[team], Material.DIAMOND, 20, 4, team, "D"));
        }
        sources.add(new Source(arena.relay, Material.EMERALD, 30, 4, -1, "E"));
    }

    void tick(int seconds) {
        int cues = 0;
        for (Source source : sources) {
            if (seconds % source.interval != 0 || !source.position.getWorld().isChunkLoaded(source.position.getBlockX() >> 4, source.position.getBlockZ() >> 4)) continue;
            boolean produced = false;
            if (source.drop != null && source.drop.isValid()) {
                ItemStack stack = source.drop.getItemStack();
                if (stack.getAmount() < source.cap) {
                    stack.setAmount(stack.getAmount() + 1);
                    source.drop.setItemStack(stack);
                    produced = true;
                }
            } else {
                source.drop = source.position.getWorld().dropItem(source.position, new ItemStack(source.material));
                try {
                    setPersistent.invoke(source.drop, false);
                } catch (ReflectiveOperationException e) {
                    source.drop.remove();
                    throw new IllegalStateException("No se pudo aislar el recurso del guardado del mundo", e);
                }
                source.drop.setVelocity(new org.bukkit.util.Vector());
                source.drop.setPickupDelay(10);
                produced = true;
            }
            if (produced && cues < GeneratorHud.MAX_CUES_PER_TICK) {
                GeneratorFx.cue(source.position, source.material);
                cues++;
            }
        }
    }

    /** Compact stored amounts for the viewer's base plus the shared relay: "H12 O3 D1 E0". */
    String summary(int team) {
        List<String> tokens = new ArrayList<>();
        for (Source source : sources) {
            if (source.team != team && source.team != -1) continue;
            int stored = source.drop != null && source.drop.isValid() ? source.drop.getItemStack().getAmount() : 0;
            tokens.add(source.key + stored);
        }
        return GeneratorHud.compact(tokens);
    }

    boolean owns(Item item) {
        for (Source source : sources) {
            if (source.drop != null && source.drop.getUniqueId().equals(item.getUniqueId())) return true;
        }
        return false;
    }

    void clear() {
        for (Source source : sources) {
            if (source.drop != null) source.drop.remove();
            source.drop = null;
        }
    }

    static final class Price {
        static final Price WOOL = new Price(Material.IRON_INGOT, 4, "hierro");
        static final Price SWORD = new Price(Material.GOLD_INGOT, 4, "oro");
        static final Price ARMOR = new Price(Material.DIAMOND, 2, "diamantes");
        static final Price APPLE = new Price(Material.EMERALD, 1, "esmeralda");
        final Material material;
        final int amount;
        final String label;
        Price(Material material, int amount, String label) {
            if (material == null || amount < 1 || amount > 4096) throw new IllegalArgumentException("Invalid price");
            this.material = material; this.amount = amount; this.label = label;
        }
        String text() { return amount + " " + label; }
    }

    private static final class Source {
        final Location position;
        final Material material;
        final int interval;
        final int cap;
        final int team;
        final String key;
        Item drop;

        Source(Location position, Material material, int interval, int cap, int team, String key) {
            this.position = position;
            this.material = material;
            this.interval = interval;
            this.cap = cap;
            this.team = team;
            this.key = key;
        }
    }
}

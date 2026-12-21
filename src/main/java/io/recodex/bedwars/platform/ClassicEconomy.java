package io.recodex.bedwars.platform;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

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
            sources.add(new Source(base, Material.IRON_INGOT, 2, 32));
            sources.add(new Source(base, Material.GOLD_INGOT, 8, 8));
            sources.add(new Source(arena.diamonds[team], Material.DIAMOND, 20, 4));
        }
        sources.add(new Source(arena.relay, Material.EMERALD, 30, 4));
    }

    void tick(int seconds) {
        for (Source source : sources) {
            if (seconds % source.interval != 0 || !source.position.getWorld().isChunkLoaded(source.position.getBlockX() >> 4, source.position.getBlockZ() >> 4)) continue;
            if (source.drop != null && source.drop.isValid()) {
                ItemStack stack = source.drop.getItemStack();
                if (stack.getAmount() < source.cap) {
                    stack.setAmount(stack.getAmount() + 1);
                    source.drop.setItemStack(stack);
                }
                continue;
            }
            source.drop = source.position.getWorld().dropItem(source.position, new ItemStack(source.material));
            try {
                setPersistent.invoke(source.drop, false);
            } catch (ReflectiveOperationException e) {
                source.drop.remove();
                throw new IllegalStateException("No se pudo aislar el recurso del guardado del mundo", e);
            }
            source.drop.setVelocity(new org.bukkit.util.Vector());
            source.drop.setPickupDelay(10);
        }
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

    static boolean pay(PlayerInventory inventory, Price price) {
        int available = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != null && stack.getType() == price.material) available += stack.getAmount();
        }
        if (available < price.amount) return false;
        int remaining = price.amount;
        for (int slot = 0; slot < 36 && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType() != price.material) continue;
            int taken = Math.min(remaining, stack.getAmount());
            int left = stack.getAmount() - taken;
            if (left == 0) inventory.setItem(slot, null);
            else {
                stack.setAmount(left);
                inventory.setItem(slot, stack);
            }
            remaining -= taken;
        }
        return true;
    }

    enum Price {
        WOOL(Material.IRON_INGOT, 4, "hierro"),
        SWORD(Material.GOLD_INGOT, 4, "oro"),
        ARMOR(Material.DIAMOND, 2, "diamantes"),
        APPLE(Material.EMERALD, 1, "esmeralda");

        final Material material;
        final int amount;
        final String label;

        Price(Material material, int amount, String label) {
            this.material = material;
            this.amount = amount;
            this.label = label;
        }

        String text() { return amount + " " + label; }
    }

    private static final class Source {
        final Location position;
        final Material material;
        final int interval;
        final int cap;
        Item drop;

        Source(Location position, Material material, int interval, int cap) {
            this.position = position;
            this.material = material;
            this.interval = interval;
            this.cap = cap;
        }
    }
}

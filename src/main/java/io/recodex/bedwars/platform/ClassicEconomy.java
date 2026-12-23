package io.recodex.bedwars.platform;

import io.recodex.bedwars.platform.hud.GeneratorHud;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

/** Each source accrues into one bounded physical stack with resource base blocks and dual-line holograms. */
final class ClassicEconomy {
    private final Method setPersistent;
    private final Method setMarker;
    private final List<Source> sources = new ArrayList<>();
    private final List<ArmorStand> holograms = new ArrayList<>();
    private final Map<Location, Material> restoredBlocks = new HashMap<>();

    ClassicEconomy(Arena arena) {
        try {
            setPersistent = Entity.class.getMethod("setPersistent", boolean.class);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("La API no permite generadores descartables", e);
        }
        Method marker = null;
        try { marker = ArmorStand.class.getMethod("setMarker", boolean.class); } catch (Throwable ignored) {}
        setMarker = marker;
        for (int team = 0; team < arena.generator.length; team++) {
            Location base = arena.generator[team];
            sources.add(new Source(base, Material.IRON_INGOT, 2, 32, team, "H", ChatColor.WHITE + "" + ChatColor.BOLD + "HIERRO/ORO " + ChatColor.DARK_GRAY + "\u00b7 " + ChatColor.YELLOW + "Nv. I", Material.IRON_BLOCK));
            sources.add(new Source(base, Material.GOLD_INGOT, 8, 8, team, "O", null, null));
            if (arena.diamonds[team] != null) {
                sources.add(new Source(arena.diamonds[team], Material.DIAMOND, 20, 4, team, "D", ChatColor.AQUA + "" + ChatColor.BOLD + "DIAMANTE " + ChatColor.DARK_GRAY + "\u00b7 " + ChatColor.YELLOW + "Nv. I", Material.DIAMOND_BLOCK));
            }
        }
        if (arena.relay != null) {
            sources.add(new Source(arena.relay, Material.EMERALD, 30, 4, -1, "E", ChatColor.GREEN + "" + ChatColor.BOLD + "ESMERALDA " + ChatColor.DARK_GRAY + "\u00b7 " + ChatColor.YELLOW + "Nv. I", Material.EMERALD_BLOCK));
        }
        placeBaseBlocksAndHolograms();
    }

    int hologramCount() { return holograms.size(); }

    private void placeBaseBlocksAndHolograms() {
        RecodexPlugin.spawningPluginEntity = true;
        try {
            for (Source source : sources) {
                if (source.position == null || source.position.getWorld() == null) continue;
                int cx = source.position.getBlockX() >> 4, cz = source.position.getBlockZ() >> 4;
                if (!source.position.getWorld().isChunkLoaded(cx, cz)) source.position.getWorld().loadChunk(cx, cz);
                if (source.baseBlock != null) {
                    Block below = source.position.clone().add(0, -1, 0).getBlock();
                    Location key = below.getLocation();
                    if (!restoredBlocks.containsKey(key)) restoredBlocks.put(key, below.getType());
                    if (below.getType() != source.baseBlock) below.setType(source.baseBlock, false);
                }
                if (source.holoTitle == null) continue;
                ArmorStand top = spawnHolo(source.position.clone().add(0, 1.75, 0), source.holoTitle);
                ArmorStand timer = spawnHolo(source.position.clone().add(0, 1.45, 0), ChatColor.GRAY + "Generando en " + source.interval + "s");
                source.holoTop = top;
                source.holoTimer = timer;
            }
        } finally {
            RecodexPlugin.spawningPluginEntity = false;
        }
    }

    private ArmorStand spawnHolo(Location loc, String text) {
        try {
            ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
            stand.setVisible(false);
            stand.setGravity(false);
            stand.setCustomNameVisible(true);
            stand.setCustomName(text);
            try { setPersistent.invoke(stand, false); } catch (Throwable ignored) {}
            if (setMarker != null) try { setMarker.invoke(stand, true); } catch (Throwable ignored) {}
            holograms.add(stand);
            return stand;
        } catch (Throwable ex) {
            Bukkit.getLogger().warning("[EMY-BED] No se pudo crear holograma de generador: " + ex.getMessage());
            return null;
        }
    }

    void tick(int seconds) {
        int cues = 0;
        for (Source source : sources) {
            if (source.holoTimer != null && source.holoTimer.isValid()) {
                int rem = source.interval - (seconds % source.interval);
                if (seconds > 0 && rem == source.interval) rem = 0;
                String next = rem == 0 ? (ChatColor.GREEN + "\u00a1Generado!") : (ChatColor.GRAY + "Generando en " + ChatColor.YELLOW + rem + "s");
                source.holoTimer.setCustomName(next);
            }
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
            if (source.holoTop != null) source.holoTop.remove();
            source.holoTop = null;
            if (source.holoTimer != null) source.holoTimer.remove();
            source.holoTimer = null;
        }
        for (ArmorStand stand : holograms) if (stand != null && stand.isValid()) stand.remove();
        holograms.clear();
        for (Map.Entry<Location, Material> entry : restoredBlocks.entrySet()) {
            Block b = entry.getKey().getBlock();
            if (b.getWorld() != null) b.setType(entry.getValue(), false);
        }
        restoredBlocks.clear();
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
        final String holoTitle;
        final Material baseBlock;
        Item drop;
        ArmorStand holoTop;
        ArmorStand holoTimer;

        Source(Location position, Material material, int interval, int cap, int team, String key, String holoTitle, Material baseBlock) {
            this.position = position;
            this.material = material;
            this.interval = interval;
            this.cap = cap;
            this.team = team;
            this.key = key;
            this.holoTitle = holoTitle;
            this.baseBlock = baseBlock;
        }
    }
}

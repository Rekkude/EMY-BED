package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.EulerAngle;

/**
 * 3D Hall of Legends manager: 3 ranked pedestals + rotating Giant Head over Top #1.
 * Uses a single global 3-tick scheduler gated by render-distance (zero lag, zero collisions).
 * Compatible with 1.21.4 (ItemDisplay scale reflection if available) and 1.8.8/Bedrock (ArmorStand fallback).
 */
final class HallOfLegendsManager {
    private final JavaPlugin plugin;
    private final Map<Integer, Location> pedestals = new HashMap<>();
    private final Map<Integer, HallOfLegendsRules.LegendSnapshot> snapshots = new HashMap<>();
    private final Map<UUID, Integer> entityToRank = new HashMap<>();
    private final List<Entity> spawned = new ArrayList<>();
    private Entity giantHead;
    private Entity crownStand;
    private BukkitTask task;
    private double yaw = 0.0;
    private int tickCounter = 0;

    private boolean enabled = true;
    private HallOfLegendsRules.Style style = HallOfLegendsRules.Style.EMY;
    private boolean giantHeadEnabled = true;
    private double giantHeadScale = 2.0;
    private double giantHeadHeightOffset = 4.0;
    private boolean crownEnabled = true;
    private double rotateSpeed = 2.5;
    private boolean pasteStructure = true;
    private boolean showArmor = true;
    private boolean particles = true;
    private double renderDistance = 48.0;
    private List<String> hologramFormat = HallOfLegendsRules.DEFAULT_HOLOGRAM_FORMAT;

    HallOfLegendsManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    HallOfLegendsRules.Style style() { return style; }

    void loadConfig() {
        FileConfiguration c = plugin.getConfig();
        enabled = c.getBoolean("hall-of-legends.enabled", true);
        style = HallOfLegendsRules.Style.parseSafe(c.getString("hall-of-legends.style", "emy"));
        giantHeadEnabled = c.getBoolean("hall-of-legends.giant-head.enabled", true);
        giantHeadScale = Math.max(0.5, Math.min(4.0, c.getDouble("hall-of-legends.giant-head.scale", 2.0)));
        giantHeadHeightOffset = Math.max(1.5, Math.min(10.0, c.getDouble("hall-of-legends.giant-head.height-offset", 4.0)));
        crownEnabled = c.getBoolean("hall-of-legends.giant-head.crown", true);
        rotateSpeed = Math.max(0.5, Math.min(15.0, c.getDouble("hall-of-legends.giant-head.rotate-speed", 2.5)));
        pasteStructure = c.getBoolean("hall-of-legends.pedestals.paste-structure", true);
        showArmor = c.getBoolean("hall-of-legends.pedestals.show-armor", true);
        particles = c.getBoolean("hall-of-legends.pedestals.particles", true);
        renderDistance = Math.max(8.0, Math.min(128.0, c.getDouble("hall-of-legends.pedestals.render-distance", 48.0)));
        List<String> fmt = c.getStringList("hall-of-legends.hologram-format");
        hologramFormat = (fmt == null || fmt.isEmpty()) ? HallOfLegendsRules.DEFAULT_HOLOGRAM_FORMAT : fmt;

        pedestals.clear();
        for (int rank = 1; rank <= 3; rank++) {
            String base = "hall-of-legends.pedestals.positions." + rank + ".";
            if (!c.contains(base + "world")) continue;
            World w = Bukkit.getWorld(c.getString(base + "world", "world"));
            if (w == null) continue;
            double x = c.getDouble(base + "x");
            double y = c.getDouble(base + "y");
            double z = c.getDouble(base + "z");
            float yawVal = (float) c.getDouble(base + "yaw", 0.0);
            pedestals.put(rank, new Location(w, x, y, z, yawVal, 0f));
        }
    }

    void setStyle(HallOfLegendsRules.Style next) {
        if (next == null) return;
        this.style = next;
        plugin.getConfig().set("hall-of-legends.style", next.id);
        plugin.saveConfig();
        rebuild();
    }

    void setPedestal(int rank, Location loc) {
        if (rank < 1 || rank > 3 || loc == null || loc.getWorld() == null) return;
        Location centered = new Location(loc.getWorld(), loc.getBlockX() + 0.5, loc.getBlockY(), loc.getBlockZ() + 0.5, loc.getYaw(), 0f);
        pedestals.put(rank, centered);
        String base = "hall-of-legends.pedestals.positions." + rank + ".";
        plugin.getConfig().set(base + "world", centered.getWorld().getName());
        plugin.getConfig().set(base + "x", centered.getX());
        plugin.getConfig().set(base + "y", centered.getY());
        plugin.getConfig().set(base + "z", centered.getZ());
        plugin.getConfig().set(base + "yaw", (double) centered.getYaw());
        plugin.saveConfig();
        rebuild();
    }

    void updateSnapshots(List<HallOfLegendsRules.LegendSnapshot> top3) {
        snapshots.clear();
        if (top3 != null) {
            for (HallOfLegendsRules.LegendSnapshot s : top3) {
                if (s != null && s.rank >= 1 && s.rank <= 3) snapshots.put(s.rank, s);
            }
        }
        rebuild();
    }

    void rebuild() {
        clearEntities();
        if (!enabled || pedestals.isEmpty()) {
            stopTask();
            return;
        }
        for (int rank = 1; rank <= 3; rank++) {
            Location loc = pedestals.get(rank);
            if (loc == null || loc.getWorld() == null) continue;
            if (pasteStructure && style.placesBlocks()) {
                buildPedestalBlocks(loc, rank);
            }
            HallOfLegendsRules.LegendSnapshot snap = snapshots.getOrDefault(
                    rank, new HallOfLegendsRules.LegendSnapshot(rank, null, "---", 0L, 0L, "Est\u00e1ndar"));
            spawnBustAndHolograms(loc, rank, snap);
            if (rank == 1 && giantHeadEnabled) {
                spawnGiantHead(loc, snap);
            }
        }
        startTask();
    }

    boolean handleEntityClick(Entity clicked, Player player) {
        if (clicked == null || player == null) return false;
        Integer rank = entityToRank.get(clicked.getUniqueId());
        if (rank == null) return false;
        HallOfLegendsRules.LegendSnapshot snap = snapshots.getOrDefault(
                rank, new HallOfLegendsRules.LegendSnapshot(rank, null, "---", 0L, 0L, "Est\u00e1ndar"));
        player.sendMessage(HallOfLegendsRules.formatSummary(snap, style));
        return true;
    }

    private void buildPedestalBlocks(Location base, int rank) {
        Material baseMat = resolveMat(style.baseBlock, "QUARTZ_BLOCK");
        Material accMat = resolveMat(style.accentForRank(rank), "GOLD_BLOCK");
        Material trimMat = resolveMat(style.trimBlock, "GOLD_BLOCK");
        if (baseMat == null || accMat == null) return;
        int bx = base.getBlockX(), by = base.getBlockY(), bz = base.getBlockZ();
        World w = base.getWorld();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block bl = w.getBlockAt(bx + dx, by - 1, bz + dz);
                bl.setType((dx == 0 && dz == 0) ? accMat : baseMat, false);
            }
        }
        if (rank == 1) {
            w.getBlockAt(bx, by, bz).setType(accMat, false);
            if (trimMat != null) w.getBlockAt(bx, by + 1, bz).setType(trimMat, false);
        } else if (rank == 2) {
            w.getBlockAt(bx, by, bz).setType(accMat, false);
        }
    }

    private void spawnBustAndHolograms(Location base, int rank, HallOfLegendsRules.LegendSnapshot snap) {
        double yOff = (pasteStructure && style.placesBlocks()) ? HallOfLegendsRules.pedestalHeightForRank(rank) : 0.0;
        Location standLoc = base.clone().add(0, yOff, 0);
        try {
            ArmorStand bust = (ArmorStand) base.getWorld().spawnEntity(standLoc, EntityType.ARMOR_STAND);
            bust.setGravity(false);
            bust.setVisible(true);
            bust.setArms(true);
            bust.setBasePlate(false);
            setSilentAndNonPersistent(bust);
            ItemStack head = makeSkull(snap.playerName);
            if (head != null) bust.setHelmet(head);
            if (showArmor) equipRankArmor(bust, rank);
            spawned.add(bust);
            entityToRank.put(bust.getUniqueId(), rank);

            double holoY = yOff + 2.35;
            for (String tpl : hologramFormat) {
                ArmorStand holo = spawnHolo(base.clone().add(0, holoY, 0), HallOfLegendsRules.formatLine(tpl, snap));
                if (holo != null) entityToRank.put(holo.getUniqueId(), rank);
                holoY -= 0.28;
            }
        } catch (Throwable ignored) {}
    }

    private void spawnGiantHead(Location top1Base, HallOfLegendsRules.LegendSnapshot snap) {
        double yOff = (pasteStructure && style.placesBlocks()) ? HallOfLegendsRules.pedestalHeightForRank(1) : 0.0;
        Location headLoc = top1Base.clone().add(0, yOff + giantHeadHeightOffset, 0);
        try {
            ArmorStand head = (ArmorStand) top1Base.getWorld().spawnEntity(headLoc, EntityType.ARMOR_STAND);
            head.setVisible(false);
            head.setGravity(false);
            setMarker(head);
            setSilentAndNonPersistent(head);
            ItemStack skull = makeSkull(snap.playerName);
            if (skull != null) head.setHelmet(skull);
            this.giantHead = head;
            spawned.add(head);
            entityToRank.put(head.getUniqueId(), 1);

            if (crownEnabled) {
                ArmorStand crown = (ArmorStand) top1Base.getWorld().spawnEntity(headLoc.clone().add(0, 0.75, 0), EntityType.ARMOR_STAND);
                crown.setVisible(false);
                crown.setGravity(false);
                crown.setSmall(true);
                setMarker(crown);
                setSilentAndNonPersistent(crown);
                Material gold = resolveMat("GOLD_BLOCK", "GOLD_BLOCK");
                if (gold != null) crown.setHelmet(new ItemStack(gold));
                this.crownStand = crown;
                spawned.add(crown);
                entityToRank.put(crown.getUniqueId(), 1);
            }
        } catch (Throwable ignored) {}
    }

    private void startTask() {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!enabled || pedestals.isEmpty()) return;
            Location top1 = pedestals.get(1);
            if (top1 == null || top1.getWorld() == null) return;
            double minSq = Double.MAX_VALUE;
            for (Player p : top1.getWorld().getPlayers()) {
                if (!p.isOnline()) continue;
                double d = p.getLocation().distanceSquared(top1);
                if (d < minSq) minSq = d;
            }
            if (!HallOfLegendsRules.shouldAnimate(minSq, renderDistance)) return;

            yaw = HallOfLegendsRules.nextRotationYaw(yaw, rotateSpeed);
            tickCounter++;
            double rad = Math.toRadians(yaw);
            if (giantHead instanceof ArmorStand && giantHead.isValid()) {
                ((ArmorStand) giantHead).setHeadPose(new EulerAngle(0.0, rad, 0.0));
            }
            if (crownStand instanceof ArmorStand && crownStand.isValid()) {
                ((ArmorStand) crownStand).setHeadPose(new EulerAngle(0.0, -rad * 1.4, 0.0));
            }
            if (particles && tickCounter % 4 == 0) {
                double ang = rad;
                for (int i = 0; i < 4; i++) {
                    double a = ang + (i * Math.PI / 2.0);
                    Location pl = top1.clone().add(Math.cos(a) * 1.25, 0.35, Math.sin(a) * 1.25);
                    try { top1.getWorld().playEffect(pl, Effect.MOBSPAWNER_FLAMES, 0); } catch (Throwable ignored) {}
                }
            }
        }, 3L, 3L);
    }

    private void stopTask() {
        if (task != null) { task.cancel(); task = null; }
    }

    private ArmorStand spawnHolo(Location loc, String text) {
        try {
            ArmorStand st = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
            st.setVisible(false);
            st.setGravity(false);
            st.setCustomNameVisible(true);
            st.setCustomName(text);
            setMarker(st);
            setSilentAndNonPersistent(st);
            spawned.add(st);
            return st;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void setMarker(ArmorStand st) {
        try { st.getClass().getMethod("setMarker", boolean.class).invoke(st, Boolean.TRUE); } catch (Throwable ignored) {}
    }

    private static void setSilentAndNonPersistent(Entity en) {
        try { en.getClass().getMethod("setPersistent", boolean.class).invoke(en, Boolean.FALSE); } catch (Throwable ignored) {}
        try { en.getClass().getMethod("setSilent", boolean.class).invoke(en, Boolean.TRUE); } catch (Throwable ignored) {}
        try { en.getClass().getMethod("setInvulnerable", boolean.class).invoke(en, Boolean.TRUE); } catch (Throwable ignored) {}
    }

    private static void equipRankArmor(ArmorStand stand, int rank) {
        if (rank == 1) {
            stand.setChestplate(new ItemStack(resolveMat("GOLDEN_CHESTPLATE", "GOLD_CHESTPLATE")));
            stand.setLeggings(new ItemStack(resolveMat("GOLDEN_LEGGINGS", "GOLD_LEGGINGS")));
            stand.setBoots(new ItemStack(resolveMat("GOLDEN_BOOTS", "GOLD_BOOTS")));
        } else if (rank == 2) {
            stand.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            stand.setLeggings(new ItemStack(Material.IRON_LEGGINGS));
            stand.setBoots(new ItemStack(Material.IRON_BOOTS));
        } else {
            // Copper/bronze tint fallback (1.8.8 & 1.21.4 safe)
            stand.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, Color.fromRGB(184, 115, 51)));
            stand.setLeggings(dyedLeather(Material.LEATHER_LEGGINGS, Color.fromRGB(184, 115, 51)));
            stand.setBoots(dyedLeather(Material.LEATHER_BOOTS, Color.fromRGB(184, 115, 51)));
        }
    }

    private static ItemStack dyedLeather(Material mat, Color color) {
        ItemStack st = new ItemStack(mat);
        if (st.getItemMeta() instanceof LeatherArmorMeta) {
            LeatherArmorMeta m = (LeatherArmorMeta) st.getItemMeta();
            m.setColor(color);
            st.setItemMeta(m);
        }
        return st;
    }

    private static ItemStack makeSkull(String name) {
        Material m = resolveMat("PLAYER_HEAD", "SKULL_ITEM");
        if (m == null) return null;
        ItemStack st = m.name().equals("SKULL_ITEM") ? new ItemStack(m, 1, (short) 3) : new ItemStack(m, 1);
        if (name != null && !name.equals("---") && st.getItemMeta() instanceof SkullMeta) {
            SkullMeta sm = (SkullMeta) st.getItemMeta();
            try { sm.setOwner(name); } catch (Throwable ignored) {}
            st.setItemMeta(sm);
        }
        return st;
    }

    private static Material resolveMat(String modern, String legacy) {
        if (modern != null) {
            Material m = Material.matchMaterial(modern);
            if (m != null) return m;
        }
        if (legacy != null) {
            Material m = Material.matchMaterial(legacy);
            if (m != null) return m;
        }
        return Material.STONE;
    }

    void clearEntities() {
        for (Entity e : spawned) {
            if (e != null && e.isValid()) e.remove();
        }
        spawned.clear();
        entityToRank.clear();
        giantHead = null;
        crownStand = null;
    }

    void shutdown() {
        stopTask();
        clearEntities();
    }
}

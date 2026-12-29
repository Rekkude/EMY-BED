package io.recodex.bedwars.platform;

import io.recodex.bedwars.platform.hud.GeneratorHud;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import org.bukkit.util.EulerAngle;

/**
 * Each source accrues into one bounded physical stack.
 * STRICT RULE: team base Iron/Gold forge has NO floating hologram clutter.
 * Diamond & Emerald pedestals have a resource base block, compact 3-line hologram, and rotating floating block.
 */
final class ClassicEconomy {
    private final Arena arena;
    private final Method setPersistent;
    private final Method setMarker;
    private final List<Source> sources = new ArrayList<>();
    private final List<ArmorStand> holograms = new ArrayList<>();
    private final Set<UUID> trackedEntityIds = new HashSet<>();
    private final Map<Location, Material> restoredBlocks = new HashMap<>();
    private int diamondCount;
    private int emeraldCount;
    private int duplicateCount;

    ClassicEconomy(Arena arena) {
        this.arena = arena;
        Method persistent = null;
        try {
            persistent = Entity.class.getMethod("setPersistent", boolean.class);
        } catch (NoSuchMethodException ignored) {
            // 1.8.8 fallback: track spawned entity UUIDs explicitly and remove in clear().
        }
        setPersistent = persistent;
        Method marker = null;
        try { marker = ArmorStand.class.getMethod("setMarker", boolean.class); } catch (Throwable ignored) {}
        setMarker = marker;
        boolean largeTeams = arena.spawn.length <= 4 && arena.capacity >= 3;
        Set<String> seenDiamonds = new HashSet<>();
        for (int team = 0; team < arena.generator.length; team++) {
            Location base = arena.generator[team];
            // Team Iron/Gold forge: clean base block ONLY (NO hologram!), reserved timings & caps.
            Material ironBase="laberinto_claro".equals(arena.id)?null:Material.IRON_BLOCK;
            sources.add(new Source(base, Material.IRON_INGOT, io.recodex.bedwars.platform.shop.AlmaEmy.BASE_IRON_INTERVAL_SEC, io.recodex.bedwars.platform.shop.AlmaEmy.groundCapIron(largeTeams), team, "H", null, ironBase));
            sources.add(new Source(base, Material.GOLD_INGOT, io.recodex.bedwars.platform.shop.AlmaEmy.BASE_GOLD_INTERVAL_SEC, io.recodex.bedwars.platform.shop.AlmaEmy.groundCapGold(largeTeams), team, "O", null, null));
            if (arena.diamonds[team] != null) {
                String dKey = HologramLayout.cellKey(arena.diamonds[team].getBlockX(), arena.diamonds[team].getBlockY(), arena.diamonds[team].getBlockZ());
                if (seenDiamonds.add(dKey)) {
                    sources.add(new Source(arena.diamonds[team], Material.DIAMOND, 30.0, io.recodex.bedwars.platform.shop.AlmaEmy.groundCapDiamond(largeTeams), team, "D", ChatColor.AQUA + "" + ChatColor.BOLD + "\u25c6 DIAMANTE " + ChatColor.DARK_GRAY + "\u2022 " + ChatColor.YELLOW + "Nv. I", Material.DIAMOND_BLOCK));
                    diamondCount++;
                } else {
                    duplicateCount++;
                }
            }
        }
        Set<String> seenEmeralds = new HashSet<>();
        for (Location emPos : arena.getEmeralds()) {
            if (emPos == null) continue;
            String eKey = HologramLayout.cellKey(emPos.getBlockX(), emPos.getBlockY(), emPos.getBlockZ());
            if (!seenEmeralds.add(eKey)) { duplicateCount++; continue; }
            sources.add(new Source(emPos, Material.EMERALD, 55.0, io.recodex.bedwars.platform.shop.AlmaEmy.groundCapEmerald(largeTeams), -1, "E", ChatColor.GREEN + "" + ChatColor.BOLD + "\u25c6 ESMERALDA " + ChatColor.DARK_GRAY + "\u2022 " + ChatColor.YELLOW + "Nv. I", Material.EMERALD_BLOCK));
            emeraldCount++;
        }
        placeBaseBlocksAndHolograms();
    }

    int hologramCount() { return holograms.size(); }
    int diamondCount() { return diamondCount; }
    int emeraldCount() { return emeraldCount; }
    int duplicateCount() { return duplicateCount; }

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
                // Rotating floating block pedestal + standardized 2-line hologram via HologramLayout.
                double fy = source.position.getY();
                source.spinner = spawnSpinner(new Location(source.position.getWorld(), source.position.getX(), HologramLayout.spinnerY(fy), source.position.getZ()), source.baseBlock);
                source.holoTop = spawnHolo(new Location(source.position.getWorld(), source.position.getX(), HologramLayout.genTopY(fy), source.position.getZ()), source.holoTitle);
                source.lastTopText = source.holoTitle;
                source.holoTier = null;
                String initTimer = progressBar(source.material, (int) Math.round(source.interval), (int) Math.round(source.interval));
                source.holoTimer = spawnHolo(new Location(source.position.getWorld(), source.position.getX(), HologramLayout.genBottomY(fy), source.position.getZ()), initTimer);
                source.lastTimerText = initTimer;
            }
        } finally {
            RecodexPlugin.spawningPluginEntity = false;
        }
    }

    private ArmorStand spawnSpinner(Location loc, Material mat) {
        if (mat == null) return null;
        try {
            ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
            stand.setVisible(false);
            stand.setGravity(false);
            stand.setSmall(true);
            stand.setHelmet(new ItemStack(mat));
            if (setPersistent != null) try { setPersistent.invoke(stand, false); } catch (Throwable ignored) {}
            if (setMarker != null) try { setMarker.invoke(stand, true); } catch (Throwable ignored) {}
            holograms.add(stand);
            trackedEntityIds.add(stand.getUniqueId());
            return stand;
        } catch (Throwable ex) {
            return null;
        }
    }

    private ArmorStand spawnHolo(Location loc, String text) {
        try {
            ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
            stand.setVisible(false);
            stand.setGravity(false);
            stand.setCustomNameVisible(true);
            stand.setCustomName(text);
            if (setPersistent != null) try { setPersistent.invoke(stand, false); } catch (Throwable ignored) {}
            if (setMarker != null) try { setMarker.invoke(stand, true); } catch (Throwable ignored) {}
            holograms.add(stand);
            trackedEntityIds.add(stand.getUniqueId());
            return stand;
        } catch (Throwable ex) {
            Bukkit.getLogger().warning("[EMY-BED] No se pudo crear holograma de generador: " + ex.getMessage());
            return null;
        }
    }

    private static String progressBar(Material mat, int remaining, int interval) {
        int filled = Math.max(0, Math.min(8, (int) Math.round(8.0 * (interval - remaining) / Math.max(1, interval))));
        ChatColor fillColor = mat == Material.EMERALD ? ChatColor.GREEN : ChatColor.AQUA;
        StringBuilder bar = new StringBuilder();
        bar.append(fillColor);
        for (int i = 0; i < filled; i++) bar.append('\u25b0');
        bar.append(ChatColor.DARK_GRAY);
        for (int i = filled; i < 8; i++) bar.append('\u25b1');
        ChatColor timeColor = remaining <= 3 ? ChatColor.GREEN : ChatColor.WHITE;
        return bar.toString() + " " + timeColor + (remaining == 0 ? "\u00a1Listo!" : (remaining + "s"));
    }

    void tick(int seconds) {
        tick(seconds, null, false);
    }

    void tick(int seconds, Map<Integer, Integer> teamForgeLevels, boolean turbo) {
        if (arena.world == null || arena.world.getPlayers().isEmpty()) return;
        int cues = 0;
        for (Source source : sources) {
            if (io.recodex.bedwars.platform.shop.ClassicMechanics.shouldPauseGenerator(source.material.name(), source.team, activeTeams)) continue;
            int forgeLv = (source.team >= 0 && teamForgeLevels != null) ? teamForgeLevels.getOrDefault(source.team, 0) : 0;
            int scaledPhaseSec = Math.max(0, (int) Math.round(seconds / Math.max(0.25, matchPace.phaseTimeFactor)));
            double baseInt = source.interval;
            if (source.material == Material.DIAMOND) baseInt = io.recodex.bedwars.platform.shop.AlmaEmy.diamondIntervalSec(scaledPhaseSec) * matchPace.midDropFactor;
            else if (source.material == Material.EMERALD && source.team < 0) baseInt = io.recodex.bedwars.platform.shop.AlmaEmy.emeraldIntervalSec(scaledPhaseSec) * matchPace.midDropFactor;
            else if (source.team >= 0 && (source.material == Material.IRON_INGOT || source.material == Material.GOLD_INGOT)) baseInt = source.interval / Math.max(0.5, matchPace.forgeSpeedMult);
            double effDouble = source.team >= 0
                    ? io.recodex.bedwars.platform.shop.AlmaEmy.forgeIntervalSec(baseInt, forgeLv, turbo)
                    : io.recodex.bedwars.platform.shop.AlmaEmy.forgeIntervalSec(baseInt, 0, turbo);
            int effInterval = Math.max(1, (int) Math.round(effDouble));
            if (source.holoTop != null && source.holoTop.isValid()) {
                String nextTop = null;
                if (source.material == Material.DIAMOND) nextTop = ChatColor.AQUA + "" + ChatColor.BOLD + "\u25c6 DIAMANTE " + ChatColor.DARK_GRAY + "\u2022 " + ChatColor.YELLOW + "Nv. " + io.recodex.bedwars.platform.shop.AlmaEmy.diamondTierRoman(scaledPhaseSec);
                else if (source.material == Material.EMERALD) nextTop = ChatColor.GREEN + "" + ChatColor.BOLD + "\u25c6 ESMERALDA " + ChatColor.DARK_GRAY + "\u2022 " + ChatColor.YELLOW + "Nv. " + io.recodex.bedwars.platform.shop.AlmaEmy.emeraldTierRoman(scaledPhaseSec);
                if (nextTop != null && !nextTop.equals(source.lastTopText)) {
                    source.holoTop.setCustomName(nextTop);
                    source.lastTopText = nextTop;
                }
            }
            if (source.holoTimer != null && source.holoTimer.isValid()) {
                int rem = Math.max(0, effInterval - (int) Math.floor(source.acc));
                String nextTimer = progressBar(source.material, rem, effInterval);
                if (!nextTimer.equals(source.lastTimerText)) {
                    source.holoTimer.setCustomName(nextTimer);
                    source.lastTimerText = nextTimer;
                }
            }
            source.acc += 1.0;
            if (source.acc + 1e-6 < effDouble || !source.position.getWorld().isChunkLoaded(source.position.getBlockX() >> 4, source.position.getBlockZ() >> 4)) continue;
            source.acc -= effDouble;
            spawnDrop(source);
            if (cues < GeneratorHud.MAX_CUES_PER_TICK) {
                GeneratorFx.cue(source.position, source.material);
                cues++;
            }
        }
        // Forge level 3/4 spawns bonus Emeralds directly on team base forge (NO hologram!)
        if (teamForgeLevels != null) {
            for (Map.Entry<Integer, Integer> en : teamForgeLevels.entrySet()) {
                int team = en.getKey();
                int emInt = io.recodex.bedwars.platform.shop.AlmaEmy.forgeBaseEmeraldInterval(en.getValue(), turbo);
                if (emInt <= 0 || seconds % emInt != 0) continue;
                for (Source source : sources) {
                    if (source.team == team && source.material == Material.IRON_INGOT && source.position != null) {
                        Item em = source.position.getWorld().dropItem(source.position, new ItemStack(Material.EMERALD));
                        if (setPersistent != null) try { setPersistent.invoke(em, false); } catch (Throwable ignored) {}
                        trackedEntityIds.add(em.getUniqueId());
                        em.setVelocity(new org.bukkit.util.Vector());
                        em.setPickupDelay(10);
                        break;
                    }
                }
            }
        }
    }

    private boolean fairSplitEnabled = true;
    private io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace matchPace = io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.NORMAL;
    private int splitCursor = 0;

    void setMatchPace(io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace pace) {
        this.matchPace = pace == null ? io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.NORMAL : pace;
    }
    private Set<Integer> activeTeams;
    private org.bukkit.scheduler.BukkitTask spinnerTask;
    private long spinnerTick = 0L;
    private float spinnerYaw = 0.0f;

    void setActiveTeams(Set<Integer> teams) {
        this.activeTeams = teams == null ? null : new HashSet<>(teams);
    }

    void startSpinnerTask(org.bukkit.plugin.Plugin plugin) {
        if (spinnerTask != null) { spinnerTask.cancel(); spinnerTask = null; }
        if (plugin == null) return;
        spinnerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (arena.match.state() != io.recodex.bedwars.core.Match.State.LIVE) return;
            if (arena.world == null || arena.world.getPlayers().isEmpty()) return;
            spinnerTick += 2L;
            spinnerYaw = io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorAnim.nextYaw(
                    spinnerYaw, io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorAnim.DEFAULT_YAW_STEP);
            double rad = Math.toRadians(spinnerYaw);
            double bob = io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorAnim.bobOffsetY(spinnerTick);
            for (Source source : sources) {
                if (source.spinner == null || !source.spinner.isValid() || source.position == null) continue;
                if (!arena.world.isChunkLoaded(source.position.getBlockX() >> 4, source.position.getBlockZ() >> 4)) continue;
                try {
                    source.spinner.setHeadPose(new EulerAngle(0, rad, 0));
                    Location base = new Location(source.position.getWorld(), source.position.getX(), HologramLayout.spinnerY(source.position.getY()) + bob, source.position.getZ());
                    source.spinner.teleport(base);
                } catch (Throwable ignored) {}
            }
        }, 2L, 2L);
    }

    void setFairSplitEnabled(boolean enabled) {
        this.fairSplitEnabled = enabled;
    }

    private void spawnDrop(Source source) {
        if (fairSplitEnabled && source.team >= 0 && (source.material == Material.IRON_INGOT || source.material == Material.GOLD_INGOT)
                && source.position != null && source.position.getWorld() != null) {
            List<org.bukkit.entity.Player> near = new ArrayList<>();
            for (org.bukkit.entity.Player pl : source.position.getWorld().getPlayers()) {
                if (!pl.isOnline() || pl.isDead() || pl.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
                io.recodex.bedwars.core.Match.Member mm = arena.match.member(pl.getUniqueId());
                if (mm != null && mm.team == source.team && mm.active() && pl.getLocation().distanceSquared(source.position) <= 6.25) {
                    near.add(pl);
                }
            }
            if (io.recodex.bedwars.platform.shop.ClassicMechanics.FairSplitPolicy.shouldSplit(true, near.size())) {
                splitCursor = io.recodex.bedwars.platform.shop.ClassicMechanics.FairSplitPolicy.nextRecipientIndex(splitCursor, near.size());
                org.bukkit.entity.Player chosen = near.get(splitCursor);
                Map<Integer, ItemStack> overflow = chosen.getInventory().addItem(new ItemStack(source.material, 1));
                if (overflow.isEmpty()) return;
            }
        }
        if (source.drop != null && source.drop.isValid()) {
            ItemStack stack = source.drop.getItemStack();
            if (stack.getAmount() < source.cap) {
                stack.setAmount(stack.getAmount() + 1);
                source.drop.setItemStack(stack);
            }
        } else {
            Location dropLoc = source.position;
            if (source.team >= 0 && (source.material == Material.IRON_INGOT || source.material == Material.GOLD_INGOT)) {
                double[] off = forgeDropOffset(Math.random(), Math.random());
                dropLoc = source.position.clone().add(off[0], 0.0, off[1]);
            }
            source.drop = source.position.getWorld().dropItem(dropLoc, new ItemStack(source.material));
            if (setPersistent != null) {
                try { setPersistent.invoke(source.drop, false); } catch (Throwable ignored) {}
            }
            trackedEntityIds.add(source.drop.getUniqueId());
            source.drop.setVelocity(new org.bukkit.util.Vector());
            source.drop.setPickupDelay(10);
        }
    }

    static double[] forgeDropOffset(double randX, double randZ) {
        return new double[]{(randX * 2.0 - 1.0) * 0.65, (randZ * 2.0 - 1.0) * 0.65};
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

    /** Idea 5: Gentle auto-collect pulls team base forge drops within ~2.2 blocks directly to the player. */
    boolean autoCollect(org.bukkit.entity.Player player, int team) {
        if (player == null || !player.isOnline()) return false;
        Location pLoc = player.getLocation();
        boolean collected = false;
        for (Source source : sources) {
            if (source.team != team || source.drop == null || !source.drop.isValid()) continue;
            if (source.position == null || !source.position.getWorld().equals(pLoc.getWorld())) continue;
            if (pLoc.distanceSquared(source.position) > 4.84) continue; // ~2.2 blocks
            ItemStack st = source.drop.getItemStack();
            if (st == null || st.getAmount() <= 0) continue;
            Map<Integer, ItemStack> left = player.getInventory().addItem(st.clone());
            if (left.isEmpty()) {
                source.drop.remove();
                source.drop = null;
                collected = true;
            } else {
                int rem = 0;
                for (ItemStack l : left.values()) rem += l.getAmount();
                if (rem < st.getAmount()) {
                    st.setAmount(rem);
                    source.drop.setItemStack(st);
                    collected = true;
                }
            }
        }
        return collected;
    }

    void clear() {
        if (spinnerTask != null) { spinnerTask.cancel(); spinnerTask = null; }
        for (Source source : sources) {
            if (source.drop != null) source.drop.remove();
            source.drop = null;
            if (source.spinner != null) source.spinner.remove();
            source.spinner = null;
            if (source.holoTop != null) source.holoTop.remove();
            source.holoTop = null;
            if (source.holoTier != null) source.holoTier.remove();
            source.holoTier = null;
            if (source.holoTimer != null) source.holoTimer.remove();
            source.holoTimer = null;
        }
        for (ArmorStand stand : holograms) if (stand != null && stand.isValid()) stand.remove();
        holograms.clear();
        if (!trackedEntityIds.isEmpty()) {
            Set<org.bukkit.World> worlds = new HashSet<>();
            for (Source source : sources) if (source.position != null && source.position.getWorld() != null) worlds.add(source.position.getWorld());
            for (org.bukkit.World w : worlds) {
                for (Entity e : w.getEntities()) if (trackedEntityIds.contains(e.getUniqueId())) e.remove();
            }
            trackedEntityIds.clear();
        }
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
        final double interval;
        double acc;
        final int cap;
        final int team;
        final String key;
        final String holoTitle;
        final Material baseBlock;
        Item drop;
        ArmorStand spinner;
        ArmorStand holoTop;
        ArmorStand holoTier;
        ArmorStand holoTimer;
        String lastTopText;
        String lastTimerText;

        Source(Location position, Material material, double interval, int cap, int team, String key, String holoTitle, Material baseBlock) {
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

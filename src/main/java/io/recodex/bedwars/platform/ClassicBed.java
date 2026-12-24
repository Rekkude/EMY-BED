package io.recodex.bedwars.platform;

import io.recodex.bedwars.platform.defense.SmartDefense.Facing;
import java.lang.reflect.Method;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

/** Real bed geometry for modern Bukkit, with no class linkage to BlockData on legacy servers. */
final class ClassicBed {
    final Block foot;
    final Block head;
    final Facing facing;
    private final Material type;

    ClassicBed(Block foot, Facing facing, Material type) {
        this.foot = foot;
        this.facing = facing;
        this.head = foot.getRelative(facing.dx, 0, facing.dz);
        this.type = type;
    }

    static boolean supported() {
        try {
            Bukkit.class.getMethod("createBlockData", String.class);
            return Material.matchMaterial("RED_BED") != null;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    static ClassicBed detect(Block selected) {
        if (!selected.getType().name().endsWith("_BED")) return null;
        try {
            Class<?> bed = Class.forName("org.bukkit.block.data.type.Bed");
            Object data = Block.class.getMethod("getBlockData").invoke(selected);
            Facing facing = Facing.valueOf(bed.getMethod("getFacing").invoke(data).toString());
            boolean head = "HEAD".equals(bed.getMethod("getPart").invoke(data).toString());
            ClassicBed pair = new ClassicBed(
                    head ? selected.getRelative(-facing.dx, 0, -facing.dz) : selected,
                    facing, selected.getType());
            return pair.matches() ? pair : null;
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            return null;
        }
    }

    boolean validSite(Arena arena) {
        for (Block block : new Block[]{foot, head}) {
            Location loc = block.getLocation();
            if (!arena.inside(loc) || !block.getRelative(0, -1, 0).getType().isSolid()) return false;
        }
        return true;
    }

    boolean matches() {
        return matches(foot, "FOOT") && matches(head, "HEAD");
    }

    private boolean matches(Block block, String part) {
        if (block.getType() != type) return false;
        try {
            Class<?> bed = Class.forName("org.bukkit.block.data.type.Bed");
            Object data = Block.class.getMethod("getBlockData").invoke(block);
            return facing.name().equals(bed.getMethod("getFacing").invoke(data).toString())
                    && part.equals(bed.getMethod("getPart").invoke(data).toString());
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    void remove() {
        try { if (!foot.getChunk().isLoaded()) foot.getChunk().load(); } catch (Throwable ignored) {}
        try { if (!head.getChunk().isLoaded()) head.getChunk().load(); } catch (Throwable ignored) {}
        foot.setType(Material.AIR, false);
        head.setType(Material.AIR, false);
    }

    boolean restore() {
        try { if (!foot.getChunk().isLoaded()) foot.getChunk().load(); } catch (Throwable ignored) {}
        try { if (!head.getChunk().isLoaded()) head.getChunk().load(); } catch (Throwable ignored) {}
        if (matches()) {
            pushClientUpdate();
            return false;
        }
        if (!restorable(foot, "FOOT") || !restorable(head, "HEAD")) {
            throw new IllegalStateException("Hay un bloque ajeno en el espacio de la cama");
        }
        try {
            Class<?> blockData = Class.forName("org.bukkit.block.data.BlockData");
            Method create = Bukkit.class.getMethod("createBlockData", String.class);
            Method set = Block.class.getMethod("setBlockData", blockData, boolean.class);
            String base = "minecraft:" + type.name().toLowerCase(Locale.ROOT)
                    + "[facing=" + facing.name().toLowerCase(Locale.ROOT) + ",part=";
            Object footData = create.invoke(null, base + "foot,occupied=false]");
            Object headData = create.invoke(null, base + "head,occupied=false]");
            set.invoke(foot, footData, false);
            set.invoke(head, headData, false);
            pushClientUpdate(footData, headData, blockData);
            return true;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("No se pudo restaurar la cama", e);
        }
    }

    private void pushClientUpdate() {
        try {
            Class<?> blockData = Class.forName("org.bukkit.block.data.BlockData");
            Method get = Block.class.getMethod("getBlockData");
            pushClientUpdate(get.invoke(foot), get.invoke(head), blockData);
        } catch (Throwable ignored) {}
    }

    private void pushClientUpdate(Object footData, Object headData, Class<?> blockDataClass) {
        if (foot.getWorld() == null) return;
        try {
            Method send = org.bukkit.entity.Player.class.getMethod("sendBlockChange", Location.class, blockDataClass);
            for (org.bukkit.entity.Player pl : foot.getWorld().getPlayers()) {
                if (!pl.isOnline()) continue;
                try { send.invoke(pl, foot.getLocation(), footData); } catch (Throwable ignored) {}
                try { send.invoke(pl, head.getLocation(), headData); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private boolean restorable(Block block, String part) {
        return block.getType() == Material.AIR || matches(block, part) || block.getType().name().endsWith("_BED");
    }

    String descriptor() {
        return type.name() + ":" + facing.name();
    }

    static ClassicBed parse(Location anchor, String descriptor) {
        String[] fields = descriptor.split(":", -1);
        if (anchor == null || fields.length != 2) throw new IllegalArgumentException("Cama invalida");
        Material type = Material.matchMaterial(fields[0]);
        if (type == null || !type.name().endsWith("_BED")) throw new IllegalArgumentException("Material de cama invalido");
        return new ClassicBed(anchor.getBlock(), Facing.valueOf(fields[1]), type);
    }
}

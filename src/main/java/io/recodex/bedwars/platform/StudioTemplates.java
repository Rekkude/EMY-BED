package io.recodex.bedwars.platform;

import io.recodex.bedwars.platform.studio.*;
import java.io.IOException;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/** Bounded, additive edits for decorative island blocks in unpublished arenas. */
final class StudioTemplates {
    private static final int MAX_EDIT = 512;
    private final TemplateRepository repository;
    private final Map<UUID, Edits> viewers = new HashMap<>();

    StudioTemplates(TemplateRepository repository) {
        this.repository = repository;
    }

    void release(UUID id) {
        viewers.remove(id);
    }

    List<String> ids() throws IOException {
        return repository.listIds();
    }

    String execute(Player player, Arena arena, EditorSession session, Vec3i cursor, String[] args)
            throws IOException {
        Edits edit = viewers.computeIfAbsent(player.getUniqueId(), ignored -> new Edits(session));
        if (edit.session != session) {
            edit = new Edits(session);
            viewers.put(player.getUniqueId(), edit);
        }
        switch (args[0]) {
            case "capture":
                if (args.length != 2) throw new IllegalArgumentException("Uso: capture <id>");
                edit.template = capture(arena, session.selection(), args[1]);
                edit.preview = null;
                return "Capturada: " + edit.template.blocks().size() + " bloques";
            case "save":
                requireTemplate(edit);
                repository.save(edit.template, false);
                return "Plantilla guardada: " + edit.template.id();
            case "load":
                if (args.length != 2) throw new IllegalArgumentException("Uso: load <id>");
                edit.template = repository.load(args[1]);
                edit.preview = null;
                return "Plantilla cargada: " + edit.template.id();
            case "preview":
                requireTemplate(edit);
                edit.preview = prepare(arena, edit.template, cursor);
                int particles = 0;
                for (Vec3i pos : edit.preview.keySet()) {
                    player.playEffect(location(arena, pos).add(.5, .5, .5), Effect.MOBSPAWNER_FLAMES, 0);
                    if (++particles == PreviewRenderer.MAX_POINTS_PER_TICK) break;
                }
                return "Vista previa: " + edit.preview.size() + " bloques en " + cursor;
            case "apply":
                if (edit.preview == null) throw new IllegalStateException("Genera primero la vista previa");
                change(arena, edit.preview, true);
                edit.last = edit.preview;
                edit.preview = null;
                return "Plantilla aplicada: " + edit.last.size() + " bloques";
            case "undo":
                if (edit.last == null) return "Nada que deshacer";
                change(arena, edit.last, false);
                edit.last = null;
                edit.preview = null;
                return "Aplicacion deshecha";
            default:
                throw new IllegalArgumentException("Accion de plantilla desconocida");
        }
    }

    private static void requireTemplate(Edits edit) {
        if (edit.template == null) throw new IllegalStateException("Captura o carga una plantilla primero");
    }

    private static IslandTemplate capture(Arena arena, RegionSelection region, String id) {
        if (!region.complete() || region.volume() > MAX_EDIT) {
            throw new IllegalArgumentException("Seleccion incompleta o mayor a " + MAX_EDIT + " celdas");
        }
        Vec3i lo = region.min(), hi = region.max();
        Map<Vec3i, String> palette = new LinkedHashMap<>();
        for (int x = lo.x; x <= hi.x; x++) {
            for (int y = lo.y; y <= hi.y; y++) {
                for (int z = lo.z; z <= hi.z; z++) {
                    Vec3i pos = new Vec3i(x, y, z);
                    Location loc = location(arena, pos);
                    if (!arena.inside(loc)) throw new IllegalArgumentException("Seleccion fuera de la arena");
                    Block block = loc.getBlock();
                    if (block.isEmpty()) continue;
                    if (!decorative(block.getType()) || !defaultBlockData(block)) {
                        throw new IllegalArgumentException("Material o estado no compatible en " + pos);
                    }
                    palette.put(new Vec3i(x - lo.x, y - lo.y, z - lo.z), block.getType().name());
                }
            }
        }
        if (palette.isEmpty()) throw new IllegalArgumentException("La seleccion esta vacia");
        return new IslandTemplate(id, "default", palette, null, null, null, null, null);
    }

    private static boolean defaultBlockData(Block block) {
        try {
            Object current = Block.class.getMethod("getBlockData").invoke(block);
            Object defaults = Material.class.getMethod("createBlockData").invoke(block.getType());
            return current.equals(defaults);
        } catch (NoSuchMethodException legacy) {
            try{return ((Number)Block.class.getMethod("getData").invoke(block)).intValue()==0;}
            catch(ReflectiveOperationException e){return false;}
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static boolean decorative(Material material) {
        switch (material.name()) {
            case "STONE": case "COBBLESTONE": case "SANDSTONE": case "STONE_BRICKS":
            case "SMOOTH_BRICK": case "QUARTZ_BLOCK": case "PRISMARINE": case "GLOWSTONE":
            case "SEA_LANTERN": case "WHITE_WOOL": case "WOOL":
                return true;
            default:
                return false;
        }
    }

    private static Map<Vec3i, Material> prepare(Arena arena, IslandTemplate template, Vec3i cursor) {
        if (template.blocks().isEmpty() || template.blocks().size() > MAX_EDIT) {
            throw new IllegalArgumentException("La plantilla debe tener entre 1 y " + MAX_EDIT + " bloques");
        }
        if (template.spawn()!=null || template.anchor()!=null || template.generator()!=null
                || template.alternateSocket()!=null || template.shop()!=null) {
            throw new IllegalArgumentException("Las plantillas decorativas no aplican marcadores");
        }
        Map<Vec3i, Material> changes = new LinkedHashMap<>();
        for (Map.Entry<Vec3i,String> entry : template.placeAt(cursor).entrySet()) {
            Material material = Material.matchMaterial(entry.getValue());
            if (material == null || !decorative(material)) {
                throw new IllegalArgumentException("Material no compatible: " + entry.getValue());
            }
            changes.put(entry.getKey(), material);
        }
        check(arena, changes, true);
        return changes;
    }

    private static void check(Arena arena, Map<Vec3i, Material> changes, boolean apply) {
        for (Map.Entry<Vec3i,Material> entry : changes.entrySet()) {
            Location loc = location(arena, entry.getKey());
            Arena.Cell cell = new Arena.Cell(loc);
            if (!arena.inside(loc) || arena.bedSpace(cell) || arena.geometry!=null && arena.geometry.reserved(cell)
                    || marker(arena, cell)) {
                throw new IllegalArgumentException("Posicion reservada o fuera de la arena: " + entry.getKey());
            }
            Block block = loc.getBlock();
            if (apply ? block.getType() != Material.AIR : block.getType() != entry.getValue()) {
                throw new IllegalStateException("Conflicto de bloques en " + entry.getKey());
            }
            if (apply && !arena.world.getNearbyEntities(loc.add(.5,.5,.5),.5,.5,.5).isEmpty()) {
                throw new IllegalStateException("Hay una entidad en " + entry.getKey());
            }
        }
    }

    private static boolean marker(Arena arena, Arena.Cell cell) {
        if (matches(arena.relay, cell)) return true;
        for (int team=0; team<arena.spawn.length; team++) {
            if (matches(arena.spawn[team],cell)||matches(arena.anchor[team],cell)
                    ||matches(arena.generator[team],cell)||matches(arena.diamonds[team],cell)) return true;
        }
        return false;
    }

    private static boolean matches(Location loc, Arena.Cell cell) {
        if (loc==null) return false;
        return new Arena.Cell(loc).equals(cell)||new Arena.Cell(loc.clone().add(0,1,0)).equals(cell);
    }

    private static void change(Arena arena, Map<Vec3i, Material> changes, boolean apply) {
        check(arena, changes, apply);
        List<Map.Entry<Vec3i,Material>> done = new ArrayList<>();
        try {
            for (Map.Entry<Vec3i,Material> entry : changes.entrySet()) {
                location(arena, entry.getKey()).getBlock().setType(apply?entry.getValue():Material.AIR, false);
                done.add(entry);
            }
        } catch (RuntimeException error) {
            for (Map.Entry<Vec3i,Material> entry : done) {
                location(arena, entry.getKey()).getBlock().setType(apply?Material.AIR:entry.getValue(), false);
            }
            throw error;
        }
    }

    private static Location location(Arena arena, Vec3i pos) {
        return new Location(arena.world, pos.x, pos.y, pos.z);
    }

    private static final class Edits {
        final EditorSession session;
        IslandTemplate template;
        Map<Vec3i, Material> preview, last;

        Edits(EditorSession session) { this.session = session; }
    }
}

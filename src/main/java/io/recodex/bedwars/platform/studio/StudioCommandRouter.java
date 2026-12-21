package io.recodex.bedwars.platform.studio;

import java.io.IOException;
import java.util.*;

/**
 * Server-independent command router for Arena Studio Interactive subcommands.
 * Keeps RecodexPlugin.java thin and enables deterministic unit testing.
 */
public final class StudioCommandRouter {
    private final EditorSession.Registry registry;
    private final TemplateRepository repository;

    public StudioCommandRouter(EditorSession.Registry registry, TemplateRepository repository) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    /**
     * Execute a Studio Interactive subcommand for {@code actor} at {@code actorBlock}.
     * Returns a concise status message for display to the administrator.
     */
    public String dispatch(UUID actor, Vec3i actorBlock, String[] args) {
        if (args == null || args.length == 0) {
            return "Subcomandos: session <arena> | pos1 | pos2 | selection | templates | undo | redo | release | worldedit";
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "session": {
                if (args.length < 2) return "Uso: session <arenaId>";
                EditorSession s = registry.acquire(actor, args[1].toLowerCase(Locale.ROOT));
                return "Sesion activa en arena '" + s.arenaId() + "' (bloqueo exclusivo adquirido)";
            }
            case "pos1": {
                EditorSession s = requireSession(actor);
                s.setPos1(Objects.requireNonNull(actorBlock, "actorBlock"));
                return "pos1=" + actorBlock + " | " + s.selection().describe();
            }
            case "pos2": {
                EditorSession s = requireSession(actor);
                s.setPos2(Objects.requireNonNull(actorBlock, "actorBlock"));
                return "pos2=" + actorBlock + " | " + s.selection().describe();
            }
            case "selection": {
                EditorSession s = requireSession(actor);
                if (!s.selection().complete()) return "Seleccion incompleta: " + s.selection().describe();
                List<Vec3i> wire = PreviewRenderer.wireframePoints(s.selection(), PreviewRenderer.MAX_POINTS_PER_TICK);
                return s.selection().describe() + " | limite=" + (s.selection().withinLimit() ? "OK" : "EXCEDIDO")
                        + " | preview=" + wire.size() + " pts";
            }
            case "templates": {
                try {
                    List<String> ids = repository.listIds();
                    return ids.isEmpty() ? "Sin plantillas guardadas (.rxtpl)" : "Plantillas: " + String.join(", ", ids);
                } catch (IOException e) {
                    return "Error al listar plantillas: " + e.getMessage();
                }
            }
            case "undo": {
                EditorSession s = requireSession(actor);
                if (s.history() == null || !s.history().canUndo()) return "Nada que deshacer";
                s.history().undo();
                return "Undo aplicado (pendientes undo=" + s.history().undoSize() + ", redo=" + s.history().redoSize() + ")";
            }
            case "redo": {
                EditorSession s = requireSession(actor);
                if (s.history() == null || !s.history().canRedo()) return "Nada que rehacer";
                s.history().redo();
                return "Redo aplicado (pendientes undo=" + s.history().undoSize() + ", redo=" + s.history().redoSize() + ")";
            }
            case "release": {
                registry.release(actor);
                return "Sesion de edicion liberada";
            }
            case "worldedit": {
                return WorldEditAdapter.statusDescription();
            }
            default:
                return "Subcomando Studio desconocido: " + sub;
        }
    }

    private EditorSession requireSession(UUID actor) {
        EditorSession s = registry.get(actor);
        if (s == null) {
            throw new IllegalStateException("Inicia una sesion primero con: session <arenaId>");
        }
        return s;
    }
}

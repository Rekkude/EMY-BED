package io.recodex.bedwars.platform.studio;

/**
 * Optional capability adapter for WorldEdit / FastAsyncWorldEdit.
 * Uses pure class-existence reflection so WorldEdit is never required at runtime.
 */
public final class WorldEditAdapter {
    private static final String[] PROBE_CLASSES = {
            "com.sk89q.worldedit.WorldEdit",
            "com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats"
    };

    private WorldEditAdapter() {}

    public static boolean isAvailable() {
        for (String cls : PROBE_CLASSES) {
            try {
                Class.forName(cls, false, WorldEditAdapter.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                return false;
            }
        }
        return true;
    }

    public static String statusDescription() {
        return isAvailable()
                ? "WorldEdit API detectada (importador schematic habilitado como adaptador opcional)"
                : "WorldEdit no detectado (usando formato nativo .rxtpl sin dependencias obligatorias)";
    }
}

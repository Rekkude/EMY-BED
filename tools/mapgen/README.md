# EMY-BED `tools/mapgen/` — Pipeline Modular de Mapas

Generador reutilizable en Python para diseñar, previsualizar y exportar arenas de **EMY-BED** sin recompilar el plugin por cada ajuste de bloques.

## Requisitos detectados / usados
- Python 3.12 (`C:\RECODEX\03_TOOLS\python\python.exe`)
- `pillow` (renders PNG de 4 vistas)
- `numpy`
- `nbtlib` (exportación real Sponge Schematic v2 `.schem` compatible con FAWE / WorldEdit / Axiom / Litematica)

## Estructura
- `core/voxel.py` — modelo de voxels con rotación exacta `90° / 180° / 270°` (incluye `facing`, `axis` y conexiones direccionales).
- `core/compat.py` — tabla `1.21.4 → 1.8.8` (`stripped_bamboo_block → sandstone`, `end_rod → sea_lantern`, `chain → iron_fence`, etc.).
- `core/exporters.py` — exportador nativo `.txt` para `/bed studio` + exportador `.schem` v2 (DataVersion `4189`).
- `core/renderer.py` — genera las 4 vistas PNG (`01_planta_y64.png`, `02_corte_lateral.png`, `03_iso_arena.png`, `04_iso_base_*.png`).
- `maps/backrooms_4t/modules.py` — los 3 módulos independientes: `build_mid_quadrant()`, `build_team_base()`, `build_diamond_island()`.
- `maps/backrooms_4t/build.py` — ensambla las 9 islas, valida reglas BedWars, exporta `.txt`/`.schem`/`arena.yml`/`metadata.json` y genera las 4 vistas PNG.
- `render_preview.py` — CLI para previsualizar cualquier `construccion.txt`.
- `import_module.py` — normaliza un `.txt` editado manualmente en Axiom/Litematica/FAWE.

## Uso rápido
```powershell
& "C:\RECODEX\03_TOOLS\python\python.exe" tools\mapgen\maps\backrooms_4t\build.py
& "C:\RECODEX\03_TOOLS\python\python.exe" tools\mapgen\render_preview.py tools\mapgen\out\backrooms_4t\construccion.txt
```

## Cómo crear el siguiente mapa (ej. `El Laberinto del Claro`)
1. Crea `tools/mapgen/maps/laberinto_claro/modules.py` con `build_mid_quadrant()`, `build_team_base(team_color, bed_mat, wool_mat)` y `build_diamond_island()`.
2. Copia `maps/backrooms_4t/build.py` y ajusta coordenadas, `biome`, `TEAM_SPECS` y colores.
3. Ejecuta el script, **revisa los 4 PNG** en `out/laberinto_claro/previews/` antes de tocar el servidor.
4. Copia `out/laberinto_claro/{arena.yml,construccion.txt,metadata.json}` a `plugins/RECODEX_BedWars/blueprints/laberinto_claro/` y ejecuta:
   ```
   /bed studio rebuild laberinto_claro --dry-run --json
   /bed studio rebuild laberinto_claro --json
   ```

## Flujo opcional manual (Axiom / Litematica / FAWE / Chunky)
- Los 3 módulos individuales están en `tools/mapgen/out/modulos/*.schem` (y `.txt`) listos para abrir o retocar en **Axiom** o proyectar con **Litematica**.
- Si instalas **FastAsyncWorldEdit (FAWE)** en Purpur `1.21.4`, copia `out/backrooms_4t/backrooms_4t.schem` a `plugins/FastAsyncWorldEdit/schematics/`.
- Si instalas **Chunky** en el PC, apunta la escena al mundo guardado `rx_backrooms_4t` para tirar un render con path-tracing.

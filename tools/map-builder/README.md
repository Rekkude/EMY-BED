# EMY-BED Map Builder — `hex_citadel_6`

Generador reproducible del mapa BedWars hexagonal de 6 equipos (`CLASSIC` SOLO: `teams: 6`, `capacity: 1`, `physical-economy: true`).

## Archivos

- `palette_188.py` — Lista blanca estricta de bloques compatibles entre Java `1.8.8` y `1.21.4` (y Geyser/Bedrock).
- `anvil_writer.py` — Escritor puro Python + `nbtlib` para:
  - Mundos Anvil `1.21.4` (`DataVersion: 4189`): `level.dat` + `region/r.*.mca`.
  - Esquemas Sponge Schematic v2 (`.schem`) compatibles con FAWE / WorldEdit.
- `build_hex_citadel_6.py` — Generador geométrico simétrico (`60°`) de:
  - **Mid** (`0, 120, 0`): ciudadela abierta sin techo (cámara diagonal `mid_overview` a `pitch ≈ 29.9°`), altar de esmeralda (`relay`).
  - **6 Islas de Diamante** (`R=32`, ejes `30°, 90°, 150°, 210°, 270°, 330°`).
  - **6 Islas de Equipo** (`R=54`, ejes `0°, 60°, 120°, 180°, 240°, 300°`):
    - `0` Rojo, `1` Azul, `2` Verde, `3` Amarillo, `4` Aqua, `5` Blanco (coincide con `ExperienceService.teamName`).
    - Cama `RED_BED:<FACING>` orientada hacia Mid, `5×5` despejado alrededor.
    - Forja base (`iron_block`/`gold_block`) en `spawn` / `generator`.
    - Plataformas planas despejadas para `TIENDA` (`spawn + (+3,0,0)`) y `MEJORAS` (`spawn + (-3,0,0)`).
    - Bastión trasero decorativo y cofres apartados de la línea visual.
  - **PRELOBBY** flotante en `(0, 168, 0)` fuera de las cámaras.

## Uso

```powershell
C:\RECODEX\03_TOOLS\python\python.exe tools\map-builder\build_hex_citadel_6.py `
  --out tools\map-builder\out `
  --template-level-dat <ruta_a_un_rx_void\level.dat>
```

## Instalación en servidor (`EMY-BED-LOCAL-SERVER`)

1. Copiar `out\rx_hex_citadel_6\` a `<server>\rx_hex_citadel_6\`.
2. Copiar `out\hex_citadel_6.yml` a `<server>\plugins\RECODEX_BedWars\arenas\hex_citadel_6.yml`.
3. Reiniciar el servidor (sin modificar `demo_classic`, `test_arena_v2`, `demo_blitz` ni `demo_fracture`).

## Importación alternativa por `.schem` (FAWE / WorldEdit)

Con WorldEdit/FAWE instalado:
```
//schem load hex_citadel_6
//paste -a
```
*(El origen del `.schem` es `(0, 120, 0)`.)*

## Comandos de prueba en el juego

- `/bed join hex_citadel_6`
- `/bed start`
- `/cam list`
- `/cam preview`

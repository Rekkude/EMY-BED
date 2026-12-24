# EMY-BED — Compatibilidad de Versiones (`1.8.8` ↔ `1.21.4+`)

Arquitectura oficial: **JARs independientes por versión** generados desde un único código fuente, con **100 % de automatización por defecto** (sin comandos admin obligatorios para activar PvP `1.8`, contención de `PRELOBBY`, camas o protección anti-bloqueo de generadores).

## 1. Qué JAR usar

| Artefacto | Servidor destino | `api-version` | Bytecode | Estado |
|---|---|---|---|---|
| `EMY-BED-0.3.0-preview-dev-MC-1.8.8.jar` | Spigot / Paper `1.8.8` | Ninguna (legacy) | Java 8 (`major version: 52`) | Recomendado para `1.8.8` dedicado |
| `EMY-BED-0.3.0-preview-dev-MC-1.21.4.jar` | Purpur / Paper `1.21.4` | `'1.21'` | Java 21 / compatible | Recomendado para `1.21.4` dedicado |
| `EMY-BED-UNIVERSAL.jar` | Pruebas mixtas `1.8.8` → `1.21.4+` | `'1.13'` (inyectado) | Java 8 (`major version: 52`) | **Opcional** (build derivada de `MC-1.8.8.jar`) |

> **Regla de despliegue:** no colocar dos JARs `EMY-BED-*.jar` simultáneamente en `plugins/`.

## 2. Esquema portable de carpetas (`plugins/RECODEX_BedWars/`)

Todos los JARs comparten el mismo esquema de datos:
- `config.yml`: presets `pvp.preset: bedwars_classic`, `protection.generator-no-build.*` (`radius: 1`, `height: 3`), `classic.*`, `modes.blitz.*`, `cameras.intro.*`.
- `arenas/*.yml`: `schema: 1`, `teams`, `capacity`, `radius`, `floor`, `mode`, `published`, `relay` (Esmeralda/Mid), `team.<i >.spawn|anchor|generator|diamonds`.
- Cofres (`ENDER_CHEST` / `CHEST`), tiendas/mejoras, `Waystones` y `PRELOBBY`: mismos nombres lógicos en `1.8.8` y `1.21.4`.
- Los mapas creados con `tools/map-builder/` pasan por la lista blanca estricta `palette_188.py` (solo bloques idénticos en `1.8.8` y `1.21.4`).

## 3. Limitaciones reales y soluciones exactas

| Área | Limitación real | Solución implementada en EMY-BED |
|---|---|---|
| **Chunks de mundos** | Los mundos Anvil `1.21.4` **no** son retrocompatibles con `1.8.8`. | Regenerar o importar mapas desde `.schem` / `tools/map-builder/` con `palette_188.py` para cada línea de versión. |
| **Plugins externos** | `Geyser`, `Floodgate`, `FAWE` y `ViaVersion` modernos requieren servidores modernos (`1.19+` / Java `21+`). | Usar sus builds compatibles con la versión de servidor elegida; EMY-BED no exige ninguno como dependencia obligatoria (`softdepend: [floodgate]`). |
| **Camas** | En `1.8.8` las camas usan `BED_BLOCK` + `HEAD`/`FOOT` legacy; en `1.13+`/`1.21.4` usan `*_BED` + `BlockData`. | `ClassicBed` aísla `BlockData` y `sendBlockChange` por reflexión; cero enlace duro a clases `1.13+` en `MC-1.8.8.jar`. |
| **PvP (`1.8` vs `1.9+`)** | `1.9+` introduce cooldown (`attack-speed`) y *sweep attack*. | Preset `bedwars_classic` activo automáticamente por defecto: `attack-speed: 20.0` al entrar/reaparecer, restauración a `4.0` al salir/`onDisable()`, cancelación de `SWEEP_ATTACK` por nombre de causa en `LIVE` y `PvpKnockbackPolicy` compartido en ambos JARs. |
| **`PRELOBBY`** | Riesgo de caída o fuga antes de iniciar la partida. | `PrelobbyBounds` (`radius: 18`, `drop: 3`, `rise: 10`), daño cancelado en `WAITING`/`COUNTDOWN` y barreras físicas opcionales en el constructor de mapas. |
| **Generadores** | Jugadores encerrando drops con bloques/agua/lava. | `GeneratorNoBuild` activo automáticamente (`radius: 1`, `height: 3`) bloqueando `BlockPlaceEvent`, `PlayerBucketEmptyEvent` y pistones en generadores de Isla, Diamante y Esmeralda con aviso ActionBar con cooldown (`1.5 s`). |

## 4. Estado real de verificación

| Verificación | `MC-1.21.4.jar` | `MC-1.8.8.jar` |
|---|---|---|
| **Compilación + integridad JAR** | `PASS` | `PASS` |
| **Bytecode `major version: 52` (`javap -v`)** | N/A | `PASS` (`210/210`, `BAD=0`) |
| **Tests unitarios (`20/20` suites)** | `PASS` | `PASS` (misma suite core/plataforma) |
| **Arranque y carga de 5 arenas en vivo** | **Verificado en Purpur `1.21.4-2416` (`127.0.0.1:25566`)** | **Pendiente de servidor/JRE `8` local** (no certificado en runtime) |

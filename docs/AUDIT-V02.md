# Auditoría técnica — FRACTURE v0.2.0-alpha

- **Fecha:** 2026-12-20
- **Agente:** Antigravity
- **SHA auditado:** `d67674ed3dd3fc8f19f3429ce8dc9f044d2cd040` (`v0.2.0-alpha`) / gobernanza `5910560`
- **Entorno local:** Java `21.0.13.1` (Temurin), Python `3.12.8` (`C:\RECODEX\03_TOOLS\python`), Windows.

## Resultados reales ejecutados en esta sesión
| Prueba | Comando | Resultado real |
| --- | --- | --- |
| CoreTest (NEXO) | `java -cp build\test-classes io.recodex.bedwars.CoreTest` | **PASS** — 69 assertions; 1000 match lifecycles (`p50 0.002 ms`, `p95 0.013 ms`, `p99 0.019 ms`, core-only sin Bukkit) |
| FractureTest | `java -cp build\test-classes io.recodex.bedwars.core.FractureTest` | **PASS** — 463 assertions; 12 card pool; deterministic drafts; 3 phases; atomic owner & fallback |
| `test_arena_pack.py` (directo) | `python tools/test_arena_pack.py` | **FAIL** en Python embebible Windows (`ModuleNotFoundError: No module named 'arena_pack'`) |
| `test_arena_pack.py` (con `tools` en `sys.path`) | `python -c "import sys,runpy; sys.path.insert(0,'tools'); runpy.run_path('tools/test_arena_pack.py',run_name='__main__')"` | **PASS** — 6 tests en `0.107s` |
| Compilación Spigot API 1.21.4 | `python tools/build.py --version 1.21.4` | **Detenida** en el paso previo `test_arena_pack.py` por el `sys.path` del Python embebible |

> No se arrancó un servidor Purpur/Paper ni clientes Java/Bedrock en esta sesión. La evidencia histórica de Purpur 1.21.4 vive en [docs/evidence/QA-EVIDENCE.txt](evidence/QA-EVIDENCE.txt) y [docs/QA-V02.md](QA-V02.md).

## Hallazgos de código (con ubicación exacta)

### 1. Medio — `Journal.record()` realiza flush síncrono por bloque
- **Ubicación:** `src/main/java/io/recodex/bedwars/platform/Journal.java` (L9-L10)
- **Impacto:** cada `BlockPlaceEvent` llama a `flush()` en el hilo principal del servidor. Bajo construcción rápida en varias arenas puede elevar el MSPT.
- **Acción recomendada (Codex / `core-hardening`):** cola acotada con flush por lote o presupuesto de E/S sin perder la invariante de recuperación.

### 2. Medio — `a.placed` no descuenta bloques rotos por jugadores
- **Ubicación:** `src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java` (L293)
- **Impacto:** al romper lana colocada por un jugador se restaura a `AIR` y se elimina de `a.temporary`, pero **no** de `a.placed`. El conjunto crece de forma monótona hasta el final de la partida y puede agotar `maxPlaced` prematuramente.
- **Acción recomendada (Codex):** limpiar `a.placed` o separar registro de bloques activos vs. journal histórico.

### 3. Medio — Sin reconexión en vivo tras desconexión
- **Ubicación:** `src/main/java/io/recodex/bedwars/core/Match.java` (L79-L84)
- **Impacto:** `leave()` marca `forfeited=true`, `alive=false` y destruye el núcleo si era el último miembro del equipo. No existe ventana de reconexión temporal.
- **Acción recomendada (Codex):** diseñar estado `DISCONNECTED` con ventana de reconexión configurable y timeout que mantenga los fallbacks de `LivingCore`.

### 4. Bajo-Medio — `tools/test_arena_pack.py` falla en Python embebible Windows
- **Ubicación:** `tools/test_arena_pack.py` (L3)
- **Impacto:** `from arena_pack import ...` falla cuando `python312._pth` restringe `sys.path`, rompiendo `tools/build.py` antes de llegar a compilar JARs.
- **Acción recomendada:** añadir `sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))` o importar como paquete.

### 5. Bajo-Medio — Limitaciones de Arena Studio 1.0
- **Ubicación:** `src/main/java/io/recodex/bedwars/platform/Studio.java` y `Arena.java`
- **Impacto:** sin plantillas de isla, duplicación, rotación/espejo, historial undo/redo, dry-run preview ni validación de simetría radial/equilibrio. `FRACTURE` está fijado a 2 equipos y coordenadas constantes.
- **Acción en curso (Antigravity):** primer corte modular desacoplado en `platform/studio/**`.

### 6. Bajo — Inconsistencia de texto en `/rx studio options`
- **Ubicación:** `src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java` (L145 vs L161)
- **Impacto:** el mensaje de uso omite `FRACTURE` aunque el autocompletado sí lo sugiere.

### 7. Notas positivas (controles verificados en código)
- **Anticheat / CPS en núcleos:** `LivingCore.hit()` aplica lockout de 2 s (`time - lastHit < 2`).
- **Power Draft determinista y anti-replay:** `PowerDraft.choose()` deja tombstone vacío (`Collections.emptyList()`).
- **Seguridad de mundos y snapshots:** `Studio.open()` bloquea symlinks; `Sessions.capture()` usa `.tmp` + `ATOMIC_MOVE`; `Arena.load()` valida rangos y `Double.isFinite`.
- **Seguridad de hilos Floodgate:** `FloodgatePresenter` reenvía el índice elegido al hilo principal con `Bukkit.getScheduler().runTask`.
- **Scheduler único y reset acotado:** una sola tarea de simulación (20 ticks) y `resetSlice()` presupuestado a 256 bloques / 2 ms.

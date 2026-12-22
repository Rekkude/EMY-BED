# Entrega entre agentes — EMY-BED (FRACTURE)

1. El agente saliente publica en el Issue el estado de cada criterio, SHA base y SHA entregado, rama, PR, rutas reservadas, comandos ejecutados, evidencia, fallos, limitaciones y siguiente acción concreta.
2. Si existen cambios sin commit, registra su ubicación y a quién pertenecen. El responsable acuerda cómo transferirlos y verifica que sigan disponibles antes de liberar el worktree.
3. El agente entrante confirma en el Issue que puede leer las referencias y repetir las comprobaciones documentadas. Compara las reservas activas, registra su propio alcance y crea su worktree desde el SHA acordado.
4. La transferencia se cierra cuando el entrante acepta la tarea en el Issue y el saliente libera las rutas acordadas. El Issue enlaza el PR y las evidencias. `docs/PROJECT_STATE.md` resume el avance verificable y enlaza los Issues.

## Registro de entrega — Fase 0 (Recuperación y publicación)
- **Agente que ejecutó**: Antigravity
- **Origen de recuperación**: Rama `transfer/emy-bed-fracture-v0.2` de `Rekkude/RECODEX-PIANO` (`handoff/EMY-BED/RECODEX-BEDWARS-v0.2-checkpoint.bundle`). **No se fusionó ni modificó `RECODEX-PIANO`.**
- **SHA-256 verificado del bundle**: `bcfd318b943f48406a5936f84dff5a56dd07337dd6521fa54809b944f495b52e`
- **Verificaciones Git**: `git bundle verify` OK, `git fsck --full` sin errores.
- **Tags preservados**: `checkpoint-v0.1-alpha` (`3c53fd3887e9b7afdc01e6f8507cb4c2b30e7ee7`), `v0.2.0-alpha` (`d67674ed3dd3fc8f19f3429ce8dc9f044d2cd040`).
- **Rutas reservadas para Antigravity (`antigravity/v0.3-arena-studio`)**:
  - `src/main/java/io/recodex/bedwars/platform/studio/**` (nuevo paquete modular de Arena Studio 2.0)
  - `src/main/java/io/recodex/bedwars/platform/Studio.java` (solo integración incremental y comandos Studio)
  - `src/test/java/io/recodex/bedwars/studio/**`
  - `docs/AUDIT-V02.md`
  - `docs/CINEMATIC-ENGINE-DESIGN.md`
- **Rutas reservadas para Codex (`codex/v0.3-core-hardening`)**:
  - `src/main/java/io/recodex/bedwars/core/**`
  - `src/main/java/io/recodex/bedwars/platform/Journal.java`
  - `src/main/java/io/recodex/bedwars/platform/Sessions.java`
  - `src/main/java/io/recodex/bedwars/platform/Results.java`
  - `tools/qa/**`

## Registro de entrega — Auditoría v0.2 y Arena Studio 2.0 (corte 1)
- **Agente saliente**: Antigravity
- **Rama**: `antigravity/v0.3-arena-studio` (Issue #2)
- **SHA base**: `5910560`
- **Entregables**:
  - [docs/AUDIT-V02.md](AUDIT-V02.md) — auditoría real de `v0.2.0-alpha` con hallazgos en `Journal`, `RecodexPlugin`, `Match`, `Studio` y `tools/test_arena_pack.py`.
  - [docs/CINEMATIC-ENGINE-DESIGN.md](CINEMATIC-ENGINE-DESIGN.md) — diseño conceptual MIT-clean del futuro Cinematic Engine (sin copiar código privado de `EMY-Waystones`).
  - `src/main/java/io/recodex/bedwars/platform/studio/**` (`Vec3i`, `IslandTemplate`, `ArenaBlueprint`, `ArenaValidator`, `EditHistory`, `StudioPreview`).
  - `src/test/java/io/recodex/bedwars/studio/ArenaStudio2Test.java` (37 assertions).
  - Fix de `sys.path` en `tools/test_arena_pack.py` y ejecución automática de `ArenaStudio2Test` en `tools/build.py`.
- **Verificación ejecutada** (`python tools/build.py --version 1.21.4`):
  - `CoreTest`: PASS 69 assertions; 1000 match lifecycles (`p50 0.001 ms`, `p95 0.013 ms`, `p99 0.021 ms`, core-only sin Bukkit).
  - `test_arena_pack.py`: PASS 6 tests en `0.099s`.
  - `FractureTest`: PASS 463 assertions.
  - `ArenaStudio2Test`: PASS 37 assertions.
  - Build Spigot `1.21.4`: COMPILE PASS; JAR integrity PASS (`95320 bytes`, Java 8 bytecode).
- **Siguiente acción para Codex**: revisar el PR de `antigravity/v0.3-arena-studio`, y priorizar en `codex/v0.3-core-hardening` (Issue #1) los hallazgos #1 (`Journal.record()`), #2 (`a.placed` en `blockBreak`) y #3 (reconexión en `Match.leave()`).

## Registro de entrega — Arena Studio Interactive (corte modular)
- **Agente saliente**: Antigravity
- **Rama**: `antigravity/v0.3-studio-interactive` (Issue #5)
- **SHA base**: `a5a2010` (`main` tras merge de PR #4)
- **Entregables**:
  - `RegionSelection.java`, `EditorSession.java` (con `SessionRegistry` y bloqueo por arena), `TemplateRepository.java` (`.rxtpl` fail-closed y escritura atómica), `PreviewRenderer.java` (presupuesto `128` puntos/tick), `WorldEditAdapter.java` (detección opcional por reflexión) y `StudioCommandRouter.java`.
  - `src/test/java/io/recodex/bedwars/studio/StudioInteractiveTest.java` (33 assertions).
  - `tools/build.py` ejecuta automáticamente `StudioInteractiveTest`.
- **Verificación ejecutada** (`python tools/dev_lab.py --version 1.21.4 --offline`):
  - `CoreTest`: PASS 69 assertions (`p50 0.002 ms`, `p95 0.014 ms`, `p99 0.026 ms`).
  - `test_arena_pack.py`: PASS 6 tests en `0.129s`.
  - `FractureTest`: PASS 463 assertions.
  - `ArenaStudio2Test`: PASS 37 assertions.
  - `ArenaSecurityFuzzTest`: PASS 32 assertions.
  - `StudioInteractiveTest`: PASS 33 assertions.
  - Build Spigot `1.21.4`: COMPILE PASS; JAR integrity PASS (`111927 bytes`).
- **Pendiente (requiere coordinación y servidor Purpur/Paper real)**: conectar `StudioCommandRouter` desde `RecodexPlugin.java` / `Studio.java` y ejecutar pruebas in-game de captura/aplicación incremental/undo-redo/publicación y profiling MSPT.

## Entrega definitiva de Antigravity a Codex
- **Fecha:** 2026-12-21
- **Agente saliente:** Antigravity
- **Rama actual:** `antigravity/v0.3-playable-integration` (PR #12 **abierto, NO fusionado**, sin release publicada)
- **Último commit de código:** `b946edc` (`feat(hud): replace raw sidebar builder in RecodexPlugin with ExperienceService and HudDirector differential updates`)
- **PRs integrados en `main`:** #4 (`a5a2010`), #6 (`cb36200`), #8 (`3841941`), #9 (`d54f9e4`), #11 (`a2bf122`).
- **Verificación real más reciente** (`python tools/dev_lab.py --version 1.21.4 --offline`):
  - **11/11 suites PASS**: `CoreTest` (69), `test_arena_pack.py` (6/6), `FractureTest` (463), `ArenaStudio2Test` (37), `ArenaSecurityFuzzTest` (32), `StudioInteractiveTest` (107), `HudEngineTest` (19), `LensEngineTest` (94), `SmartDefenseTest` (18), `SoundEngineTest` (8), `ExperienceServiceTest` (14).
  - Build Spigot `1.21.4`: **PASS** (`137495 bytes`, bytecode Java 8).
- **Herramientas y estado del laboratorio local:**
  - Disponibles: `Temurin JDK 21.0.13.1+2`, `Python 3.12.8`, `Node.js v26.14.0`, `Git 2.56.1`, `gh 2.106.1`, `SKLauncher` (`%APPDATA%\.sklauncher\sklauncher-fx.jar`).
  - **No disponibles localmente en esta sesión:** JARs de Purpur/Paper/Spigot, WorldEdit/FAWE, spark, Geyser/Floodgate, ViaVersion ni Mineflayer.
- **Pendientes para Codex:**
  1. Revisión cruzada e integración de PR #12.
  2. Hallazgos de `docs/AUDIT-V02.md` (`Journal.record()` flush síncrono, ventana de reconexión en `Match.leave()`).
  3. Camas reales de 2 bloques con detección automática de orientación (`head`/`foot`) y generadores físicos (hierro, oro, diamantes, esmeraldas) en `CLASSIC`.
  4. Prueba jugable completa en servidor Purpur/Paper aislado + clientes automatizados y cliente gráfico SKLauncher.
- **Liberación de rutas:** Antigravity **libera explícitamente todas sus rutas reservadas** (`platform/studio/**`, `platform/hud/**`, `platform/lens/**`, `platform/defense/**`, `platform/audio/**`, `ExperienceService.java`, `RecodexPlugin.java`, `plugin.yml`, `tools/build.py`, `tools/dev_lab.py`, `src/test/**`, `docs/**`). Codex puede asumir el desarrollo completo desde el último commit remoto de `antigravity/v0.3-playable-integration`.


## Recepción de Codex

Codex confirmó el SHA remoto ecee83e3366f686936bae368edf763c173f04141 y registró su alcance en el Issue #1. El [registro del laboratorio](QA-V03-CLASSIC.md) contiene el primer recorrido reproducible y las comprobaciones pendientes para certificar CLASSIC.

## Continuidad de estabilidad desde c6db753

Codex retomó Issue #1 y amplió Issue #5 desde el PR #13 en borrador. Los cortes de código identificados son 6fda6c8 para reconexión y snapshots y 3e158ac para plantillas y señales de experiencia. Consultar [QA CLASSIC](QA-V03-CLASSIC.md) para reproducir los ensayos, identificar sus límites y evitar repetir una afirmación como prueba gráfica.

## Entrega Endgame CLASSIC

661abe7 expone Match.classicPhase(), classicBorderScale(), seconds() y duration() para HUD y avisos de Antigravity. El adaptador conserva la autoridad sobre daño, camas y restauración. Director puede consumir estas señales. Last Breath e Inner Regen deben reutilizar el flujo de daño y derrota, con efectos por partida y sin persistir estado de combate en snapshots. Evidencia en QA-V03-CLASSIC. Rutas liberadas.

## Señal experimental de Incursion

`IncursionPhaseEvent` publica arena, fase y número de criaturas al cambiar de estado. HUD y audio pueden consumir WARNING, ACTIVE, RETREAT y FINISHED sin tocar entidades, recompensas ni la lógica del combate. Las zonas no forman parte de la señal.

## Overhaul v0.3 (HUD) - continuidad

Fases 1-4 completadas: sidebar unificado por modo, BossBar centralizada en el arbiter (TTL, prioridades, deduplicacion), generadores con resumen privado y particulas reflectivas con cap, cola de notificaciones ActionBar con prioridad/TTL/deduplicacion y ayuda/autocompletado/sonido de fase. Ver [OVERHAUL-V03.md](OVERHAUL-V03.md) para el informe, lo verificado, lo no verificado (refresco del BossBar en cliente grafico) y pendientes exactos. Evidencia E2E en docs/evidence/overhaul-2026-12-22/.

## Fase 6 UX y Test Mode

Menus GUI en RecodexPlugin (Menu/Menu.Kind), modo TEST en Match.startTest con `/bed test iniciar|fin <arena>` y panel `/bed admin`, preferencias por jugador en memoria. E2E en tools/qa/run_menu_demo.py (lab 25579). Pendientes: cliente grafico humano, persistencia de preferencias y prueba de dos arenas TEST simultaneas.

## Fase 7 UX y TEST hardening

Preferencias persistentes (`PreferenceStore`, Properties atomico), anti doble clic en menus, guardas de estado en `/bed jugar`, limpieza automatica de TEST sin miembros y matriz de permisos en docs/PERMISSIONS.md. E2E `tools/qa/run_menu_demo.py`: TEST 1/2 jugadores, reconexion, finalizacion natural y stats intactas; CLASSIC normal reejecutado. Pendiente: dos arenas TEST simultaneas y cliente grafico humano.

## Fase 8 TEST multiarena y permisos

Nuevos E2E: `run_multiarena_test.py` (dos TEST simultaneos, aislamiento, timers, eventos, finalizacion independiente, reconexion, stats intactas) y `run_permissions_test.py` (grant/revoke dinamico). Probe moderno: accion `perm` y `state` segura en modos sin FRACTURE. Pendiente: cliente grafico humano y LuckPerms real.

## Fase 9 permisos hibridos

`PermissionService` (platform): proveedor detectado por presencia de plugin; resolucion via Bukkit + superusuario admin + concesiones nativas persistentes solo sin proveedor. Comandos `/bed permisos`. Nodos setup/arena/test/bypass/stats/top/reload en plugin.yml. E2E `tools/qa/run_permissions_test.py` con proveedor dinamico. Pendiente: LuckPerms real, BossBar contextual de lobby/prelobby y scoreboard de lobby; ver docs/OVERHAUL-V03.md Fase 9.

## Fase 10 Visual Engine V1

`Hud` ahora existe para todo jugador conectado: sidebar de lobby (jugadores, arenas por modalidad, comandos), BossBar de lobby por jugador, prelobby con arena/modalidad/cuenta atras y restauracion al salir; reutiliza el mismo scoreboard al entrar/salir de arenas. Nuevo E2E `tools/qa/run_lobby_demo.py`. Regresiones de menus/TEST y CLASSIC en verde. Arquitectura y pendientes V2-V5 en docs/VISUAL-ENGINE.md.

## Bloque Visual Engine V2-V5 + Diseño Rankings (handoff a OpenCode)

- **Agente:** Antigravity
- **Rama local (sin push ni merge):** `antigravity/v0.3-visual-engine-v2-v5`
- **Commit base:** `66e57e6` (`codex/v0.3-reconciled` local)
- **Archivos modificados/creados:**
  - `src/main/java/io/recodex/bedwars/platform/ExperienceService.java`: `classicBossBar(Match)` (V2 Endgame), sobrecarga `sidebar(..., Incursion.Phase)` (V3 BLITZ `WARNING`/`ACTIVE`/`RETREAT`), nombres de fase localizados + `Poder` activo real (V4 FRACTURE) y pistas limpias de retorno (V5 ESPECTADOR/FINISHED).
  - `src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java`: `classicBar` delega en `ExperienceService.classicBossBar`; `Hud.update` pasa `a.incursion.phase()`.
  - `src/test/java/io/recodex/bedwars/platform/ExperienceServiceTest.java`: nuevas aserciones V2-V5 (total 86).
  - `docs/VISUAL-ENGINE.md`: tabla V1-V5 actualizada con estado honesto.
  - `docs/RANKINGS-DESIGN.md`: diseño técnico de tops/estadísticas originales y evaluación de coste (GUI `/bed top` base + podio opcional estático; descarta hologramas pesados y animación por tick).
- **No modificado:** `main`, `core/`, `Permissions`, `SmartShop`, `Incursion` ni el worktree local de Codex.

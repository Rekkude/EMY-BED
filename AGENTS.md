# Contrato de trabajo para Codex y Antigravity

GitHub (`Rekkude/EMY-BED`) es la fuente de verdad. Antes de empezar cada sesión, consulta las referencias remotas, los Issues y PR abiertos, `docs/PROJECT_STATE.md`, `docs/ROADMAP.md` y `docs/AI_HANDOFF.md`.

1. **Un Issue por tarea.** Registra en él: agente responsable, rama, SHA base, componentes y rutas reservadas, y criterio de liberación. Consulta las reservas activas antes de editar. Si hay solapamiento, acuerda por escrito el orden o el reparto con el agente responsable antes de tocar rutas reservadas.
2. **Rama y worktree propios.** Usa ramas independientes como `codex/v0.3-core-hardening` o `antigravity/v0.3-arena-studio` (o `feat/<agente>-<tarea>`). Revisa `git status --short`, `git worktree list` y las referencias antes de actuar. Conserva los cambios ajenos, incluidos los que estén sin commit.
3. **Commits pequeños y seguros.** Haz commits pequeños, descriptivos y verificables. Quedan prohibidos `force-push`, restauración de cambios ajenos, publicación de releases sin aprobación del titular y actualización directa de `main`.
4. **Arquitectura y dependencias.** Justifica en el Issue cualquier dependencia o cambio arquitectónico. Registra las decisiones aceptadas en `docs/adr/`. Evita dependencias obligatorias innecesarias y no copies código privado (por ejemplo de `EMY-Waystones` o `RECODEX-PIANO`) sin verificar titularidad y licencia MIT compatible.
5. **Pull Requests con evidencia real.** Abre un PR vinculado al Issue con SHA base/entregado, comandos exactos, resultados reales, fallos y limitaciones. Las afirmaciones de compatibilidad deben identificar versión exacta, plataforma y clase de prueba (compilación vs. simulación vs. integración vs. servidor real).
6. **Seguimiento y cierre.** Actualiza `docs/PROJECT_STATE.md` y `docs/AI_HANDOFF.md`. Libera la reserva al cerrar, transferir o abandonar la tarea. Solo marca completado un criterio con evidencia vinculada.

El protocolo de entrega y aceptación está en [AI_HANDOFF](docs/AI_HANDOFF.md).

---
## Estándar obligatorio para arenas y mapas (`tools/mapgen/` + Auditoría real)

1. **Fuente de verdad única (no construir mapas a ciegas en Java):**
   - Toda arena nueva o rediseño vive en `tools/mapgen/maps/<arena_id>/` usando los módulos comunes (`core/voxel.py`, `core/compat.py`, `core/exporters.py`, `core/renderer.py`).
   - No parchar builders legacy en Java como fuente principal; exportar desde Python a `construccion.txt`, `construccion_1_8_8.txt`, `.schem` (Sponge v2 vía `nbtlib`), `arena.yml` y `metadata.json`, y desplegar mediante blueprint + `/bed studio rebuild <arena>`.
   - Guardar módulos individuales en `tools/mapgen/out/modulos/` para edición manual opcional (Axiom / Litematica / FAWE).

2. **Vista previa visual obligatoria y reparto Antigravity vs. OpenCode:**
   - Todo cambio de mapa debe generar los 4 PNG (`01_planta_y64.png`, `02_corte_lateral.png`, `03_iso_arena.png`, `04_iso_base_roja.png`).
   - **OpenCode (CLI):** arma o duplica módulos, corre `build.py`, exporta archivos, verifica conteos exactos y se detiene antes de desplegar si hay cambios visuales sin revisar (no afirmar fidelidad visual sin ver los PNG).
   - **Antigravity (visual / arquitectura):** inspecciona visualmente los 4 PNG contra la referencia antes de tocar `127.0.0.1:25566`, y resuelve fallos de concurrencia/corrupción `.mca` o refactors de Java.

3. **Compatibilidad dual y `ViaRewind` (`1.8.8` / `1.21.4`):**
   - Evitar bloques `1.20+` sin traducción fiel (ej. `stripped_bamboo_block`) en paredes o pilares visibles por clientes `1.8.x`.
   - Cuando se usen bloques `1.9+` en `1.21.4` (ej. `end_rod`, `chain`), documentar su fallback en `construccion_1_8_8.txt` y cómo se ven vía `ViaRewind` en `1.8.x` (y en Bedrock/Geyser si aplica).
   - Declarar de forma transparente las limitaciones del cliente `1.8.8` (textura única de cama roja y cielo vanilla sin bioma JSON) sin presentarlas como bugs resueltos.

4. **Integridad de mundos y plantillas (`.mca`):**
   - No copiar `world_templates/` mientras el mundo siga cargado en Paper/Purpur: usar siempre `flushAndUpdateTemplate` (`unloadWorld(w, true)` -> copiar excluyendo `*.backup` -> recargar).
   - Al posicionar NPCs, spawns o muebles relativos a una base, usar vectores locales según `base.getYaw()`, nunca offsets fijos en un solo eje global (`X`/`Z`).

5. **Reglas base de BedWars y auditoría real post-despliegue:**
   - Salvo instrucción explícita distinta: `0` puentes preconstruidos entre Mid/bases/satélites, interior de base despejado sin mesas ni mostradores bloqueando NPCs, y generador de equipo plano al ras del suelo.
   - No cerrar una tarea solo con unit tests o logs de compilación: tras `rebuild` y `/reload confirm`, escanear los `.mca` reales (mundo activo + `world_templates/`) con `nbtlib` verificando `corrupt_headers=0`, bloques prohibidos en `0`, conteo exacto de camas/banderas/generadores y bioma en Mid y bases.
   - Respaldo `git bundle` en `C:\RECODEX\06_BACKUPS\` antes de editar código o mapas, `tools/build.py --offline` + SHA-256 de ambos JARs solo si se toca Java, y dejar Playit intacto.
   - **Servidor siempre encendido al terminar:** al finalizar cualquier tarea o cambio en `EMY-BED` / `EMY-BED-LOCAL-SERVER`, dejar **Purpur `1.21.4`** encendido en segundo plano (`127.0.0.1:25566`, auto-RAM `2G` si se está trabajando / `4G` si la PC está despejada). Si una validación o `tools/backup_server.ps1` requiere detenerlo temporalmente, volver a encenderlo inmediatamente después.

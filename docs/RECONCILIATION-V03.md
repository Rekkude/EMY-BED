# Reconciliación v0.3 — rama `codex/v0.3-reconciled`

Fecha: 2026-12-22. Base: PR #13 (`cf2c042`) como referencia funcional.

Issue de seguimiento: **#17** (aceptación parcial; este PR la referencia con `Refs #17`, sin cierre automático). Publicación: **PR #18** (borrador).

## Linaje resultante

```
main (a2bf122)
 └─ PR #12 ecee83e (6 commits)
     └─ PR #13 cf2c042 (38 commits en main..cf2c042)
         └─ PR #16 1e7fd75 (audiovisual Incursion)
             ├─ 733a4eb  test(incursion): preserve server isolation and restart evidence   [cherry-pick 467f23b]
             ├─ 87ef436  feat(preview): integrate configurable catalog and material-safe defenses [cherry-pick 7c08152]
             ├─ 1b3aee8  build: identify v0.3 playable preview artifacts consistently    [cherry-pick 9715bf2]
             ├─ 0f7e028  fix(shop): keep built-in catalog as single source of defaults   [nuevo]
             ├─ a965e5b  test(qa): harden lab probes, load run and shop checks; record build manifest [nuevo]
             └─ 77f8da4  feat(preview): add source-linked Windows playable preview packaging and checks [nuevo]
```

- `cf3683d` (clon local) es un **parche idéntico** a `1e7fd75` (patch-id `7aab6b69dc77…`); no se duplica. Su contenido está íntegro vía PR #16.
- El árbol tras los tres cherry-picks es idéntico a `9715bf2` (verificado con `git diff 9715bf2 HEAD` vacío).
- El trabajo sin confirmar se recuperó en tres commits atómicos y el árbol queda limpio.
- `main` no se modificó. No se hizo push, merge, rebase, reset, force push ni borrado de ramas.

## Backup

`C:\RECODEX\06_BACKUPS\EMY-BED\2026-12-22_pre-reconciliation\`

| Artefacto | Verificación |
| --- | --- |
| `EMY-BED-all.bundle` | `git bundle verify` OK; 15 refs + HEAD; historial completo |
| `uncommitted.patch` | `git diff --binary` previo a la integración; aplicó sin conflictos vía `stash pop` |
| `working-tree/` | 134 archivos; hashes de los 9 modificados/nuevos comparados contra el original (0 discrepancias) |
| `SHA256SUMS.txt` | SHA-256 de los artefactos, recomprobado |

## Duplicación resuelta: catálogo Shop

`config.yml` repetía los 14 productos con los mismos valores que `RecodexPlugin.defaultOffer`. El catálogo Java pasa a ser la única fuente de defaults y `config.yml` solo documenta overrides opcionales (`shop.<producto>.*`). Los servidores con claves `shop.*` siguen sobrescribiendo igual; los que no las tienen usan el catálogo integrado. Verificado en servidor real (14/14 ofertas visibles).

## Pruebas ejecutadas

PATH solo por sesión: `C:\RECODEX\03_TOOLS\jdk21\bin`, Python en `C:\RECODEX\03_TOOLS\python`.

### Suites y compilación (`python tools/build.py --version 1.21.4 --version 1.8.8 --offline`)

| Suite | Resultado |
| --- | --- |
| CoreTest | PASS, 133 aserciones, 1000 ciclos |
| test_arena_pack.py | 6 tests OK |
| FractureTest | PASS, 463 |
| ArenaStudio2Test | PASS, 37 |
| ArenaSecurityFuzzTest | PASS, 32 |
| StudioInteractiveTest | PASS, 107 |
| HudEngineTest | PASS, 19 |
| LensEngineTest | PASS, 94 |
| SmartDefenseTest | PASS, 3086 |
| SoundEngineTest | PASS, 8 |
| ExperienceServiceTest | PASS, 49 |

- Spigot 1.21.4: COMPILE PASS, JAR 205.420 bytes.
- Spigot 1.8.8: COMPILE PASS, JAR 205.414 bytes.
- Matriz completa de 22 APIs: no ejecutada en local (requiere descarga online de 20 JARs; CI la cubre).

### Servidor real (evidencia en `docs/evidence/reconciliation-2026-12-22/`)

| Entorno | Prueba | Resultado |
| --- | --- | --- |
| Purpur 1.21.4 build 2416, lab `build/emy-dev-lab` (127.0.0.1:25577, offline) | Arranque con `config.yml` antiguo (sin claves `shop/defense/experience`), `plugins`, `/bed help`, `bed studio classic preview2 2`, `bed studio validate preview2`, `stop` | Plugin habilitado (5 arenas), "Arena lista", "Validacion correcta", apagado limpio; 0 excepciones |
| Paper 1.21.4 build 232, lab `build/emy-dev-paper` (127.0.0.1:25578) | Arranque, `plugins`, `/bed help`, `bed lista`, `stop` | Habilitado, arena `currency` CLASSIC WAITING 0/4, apagado limpio; 0 excepciones |
| Purpur 2416 + dos clientes Mineflayer 4.32 (`bot_smoke.cjs`) | `/bed jugar preview2` x2, espera de LIVE, `/bed tienda`, inspección de ventana, `/bed salir` | `Protege tu nexo` recibido, ventana `generic_9x6` con 22 ítems y 14/14 productos del catálogo integrado, "Inventario original recuperado", `QA_BOT_SMOKE_OK`; 0 excepciones |

Logs: `purpur_smoke.log`, `paper_smoke.log`, `purpur_bot.log`; guiones: `drive_server.py`, `run_bot_smoke.py`, `bot_smoke.cjs`.

### QA completa de preview (Purpur 2416, `build/classic-recovery-lab:25579`)

Probe reconstruido con `tools/qa/Probe.java` + `tools/qa/PreviewChecks.java` contra el JAR 1.21.4; `python tools/qa/run_preview.py --server-jar purpur.jar`:

- `QA_PASS_PREVIEW_CATALOG_10`: compras x1, invalid config oculta ofertas, valid las recupera, rollback de inventario ante fallo inyectado.
- `QA_PASS_PREVIEW_DEFENSE_20`: 4 orientaciones × 5 materiales (lana, madera, piedra del End, vidrio, obsidiana).
- Menú contextual (`generic_9x9`), arco nativo con daño real (salud 13.17), limpieza, paquetes `boss_bar`, `sound_effect` y `scoreboard_score`, `QA_PREVIEW_COMPLETE`.
- Server log: 0 líneas `Exception`/`ERROR`. Logs en `docs/evidence/reconciliation-2026-12-22/preview-purpur-*.log`.

## Límites y pendientes conocidos

- **1.8.8**: solo compilación. No hay JRE 8 en el equipo para ejecutar Spigot 1.8.8.
- **Cliente gráfico humano**: pendiente de inicializar el launcher Minecraft (sin `.minecraft` en el equipo).
- **Carga multiarena prolongada**: evidencia histórica en `docs/QA-V03-CLASSIC.md`; no repetida aquí (RAM libre ~3 GB).
- La matriz de 22 APIs se ejecuta en CI, no en local.
- `tools/package_preview.py --output dist/EMY-BED-0.3.0-preview-dev-windows.zip` → OK: 13 archivos, 406.196 bytes, SHA-256 `1706b6e3f3262276b2e51cc0b78fea1bdd60218b31814b845228adc5b30759af`, commit de empaquetado `b3a5786`; incluye `QUICKSTART.md`, `evidence/GATE.md`, `evidence/QA.md`, `examples/config.yml` y los JAR 1.21.4/1.8.8. El ZIP no se versiona (`dist/` está ignorado); se reproduce con el comando anterior.
- Los logs de `docs/evidence/` se versionan con `git add -f` porque `*.log` está en `.gitignore`.

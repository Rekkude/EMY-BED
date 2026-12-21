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

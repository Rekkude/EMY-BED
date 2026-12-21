# Contrato de trabajo para Codex y Antigravity

GitHub (`Rekkude/EMY-BED`) es la fuente de verdad. Antes de empezar cada sesión, consulta las referencias remotas, los Issues y PR abiertos, `docs/PROJECT_STATE.md`, `docs/ROADMAP.md` y `docs/AI_HANDOFF.md`.

1. **Un Issue por tarea.** Registra en él: agente responsable, rama, SHA base, componentes y rutas reservadas, y criterio de liberación. Consulta las reservas activas antes de editar. Si hay solapamiento, acuerda por escrito el orden o el reparto con el agente responsable antes de tocar rutas reservadas.
2. **Rama y worktree propios.** Usa ramas independientes como `codex/v0.3-core-hardening` o `antigravity/v0.3-arena-studio` (o `feat/<agente>-<tarea>`). Revisa `git status --short`, `git worktree list` y las referencias antes de actuar. Conserva los cambios ajenos, incluidos los que estén sin commit.
3. **Commits pequeños y seguros.** Haz commits pequeños, descriptivos y verificables. Quedan prohibidos `force-push`, restauración de cambios ajenos, publicación de releases sin aprobación del titular y actualización directa de `main`.
4. **Arquitectura y dependencias.** Justifica en el Issue cualquier dependencia o cambio arquitectónico. Registra las decisiones aceptadas en `docs/adr/`. Evita dependencias obligatorias innecesarias y no copies código privado (por ejemplo de `EMY-Waystones` o `RECODEX-PIANO`) sin verificar titularidad y licencia MIT compatible.
5. **Pull Requests con evidencia real.** Abre un PR vinculado al Issue con SHA base/entregado, comandos exactos, resultados reales, fallos y limitaciones. Las afirmaciones de compatibilidad deben identificar versión exacta, plataforma y clase de prueba (compilación vs. simulación vs. integración vs. servidor real).
6. **Seguimiento y cierre.** Actualiza `docs/PROJECT_STATE.md` y `docs/AI_HANDOFF.md`. Libera la reserva al cerrar, transferir o abandonar la tarea. Solo marca completado un criterio con evidencia vinculada.

El protocolo de entrega y aceptación está en [AI_HANDOFF](docs/AI_HANDOFF.md).

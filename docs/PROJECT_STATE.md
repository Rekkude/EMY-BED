# Estado del proyecto — EMY-BED (FRACTURE)

| Elemento | Evidencia |
| --- | --- |
| Repositorio público | `Rekkude/EMY-BED` (licencia MIT) |
| Fuente original | Recuperada desde `RECODEX-BEDWARS-v0.2-checkpoint.bundle` (SHA-256 `bcfd318b943f48406a5936f84dff5a56dd07337dd6521fa54809b944f495b52e`) |
| Checkpoint v0.1 | `checkpoint-v0.1-alpha` → `3c53fd3887e9b7afdc01e6f8507cb4c2b30e7ee7` |
| Checkpoint v0.2 | `v0.2.0-alpha` / `feat/v0.2-fracture` → `d67674ed3dd3fc8f19f3429ce8dc9f044d2cd040` |
| Rama estable | `main` (fast-forward desde `3c53fd3` a `d67674e`, más commit de gobernanza) |
| Ramas de agentes | `codex/v0.3-core-hardening` (Codex) y `antigravity/v0.3-arena-studio` (Antigravity) |
| Evidencia histórica v0.2 | Preservada en [docs/evidence/](evidence/) y detallada en [docs/QA-V02.md](QA-V02.md) |
| Estado de CI / PR | PR #4 integrado en `main` (`a5a2010`); nuevo trabajo en `antigravity/v0.3-studio-interactive` (Issue #5) |

## División de responsabilidades (v0.3)
- **Antigravity (`antigravity/v0.3-arena-studio`)**: Arena Studio 2.0 (plantillas de islas, duplicación/rotación/espejo, validación espacial/simetría, preview/dry-run e importación segura).
- **Codex (`codex/v0.3-core-hardening`)**: Endurecimiento del núcleo (`core/`), journal/snapshots, recuperación tras reinicio, reconexión, optimización medida y matriz de compatibilidad.

Ningún agente modifica rutas reservadas del otro sin coordinación explícita en el Issue correspondiente.

## Próximos pasos verificables
1. Revisar e integrar el PR de Antigravity en `antigravity/v0.3-arena-studio` (Issue #2: auditoría v0.2, diseño Cinematic Engine y primer corte modular de Arena Studio 2.0 con pruebas).
2. Codex (`codex/v0.3-core-hardening`, Issue #1): atender los hallazgos de [docs/AUDIT-V02.md](AUDIT-V02.md) (flush por lotes de `Journal`, limpieza de `a.placed` al romper lana, ventana de reconexión en `Match.leave()`).
3. Integrar `platform/studio/**` en comandos `/rx studio` y añadir pruebas reales en servidor Paper/Purpur con clientes Java y Floodgate/Bedrock.

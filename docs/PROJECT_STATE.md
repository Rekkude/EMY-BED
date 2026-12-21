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
| Estado de CI / PR | En configuración inicial; ver sección de próximos pasos |

## División de responsabilidades (v0.3)
- **Antigravity (`antigravity/v0.3-arena-studio`)**: Arena Studio 2.0 (plantillas de islas, duplicación/rotación/espejo, validación espacial/simetría, preview/dry-run e importación segura).
- **Codex (`codex/v0.3-core-hardening`)**: Endurecimiento del núcleo (`core/`), journal/snapshots, recuperación tras reinicio, reconexión, optimización medida y matriz de compatibilidad.

Ningún agente modifica rutas reservadas del otro sin coordinación explícita en el Issue correspondiente.

## Próximos pasos verificables
1. Auditoría técnica de `v0.2.0-alpha` y ejecución local de `tools/build.py` y pruebas unitarias.
2. Primer corte funcional de Arena Studio 2.0 en `antigravity/v0.3-arena-studio` con pruebas automatizadas y PR hacia `main`.
3. Revisión por Codex e integración ordenada sin modificar simultáneamente el motor principal.

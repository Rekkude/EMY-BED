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
| Estado de CI / PR | PR #4 (`a5a2010`), PR #6 (`cb36200`), PR #8 (`3841941`), PR #9 (`d54f9e4`) y PR #11 (`a2bf122`) integrados en `main`. **PR #12 abierto (NO fusionado)** en `antigravity/v0.3-playable-integration` (base antes de handoff: `b946edc`) |

## División de responsabilidades (entrega a Codex)
- **Antigravity**: libera **todas** sus rutas reservadas al cerrar esta entrega para que Codex asuma el desarrollo sin bloqueos.
- **Codex**: revisión cruzada de PR #12, endurecimiento del núcleo (`AUDIT-V02.md`), camas reales de 2 bloques y generadores físicos en `CLASSIC`, y pruebas reales en servidor Purpur/Paper aislado.

## Próximos pasos verificables
1. Revisar e integrar el PR de Antigravity en `antigravity/v0.3-arena-studio` (Issue #2: auditoría v0.2, diseño Cinematic Engine y primer corte modular de Arena Studio 2.0 con pruebas).
2. Codex (`codex/v0.3-core-hardening`, Issue #1): atender los hallazgos de [docs/AUDIT-V02.md](AUDIT-V02.md) (flush por lotes de `Journal`, limpieza de `a.placed` al romper lana, ventana de reconexión en `Match.leave()`).
3. Integrar `platform/studio/**` en comandos `/rx studio` y añadir pruebas reales en servidor Paper/Purpur con clientes Java y Floodgate/Bedrock.

## Continuidad de Codex

- Rama activa: codex/v0.3-first-playable-handoff desde ecee83e3366f686936bae368edf763c173f04141. Reserva registrada en Issue #1.
- Purpur 1.21.4 build 2416: recorrido parcial CLASSIC con dos clientes de protocolo reales. Resultados y límites en [QA v0.3 CLASSIC](QA-V03-CLASSIC.md).
- La revisión de la copia original de Antigravity mostró un árbol limpio en el mismo SHA. La evidencia de la entrega procede de AI_HANDOFF y del PR #12.

### Candidato CLASSIC

El PR #13 agrega camas fisicas, economia por objetos, HUD/BossBar/sonidos y un recorrido de espectador en Studio. La [evidencia CLASSIC](QA-V03-CLASSIC.md) distingue los recorridos automatizados y las brechas de validacion. El PR #12 conserva la entrega original de Antigravity.

### Corte de estabilidad y Studio

Sobre c6db753 se añadió la reconexión limitada de CLASSIC y se verificaron restauración y journal tras cierre forzado. Studio ya conecta una paleta decorativa con menú, vista previa, aplicación y deshacer. El formato y el alcance de los ensayos se registran en [QA CLASSIC](QA-V03-CLASSIC.md). El PR #13 permanece en borrador. La revisión humana y los ensayos de interrupción adicionales siguen pendientes.

## Fase 6 UX y Test Mode (v0.3)

- Menus GUI: principal (Jugar, Arenas, Preferencias, Ayuda), modalidad (CLASSIC/BLITZ/FRACTURE), lista de arenas con estado, panel de administracion y preferencias por jugador (HUD y sonido).
- Modo TEST administrativo (`/bed test iniciar|fin <arena>` y boton del panel): inicia con 1 jugador o grupos pequenos, marca la partida como TEST, no registra estadisticas y restaura arena e inventarios al finalizar.
- Comandos simplificados (`/bed` abre menu, `/bed arenas`, `/bed menu`, `/bed admin`) conservando alias anteriores y autocompletado contextual.
- Verificado en Purpur 1.21.4 con E2E de menus y TEST de un jugador; compila para 1.21.4 y 1.8.8. Detalles en OVERHAUL-V03.md.

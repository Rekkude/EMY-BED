# Directiva de diseño — EMY-BED (Innovar BedWars sin perder su esencia)

EMY-BED debe ser **inmediatamente reconocible como BedWars**. No es un RPG, ni un MOBA, ni un minijuego sobrecargado de reglas innecesarias.

## 1. Pilares intocables de BedWars
Todo perfil de juego conserva:
1. **Camas / Nexos** como condición clara de reaparición y objetivo principal.
2. **Reapariciones** mientras el nexo/cama siga intacto; **eliminación definitiva** al perderlo.
3. **Generadores** de recursos claros y predecibles en bases e islas.
4. **Construcción libre de puentes** y **defensa física mediante bloques**.
5. **Tiendas y mejoras** accesibles y legibles.
6. **PvP directo y legible** como factor decisivo.

## 2. Economía híbrida propuesta (física + estratégica opcional)
- **Recursos físicos clásicos (propuesta v0.4):** `Hierro`, `Oro`, `Diamantes` y `Esmeraldas` como eje reconocible de compras y mejoras de equipo.
- **Resonancia (opcional por perfil):** recurso estratégico adicional obtenido al disputar el relevo central, **nunca obligatorio** en `CLASSIC`.
- La economía virtual actual (créditos `0..500`) se mantiene como implementación operativa hasta completar la migración y pruebas comparativas.

## 3. Perfiles sobre un único motor compartido
| Perfil | Cartas (Power Draft) | Fases / Puentes FRACTURE | Traslado de núcleo | Resonancia / Evoluciones | Propósito |
| --- | :---: | :---: | :---: | :---: | --- |
| `CLASSIC` | No | No | No | No | BedWars puro y reconocible |
| `BLITZ` | No | No | No | Opcional | Partidas cortas (6 min) |
| `EVOLUTION` | No | No | No | Sí | BedWars con pulsos y ramas de equipo |
| `FRACTURE` | Sí (1 de 12) | Sí | Sí | Sí | Innovación táctica que **complementa** construcción y PvP |
| `CUSTOM` | Configurable | Configurable | Configurable | Configurable | Reglas de servidor/torneo |

## 4. Guardrails anti-injusticia
- Prohibidas las mecánicas pay-to-win o ventajas inaccesibles para jugadores nuevos.
- Prohibida la destrucción arbitraria de construcciones de jugadores fuera de reglas explícitas.
- Toda carta o mejora debe tener **contrajuego claro**, **límites numéricos** (caps de daño/integridad) y **exclusiones**.
- Las mecánicas de `FRACTURE` nunca deben volver irrelevantes construir puentes, defender la base o pelear en PvP.

## 5. Límites de EMY Lens (cámaras)
- **Permitido:** previsualización de arenas en Studio, introducciones opcionales antes del combate, cámara de espectadores y cinemática de victoria.
- **Prohibido:** interrumpir combates activos, bloquear controles durante PvP o revelar información privada enemiga.
- **Accesibilidad:** perfiles `FULL`, `REDUCED` y `COMPETITIVE` (desactivado) con restauración idempotente garantizada.

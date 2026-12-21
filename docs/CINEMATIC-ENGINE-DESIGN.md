# Diseño conceptual — Cinematic Engine (MIT-clean)

> **Estado:** Diseño previo (no implementado). No copia código privado de `EMY-Waystones` ni de otros proyectos cerrados; únicamente documenta patrones arquitectónicos generales aplicables a un motor MIT original.

## Principios
1. **Cero tareas en reposo:** sin schedulers activos cuando no hay una cinemática en ejecución.
2. **Sin ventajas competitivas:** las secuencias de intro, victoria y espectador no otorgan visión privilegiada ni bloquean controles durante combate activo.
3. **Fail-closed y restauración idempotente:** cualquier desconexión, cancelación, error de chunk o cambio de mundo restaura cámara, gamemode, vuelo, inventario y visibilidad de forma determinista e idempotente.
4. **Accesibilidad:** perfiles `FULL`, `FAST` y `OFF` por jugador, más respeto de reducción de movimiento y salida instantánea (`/rx skip`).
5. **Compatibilidad progresiva por capacidades:** detecciones explícitas de cliente/plataforma (Java moderno, legacy, Floodgate/Bedrock opcional); si no hay soporte nativo se usa fallback seguro sin error.

## Fases de implementación propuestas
1. **Fase C1 — Preview de Arena Studio 2.0:** recorrido de cámara opcional sobre el bounding box del borrador y sockets de núcleo antes de publicar.
2. **Fase C2 — Intro de partida y victoria:** spline suave de 3–5 s (cancela inmediatamente en movimiento o comando) y toma de victoria al cerrar la partida.
3. **Fase C3 — Modo espectador seguro:** presets de cámara entre puntos clave (relevo central, sockets activos) sin escaneos de mundo por tick.

## Componentes desacoplados previstos
- `CameraPath` (spline / waypoints validados dentro de los límites de la arena).
- `CinematicProfile` (`FULL` / `FAST` / `OFF`).
- `CinematicSession` (propietario único, estado, timeout, restauración garantizada).
- `CapabilityAdapter` (detección opcional de plataforma sin dependencias obligatorias).

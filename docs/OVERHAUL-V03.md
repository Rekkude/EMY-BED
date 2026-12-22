# Overhaul v0.3 - informe de fases

Rama: `codex/v0.3-reconciled`. Base: `8c457c4`. Alcance: evolución visual/funcional sin
reconstruir el plugin ni alterar mecánicas equilibradas.

## Fase 1 - HUD unificado (COMPLETADA y verificada)

### Qué se hizo
1. **Sidebar con identidad EMY-BED** (`ExperienceService.sidebar`):
   - Título del objetivo: `EMY BEDWARS` (negrita, cian/blanco) en lugar de `EMY BED`.
   - Primera fila: `> <MODO> | <arena>` (identidad + mapa).
   - Cuerpo por modo: CLASSIC (tiempo, fase, tu equipo, tabla de equipos con nexo y vivos,
     bajas/créditos), BLITZ (tiempo, flujo, tu nexo, bajas/créditos), FRACTURE (tiempo, fase,
     núcleo, socket, nivel, bajas/créditos), EVOLUTION (tiempo, nexo, flujo, stats).
   - Estados: WAITING, COUNTDOWN, LIVE, ESPECTADOR, FINISHED; pie común `EMY NETWORK`.
   - Privacidad: solo supervivencia pública de equipos y datos propios del jugador.
   - Límite de filas respetado (<= 15; 8 equipos caben).
2. **BossBar centralizada** (`BossBarArbiter` + `renderBossBar` en `RecodexPlugin`):
   - Entradas con TTL (`expiresAt`), purga automática y retorno determinista a la anterior.
   - Un único punto de render por arena: el arbiter decide y `CarrierFeedback` dibuja.
   - CLASSIC usa un solo canal (`classic`) que se reemplaza por estado (cuenta atrás,
     temporizador, resultado): un canal obsoleto no puede quedar por encima.
   - Incursion y traslado de núcleo FRACTURE usan el mismo arbiter (TTL para avisos).
3. **Menos paquetes** (`CarrierFeedback.update`): deduplicación de título/progreso; no
   reenvía BossBar idéntica. Se añadieron campos de caché en `Arena`.
4. **Ancho de línea**: 40 caracteres en APIs modernas, 16 en legacy (1.8.8), elegido en runtime.

### Archivos modificados
- `src/main/java/io/recodex/bedwars/platform/hud/BossBarArbiter.java`
- `src/main/java/io/recodex/bedwars/platform/ExperienceService.java`
- `src/main/java/io/recodex/bedwars/platform/CarrierFeedback.java`
- `src/main/java/io/recodex/bedwars/platform/Arena.java`
- `src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java`
- `src/test/java/io/recodex/bedwars/hud/HudEngineTest.java` (24 aserciones)
- `src/test/java/io/recodex/bedwars/platform/ExperienceServiceTest.java` (72 aserciones)
- `tools/qa/hud_demo.cjs` (E2E HUD en servidor real)
- `docs/evidence/overhaul-2026-12-22/{hud-demo.log,build.txt}`

### Verificado
- `python tools/build.py --version 1.21.4 --version 1.8.8 --offline`: 11 suites PASS
  (HUD 24, Experience 72), `COMPILE PASS; jar integrity PASS` en ambas APIs.
- `tools/qa/hud_demo.cjs` contra el demo host Purpur 1.21.4 real: objetivo `nexo`, filas
  `CLASSIC`, `Tiempo`, `E1/E2`, BossBar con etiqueta CLASSIC, ActionBar de inicio,
  deduplicación del BossBar, inventarios restaurados (`QA_PASS_HUD_DEMO`).

### Hallazgo corregido
- El canal de cuenta atrás CLASSIC (prioridad 20) seguía activo tras el inicio y tapaba el
  temporizador en vivo (prioridad 10). Se unificó en un único canal reemplazable.

### No verificado (no afirmar lo contrario)
- Actualización visual del BossBar segundo a segundo en cliente humano: la captura con
  Mineflayer confirma creación/identidad/deduplicación, pero no el refresco por segundo.
  Requiere cliente gráfico 1.21.4.

## Fase 2 - Generadores (PENDIENTE, instrucciones concretas)
1. `ClassicEconomy.Source`: añadir indicador de progreso por fuente (segundos hasta el
   siguiente recurso y cantidad/cap) expuesto como snapshot de solo lectura.
2. Mostrar el progreso en la sidebar solo para el equipo propio (máx. 2 filas) y nunca datos
   enemigos; mantener el aislamiento por arena (cada `ClassicEconomy` es de una arena).
3. Partículas/sonidos de producción con reflexión y cap por tick (máx. 1 evento cada 2 s por
   fuente), siempre degradando a no-op en 1.8.8. No usar entidades nuevas.
4. Pruebas: duplicación (dos jugadores recogen el mismo drop), cap, reinicio de partida
   (`clear()` deja 0 drops), y separación entre dos arenas simultáneas.

## Fase 3 - Notificaciones y ActionBar (PENDIENTE)
1. Cola por jugador con prioridades (CRITICAL/EVENT/INFO) y expiración; unificar
   `MatchFeedback.action` y los anuncios de eventos para no solapar textos.
2. Deduplicar mensajes idénticos en ventana corta y limpiar en `quit`/`leave`.
3. Títulos: CLASSIC victoria/derrota ya existe; añadir títulos de colapso/fase final con
   expiración y sin repetirse cada segundo.

## Fase 4 - Comandos y sonidos (PENDIENTE)
1. `/bed ayuda` con secciones (Jugar/Gestión/Administración) y autocompletado de subcomandos
   existentes; mantener alias.
2. Mapear `SoundCue` a eventos nuevos (colapso, núcleo destruido, incursion) con cap por
   jugador para evitar spam.
3. Pruebas de permisos consola/jugador y de mensajes de error.

## Cómo retomar
```powershell
$env:PATH = "C:\RECODEX\03_TOOLS\jdk21\bin;C:\Program Files\nodejs;C:\RECODEX\03_TOOLS\python;" + $env:PATH
python tools/build.py --version 1.21.4 --version 1.8.8 --offline
# HUD E2E (host demo en 25565 debe estar encendido):
Copy-Item tools/qa/hud_demo.cjs build/client-qa/hud_demo.cjs -Force
cd build/client-qa; $env:EMY_HOST_PORT=25565; $env:EMY_QA_SUFFIX='<n>'; node hud_demo.cjs
```
Evitar repetir nombres de bots: usa un sufijo nuevo o espera 35 s a que expire la ventana de
reconexión CLASSIC.

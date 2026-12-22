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

## Fase 2 - Generator Experience (COMPLETADA y verificada)

### Qué se hizo
- `GeneratorHud` (hud, sin Bukkit): `secondsToNext` (respeta el calendario por módulo actual),
  `percent`, medidor ASCII y resumen compacto acotado a 32 caracteres.
- `ClassicEconomy`: cada fuente conoce equipo y clave (`H/O/D/E`); `summary(team)` expone solo
  los recursos de tu base más la esmeralda central compartida (`H12 O3 D1 E0`).
- `GeneratorFx`: partículas diferenciadas por recurso (hierro CRIT, oro FLAME, diamante
  FIREWORK, esmeralda HAPPY_VILLAGER) con reflexión total: `Particle` moderno o `Effect`
  legacy; cualquier fallo degrada a no-op. Cap `MAX_CUES_PER_TICK = 4`.
- La línea `Gen:` aparece en la sidebar CLASSIC solo si hay economía física y solo con datos
  de tu equipo; no se muestra a espectadores ni a rivales.
- Sin cambios de intervalos, caps ni precios: equilibrio intacto.

### Verificado
- Build 11 suites: HUD 40 aserciones (incluye GeneratorHud y NotificationQueue),
  Experience 74. `COMPILE PASS` en 1.21.4 y 1.8.8.
- E2E HUD en Purpur real: fila `Gen` presente, partículas durante la partida sin errores en
  el log, economía física intacta (`QA_PASS_HUD_DEMO`).
- E2E CLASSIC completo en lab: compra exacta de hierro 4→0 y lana 64, defensa 8/8,
  reconexión, combate, cama y victoria (`QA_PASS_CLASSIC_INTEGRATION_RUN`).
- `clear()` sigue eliminando los drops al terminar/reiniciar (probado en las suites E2E).

### Pendiente exacto
- Prueba de duplicación con dos jugadores recogiendo el mismo drop y de dos arenas
  simultáneas a nivel de partículas: requiere dos clientes en la misma arena durante 20 s;
  la lógica de drops ya está cubierta por la E2E CLASSIC y por el aislamiento de economía
  por arena.

## Fase 3 - Notification System (COMPLETADA y verificada)
- `NotificationQueue` (hud, sin Bukkit): canales independientes, prioridades
  INFO/EVENT/ALERT/CRITICAL, TTL con expiración, deduplicación por canal+texto, restauración
  automática del mensaje anterior y `clearAll`.
- Integración por jugador en `Hud`: el mensaje activo se envía a ActionBar solo cuando cambia
  (sin spam). Cola eliminada al desconectar, salir o terminar partida.
- Eventos reales conectados: nexo destruido (ALERT 4 s), cambios de fase CLASSIC
  (ALERT/CRITICAL 4-5 s) y presión de defensa (ALERT 2,5 s, deduplicado).
- BossBar sigue en `BossBarArbiter`; no comparten canal ni se pisan.
- Verificado con 7 aserciones unitarias de prioridad, TTL, restauración y deduplicación, y
  en servidor real con ActionBar de inicio.

## Fase 4 - Command & Sound Experience (COMPLETADA parcialmente)
- `/bed ayuda` ahora responde en cuatro líneas por categorías (Jugar, Partida, Perfil,
  Admin solo con permiso), manteniendo alias y comandos existentes.
- Autocompletado añadido para `/bed jugar <arena>`, `/bed defensa [menu]` y
  `/bed poder [1-3]`; se conserva el de studio.
- Nueva señal de sonido `PHASE_CHANGE` (moderna/legacy) al cambiar de fase CLASSIC, con
  anti-spam de `SoundDirector` (cooldown por cue y perfil).
- Pendiente exacto: pruebas de permisos consola/jugador por comando (existe cobertura E2E de
  consola y jugador, no tabla sistemática) y títulos de colapso (hoy se usa ActionBar).

## Validación global de esta ronda
- `python tools/build.py --version 1.21.4 --version 1.8.8 --offline`: 11/11 suites PASS.
- E2E CLASSIC 1.21.4 (lab 25579): PASS.
- E2E HUD 1.21.4 (host 25565): PASS.
- 1.8.8: solo compilación/integridad en esta ronda; el QA funcional legacy previo sigue en
  `docs/evidence/legacy-1.8.8-classic/`.

## Pendiente para certificar (no afirmar que funciona)
- Refresco visual del BossBar segundo a segundo en cliente gráfico humano 1.21.4.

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

## Fase 6 - UX, menus, comandos y Test Mode (COMPLETADA y verificada)

### Que se hizo
- Menus GUI con `Menu`/`Menu.Kind`: principal (Jugar, Arenas, Preferencias, Ayuda), modalidades, arenas con disponibilidad, panel admin y preferencias.
- Navegacion consistente: volver, cerrar, actualizar; cada boton valida estado antes de actuar (arena ocupada, permiso, partida TEST).
- Preferencias por jugador (en memoria): perfil visual FULL/REDUCED/COMPETITIVE y sonido NORMAL/REDUCED/MUTED aplicados al HUD y a `SoundDirector`.
- Comandos: `/bed` abre menu (consola mantiene ayuda), `/bed arenas`, `/bed menu`, `/bed admin`, `/bed test iniciar|fin <arena>`; alias previos conservados.
- Test Mode: `Match.startTest()` exige 1+ miembros reales, sin jugadores ficticios, activa todos los nexos para poder probar cada marcador, marca `TEST` en sidebar, omite `results.tsv` y rechaza ingresos de no administradores. `finishTest` usa el abort/restauracion existente.
- Autocompletado contextual para `jugar <arena>`, `defensa [menu]`, `poder [1-3]` y `test <iniciar|fin> <arena>`.

### Archivos
- `core/Match.java`, `platform/RecodexPlugin.java`, `platform/ExperienceService.java`
- `src/test/java/io/recodex/bedwars/CoreTest.java`
- `tools/qa/menu_demo.cjs`, `tools/qa/run_menu_demo.py`
- Evidencia: `docs/evidence/overhaul-2026-12-22/menu-demo-2-{server,client}.log`

### Verificado
- Build 1.21.4 + 1.8.8: 11 suites PASS (Core 139 con TEST, HUD 40, Experience 74), `COMPILE PASS; jar integrity PASS`.
- E2E Purpur 1.21.4: navegacion completa de menus, preferencia ciclada y cierre; con 1 jugador la partida normal NO inicia; `/bed test iniciar` de jugador sin permiso rechazado; consola inicia TEST con 1 jugador (kit entregado); `bed test fin` restaura inventario y la arena vuelve a WAITING (`QA_PASS_MENU_DEMO_RUN`).

### Pendiente exacto
- Cliente grafico humano 1.21.4 (no certificado).
- Persistencia de preferencias entre reinicios.
- Dos arenas TEST simultaneas y tabla sistematica de permisos por comando.

## Fase 7 - UX polish, TEST hardening y QA (COMPLETADA)

### Que se hizo
- TEST: guardas de estado en `/bed jugar` (arena LIVE/FINISHED), limpieza automatica si una partida TEST queda sin miembros, `finishTest` rechaza arenas en reinicio y `/bed arenas` marca las partidas `TEST`.
- Menus: anti doble clic (debounce 200 ms, solo LEFT/RIGHT), guard de inventario y limpieza del debounce al desconectar.
- Preferencias HUD/sonido persistentes por jugador con `PreferenceStore` (Properties, escritura atomica, valores invalidos o ausentes -> defaults); carga al entrar y guardado al cambiar.
- Permiso `recodex.bedwars.play` aplicado tambien al entrar desde el menu.
- Matriz de permisos en docs/PERMISSIONS.md.

### Verificado
- Build 1.21.4 + 1.8.8: 11 suites PASS (HUD 47, Core 139); `COMPILE PASS; jar integrity PASS`.
- E2E `run_menu_demo.py` (Purpur 1.21.4, JAR final): navegacion de menus, TEST con 1 jugador, TEST con 2 jugadores, reconexion durante TEST, restauracion, finalizacion natural durante TEST con `results.tsv` sin cambios, arena de vuelta a WAITING (`QA_PASS_MENU_DEMO_RUN`).
- Regresion CLASSIC normal: `QA_PASS_CLASSIC_INTEGRATION_RUN`.

### Pendiente exacto
- Dos arenas TEST simultaneas: el aislamiento multiarena esta cubierto por las suites de Incursion/Carga, pero no hay un E2E TEST especifico con dos arenas a la vez.
- Validacion con cliente grafico humano.
- Matriz de permisos probada solo con los defaults de plugin.yml (sin plugin de permisos externo).

## Fase 8 - TEST multiarena y permisos (COMPLETADA)

### Verificado
- E2E multiarena (`tools/qa/run_multiarena_test.py`, Purpur 1.21.4): dos TEST simultaneos (endgame2 y recovery), timers independientes (4s vs 2s), sidebars aisladas, destruccion de nexo solo en su arena, finalizacion de una arena sin afectar la otra, reconexion durante TEST, restauracion total, `results.tsv` intacto y ambas arenas de vuelta a WAITING (`QA_PASS_MULTIARENA_TEST_RUN`).
- E2E de permisos (`tools/qa/run_permissions_test.py`): jugador sin admin rechazado en menu y comando; concesion/revocacion dinamica via PermissionAttachment (equivalente funcional a un proveedor externo) permite y luego retira el acceso; consola opera como admin (`QA_PASS_PERMISSIONS_RUN`).
- Build 1.21.4 + 1.8.8: 11 suites PASS (Core 139, HUD 47); `COMPILE PASS; jar integrity PASS`.

### Limitaciones reales
- Cliente grafico humano: no disponible en este entorno (sin launcher configurado); la UX de menus se valida a nivel de protocolo (apertura, slots, clicks, navegacion).
- LuckPerms no esta instalado; la prueba dinamica usa el attachment de permisos del probe QA como sustituto equivalente.

## Fase 9 - Permisos hibridos (COMPLETADA y verificada)

### Que se hizo
- `PermissionService`: deteccion de proveedor (LuckPerms/PEX/GroupManager/zPermissions/UltraPermissions/Vault o nativo),
  resolucion efectiva via Bukkit, superusuario `admin`, concesiones nativas persistentes solo sin proveedor.
- Nodos nuevos en `plugin.yml`: setup, arena, test, bypass, stats, top, reload.
- Comandos `/bed permisos [info|proveedor|diagnostico|grant|revoke]` y autocompletado.
- Studio usa `setup`; TEST usa `test`; panel admin usa `admin`; ingresar a una arena TEST exige `test`.

### Verificado
- Build 1.21.4 + 1.8.8: 11 suites PASS; `COMPILE PASS; jar integrity PASS`.
- E2E de permisos (Purpur 1.21.4, proveedor dinamico de prueba): sin admin rechazado en menu y comando;
  concesion/revocacion dinamica; `/bed permisos info` reporta `EMY-BED nativo`; grant nativo de `test`
  permite iniciar TEST sin admin; revoke nativo vuelve a `Sin permiso` (`QA_PASS_PERMISSIONS_RUN`).

### Limitacion real
- LuckPerms no esta instalado en el laboratorio: integracion efectiva probada via API Bukkit con un
  proveedor dinamico equivalente, no contra LuckPerms real.

### Pendiente exacto de las fases 2-4 del handoff
- BossBar contextual de lobby/prelobby/espectador y eventos por modalidad (existe estado/prioridades/TTL y clases por modo).
- Scoreboard de lobby/prelobby para jugadores fuera de arena y finalizacion con transicion al lobby.
- Validacion visual con cliente grafico 1.21.4.

## Fase 10 - Visual Engine V1: lobby y prelobby (COMPLETADA y verificada)

### Que se hizo
- `Hud` pasa a existir para todos los jugadores conectados: lobby y arena comparten un unico scoreboard por jugador, reutilizado al entrar/salir (sin recrearlo por actualizacion).
- Sidebar de lobby (`ExperienceService.lobbySidebar`): identidad EMY-BED, jugadores en linea, arenas publicadas por modalidad y atajos de comando.
- BossBar de lobby por jugador con `CarrierFeedback` (independiente de la barra de arena); se retira al entrar a una arena y se restaura al salir.
- Prelobby: arena, modalidad, equipos, capacidad y cuenta atras (sidebar) + BossBar CLASSIC de cuenta atras.
- Correccion: las notificaciones ActionBar ya se procesan aunque la sidebar no cambie.
- Limpieza: Hud y BossBar de lobby se eliminan al desconectar; la arena conserva su propio arbiter.

### Verificado
- Build 1.21.4 + 1.8.8: 11 suites PASS; `COMPILE PASS; jar integrity PASS`.
- E2E lobby (`tools/qa/run_lobby_demo.py`, Purpur 1.21.4): `QA_PASS_LOBBY_HUD` (sidebar+BossBar al entrar), `QA_PASS_PRELOBBY_HUD` (cambio a arena y barra CLASSIC), `QA_PASS_LOBBY_DEMO` (restauracion al salir).
- Regresiones: `QA_PASS_MENU_DEMO_RUN` (menus/TEST) y `QA_PASS_CLASSIC_INTEGRATION_RUN`.

### Pendiente exacto (V2-V5)
- CLASSIC: alertas Endgame en BossBar (el arbiter ya soporta TTL/prioridad).
- BLITZ: indicador de evento/Incursion en sidebar.
- FRACTURE: pulido de identidad visual y eventos de colapso.
- Espectador/finalizacion: transicion y scoreboard de cierre.
- Validacion con cliente grafico 1.21.4.

Arquitectura y tabla V1-V5: docs/VISUAL-ENGINE.md.

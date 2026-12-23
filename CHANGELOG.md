# Changelog
## 0.3.0-preview-dev (rama antigravity/v0.3-visual-engine-v2-v5) - 2026-12-23
- **FASE C.1 — EMY STUDIO PRO:** suite visual `/bed studio` (`§8EMY §7▸ §b§lSTUDIO`), importador blindado `MapImporter` (anti Zip-Slip, anti zip-bomb, `level.dat` raíz o nivel 1, limpieza de `uid.dat`/`session.lock`/`playerdata/`, rotación `.bak`), `StudioSession` (`Undo/Redo` 25 pasos, bloqueo por arena, restauración automática en `PlayerQuitEvent`/`onDisable`), `StudioAutoDetector` (camas, `DIAMOND_BLOCK`, `EMERALD_BLOCK`, `CHEST`, `ENDER_CHEST` `<= 15` blq con confirmación `Aplicar/Omitir`), `StudioCameraEditor` (4 pistas `INTRO`/`ESPECTADOR`/`LOBBY_ORBIT`/`KILLCAM_FRACTURE`, duración `3–15 s`, easing `LINEAL/SUAVE`, fallback `1.8.8`), `StudioArenaState` (checklist `OK/WARN/BLOCKER`, publicación bloqueada con faltantes) y vinculación `Otorgar` sin destruir bloques.
- **Scoreboard EMY-BED compacto:** título `EMY · BEDWARS` con shimmer brillante (`§b`/`§f`/`§e`), línea de evento angosta + barra de `10` segmentos sin corchetes en línea propia, compactación automática en `8` equipos (`<= 15` líneas), línea vacía limpia sobre `emy-bed.local`, `splitLegacy188`.
- **Fixes P0 Utilidades (`PLUS`):** `Bomba de Humo` ya NO da invisibilidad (nube compacta `4.0 s` en 1 ticker compartido auto-cancelable, máx `2`/equipo, `0` entidades); `Slime Pad` coloca `SLIME_BLOCK` real con `▲ SALTO` (1 uso aliado, inmunidad a caída `3 s`, máx `2`/equipo); `Cristal de Emergencia` (`Clutch Pad`) funciona en aire y bloque (`3.5 s`, frena `vy < 0`); `Recall` rebalanceado a `3 Esmeraldas`, `90 s` cooldown, `5.0 s` quieto.
- **Scoreboard & Empuje radial:** `Bajas: X  Camas: Y` (sin `B/F/C`), `Modo: Clásico/Blitz/Fracture` en colores suaves; empuje estrictamente radial (`distHoriz < 0.30` vertical neutro).
- **Firma EMY-BED (0% P2W) & Frontera de modos:**
  - `CLASSIC PURO`: `Defensa Limpia` (`<= 10` blq), `Primera Sangre`, `Eco de Herramientas`.
  - `CLASSIC PLUS`: `Humo`, `Slime Pad`, `Clutch Pad`, `Recall`, `Bounty`, `Ancla de Puente` (`24 Hierro`, anti-TNT/Fireball `20 s`, máx `2`/equipo), `Señuelo de Sonido` (`12 Hierro`, `8 s` cd, `3 s` pasos falsos).
  - `BLITZ`: reservado para `Shock Wall`, `Esmeralda Dorada` e `Intercambio Táctico`.
  - `FRACTURE`: reservado para `Reverse Pickaxe`, `Last Stand Chest` y `Kill Cam` (`LensSession`).
- **Tienda & Progresión Clean-Room MIT:** `ShopCatalog` (8 pestañas, `Quick Buy` 21 slots, filtrado estricto, `Lana <Color> x16`, proporción `17/4` junto a la barra `▰▰▰▱▱`, `NBT` limpio, `hideTooltip` en decoración), `PlayerLoadout` (armadura 4/4 permanente con casco, reemplazo in-place de espada/pico/hacha, degradación `-1` al morir).
- **`TNT` real + contador `0.00s` + empuje calibrado:** fix en `PlayerInteractEvent`, `TNTPrimed` centrado (`fuse=50`, `yield=2.8f`), `ArmorStand` marker `0.00s` (`Locale.US`, tarea de `1 tick` auto-cancelable, sonido solo en hitos `2.0/1.5/1.0/0.5/0.25s`), perfiles `classic.tnt-jump` (`5.8 / 1.58 / 0.82 / 1.65 / 1.02`) y `classic.fireball-jump` (`4.8 / 1.42 / 0.72 / 1.50 / 0.92`) con ajuste en vivo `/bed jump`.
- **Scoreboard zero-flicker:** 15 `Team` fijos (`rx_l0..rx_l14`) sin `resetScores()` por actualización, layout compacto `B/F/C`, `BELOW_NAME` (`❤`, sin `NumberFormat.blank()`), toggle `scoreboard.title-animation`.
- **`MEJORAS` minimalista (`36 slots`) + `Defensa Adaptativa` (`slot 16`):** 4 filas exactas con `Cola de Trampas (1/2/4 Diam.)`, evolución `0..5` en 1 clic y reciclaje inteligente de bloques desplazados en Action Bar.
- **`Forja de Base` real + utilidades + `CombatProfile`:** `ClassicEconomy` escala `Nv.0..4` (Esmeralda en base desde `Nv.3`), `Torre Compacta` incremental, `Pez de Plata` (`<=4`/equipo), `Golem Defensor` (`<=2`/equipo), `/bed combat <fast|tactical>`.
- **`Alma EMY` (`classic.profile: PURO | PLUS` + `/bed classic`):** `Siege Pulse`, `Auto-Collect`, `TeamPing` (`/ping`), `LootPop`, `MatchAwardsTracker` + `/bed gg`, `✦ ¡CLUTCH!`, y en `PLUS`: `Bomba de Humo`, `Slime Pad`, `Bounty`, `Clutch Pad`, `Recall`, `Turbo Gens`.
- **Compatibilidad `1.8.8`:** `setPersistent` opcional en `ClassicEconomy`/`ProjectileLaunchEvent`, títulos `<=30`, límites `Scoreboard <=40` y bytecode `major version: 52` verificado.
- **Pendiente real:** smoke test en servidor `1.8.8` real (esperando `Temurin 8` + `spigot-1.8.8.jar` vía `BuildTools`), y `FASE B.7` (invisibilidad real `4/4` + prelobby grupal `P0-1`).

## 0.3.0-preview-dev (rama codex/v0.3-reconciled, sin publicar) - 2026-12-22
- Reconciliación de PR #13, PR #16 y trabajo local de Codex en una sola línea; ver docs/RECONCILIATION-V03.md.
- Catálogo de tienda integrado como única fuente de defaults; config.yml solo documenta overrides.
- Recuperadas herramientas de QA (manifest de build, Probe, carga, tienda) y empaquetado preview en commits separados.
- Verificado: 11 suites, builds 1.21.4/1.8.8, Purpur 2416, Paper 232 y dos clientes Mineflayer en preview2 (tienda 14/14).

## 0.2.0-alpha - 2026-12-20
- FRACTURE: nuevo modo, máquina LivingCore, dos sockets por equipo, traslado atómico y retorno por timeout, muerte, salida o interrupción.
- 3 fases, 40 bloques de puentes predefinidos, zona de salto/gravedad, protección inicial y 3 ramas con 3 niveles.
- Power Draft: 12 cartas, ofertas deterministas con expiración, selección única, GUI Java y adaptador opcional Floodgate.
- Recuperación de geometría en cierre y arranque; límites y protección de celdas.
- Pruebas de núcleo y compilación multiversión; QA real con Purpur 1.21.4, dos clientes automatizados y auxiliar de eventos. Ver docs/QA-V02.md.

## 0.1.0-alpha — 2026-12-20
- Implementación original de NEXO, con 3 modos, asignación equilibrada, cuenta regresiva, reapariciones por nexo, relevo y evoluciones.
- Pulsos deterministas, puente fase, HUD, mercado y estadísticas locales.
- Arena Studio, quick-create, generación original, importación de mundos y asistente de marcadores.
- Portabilidad .rxpack con validación, snapshots de sesiones, journal y reset por lotes.
- Build reproducible con APIs fijadas y CI, pruebas de core y herramientas.
- Estado: compilación y pruebas aisladas; validación de servidor y madurez de producción pendientes.

# ZENTEX_DEPLOY — Guía de despliegue y soporte para ZentexGame

> **Documento de soporte (solo lectura / referencia).** No modifica código Java ni el servidor en
> ejecución. Objetivo: dejar listo el despliegue de **EMY-BED v0.3** en el host compartido
> **ZentexGame** — **4 GB RAM / 40 GB disco**, **Purpur 1.21.11 + Java 25**, con
> **Geyser/Floodgate** (crossplay Bedrock) + **Survival** + **Lobby** + **BedWars Beta** en la
> **misma JVM**.
>
> Fuente de verdad del aislamiento: `src/main/java/io/recodex/bedwars/platform/ZentexIsolation.java`
> (pure-Java, sin Bukkit) y las claves `standalone-lobby` / `allowed-worlds` de `config.yml`.
> Commit de referencia de la rama de trabajo: `feat/zentex-isolation-4gb` → `529dd45`
> *"feat(zentex): add opt-in standalone-lobby isolation, 250ms rate limiter & production defaults"*.

---

## 1. `server.properties` recomendados (4 GB RAM / 40 GB disco)

Valores para un host **compartido** (Lobby + Survival + BedWars en un solo proceso). Los mundos de
arena (`rx_*`) los gestiona el plugin; aquí va el servidor base.

| Clave | Valor recomendado | Motivo |
|---|---|---|
| `server-port` | `25565` | Puerto Java por defecto (ajusta si ya ocupas 25566 en local). |
| `server-ip` | *(vacío)* | Escucha en todas las interfaces; no fijar IP salvo NAT concreta. |
| `online-mode` | `true` | Servidor público: autenticación Java + skins. **Floodgate** gestiona a los
  jugadores Bedrock (UUID offline derivado del dispositivo) y es **compatible con `true`**.
  Si necesitas aceptar Java sin autenticar (offline), usa `false` — pero entonces **todos** los
  UUID pasan a modo offline (sin skins/sesión). |
| `enforce-secure-profile` | `true` | Firma de chat con `online-mode=true`. Si Geyser diera errores de
  chat firmado, probar `false` como último recurso. |
| `gamemode` | `survival` | Por defecto Survival/Lobby; las arenas BedWars usan creativo vía plugin. |
| `force-gamemode` | `false` | El plugin fija el gamemode por sesión/mundo. |
| `pvp` | `true` | BedWars necesita PvP; el plugin aplica preset/reglas por mundo-arena. |
| `level-name` | `world` | Mundo principal (Lobby/Survival según tu esquema). |
| `level-seed` | *(vacío)* | Opcional. |
| `allow-nether` | `false` | Si no usas Nether: ahorra disco y tick. Pon `true` solo si hace falta. |
| `allow-end` | `false` | Ídem (El End rarely usado en este setup). |
| `spawn-protection` | `0` | Protección por plugin/regiones, no por server.properties. |
| `max-players` | `40` | Punto de partida para 4 GB con 3 modos; sube/baja midiendo MSPT. |
| `view-distance` | `8` | Equilibrio visual/CPU en 4 GB. Las arenas son pequeñas; basta. |
| `simulation-distance` | `6` | Reduce carga de tick (entidades/chunk ticking). Sube a 8 si sobra CPU. |
| `sync-chunk-writes` | `false` | **Importante**: evita stalls de I/O al guardar chunks. |
| `network-compression-threshold` | `256` | Default; súbelo (512) solo si tienes mucho ancho de banda. |
| `entity-broadcast-range-percentage` | `100` | Default; bajar a 90 aligera en partidas grandes. |
| `enable-command-block` | `false` | Seguridad (salvo que uses mapmaking con command blocks). |
| `enable-rcon` | `false` | No exponer RCON en público. Si lo necesitas, `true` + `rcon.port` ligado a
  `127.0.0.1` y contraseña fuerte. |
| `enable-query` | `false` | No necesario; reduce superficie. |
| `broadcast-console-to-ops` | `true` | Operatividad. |
| `hide-online-players` | `false` | Listado normal. |
| `max-build-height` | `320` | Altura de mundo 1.21 (no tocar salvo límite custom). |
| `function-permission-level` | `2` | Default. |

> **Ajustes que NO van en `server.properties`:** caps de mobs, tracking, `simulation-distance` por
> mundo, distancias de spawn, etc. Van en `config/paper-global.yml`, `paper-world.yml` (por mundo) y
> `purpur.yml`. Para las arenas `rx_*` puedes bajar `simulation-distance`/`view-distance` por mundo
> para liberar CPU en BedWars.

### 1.1 JVM (4 GB totales, misma JVM para los 3 modos)

Como Lobby + Survival + BedWars comparten proceso, el heap cubre todo. Con **4 GB de RAM física**
deja cabeza al SO:

```
-Xms2G -Xmx3G -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=100
-XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:G1NewSizePercent=30
-XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20
-XX:InitiatingHeapOccupancyPercent=15 -jar purpur.jar --nogui
```

- **Java 25**: Purpur/Paper soportan Java 21+; el JAR de EMY-BED (bytecode Java 21) corre sin
  cambios en Java 25. No hay reflect sobre internos del JDK (ver §5), así que el encapsulado fuerte
  de Java 25 no bloquea al plugin.
- **Disco 40 GB**: sobran para Lobby+Survival+varias arenas (`rx_*` ≈ 10 MB c/u). Ojo: cada arena
  publicada duplica su mundo en `world_templates/` (reset de partidas). Limita nº de arenas
  publicadas y vigila `plugins/RECODEX_BedWars/world_templates/`.

### 1.2 Geyser / Floodgate (crossplay Bedrock)

- Plugins: **Geyser-Spigot/Paper** + **Floodgate** (EMY-BED los declara `softdepend: [floodgate]`,
  no son obligatorios).
- **Puerto Bedrock (UDP): `19132`** (default de Geyser). Abre UDP en el firewall; el Java sigue en
  TCP `25565`.
- Verifica builds de Geyser/Floodgate **compatibles con Purpur 1.21.11** (suelen ir por detrás de la
  versión Java; si aún no hay build para 1.21.11, baja el servidor a la última versión soportada por
  Geyser antes que romper crossplay).
- Clientes Java antigos: **ViaVersion + ViaBackwards + ViaRewind** (como en el local 25566) para
  permitir `1.8.8 → 1.21.x`.

---

## 2. Permisos (exactos, de `src/main/resources/plugin.yml`)

El `plugin.yml` fuente **no** declara `api-version` (lo inyecta el build: `'1.21'` para el JAR de
1.21.x, `'1.8.8'` legacy, `'1.13'` universal). Para 1.21.11 sigue aplicando `api-version: '1.21'`.

### 2.1 Nodo → destinatario

| Nodo | `default` | Descripción (verbatim) | Dar a |
|---|---|---|---|
| `recodex.bedwars.play` | `true` | *(sin descripción)* | **Jugadores normales** |
| `recodex.bedwars.stats` | `true` | Consultar estadisticas propias | **Jugadores normales** |
| `recodex.bedwars.top` | `true` | Consultar rankings | **Jugadores normales** |
| `recodex.bedwars.admin` | `op` | Superusuario de gestion de EMY-BED | **Staff / OP** |
| `recodex.bedwars.setup` | `op` | Studio y edicion de arenas | **Staff / OP** |
| `recodex.bedwars.arena` | `op` | Gestion de arenas en ejecucion | **Staff / OP** |
| `recodex.bedwars.test` | `op` | Partidas TEST de desarrollo | **Staff / OP** |
| `recodex.bedwars.bypass` | `op` | Saltar restricciones de laboratorio | **Staff / OP** |
| `recodex.bedwars.reload` | `op` | Recargar configuracion | **Staff / OP** |

**Resumen:** a jugador normal solo `play`, `stats`, `top` (ya son `default: true`, no hay que darlos).
Todo lo demás es `default: op` → resérvalo a staff/OP (consola también los tiene).

### 2.2 Comandos registrados (de `plugin.yml`)

| Comando | Aliases | Uso típico | Permiso que lo gobierna |
|---|---|---|---|
| `/bed` (principal) | `rx`, `recodexbw`, `rxbw`, `bed` | Menú, jugar, tienda, defensa, studio, admin | `play` (jugador) / `admin`+`setup`+`arena`+`test`+`reload` (staff) |
| `/leave` | `salir` | Salir de la partida y volver al lobby | `play` |
| `/p` | `ping` | Ping rápido al equipo (`v`,`d`,`a`,`h`) | `play` |
| `/cam` | — | Cámaras EMY Lens / Team Cam | `play` (espectador) |

Mapeo funcional (ver `docs/PERMISSIONS.md`): `play` → jugar/menú/tienda/defensa/poder/estado;
`stats` → `/bed stats`; `top` → rankings; `admin` → `/bed admin` + `/bed test`; `setup` →
`/bed studio …`; `arena` → gestión de arenas en vivo; `bypass` → saltar restricciones de lab;
`reload` → recargar config. La resolución efectiva usa `PermissionService` (LuckPerms/Vault/… o
nativo) vía `Player#hasPermission`.

---

## 3. Checklist de prueba cerrada en ZentexGame

Marca cada ítem con evidencia (log, `/bed` o capture). **No cerrar** sin evidencia vinculada
(contrato `AGENTS.md`).

### 3.1 Aislamiento Lobby / Survival / BedWars (misma JVM)

- [ ] `config.yml` → `standalone-lobby: false` (modo pasivo opt-in) y `allowed-worlds: []` salvo
      mundos explícitos. Confirmar que `ZentexIsolation.shouldHandleLobbyJoin(false, false)` = `false`
      (un jugador que entra al Lobby/Survival **no** recibe teleport, hotbar, BossBar ni Scoreboard de
      EMY-BED).
- [ ] `ZentexIsolation.shouldHandlePlayerEvent(false, inBedWarsSession=false, inArenaWorld=false,
      isStudioEditor=false)` = `false` → jugadores fuera de sesión/arena/studio quedan **intactos**.
- [ ] `ZentexIsolation.isBedWarsWorld(...)` devuelve `true` solo para `rx_*` y `allowed-worlds`;
      verificar que Lobby/Survival **no** coinciden (ningún mundo de BedWars se cuela).
- [ ] Rate limiter 250 ms (`ZentexIsolation.DEFAULT_RATE_LIMIT_MS`, `actionLimiter.allow(...,"join",…)`):
      spam de `/bed join` no satura el hilo principal.
- [ ] Con `standalone-lobby:false`, `/bed leave` **no** teletransporta a menos que se haya fijado un
      comando de lobby (`config.yml`) o hubiera snapshot previo.
- [ ] Los mundos `rx_*` y `world_templates/` están fuera de los mundos de Lobby/Survival (sin solape
      de chunks/bordes). Probar que no se puede cruzar puentes/bordes entre worlds.
- [ ] Sin `ERROR`/`Exception` en `logs/latest.log` al entrar/salir de Lobby↔Survival↔BedWars.

### 3.2 RAM estable (4 GB, heap compartido)

- [ ] Heap observado (`-XX:+PrintGCDetails` o jconsole/VisualVM): pico < ~85 % del `-Xmx`, sin
      `OutOfMemoryError` ni *full GC* frecuentes en reposo.
- [ ] **N partidas consecutivas** de BedWars (p. ej. 10) + reinicio de servidor: sin fuga de memoria
      (el heap vuelve a línea base tras `clearArena`/`onDisable`; los mapas de estado se limpian en
      `RecodexPlugin` líneas ~933/2529/4872).
- [ ] Restauración de plantilla (`world_templates` → mundo activo) sin pico de RAM/MSPT anómalo;
      usar `flushAndUpdateTemplate` (nunca copiar `world_templates/` con el mundo cargado).
- [ ] MSPT p95 estable con 1 y con carga simultánea (varias arenas + Lobby + Survival). Medir con la
      metodología de `docs/PERFORMANCE.md` (misma JVM/heap/carga; baseline vs candidato).
- [ ] `sync-chunk-writes=false` activo; sin stalls de guardado (log sin *Can't keep up!* por I/O).

### 3.3 Crossplay Bedrock (Geyser/Floodgate) + clientes Java antigos

- [ ] Cliente **Bedrock** entra por `19132` (Geyser+Floodgate), aparece en Lista, juega una partida
      BedWars completa (comprar, romper cama, ganar/perder).
- [ ] UUID Floodgate correcto y estable (el mismo jugador Bedrock conserva identidad/inventario entre
      sesiones); sin conflicto con jugadores Java con `online-mode=true`.
- [ ] **GUIs clicables** (menú de votaciones Fase A, tienda, studio) funcionan desde Bedrock: Geyser
      tiene que traducir los `ClickEvent`. ⚠️ Riesgo: el plugin usa chat **Bungee/Spigot legacy**
      (`net.md_5.bungee.api.chat.*` + `spigot()`, ver §5) — validar que los clics llegan en Bedrock.
- [ ] **BossBars** y **ActionBars** visibles en Bedrock (`BossBarService` 4-tier + `ActionBarRouter`).
- [ ] Camas: colocar/romper/restaurar cama y `sendBlockChange` sincroniza en cliente Bedrock
      (`ClassicBed` usa `BlockData` por reflexión).
- [ ] Cliente **Java 1.8.8** entra vía ViaVersion/ViaBackwards/ViaRewind y juega (preset `bedwars_classic`,
      `attack-speed`, camas legacy `BED_BLOCK`).
- [ ] Sin kicks por protocolo/versión al mezclar Bedrock + Java 1.8.8 + Java 1.21.x a la vez.

---

## 4. Rollback rápido al tag `v0.3.0-pre-public`

Tag objetivo: **`v0.3.0-pre-public`** = `3d7cb3a024ec96ba1b156df99bb9a43dfffa0aa7`
(*"fix(bossbar): unify lobby/arena BossBars via BossBarService and add configurable bossbar.yml"*,
2026-12-26 14:54 −0500).

> **Regla de seguridad (contrato `AGENTS.md`):** la rama `feat/zentex-isolation-4gb` la comparte
> Antigravity. **No** hacer `git reset --hard` ni `force-push` sobre una rama compartida. El rollback
> de **runtime** se hace desplegando el JAR del tag + restaurando configs; el de **código** se hace
> con `git revert` (历史 preservada) o construyendo el tag en detached HEAD.

### 4.1 Respaldo previo (obligatorio)

```powershell
# Bundle completo antes de tocar nada (va a C:\RECODEX\06_BACKUPS\)
git -C C:\Users\CONTABILIDAD_ASIS\.gemini\antigravity\scratch\EMY-BED `
  bundle create C:\RECODEX\06_BACKUPS\EMY-BED-pre-rollback-$(Get-Date -Format yyyyMMdd-HHmmss).bundle --all
# Copia de configs/arenas/plantillas en vivo (servidor PARADO)
Copy-Item <live>\plugins\RECODEX_BedWars\config.yml      <live>\backups\config.yml.pre-rollback
Copy-Item <live>\plugins\RECODEX_BedWars\arenas          <live>\backups\arenas.pre-rollback -Recurse
Copy-Item <live>\plugins\RECODEX_BedWars\world_templates <live>\backups\world_templates.pre-rollback -Recurse
```

### 4.2 Rollback de runtime (sin mover la rama) — recomendado

1. **Parar** el servidor de ZentexGame (con `/stop` desde consola/op; esperar *All dimensions are saved*).
2. **Obtener el JAR del tag** (build reproducible):
   ```powershell
   git -C <repo> switch --detach v0.3.0-pre-public
   # compilar SOLO si tocas Java (contrato): tools/build.py --offline  -> dist/*.jar
   git -C <repo> sha256sum dist\*.jar   # registrar SHA-256 (evidencia)
   git -C <repo> switch feat/zentex-isolation-4gb   # volver a la rama de trabajo
   ```
   *(Si ya existe un JAR publicado de ese tag en `dist/` o en el artefacto de release, usarlo directo.)*
3. **Sustituir** el JAR en `<live>\plugins\` por el de `v0.3.0-pre-public` (dejar solo **un** JAR
   `EMY-BED-*.jar`; no mezclar variantes).
4. **Restaurar** `config.yml` / `arenas/` / `world_templates/` desde `backups\*.pre-rollback` si la
   regresión viene de config/datos (si solo fallaba el JAR, no hace falta).
5. **Arrancar** y verificar: `/bed arenas` (todas en `WAITING`), `/bed studio check <arena>` →
   `✓ LISTO`, `/bed studio validate <arena>` → `Validacion correcta.`, sin `ERROR` en `latest.log`.
6. **Registrar** en el Issue/PR: SHA base (`529dd45`), SHA tag (`3d7cb3a`), comandos exactos y
   resultado real.

### 4.3 Rollback de código (history-safe)

```powershell
# Revertir el(s) commit(s) problemático(s) de la rama, preservando historial:
git -C <repo> switch feat/zentex-isolation-4gb
git -C <repo> revert --no-edit <sha-a-revertir>   # o rango  <sha-antes>..HEAD
# Push normal (NUNCA force-push a rama compartida)
git -C <repo> push origin feat/zentex-isolation-4gb
```

Si se desea "volver al tag" como estado de rama (destructoro, **solo con aprobación del titular**):
`git switch -C rollback/v0.3.0-pre-public v0.3.0-pre-public` y abrir PR desde ahí, sin pisar la rama
de Antigravity.

---

## 5. Referencias rápidas (solo lectura)

- Aislamiento: `src/main/java/io/recodex/bedwars/platform/ZentexIsolation.java`
  (`DEFAULT_RATE_LIMIT_MS=250`, `shouldHandleLobbyJoin`, `shouldHandlePlayerEvent`, `isBedWarsWorld`).
- Config: `src/main/resources/config.yml` → `standalone-lobby: false`, `allowed-worlds: []`, comando
  de lobby opcional.
- Permisos: `src/main/resources/plugin.yml` (9 nodos, §2) + `docs/PERMISSIONS.md` (matriz comandos).
- Compatibilidad/JARs: `docs/VERSION_COMPATIBILITY.md`, `docs/DEPLOYMENT.md`.
- Rendimiento (metodología de medida): `docs/PERFORMANCE.md`.
- Contrato de trabajo / auditoría: `AGENTS.md`.

*Generado como documento de soporte. No altera código Java, `config.yml`, `tools/mapgen/` ni el
servidor `127.0.0.1:25566`.*
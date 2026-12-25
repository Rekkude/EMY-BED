# EMY-BED v0.3.0-preview-dev
### CLASSIC · Táctico EMY · BLITZ 2.0 (*El Precio del Oro*) · FRACTURE

Motor multi-arena de BedWars con **JAR independiente por versión (`MC-1.8.8.jar` / `MC-1.21.4.jar`)** y carpeta de datos portable (`plugins/RECODEX_BedWars/`). Cero dependencias obligatorias (`floodgate`, `ViaRewind`, etc. son opcionales).

## Modos disponibles
- **`Clásico Puro` (`CLASSIC`):** camas reales de color, economía física (Hierro/Oro/Diamante/Esmeralda), tienda y mejoras clásicas, *Smart Defense*, *Fireball/TNT jumping*.
- **`Táctico EMY`:** votable sobre `CLASSIC`, suma las **5 herramientas EMY** (*Brújula Rastreadora*, *Regreso a Base*, *Cristal de Emergencia*, *Señuelo de Sonido*, *Ancla Puente*) y *Suministro Central*.
- **`BLITZ 2.0 · El Precio del Oro` (`BLITZ`):** camas físicas de **3 cargas** (desde prelobby), economía **100% en Oro** con drenaje (`35 s` de gracia, `-1/4s` normal, `-1/2.5s` en `CAZA`, anti-camper `×1.5`), **La Bóveda** en el centro (`Oro fijo +4/3s`), NPC **La Banca** (apuestas y *Jackpot* con CD `10 s` / `20 s`), caída `-30%` al Pozo y penalización de quiebra (`3/3` → `-1` carga).
- **`FRACTURE`:** núcleo vivo transportable entre dos sockets, 3 fases y draft de 12 cartas.

## Guía rápida para Admins (< 2 minutos)
1. **Instalar:** copia **un solo JAR** en `plugins/` según tu servidor (`MC-1.8.8.jar` para Spigot/Paper `1.8.8`, o `MC-1.21.4.jar` para Paper/Purpur `1.21.4+`).
2. **Arrancar y preparar Lobby:** inicia el servidor y otórgate OP. El Lobby se genera automáticamente en `(0.5, 65.0, 0.5)` (`Y=64`, compatible con `1.8.8`).
3. **Crear arenas en 1 comando:**
   - `/bed studio bootstrap` — crea `demo_classic`, `demo_blitz` y `demo_fracture`.
   - `/bed studio classic <id> <2-8>` — arena `CLASSIC` lista (compatible `1.8.8` y `1.21.4`).
   - `/bed studio blitz <id> <2-8>` — arena `BLITZ 2.0` con camas de 3 cargas y *La Banca*.
4. **Importar un mapa propio:** coloca tu `.zip` o carpeta con `level.dat` en **`plugins/RECODEX_BedWars/imports/`** y usa `/bed studio` → **Importar / Crear Mapa**, o `/bed studio load <id>` en vivo.
5. **Editar, validar y guardar:** usa `/bed setup <arena>` (hotbar interactiva), `/bed studio check <id>` (auditoría rápida `LISTO`/`AVISO`/`BLOQUEANTE`), `/bed studio save <id>` (actualización atómica de `world_templates/<id>/`) y `/bed studio publish <id>`.

### Comandos principales
| Comando | Uso |
| :--- | :--- |
| `/bed` | Menú de modos, salas y estadísticas (`/rx` alias legacy) |
| `/leave` | Salir de la partida al Lobby |
| `/bed admin` | Panel maestro GUI |
| `/bed setup <arena>` | Hotbar interactiva de configuración |
| `/bed reload` | Recarga atómica de YAMLs |
| `/bed test iniciar\|fin\|nightgold\|event <arena>` | Pruebas rápidas de admin |
| `/bed banca` | Menú de *La Banca* en partidas `BLITZ` |

## Estado honesto
**Preview de desarrollo.** Motor y 22 compilaciones probados (`37/37` suites automatizadas `PASS`). Arranque real verificado en Purpur `1.21.4`. No instalar sobre mundos únicos sin copias de seguridad.

---

# Histórico v0.2 — FRACTURE (NEXO)
### v0.2.0-alpha · núcleo vivo, tres fases, 12 cartas

Motor de partidas de combate por islas: protege tu nexo, disputa el relevo y elige una evolución de equipo. Cada partida tiene pulsos cambiantes y un final de colapso. No utiliza mapas, interfaces, código ni recursos de otros juegos o servidores.

## Estado honesto
**Alpha para servidor de prueba.** El motor y las 22 compilaciones se han probado. Se arrancó Purpur 1.21.4 con clientes automatizados para pruebas específicas (ver docs/QA-V02.md). No es prueba de jugabilidad humana, de todos los clientes/objetos ni de carga representativa. No instalar en una red pública ni sobre mundos o inventarios únicos. Usa un servidor aislado con copias de seguridad.

## EMY-BED v0.3 en desarrollo

En Paper o Purpur 1.21.4, `/bed studio classic demo 2` genera una arena original con camas reales, recursos físicos y Smart Defense. Los jugadores entran con `/bed jugar demo`. Sigue la [guía de CLASSIC](docs/QUICKSTART-PLAYABLE.md) para iniciar una partida y el [registro de QA](docs/QA-V03-CLASSIC.md) para ver qué se verificó en servidor. El HUD (sidebar por modo y BossBar centralizada) se documenta en [OVERHAUL-V03.md](docs/OVERHAUL-V03.md).

## FRACTURE: prueba rápida v0.2
1. Recomendada: Purpur 1.21.4 + Java 21 y JAR `MC-1.21.4` de la v0.2, **solo uno**.
2. `/rx studio fracture fractura`: crea y publica un mapa simétrico de dos equipos con dos sockets por equipo, dos puentes dinámicos (40 bloques en total) y zona central con salto/gravedad alterados.
3. Dos jugadores: `/rx join fractura`. Cada uno mantiene su inventario original al salir. La apertura protege el núcleo 60 segundos, no al jugador.
4. A los 5, 180 y 360 s se ofrecen tres de 12 cartas; usa estrella / clic derecho, `/rx draft` o `/rx draft 1`–`3`. Elige dentro de 35 s. Solo una carta activa; reemplaza la anterior. No se abre un menú por fuerza.
5. A los 120 s se abren puentes y se permite mover los núcleos. Agachado + clic derecho en tu socket activo, luego en el socket alternativo; 3 s de canalización a menos de 3 bloques. Dispones de 35 s y cooldown de 45 s. Daño mientras se ancla, salida, muerte o timeout devuelven el núcleo al socket anterior.
6. A los 420 s se cierran los puentes y se desactivan todos los núcleos; límite 540 s. Aviso 10 s antes de cada cambio. Se restaura el mapa al acabar.
7. Tres ramas exclusivas, 3 niveles: economía, fortaleza y asalto, cuestan 8/12/16 resonancias. Fortaleza incrementa integridad hasta cinco; asalto y cartas tienen caps de daño.
8. Los ataques al nexo fuera de protección restan integridad; uno cada 2 s por núcleo. Home/alternativo se representan por beacon activo y linterna marina inactiva.

La UI de cartas funciona en Java. Floodgate se intenta usar por integración opcional; si no está o falla, usa menú/comando. No se ha certificado Bedrock. No hay clases ni Combat 2.0 en esta etapa. Los mapas FRACTURE generados son de 2 equipos; las importaciones de mundos clásicos siguen disponibles en los demás modos. El editor de geometría FRACTURE importada viene en Studio 2.0.

## Instalación en 3 minutos (tras arrancar un servidor de pruebas)
1. Apaga el servidor **Spigot o Paper**. Selecciona un JAR de `JARS/` cuyo sufijo coincida con tu versión de Minecraft (p. ej. `MC-1.21.4.jar`). Instala **solo uno** en `plugins/`. Requiere el Java adecuado al servidor.
2. Inícialo, comprueba el log de habilitación y otórgate OP en el servidor privado.
3. Ejecuta `/rx studio quick cosmos 2` como administrador. Genera un mapa de dos bases y lo publica si es válido.
4. Dos jugadores ejecutan `/rx join cosmos`. La partida comienza en 12 s. Cada jugador entra con equipo inicial.
5. Rompe el nexo rival para quitarle reapariciones. En modos clásicos el núcleo es un bloque señal que permanece; en FRACTURE cambia visualmente entre dos sockets y puede ser transportado. Compra con `/rx shop` cerca de tu base (también agachado al interactuar con un bloque).
6. Captura el centro sin rivales presentes para conseguir créditos y resonancia. Elige FORJA, AEGIS o IMPULSO. En EVOLUTION y BLITZ puedes comprar un puente temporal.
7. `/rx leave` devuelve el inventario y ubicación originales. Al terminar se limpia el mapa.

`/rx list` · `/rx status` · `/rx stats` · `/rx help`

## Arena Studio
### EMY STUDIO PRO (`/bed studio`, 3 pasos)
1. **Importar:** coloca tu mapa (`.zip` o carpeta con `level.dat`) en `plugins/EMY-BED/imports/` y abre `/bed studio` → **Importar / Crear Mapa**. Se limpian automáticamente `uid.dat`, `session.lock` y `playerdata/`.
2. **Editar:** entra a la arena en **Arenas y Borradores** para usar la hotbar visual (Equipos, Generadores `Otorgar` sin destruir bloques, Cofre de Equipo / Ender Chest, Prelobby/Límites, Auto-Detectar con confirmación, Cámaras y `Undo/Redo`).
3. **Validar y Publicar:** abre **Checklist / Publicar**; cuando haya `0` bloqueantes, pulsa **PUBLICAR ARENA**. Al salir se restaura tu inventario, gamemode y posición previa.

### Comandos CLI legados
- `/rx studio create cosmos 4` genera un borrador radial original con cuatro bases y una estética derivada del ID.
- `/rx studio edit cosmos` abre el mundo para edición administrativa. En creativo puedes construir tus propias islas o cambiar las existentes.
- `/rx studio wizard cosmos`: menú de marcadores. Párate en cada spawn/generador/centro; para el nexo apunta al bloque sólido a menos de seis bloques. Cada marcador se guarda en YAML.
- `/rx studio options cosmos EVOLUTION 2 64 98`: modo, jugadores por equipo, radio, suelo de eliminación.
- `/rx studio validate cosmos`: valida los marcadores, separación, límites y suelo. Es una validación básica de integridad espacial, no de balance.
- `/rx studio exit cosmos` y `/rx studio publish cosmos`. No puede publicarse con personas dentro.
- `/rx studio unpublish cosmos`: vuelve a borrador cuando no hay partida.

El modo editor no cambia automáticamente tu modo de juego. Usa creativo de forma intencionada con permisos de administrador. No edites directamente un mundo publicado.

### Importación de mundos existentes (sin destruir el original)
1. Apaga el servidor de referencia y haz una **copia** del mundo compatible con la versión del servidor destino. No uses el mundo principal.
2. En un servidor de pruebas, coloca esa copia como carpeta `rx_mapa1` bajo la carpeta de mundos de Bukkit. Debe contener `level.dat`. No uses enlaces simbólicos ni mapas no confiables. Deshabilita command blocks y datapacks ajenos antes de cargarlo.
3. Arranca el servidor y usa `/rx studio import mapa1 4`.
4. Entra al borrador, usa Wizard para marcar equipo/centro y ajusta radio/suelo, valida y publica.
5. Si tienes un schematic, impórtalo previamente a un mundo de copia con tu editor compatible y luego sigue los pasos anteriores. Esta alpha **no lee .schem/.schematic directamente** ni traduce YAML de BedWars de terceros.

### Paquetes portables .rxpack
Con el servidor completamente apagado y sin journal pendiente:
```bash
python tools/arena_pack.py pack --server "/ruta/servidor" --id cosmos --file cosmos.rxpack --offline
python tools/arena_pack.py unpack --server "/ruta/otro-servidor" --id cosmos2 --file cosmos.rxpack --offline
```
El paquete incluye región, POI, entidades, level.dat y marcadores; no incluye datos de jugadores, UID, bloqueo del mundo, datapacks ni journal. El importador valida rutas, límites, duplicados, hashes y colisiones. Se abre como borrador para una nueva validación. Mantén la versión de los datos del mundo; **no convierte mapas entre formatos de Minecraft**. Solo utiliza mapas que tengas derecho a usar.

## Diseño del juego
| Modo | Duración máxima | Mecánicas |
|---|---:|---|
| FRACTURE | 9 min | Núcleo móvil, tres fases, 12 cartas, 3 niveles y colapso a 7 min |
| EVOLUTION | 15 min | Relevo, pulsos, tres evoluciones, puente fase, colapso a 13 min |
| BLITZ | 6 min | Mismas mecánicas con colapso a 4 min |
| CLASSIC | 15 min | Camas de dos bloques, recursos físicos y Smart Defense en arenas nuevas. Las arenas anteriores conservan balizas y créditos |

### Mecánicas originales
- **Relevo central disputable**: a 4 bloques, un solo equipo gana ingresos; si hay varios equipos presentes, se interrumpe la captura.
- **Resonancia de equipo**: cada cuatro segundos sin disputa, hasta 20. Evolución única por 8.
- **FORJA**: +1 crédito por cada ciclo de base. **AEGIS**: reducción de daño del 15%. **IMPULSO**: velocidad mientras esté activo.
- **Pulsos**: FOUNDRY (ingreso adicional), RELAY (doble resonancia), ASCENSION (descuento de bloques y puente fase de 15 s). Cambian cada minuto sin repetición consecutiva; semilla reproducible en log.
- **Puente fase**: herramienta consumible; genera hasta seis bloques de vidrio en una dirección, expira a 9 s o 15 s. Limitado a 128 bloques temporales y cooldown de un segundo.
- **Colapso**: todos los nexos pierden reaparición a dos minutos del límite. Si no se resuelve antes del límite, empate.
- **Economía virtual**: 12 créditos iniciales, hasta 500, ingresos por proximidad a generador/base y por relevo. Comprar cerca de la base. Caer reduce créditos a la mitad. No se canjea dinero real.
- **Resultados locales**: partidas, victorias y bajas persistentes por UUID. Abandonar una partida en vivo cuenta como rendición.

## Rendimiento, límites y arquitectura
- `core.Match` independiente de Bukkit y controlado por un solo propietario; semilla y reglas deterministas.
- `platform`: Bukkit, Studio, sesiones, resultados, journal, menú, HUD, eventos.
- Un scheduler por segundo para todas las arenas; tarea de reset adicional solo con trabajo pendiente, máximo 256 bloques/paso y presupuesto objetivo de 2 ms (no incluye operaciones individuales ni world.save).
- Economía, HUD y eventos sin búsqueda global de entidades o jugadores; las arenas vacías en espera no ejecutan simulación.
- No hay dependencias runtime obligatorias. Las bibliotecas de API solo se usan al compilar.
- Guardado local sin base de datos externa. Journal de coordenadas de bloques colocados, snapshot de inventario anterior antes de participar.
- El snapshot y journal aún realizan escritura local síncrona para reducir riesgo de perder datos. No hay fsync garantizado ante pérdida de energía. Las restauraciones incompletas bloquean el mapa o mantienen un snapshot; no son transacciones distribuidas.
- La carga de mapas, generation, guardado del mundo y restauración inicial son deliberadamente en el hilo de servidor. Pueden causar pausas. Los mapas cargados permanecen en memoria en esta alpha.
- Las arenas deben ser mundos de minijuegos dedicados, aislados de plugins de economía/inventario externos. En especial no usar `/reload`.

## Compilar
Python 3 y Java 21 (o superior compatible con ECJ). El script descarga las APIs exactas enumeradas en `tools/dependencies.lock.json`, comprueba SHA-256 y compila clases objetivo Java 8. El API del servidor no se empaqueta.
```bash
python tools/build.py --version 1.8.8
python tools/build.py --version 1.21.4
python tools/build.py
```
Salida `dist/`; `--offline` usa únicamente caché verificada. Compilación y pruebas CI en `.github/workflows/quality.yml`.
No es necesario compilar para usar los JAR entregados. Instala exactamente un artefacto según tu servidor.

## Ver más
- `docs/COMPATIBILITY.md`: matriz y requisitos.
- `docs/QA.md`: matriz general de pruebas y riesgos históricos de v0.1.
- `docs/QA-V02.md`: evidencias y límites de v0.2.
- `docs/ROADMAP.md`: profundidad completa, fases y criterio de entrega.

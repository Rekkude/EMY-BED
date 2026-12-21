# RECODEX BEDWARS — NEXO
### v0.1.0-alpha · primer corte ejecutable, proyecto original

Motor de partidas de combate por islas: protege tu nexo, disputa el relevo y elige una evolución de equipo. Cada partida tiene pulsos cambiantes y un final de colapso. No utiliza mapas, interfaces, código ni recursos de otros juegos o servidores.

## Estado honesto
**Alpha para servidor de prueba.** El motor puro y la compilación se han probado; todavía no se han arrancado servidores Minecraft ni jugado partidas reales. No instalar en una red pública ni sobre mundos o inventarios únicos. Usa un servidor aislado con copias de seguridad.

## Instalación en 3 minutos (tras arrancar un servidor de pruebas)
1. Apaga el servidor **Spigot o Paper**. Selecciona un JAR de `JARS/` cuyo sufijo coincida con tu versión de Minecraft (p. ej. `MC-1.21.4.jar`). Instala **solo uno** en `plugins/`. Requiere el Java adecuado al servidor.
2. Inícialo, comprueba el log de habilitación y otórgate OP en el servidor privado.
3. Ejecuta `/rx studio quick cosmos 2` como administrador. Genera un mapa de dos bases y lo publica si es válido.
4. Dos jugadores ejecutan `/rx join cosmos`. La partida comienza en 12 s. Cada jugador entra con equipo inicial.
5. Rompe el nexo rival para quitarle reapariciones. El núcleo es un bloque señal; visualmente permanece en el mapa, pero la capacidad de reaparecer se desactiva. Compra con `/rx shop` cerca de tu base (también agachado al interactuar con un bloque).
6. Captura el centro sin rivales presentes para conseguir créditos y resonancia. Elige FORJA, AEGIS o IMPULSO. En EVOLUTION y BLITZ puedes comprar un puente temporal.
7. `/rx leave` devuelve el inventario y ubicación originales. Al terminar se limpia el mapa.

`/rx list` · `/rx status` · `/rx stats` · `/rx help`

## Arena Studio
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
| EVOLUTION | 15 min | Relevo, pulsos, tres evoluciones, puente fase, colapso a 13 min |
| BLITZ | 6 min | Mismas mecánicas con colapso a 4 min |
| CLASSIC | 15 min | Nexos, crédito por base y centro, tienda básica, sin pulsos/evoluciones/puente fase |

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
- `docs/QA.md`: prueba real de aceptación y riesgos conocidos.
- `docs/ROADMAP.md`: profundidad completa, fases y criterio de entrega.

# Arquitectura — EMY-BED (FRACTURE)

Resumen grounded en la estructura recuperada en `v0.2.0-alpha` (`d67674ed3dd3fc8f19f3429ce8dc9f044d2cd040`).

| Área | Rutas principales | Responsabilidad |
| --- | --- | --- |
| Core independiente de Bukkit | `src/main/java/io/recodex/bedwars/core/Match.java`, `Fracture.java`, `LivingCore.java`, `PowerDraft.java` | Máquina de estados de partidas, fases FRACTURE, núcleos vivos (sockets/traslado/fallback), draft de 12 cartas con semilla determinista |
| Plataforma Bukkit/Spigot/Paper | `src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java`, `Arena.java`, `FractureMap.java` | Ciclo de vida del plugin, comandos `/rx`, listeners, scheduler único por segundo, mapas FRACTURE simétricos |
| Arena Studio | `src/main/java/io/recodex/bedwars/platform/Studio.java` | Creación, edición, wizard de marcadores, validación básica y publicación de arenas |
| Presentación y compatibilidad | `CarrierFeedback.java`, `DraftPresenter.java`, `FloodgatePresenter.java` | Feedback al portador del núcleo, GUI Java y puente opcional por reflexión a Floodgate/Bedrock |
| Persistencia y recuperación | `Journal.java`, `Sessions.java`, `Results.java` | Snapshots de inventario, journal de bloques colocados, estadísticas locales por UUID |
| Pruebas y empaquetado | `src/test/java/**`, `tools/build.py`, `tools/arena_pack.py`, `tools/qa/**` | Pruebas unitarias/simulación, compilación reproducible contra 22 APIs Spigot, paquetes `.rxpack` y arneses QA |

## Frontera de hilos
- Operaciones de mundo, entidades, inventarios y bloques se ejecutan en el hilo principal del servidor Bukkit.
- `core/` no depende de `org.bukkit.*` y puede probarse de forma aislada y determinista.

# Evolución hacia la plataforma definitiva
Principio: desarrollar sistemas originales, conservar el combate por islas y evitar complejidad que no se pueda medir. Sin pay-to-win. No anunciar compatibilidad ni estabilidad sin demostración.

| Etapa | Trabajo concreto | Gate de aceptación |
|---|---|---|
| 0.1 Alpha (entregado) | Core, Studio, 3 modalidades, relé, evoluciones, pulsos, tienda, puentes fase, resultados y packs, snapshots/journal | Motor y builds reproducibles; smoke test real pendiente |
| 0.2 FRACTURE y estabilización | Living Core, 3 fases, Power Draft 12 cartas, QA local (primera implementación); matriz runtime, recuperación crash-safe exhaustiva, cola de I/O y métricas avanzadas pendientes | 1.000 resets sin pérdida, 24h soak y pruebas de interacción |
| 0.3 Arena Studio 2 | Editor de límites con selección, previsualización, autocompletado del esquema, duplicar y rotar bases, plantillas de biomas, isla individual reusable, traducción de mapas propios BedWars (asistentes por formato), importación Schematic/Sponge via WorldEdit opcional, importación con preview/dry run | Construir y publicar una arena en 3 min, roundtrip real, sin modificación del original |
| 0.4 Evolution 2 | Ramas de tecnología con contrajuego, contratos cooperativos, zonas que migran, rutas de energía, objetivos secundarios, objetos modulares, director con semilla y exclusiones, editor de reglas JSON/YAML, presets por duración | Eventos componibles, telemetría de balance, sin ventaja injusta o repetición |
| 0.5 Modos originales | SIEGE, SURVIVAL cooperativo, TRIALS, DUOS, RANKED y CHAOS como perfiles del mismo motor, lobby/party/matchmaking, espectador seguro/rejoin | Suite de reglas por modo, matchmaking y reconexión comprobados |
| 0.6 Experiencia | HUD adaptable por versión, tienda configurable, menús visuales, sonidos/partículas con presupuesto, pack opcional original, accesibilidad (colores/idiomas), estadísticas/historial, misiones/cosméticos | Clientes legacy/moderno sin pack obligatorio; perfil visual ligero |
| 0.7 Servidor/red | Lazy-loading y pool de arenas, SQLite WAL local, MySQL/MariaDB opcional, proxy y colas, temporadas/ranking, migraciones de esquema y copia/restauración, API SDK/policies, integraciones de permisos/PlaceholderAPI opcionales | Prueba concurrente multiserver sin duplicación de partidas/monedas |
| 0.8 Plataforma | Adaptador exclusivo Folia (region/entity scheduler), Paper/Purpur, evaluación ViaVersion/Geyser/Floodgate/Velocity/Bungee, perfiles de combate por modo/versión | Matriz de pruebas reales documentada, no solo compilación |
| 1.0 Release | CI reproducible, firmas/checksums, licencia a decidir con titular, guías ES/EN, QA adversarial, migración, recuperación, benchmarks comparables | Sin bugs críticos conocidos; estándares de rendimiento definidos contra baseline |

## Ideas de juego que identifican NEXO
- **Circuitos de energía**: el control del centro alimenta rutas laterales; decisiones entre recursos y movilidad.
- **Islas temporales**: fases de acceso a islotes laterales ya existentes; rutas con advertencias y rutas permanentes de respaldo.
- **Contratos de equipo**: objetivos secundarios públicos y cortos que recompensan cooperación sin hacer la partida obligatoriamente larga.
- **Tecnologías incompatibles**: defensa, movilidad, producción o control, con contramedidas y techos de poder.
- **Finales alternativos**: rotación de objetivos y arenas en colapso; el director no escoge eventos que vuelvan imposible una remontada.
- **Repeticiones eficientes**: registro de acciones discretas y semillas, no video ni captura completa por tick.
- **Studio como herramienta**: mapas portables con etiquetas/capacidades y catálogo propio; validación de distancias, asimetría, seguridad, puntos de aparición y recursos.

## Objetivos mensurables (no medidos aún)
- Core estable y sin fuga de memoria; servidor 20 TPS bajo carga de referencia declarada.
- Comparar p95 de MSPT del plugin con baseline sin plugin, presupuestar eventos y partículas.
- Cero I/O de base de datos síncrono en tick; el journal debe conservar garantías y medirse con pruebas de caídas.
- Sin tareas por jugador o generador en reposo; pools de arenas con límites de memoria.
- Pruebas de APIs/Java y ejecución en servidores de cada familia, mediante CI y staging.

## Corte jugable v0.3 CLASSIC

El [PR #13](https://github.com/Rekkude/EMY-BED/pull/13) entrega un candidato con camas, economía física y defensa híbrida, con [evidencia de laboratorio](QA-V03-CLASSIC.md). Para cerrar v0.3 siguen abiertos el endurecimiento de reconexión y recuperación ([#1](https://github.com/Rekkude/EMY-BED/issues/1)), el flujo completo de plantillas de Arena Studio ([#5](https://github.com/Rekkude/EMY-BED/issues/5)) y la validación humana y de carga. Las fases posteriores siguen fuera de este corte.

## UX y Test Mode v0.3

Completado en la rama de desarrollo: menus GUI, modo TEST para QA con pocos jugadores y preferencias por jugador. Pendiente: validacion con cliente grafico humano, persistencia de preferencias entre reinicios y tabla sistematica de permisos por comando.

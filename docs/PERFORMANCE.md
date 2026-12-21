# Rendimiento — EMY-BED (FRACTURE)

Línea base histórica disponible:
- `docs/evidence/BUILD-RESULTS.txt`: benchmark *core-only* (sin Bukkit, perfil EVOLUTION, 256 miembros simulados / 8 arenas): `p50 0.002 ms`, `p95 0.012 ms`, `p99 0.023 ms`.
- **Pendiente de medir en servidor real**: TPS, MSPT (p50/p95/p99/máx), CPU, heap/RAM, pausas de GC y tiempos de restauración para FRACTURE en Purpur/Paper con carga controlada.

## Metodología requerida
1. Usar misma máquina, JVM, límites de heap, versión y build de servidor, configuración y carga al comparar baseline vs. candidato.
2. Registrar calentamiento, duración y repeticiones.
3. Medir reposo, 1 arena, carga simultánea creciente y recuperación tras partidas consecutivas.
4. No declarar mejoras de rendimiento sin comparación directa contra baseline reproducible.

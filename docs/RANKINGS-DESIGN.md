# Diseño técnico — Tops y Estadísticas Originales (EMY-BED)

> **Estado:** Diseño propuesto (no implementado aún). Sin pay-to-win, sin cálculos por tick y sin entidades innecesarias.

## 1. Principios
1. **Verificable y por modalidad:** métricas reales persistidas por UUID y modalidad (`CLASSIC`, `BLITZ`, `FRACTURE`), nunca datos ficticios ni partidas `TEST`.
2. **Cero coste en el tick principal:** las clasificaciones se recalculan solo al cerrar una partida o en un snapshot periódico acotado (por ejemplo cada 60 s), manteniendo el resultado en memoria de solo lectura.
3. **Compatible 1.8.8 y 1.21.4:** ninguna dependencia obligatoria de hologramas externos.

## 2. Evaluación de representaciones visuales
| Alternativa | Coste de servidor | Compatibilidad 1.8.8 / 1.21.4 | Riesgos | Recomendación |
| --- | --- | --- | --- | --- |
| Hologramas clásicos de múltiples ArmorStands | Medio-Alto (1 entidad por línea) | Alta | Muchos paquetes/entidades en lobby lleno | **No usar como base** |
| **Menú interactivo `/bed top`** (GUI paginada) | **Muy bajo** (0 entidades) | **Alta (nativa)** | Requiere abrir menú | **Base obligatoria (Fase R1)** |
| **Podio de campeones (Display Entities 1.20+ / Fallback ArmorStand cabeza+placa en legacy)** | Bajo (máx. 3 entidades estáticas por modalidad) | Media (requiere adaptador) | Cuidado con limpieza al recargar/apagar | **Opcional visual (Fase R2)** |
| **Cabezas flotantes animadas** | Medio (paquetes de rotación por tick) | Media | Movimiento constante genera tráfico de red | **Descartar animación por tick** |

## 3. Métricas y reconocimientos originales propuestos
- **Clasificaciones base:** Victorias, Bajas finales, Camas/Núcleos destruidos, Racha de victorias.
- **Índice de Rendimiento (no pay-to-win):** relación ponderada por modalidad (`CLASSIC` premia objetivos + supervivencia; `BLITZ` premia participación en eventos; `FRACTURE` premia defensa/traslado de núcleo).
- **Reconocimientos rotativos (sin ventajas):** *Arquitecto* (defensas completadas sin brecha), *Resonante* (control de relevo en FRACTURE), *Relámpago* (victoria más rápida en BLITZ).

## 4. Persistencia y rendimiento propuestos
- Evolucionar `Results` (actualmente `results.tsv`) hacia un almacén con esquema versionado e índice en memoria acotado (top-N por modalidad).
- Actualización **incremental** únicamente al registrar una partida no-TEST finalizada.
- Escritura atómica en archivo temporal y verificación de integridad al arrancar.

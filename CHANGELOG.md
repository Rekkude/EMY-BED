# Changelog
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

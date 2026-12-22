# Gate del preview v0.3.0-preview-dev

Estado a 2026-12-22. Decisión: **preview para revisión, no estable**. Ningún punto
pendiente debe presentarse como aprobado.

## Verificado

| Gate | Evidencia |
| --- | --- |
| 11 suites unitarias/seguridad/arnés (Core 133, pack 6, Fracture 463, Studio 37/32/107, HUD 19, Lens 94, SmartDefense 3086, Sound 8, Experience 49) | `python tools/build.py --version 1.21.4 --version 1.8.8 --offline` |
| Compilación e integridad JAR 1.21.4 y 1.8.8 (bytecode Java 8) | `dist/BUILD-RESULTS.txt`, `BUILD-MANIFEST.json` |
| CI Quality gate (11 suites + matriz de 22 APIs + empaquetado de artefactos) | workflow `Quality gate` en GitHub Actions |
| Purpur 1.21.4 build 2416: arranque con config antigua, comandos `/bed`, creación y validación de arena | `evidence/QA.md`, `docs/QA-V03-CLASSIC.md` |
| Paper 1.21.4 build 232: arranque, arena `currency`, comandos, apagado limpio | `docs/QA-V03-CLASSIC.md` |
| Purpur + 2 clientes Mineflayer: tienda con 14/14 productos (catálogo integrado sin bloque `shop:` en config) e inventarios restaurados | `docs/RECONCILIATION-V03.md` |
| QA de preview en Purpur 2416: catálogo 10 (compras, invalid/valid, rollback), defensas 20 (4 orientaciones × 5 materiales), menú contextual, arco nativo, BossBar/sonido/scoreboard y restauración | `preview-purpur-server.log`, `preview-purpur-client.log` |
| Integración CLASSIC E2E en Purpur 2416 (`endgame2`, 3 clientes Mineflayer): camas reales, hierro físico, compra SmartShop, defensa 8/8 y duplicado sin coste, reconexión, fuego amistoso bloqueado, bloqueo de reconexión en combate, rotura real de cama, victoria/derrota y restauración de inventarios | `tools/qa/run_classic_integration.py`, `docs/evidence/reconciliation-2026-12-22/classic-integration-{server,client}.log` |
| BLITZ / Incursion en Purpur 2416 (`breathqa`): control, oleada activa (Riftling/Revenant, aislamiento, guardas), reinicio y estado limpio (`QA_PASS_INC_CONTROL`, `QA_PASS_INC_ACTIVE`, `QA_PASS_INC_RESTART`, MSPT ~1,6-2,4 ms) | `tools/qa/run_incursion.py` |
| FRACTURE E2E en Purpur 2416 (`rx studio fracture fracture`, 2 clientes Mineflayer): draft GUI en vivo, colocación con journal, puente de fase, traslado/ancla/fallback, colapso, restauración de inventarios y limpieza (`FRACTURE PASS`, `QA_PASS_RESET GEOMETRY`, `QA_PASS_FRACTURE_LAB`) | `tools/qa/run_fracture_lab.py` |

## Nota de diseño / uso de Studio

- `/rx studio quick <id> <n>` seguido de `/rx studio options <id> CLASSIC ...` crea una arena `CLASSIC` válida con nexo `BEACON` heredado (`beds[i]==null`, `physicalEconomy=false`), donde `/bed defensa` no aplica. Para la experiencia CLASSIC completa con camas reales, defensa inteligente y economía física, usar `/rx studio classic <id> <n>`.
- El script legado `tools/qa/classic_recovery.cjs` espera mensajes de defensa anteriores (`Defensa completa: 7`); el plugin actual emite `Defensa N/8: M colocados; coste exacto.` / `Defensa completa (8/8)`. No debe usarse como evidencia vigente sin actualizarlo.

## Pendiente / no certificado

| Gate | Estado |
| --- | --- |
| Runtime real 1.8.8 (Paper 1.8.8 build 445 + Temurin JRE 8u514) | Smoke test PASS (`docs/evidence/legacy-1.8.8-smoke/`) y QA funcional CLASSIC completo PASS (`docs/evidence/legacy-1.8.8-classic/`): equipos, generadores, SmartShop con creditos, reconexion, bloqueo de combate, nexo BEACON, eliminacion/victoria, restauracion y limpieza en 1.8.8. Camas reales, Smart Defense, economia fisica, titulos y BossBar no disponibles en esta API (degradacion intencional; ver README de evidencia). |
| Cliente gráfico humano (Java 1.21.4) | Pendiente: requiere inicializar el launcher y descargar recursos. |
| Carga multiarena prolongada (16 clientes / 8 arenas) | Evidencia histórica en `docs/QA-V03-CLASSIC.md`; no repetida en esta ronda por RAM libre (~3 GB). |
| Mapas con estados de bloque/marcadores en plantillas Studio | No implementado. |
| Cualquier versión distinta de Purpur 2416 / Paper 232 | No verificado. |

Para repetir el gate automatizado de preview: reconstruir `classic-probe.jar` con
`tools/qa/Probe.java` + `tools/qa/PreviewChecks.java` contra el JAR 1.21.4, instalarlo
junto al plugin en un laboratorio localhost con la arena `endgame2` y ejecutar
`python tools/qa/run_preview.py --server-jar purpur.jar`.

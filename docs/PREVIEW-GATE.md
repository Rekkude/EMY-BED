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

## Pendiente / no certificado

| Gate | Estado |
| --- | --- |
| Runtime real 1.8.8 (Spigot 1.8.8) | No ejecutado: no hay JRE 8 en el equipo de pruebas; solo compilación. |
| Cliente gráfico humano (Java 1.21.4) | Pendiente: requiere inicializar el launcher y descargar recursos. |
| Carga multiarena prolongada (16 clientes / 8 arenas) | Evidencia histórica en `docs/QA-V03-CLASSIC.md`; no repetida en esta ronda por RAM libre (~3 GB). |
| Mapas con estados de bloque/marcadores en plantillas Studio | No implementado. |
| Cualquier versión distinta de Purpur 2416 / Paper 232 | No verificado. |

Para repetir el gate automatizado de preview: reconstruir `classic-probe.jar` con
`tools/qa/Probe.java` + `tools/qa/PreviewChecks.java` contra el JAR 1.21.4, instalarlo
junto al plugin en un laboratorio localhost con la arena `endgame2` y ejecutar
`python tools/qa/run_preview.py --server-jar purpur.jar`.

# Inventario del entorno (TOOLCHAIN) — EMY-BED

- **Fecha de verificación:** 2026-12-20
- **Equipo:** Windows (`FINANZAS_2`)
- **Repositorio local:** `C:\Users\CONTABILIDAD_ASIS\.gemini\antigravity\scratch\EMY-BED`

## Herramientas verificadas en `C:\RECODEX\03_TOOLS`
| Herramienta | Ruta | Versión real verificada | Uso en EMY-BED |
| --- | --- | --- | --- |
| Java (Temurin JDK) | `C:\RECODEX\03_TOOLS\jdk21\bin` | `openjdk 21.0.13.1+2-LTS` (`javac 21.0.13.1`) | Compilación (target Java 8) y pruebas unitarias |
| Python (embeddable) | `C:\RECODEX\03_TOOLS\python` | `Python 3.12.8` | `tools/build.py`, `tools/arena_pack.py`, `tools/dev_lab.py` |
| Node.js | `C:\RECODEX\03_TOOLS\node` | `v26.14.0` | Scripts QA (`tools/qa/*.cjs`) cuando haya servidor activo |
| Git | `C:\RECODEX\03_TOOLS\git` / sistema | `git 2.56.1.windows.2` | Control de versiones, ramas y verificación de bundles |
| GitHub CLI | `C:\RECODEX\03_TOOLS\gh\bin\gh.exe` | `gh 2.106.1` | Issues, PRs, autenticación `Rekkude` |
| Perl / Rust | `C:\RECODEX\03_TOOLS\perl`, `rust` | Presentes en el ecosistema | No requeridos por EMY-BED |
| Compilador ECJ | `.deps/ecj.jar` (lockfile) | Descargado y verificado por SHA-256 en `tools/dependencies.lock.json` | Compilación reproducible sin Maven/Gradle |

## Herramientas **NO** presentes en esta sesión
- **Servidores Minecraft locales** (`Paper`, `Purpur`, `Spigot`, `Folia`): sin JARs locales en el entorno de Antigravity.
- **Plugins externos** (`WorldEdit`, `FAWE`, `spark`, `Geyser`, `Floodgate`, `ViaVersion`): sin JARs locales.
- **Clientes gráficos Java/Bedrock y profilers GUI (`VisualVM`)**: no disponibles en esta sesión.

## Notas de compatibilidad local
- El Python embebible en `C:\RECODEX\03_TOOLS\python` incluye `python312._pth`, por lo que `tools/test_arena_pack.py` añade explícitamente su propio directorio a `sys.path` (corregido en commit `02d1970`).
- Ninguna herramienta de desarrollo se empaqueta en el JAR final de producción.

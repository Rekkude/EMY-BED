# Guía de contribución — EMY-BED (FRACTURE)

Gracias por contribuir a **EMY-BED** (`RECODEX BEDWARS — FRACTURE`), software libre bajo licencia **MIT**.

## Flujo de trabajo
1. Asegúrate de tener Python 3.12+ y Java 21+.
2. Revisa los Issues abiertos, `AGENTS.md`, `docs/PROJECT_STATE.md` y `docs/ROADMAP.md`.
3. Crea una rama desde `main`:
   - Codex: `codex/<tema>`
   - Antigravity: `antigravity/<tema>`
   - Comunidad: `feat/<tema>` o `fix/<tema>`
4. Mantén los cambios enfocados y haz commits pequeños con mensajes descriptivos (`feat:`, `fix:`, `docs:`, `test:`, `refactor:`, `perf:`).
5. Ejecuta la compilación y pruebas locales antes de abrir el PR:
   ```powershell
   python tools/build.py --version 1.21.4
   python -m unittest tools/test_arena_pack.py
   ```
   (Para validar toda la matriz de APIs: `python tools/build.py`.)
6. Abre un Pull Request usando la plantilla `.github/PULL_REQUEST_TEMPLATE.md` indicando comandos ejecutados, resultados reales y limitaciones conocidas.

## Reglas esenciales
- No uses `force-push` ni hagas commits directos sobre `main`.
- No incluyas binarios de servidores, mundos de prueba, credenciales, cachés ni archivos de terceros sin licencia compatible.
- No confundas compilación exitosa con certificación runtime en servidor real.
- Mantén el diseño original de **FRACTURE** y sin mecánicas pay-to-win.

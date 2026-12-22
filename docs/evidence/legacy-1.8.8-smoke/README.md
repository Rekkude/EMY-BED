# Smoke test real 1.8.8 - EMY-BED 0.3.0-preview-dev

Fecha: 2026-12-22. Rama: `codex/v0.3-reconciled`. Servidor y datos aislados en
`build/legacy-188-lab` (ignorado por git), solo `127.0.0.1:25583`, offline-mode, sin RCON ni query.

## Entorno usado

| Componente | Version / build | Origen | SHA-256 |
| --- | --- | --- | --- |
| JRE | Temurin JRE 8u514-b01 (`jdk8u514-b01`, portable, x64 Windows) | Adoptium API `api.adoptium.net/v3/assets/latest/8/hotspot?...image_type=jre&os=windows` | `24c1162da5716dc261a57544a9a97ab302f5b3bd425ebea68769a39a29af3efe` |
| Servidor | Paper 1.8.8 build 445 (`paper-1.8.8-445.jar`, PaperSpigot-445) | PaperMC API `fill.papermc.io/v3/projects/paper/versions/1.8.8/builds` | `7ff6d2cec671ef0d95b3723b5c92890118fb882d73b7f8fa0a2cd31d97c55f86` |
| Plugin | `EMY-BED-0.3.0-preview-dev-MC-1.8.8.jar` (205.545 B) | `python tools/build.py --version 1.8.8 --offline` | `fc80cd30a7902c78e65a579f33ce7f0eacb791ba468b144bbde2721ebf3134a0` |

Ambos SHA-256 coinciden con los publicados por las APIs oficiales de Adoptium y PaperMC en el
momento de la descarga. Java 21 (Temurin 21.0.13.1) no se modifico; el JRE 8 se usa por ruta absoluta.

## Resultado por paso

| Paso | Resultado |
| --- | --- |
| Compilacion `python tools/build.py --version 1.8.8 --offline` | PASS: 11 suites; `1.8.8: COMPILE PASS; jar integrity PASS; 205545 bytes` |
| Arranque completo (`Done (3.2s)`, PaperSpigot-445, MC 1.8.8) | PASS |
| Carga de `plugin.yml` y listeners (`Enabling RECODEX_BedWars v0.3.0-preview-dev`) | PASS |
| `/bed help` en consola | PASS: `/bed lista \| jugar <arena> \| salir \| tienda \| defensa \| poder [1-3] \| estado \| stats \| studio` |
| `bed lista` | PASS: sin salida porque no hay arenas publicadas (`0 arenas`); `bed help` posterior confirmo que la consola seguia procesando comandos |
| Apagado limpio (`stop`) | PASS: `Disabling RECODEX_BedWars`, guardado de mundos y exit code 0 |

## Excepciones o warnings de API legacy

- Sin excepciones ni stack traces. Sin avisos de API legacy del plugin.
- El propio plugin informa: `EMY-BED 0.3.0-preview-dev; 0 arenas. API base 1.8.8; compatibilidad runtime no certificada.`
- Unico WARN: modo offline/inseguro del servidor de laboratorio (esperado).

## Reproduccion

```powershell
python tools/build.py --version 1.8.8 --offline
python tools/qa/run_legacy_smoke.py --download   # primera vez; luego sin --download
```

El script verifica los hashes fijados, extrae el JRE 8 en `build/legacy-188-jre8`, prepara
`build/legacy-188-lab` y guarda `docs/evidence/legacy-1.8.8-smoke/server.log`.
Log de esta ejecucion: `docs/evidence/legacy-1.8.8-smoke/server.log` (`LEGACY_SMOKE_PASS`).

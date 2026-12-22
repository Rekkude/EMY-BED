# QA Legacy Playable 1.8.8 - CLASSIC funcional real

Fecha: 2026-12-22. Rama `codex/v0.3-reconciled` (commit base `b24a7f1` + QA legacy).
Servidor, mundos y datos completamente aislados en `build/legacy-188-lab` (ignorado por git),
solo `127.0.0.1:25583`, offline-mode, sin RCON ni query.

## Entorno

| Componente | Version / build | SHA-256 |
| --- | --- | --- |
| JRE | Temurin JRE 8u514-b01 (portable, x64 Windows) | `24c1162da5716dc261a57544a9a97ab302f5b3bd425ebea68769a39a29af3efe` |
| Servidor | Paper 1.8.8 build 445 (`paper-1.8.8-445.jar`) | `7ff6d2cec671ef0d95b3723b5c92890118fb882d73b7f8fa0a2cd31d97c55f86` |
| Plugin | `EMY-BED-0.3.0-preview-dev-MC-1.8.8.jar` (205.545 B) | `fc80cd30a7902c78e65a579f33ce7f0eacb791ba468b144bbde2721ebf3134a0` |
| Clientes | Mineflayer 4.32.0, protocolo 1.8.8, 3 bots (`LegQA_A/B/C`) | - |
| Probe QA | `legacy-probe.jar` (solo consola, nunca empaquetado) | `93359e8638b313e89f2e856868a261c07bbdc3726d59b2d76e9c1a60cd4c71e0` |

Java 21 (Temurin 21.0.13.1) no se modifico; el JRE 8 se usa por ruta absoluta.

## Cobertura real ejecutada (`QA_PASS_LEGACY_CLASSIC`, 65,6 s, 0 errores)

Arena desechable `legacyqa` (`rx studio quick` + `options CLASSIC 2 64 98`): nexo BEACON heredado
y creditos virtuales; en 1.8.8 no existe BlockData, por lo que camas reales, Smart Defense y
economia fisica estan estructuralmente fuera de alcance (verificado: `rx studio classic tryclassic 2`
responde "Camas reales requieren Bukkit con BlockData" sin dejar artefactos).

| Fase | Resultado |
| --- | --- |
| Equipos y kit | PASS: 2 equipos (A+C vs B), espada + 32 lana, inventarios originales ocultos |
| Generadores | PASS: creditos de base cada 3 s junto al generador propio (12 iniciales) |
| SmartShop positivo | PASS: compra lana x32 por 6 creditos exactos; ventana de 90 slots |
| SmartShop negativo | PASS: espada (18 creditos) denegada con "Recursos insuficientes", sin entrega ni cargo |
| SmartShop bulk negativo | PASS: shift x4 inasequible denegado sin debito |
| SmartShop anti-duplicacion | PASS: dos clicks protocolo simultaneos -> 1 sola compra (cooldown 175 ms), lana +32 exacta y conservacion exacta de creditos |
| Smart Defense | PASS (no disponible): responde "Defensa disponible cerca de tu cama" / menu inaccesible; sin camas no aplica en 1.8.8 |
| Colocacion de bloques | PASS: 1 bloque real via protocolo, journal registro exactamente 1 celda |
| Reconexion | PASS: "Partida recuperada", posicion y estado de partida conservados |
| Fuego amistoso | PASS: dano entre companeros rechazado sin bajar salud |
| Bloqueo de combate | PASS: sale en combate -> sin reconexion, inventario original restaurado (2 diamantes), kit retirado |
| Destruccion de nexo | PASS: BEACON enemigo destruido via dig real, anuncio y `anchor1=false` |
| Eliminacion y victoria | PASS: con nexo caido, muerte final -> "Eliminado.", "Victoria del equipo 1", inventarios originales restaurados (A=3/B=5 diamantes, sin kit) |
| Limpieza | PASS: bloque colocado -> AIR tras reset, journal eliminado, sin sesiones, BEACONs restaurados, arena WAITING 0/4 |
| Apagado | PASS: `stop` limpio, exit code 0, sin excepciones |

## Diferencias 1.8.8 vs 1.21.4 (comparativa con `run_classic_integration.py` en Purpur 2416)

| Aspecto | 1.21.4 (Purpur 2416) | 1.8.8 (Paper 445) |
| --- | --- | --- |
| Camas reales | Si (RED_BED head/foot via BlockData) | No: `rx studio classic` rechazado ("requieren Bukkit con BlockData") |
| Economia | Fisica (hierro/oro/diamante/esmeralda) + tienda con precios materiales | Virtual: creditos de base; precios en creditos |
| Smart Defense | Shell 8/8 con coste exacto y duplicado sin coste | No disponible (depende de cama real) |
| Titulos Victoria/Derrota | Paquetes `set_title_text` recibidos | No: `sendTitle` no existe en 1.8.8; victoria solo por chat (`MatchFeedback` hace no-op) |
| Sidebar/BossBar | Paquetes scoreboard/bossbar | Scoreboard disponible; BossBar no existe en 1.8.8 (HUD degrada sin fallo) |
| Mecanica CLASSIC nucleo | Identica: fases, reconexion, combate, nexo, eliminacion, restauracion | Identica |

La suite 1.21.4 completa (`QA_PASS_CLASSIC_INTEGRATION_RUN`) se reejecuto despues de esta fase
sobre el mismo commit (ver `docs/evidence/reconciliation-2026-12-22/classic-integration-*.log`)
y sigue en verde; no se toco codigo del plugin en esta ronda (solo herramientas QA).

## Incompatibilidades reales de API registradas

- `Bukkit.createBlockData` / `org.bukkit.block.data.*` ausentes -> `ClassicBed.supported()==false`;
  camas reales, `studio classic`, Smart Defense y economia fisica bloqueados con mensajes claros.
- `Player.sendTitle(String,String,int,int,int)` / `sendActionBar` ausentes -> `MatchFeedback`
  hace no-op (diseñado); la informacion llega por chat.
- `Entity.setPersistent` ausente -> los proyectiles en arenas legacy usan el path sin persistencia
  (sin fallo; no se ejercito arco en 1.8.8 porque la oferta BOW es null sin BlockData).
- `World.setKeepSpawnInMemory` cubierto por reflexion en `Studio.open` (warning benigno si falta).
- Nombres de material antiguos (`WOOL`, `ENDER_STONE`, `WOOD`) resueltos por `Studio.material`.

## Reproduccion

```powershell
python tools/build.py --version 1.8.8 --offline
python tools/qa/run_legacy_smoke.py --download        # primera vez: JRE 8 + Paper 445 verificados
python tools/qa/build_legacy_probe.py --install       # probe QA (solo lab)
python tools/qa/run_legacy_classic.py                 # suite funcional completa
```

Logs: `legacy-classic-server.log`, `legacy-classic-client.log`, `summary.json` en este directorio.

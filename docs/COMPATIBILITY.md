# Compatibilidad multiversión
Fecha de corte: 2026-12-20. El código fuente se compila por separado contra cada API, lo que también evita incompatibilidades binarias al cambiar los tipos de la API (como InventoryView y gamerules).

| Familia | APIs incluidas | JVM orientativa del servidor |
|---|---|---|
| Legacy | 1.8.8, 1.9.4, 1.10.2, 1.11.2, 1.12.2 | Java 8/11, según build |
| Transición | 1.13.2, 1.14.4, 1.15.2, 1.16.5 | Java 8/11/16, según servidor |
| Moderna | 1.17.1, 1.18.2, 1.19.4 | Java 16/17, según servidor |
| Moderna reciente | 1.20.4, 1.20.6, 1.21.1, 1.21.4, 1.21.11 | Java 17/21, según servidor |
| Nueva numeración | 26.1, 26.1.2, 26.2, 26.3, 26.4.1 | Java 25 para Paper 26.1+ |

No es una certificación runtime universal. Purpur 1.21.4 fue probado por separado en QA local; el resto de versiones corresponde a compilación. Se han usado artefactos API reales de Spigot y cada build tiene su descriptor de API cuando procede. Las builds intermedias no listadas y servidores Paper/Purpur deben probarse en entornos reales. No se garantiza compatibilidad 1.7 ni futuras. Folia queda explícitamente fuera hasta implementar schedulers por región/entidad. Velocity, BungeeCord, ViaVersion, Geyser/Floodgate son integraciones previstas, no certificadas. No se recomienda exponer versiones antiguas sin mantenimiento a Internet.

Fuentes oficiales:
- https://docs.papermc.io/paper/getting-started/ — Java requerido por versiones.
- https://docs.papermc.io/paper/dev/folia-support/ — modelo de regiones y schedulers.
- https://hub.spigotmc.org/javadocs/spigot/org/bukkit/WorldCreator.html — creación/carga de mundos.
- https://hub.spigotmc.org/nexus/content/repositories/snapshots/org/spigotmc/spigot-api/ — artefactos API utilizados (URLs y SHA-256 exactos en tools/dependencies.lock.json).

## Evidencia v0.3 CLASSIC

En Windows 11 con Java 21 se ejecutó un recorrido de partida con clientes Java de protocolo en Purpur 1.21.4 build 2416 y un recorrido de economía base en Paper 1.21.4 build 232. Las pruebas no certifican clientes gráficos, Bedrock ni otras versiones de servidor. El modo de arenas nuevas con camas y generadores físicos usa APIs modernas; las arenas anteriores siguen siendo compatibles con su esquema de balizas y créditos. Ver [QA de CLASSIC](QA-V03-CLASSIC.md) para commits, alcance y resultados.

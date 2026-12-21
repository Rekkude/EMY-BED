# Quality Gate y prueba real
## Lo validado
- Pruebas deterministas de estados, equipos, economía, eliminación, colapso, límite temporal, evolución, semillas, caps y 1.000 ciclos de partida.
- Microbenchmark aislado del core, 8 arenas/256 miembros simulados, no es medición real de servidor.
- Pruebas de paquetes con fixtures sintéticos: ida y vuelta, no sobrescritura, journal pendiente, path traversal, checksum inválido, ID inválido.
- Compilación, integridad ZIP, comprobación de bytecode Java 8 y ausencia de inclusión de clases Bukkit por cada JAR.
- Resultados medidos en BUILD-RESULTS.txt.

## Aún pendiente: pruebas de servidor
Usa servidores locales aislados con EULA aceptada por el operador y versiones de Java correctas. No pruebes primero con inventarios reales.
1. Smoke test en cada versión: habilitar/deshabilitar, comando help y creación rápida.
2. 2 clientes reales: entrar, elegir equipo automáticamente, countdown, partida completa, derrota y reaparición, anulación de nexo, espectador, empate y victoria.
3. Verifica que los puentes y la tienda funcionan con mano principal/secundaria; no duplicar por shift, número, drag o clic doble.
4. Comprueba que no se puede interactuar con contenedores, puertas, mecanismos, bloques ajenos a la lista de permitidos ni usar teleports/comandos de otros plugins.
5. Simula salida, caídas, reinicio limpio y proceso interrumpido tras colocar bloques. Antes/después: inventario exacto (incluida armadura, offhand donde exista, nivel, efectos y posición), auditoría de journal y bloques.
6. Importa un mundo pequeño propio, usa Wizard, exporta un pack y reimpórtalo bajo otro ID. Prueba formato/versiones con mapa de copia.
7. Prueba 2/4/8 equipos, 1–4 miembros por equipo, 1/5/10/16 arenas. Mide TPS/MSPT p50/p95/p99, CPU, heap, GC, pausas de carga/guardado, disco y tráfico mediante spark/JFR; registra hardware y versión.
8. Haz soak test 24 h y 1.000 resets bajo carga real. Verifica que no quedan snapshots, tareas, entidades, chunk tickets ni journals huérfanos tras cada ciclo.
9. Prueba interoperabilidad con plugin de permisos, protección y chat. El aislamiento actual no reemplaza la auditoría de un servidor de producción.
10. Prueba cliente de distintas versiones, anticheat y proxy en staging antes de habilitarlos.

## Riesgos/decisiones del primer corte
- Nexus representado por bloque señal que permanece al desactivarse; no hay animación de destrucción aún.
- Afuera de arena se intenta recuperar posición original. Si el mundo anterior no está disponible o el inventario tiene tamaño distinto, la sesión se conserva y se expulsa al jugador para proteger datos.
- Scoreboard anterior se restaura en memoria; tras reinicio se vuelve al scoreboard principal. No se serializa scoreboard externo.
- Desconectarse durante partida equivale a rendición. Rejoin con ventana segura queda pendiente.
- No usar mundos con scripts, bloques de comandos, inventarios valiosos, regiones conflictivas o datapacks desconocidos. La protección por eventos es limitada y no garantiza seguridad contra todos los plugins.
- El journal no utiliza fsync por bloque; una pérdida de energía/disco puede perder datos recientes. El reset por lotes reduce trabajo pero no garantiza tiempo máximo por tick, especialmente world.save.
- Los límites por defecto son de seguridad y configurables; no hay evidencia de TPS real bajo esos límites.
- Los paquetes se validan por integridad, no por autenticidad; únicamente importar mapas de confianza.

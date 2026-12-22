# EMY DEV LAB — primer recorrido CLASSIC

- Base Antigravity: ecee83e3366f686936bae368edf763c173f04141 (PR #12). El código heredado termina en b946edc.
- Candidato: 0b598d8af0b0ef7f3158af5e5fe5af5a5225c373 (Issue #1).
- Entorno: Windows 11, Temurin 21.0.13.1+2, Purpur 1.21.4 build 2416 (51aafbc) en 127.0.0.1:25577, Mineflayer 4.32.0, dos clientes Java de protocolo 1.21.4. JARs de servidor obtenidos y comprobados con los hashes de tools/qa/README.md.
- Inicio de JVM: java -Xms384m -Xmx1400m -jar purpur.jar --nogui. Servidor de laboratorio con EULA aceptado, RCON y query desactivados. Los mundos, logs completos y binarios viven bajo build/ y dist/.

| Control | Resultado |
| --- | --- |
| Base: python tools/dev_lab.py --version 1.21.4 | 11/11 suites. Simulación de ocho arenas y 256 miembros: p50 0.002, p95 0.009, p99 0.017 ms |
| Candidato: python tools/build.py --version 1.8.8 --version 1.21.4 | 11/11 suites (861 aserciones Java + 6 pruebas Python), compilación e integridad en ambas API |
| Arena Studio, consola Purpur | /bed studio quick baseline 2 → unpublish baseline → options baseline CLASSIC 2 64 98 → validate baseline → publish baseline. Validación y publicación correctas. La arena se volvió a cargar tras reiniciar |
| Recorrido con clientes | Cuenta atrás, equipo, kit, tienda y compra con créditos virtuales. Ambos clientes recuperaron 3 y 5 diamantes originales al salir |
| Defensa automática, node baseline.cjs --classic-defense | Ocho bloques de lana visibles para un cliente y registrados en el journal. Descuento exacto de ocho unidades. El segundo uso confirmó 8/8 y no descontó más lana |
| Limpieza | Journal de baseline ausente y directorio de snapshots sin archivos tras el reset |
| Colocación manual | Sin confirmar en base y candidato. El bloque sondeado no cambió durante la espera |
| Rendimiento en Purpur | Una observación alrededor del arranque: TPS 5 s / 1 min = 19.99 / 20.0. MSPT durante el recorrido, ventana de 5 s: 1.5 promedio, 0.7 mínimo, 15.7 máximo. Sin comparación de carga controlada |

SHA-256 del JAR 1.21.4 ensayado: cee2a145dd2e1a4accd6e1317b62df455d5fd8ff83d08a6259ae40ae8a60f51a.

Para repetir la prueba, copiar tools/qa/baseline.cjs a build/client-qa junto con Mineflayer 4.32.0. Con la arena baseline publicada en CLASSIC y el servidor en build/emy-dev-lab, ejecutar node baseline.cjs --classic-defense desde build/client-qa. Al ver CLIENTS_CONNECTED, preparar mediante consola los 3 y 5 diamantes en los inventarios iniciales de QA_A y QA_B, respectivamente. Revisar el journal y los snapshots después de que termine. El caso de colocación manual es informativo y debe leerse aunque el proceso termine con código cero.

Sigue pendiente la destrucción de camas reales de dos bloques, economía física, final de partida por derrota, reconexión, interacción manual verificada, flujo completo de Studio 2.0 y verificación de HUD, BossBar, audio y cámara desde el cliente. Paper independiente y cliente gráfico quedan pendientes. El tiempo de CPU y la RAM no se midieron.

## Camas reales en Purpur

Candidato f036af1c90d98f2bb6a69930a80d82b2f204812b. Las 11 suites pasaron y se verificó la compilación para 1.8.8 y 1.21.4. SHA-256 del JAR 1.21.4: 5a47e5edf011496947551b359ba196bf34b6f8c58136e9ef1726c574c5cad70d.

Con el mismo Purpur del laboratorio, ejecutar /bed studio classic realbeds 2. Instalar Probe solo en el laboratorio, copiar tools/qa/classic_beds.cjs a build/client-qa y ejecutar node classic_beds.cjs. El script imprime dos intervenciones de consola: traslado de BedQA_A a la base rival y derrota controlada de BedQA_B. El golpe a la cama se envió desde el cliente de protocolo. Los clientes comprobaron ambas orientaciones, rechazo de rotura propia y retiro de ambos bloques al romper la cabecera enemiga. Los mensajes confirmaron victoria y recuperación de ambos inventarios. Tras el reset, /bed studio validate realbeds confirmó que los dos pares volvían a cumplir geometría, orientación y soporte. Purpur emitió avisos de movimiento rápido durante el traslado de QA.

Quedan pendientes la detección y publicación de una cama importada desde el editor con cliente gráfico, la rotura de la mitad de los pies como segundo caso y la recuperación de una cama tras un cierre abrupto.

## Economía, feedback y recorrido de Studio

Candidato 600ad1cede1f45fd359d4ae3860290c14d7d2cb8. Dos compilaciones con el mismo SHA-256 del JAR 1.21.4: ff6dfa4cfca97ac3221c627680a052cce4bc451881364f6649afa4bf2cd2fff1. Compilación e integridad también aprobadas en API 1.8.8. Las 11 suites aprobaron.

| Servidor | Prueba | Resultado |
| --- | --- | --- |
| Purpur 1.21.4 build 2416 | node classic_economy.cjs --bossbar | Dos clientes recogieron hierro/oro generados. Compra de 32 lanas por 4 hierros. Probe observó entidades de diamante y esmeralda. El cliente recibió el HUD de economía física, paquetes de sonido y alta/baja de BossBar. Restauración de inventarios aprobada |
| Purpur 1.21.4 build 2416 | node studio_tour.cjs | Cliente administrador abrió borrador, reservó y liberó sesión, seleccionó región y consultó previsualización. El recorrido desplazó al espectador y restauró sus coordenadas al cancelar y finalizar |
| Paper 1.21.4 build 232 (12d8fe0) | EMY_LAB_PORT=25578 node classic_economy.cjs --bossbar --base-only | Creación y publicación de arena CLASSIC, dos clientes, hierro/oro, compra de lana, HUD, sonido, alta/baja BossBar y restauración aprobados |

Para repetir en Purpur, publicar una arena nueva con /bed studio classic currency 2. Ejecutar la prueba desde build/client-qa con Probe de laboratorio instalado y ejecutar rxqa currency CoinQA_A cuando el cliente lo solicite. En Paper, usar el JAR oficial build 232 (SHA-256 5ee4f542f628a14c644410b08c94ea42e772ef4d29fe92973636b6813d4eaffc) en otro directorio, puerto 25578 y el modo --base-only. Para el recorrido, crear un borrador con /bed studio create tourlab 2 y habilitar temporalmente op TourQA en el servidor aislado. El cliente de prueba desactiva su simulación de movimiento porque el primer intento de economía fue desconectado por coordenadas inválidas emitidas por Mineflayer.

Paper durante la partida, lectura puntual: TPS 1 min 19.88. MSPT 5 s promedio/mínimo/máximo 1.5/0.6/33.5. La ventana de un minuto incluyó un máximo de 747.5 ms durante la ventana que abarcó arranque y preparación del mundo. Estas lecturas de un host no constituyen una comparación de rendimiento ni un ensayo multiarena.

La prueba de cámara cubrió paquetes y desplazamiento, sin inspección gráfica. La de sonido verificó recepción de paquetes, sin escucha humana. Sigue pendiente validar la captura y aplicación de plantillas en Arena Studio 2.0, recuperación tras caída, reconexión representativa, carga multiarena y un cliente gráfico.

## Defensa híbrida y cierre de partida

Candidato 03def862e38dc728415851dbbf4a496299b1c467. JAR 1.21.4 SHA-256: 6395405cefc9c88026f4aa0990ce813b43380965ca97525fddb55a1a005e4c24. Volvieron a pasar las 11 suites y las verificaciones de los JAR para 1.8.8 y 1.21.4.

En Purpur 2416, ejecutar node classic_beds.cjs --hybrid con Probe, sobre la arena realbeds. Seguir las dos líneas CONSOLE impresas por el script. Los intentos iniciales de colocación junto a y encima de la cama expiraron. En el sondeo junto a la cama, el evento de interacción llegaba con el soporte denegado, sin evento de colocación. Tras permitir el uso normal de los soportes pasivos al colocar lana, el cliente puso un bloque manual junto a la cama y Smart Defense completó los siete restantes. Se descontaron ocho lanas en total. Los dos clientes volvieron a verificar protección propia, destrucción del par enemigo, victoria y restauración de inventarios. En el servidor, /bed studio validate realbeds aprobó tras el reset, el journal desapareció y no quedaron snapshots. La colocación directamente encima de la cama queda fuera de este resultado.

Comprobaciones pendientes para certificar una release: recorrido humano, reconexión, caída abrupta, ensayo de carga multiarena y matriz operativa fuera de 1.21.4.

## Continuidad desde c6db753 · estabilidad y Studio

- Implementación de reconexión CLASSIC: una oportunidad por partida, 30 segundos del reloj de arena, posición con suelo y fuera de la ventana de combate de ocho segundos. El jugador recupera el mismo estado de partida sin volver a recibir el kit. Si expira, se retira al participante y el snapshot original vuelve al siguiente login. Los modos restantes conservan su ciclo de salida.
- El snapshot se fuerza a disco antes de entrar. Se pide a Bukkit guardar los datos restaurados antes de eliminar el snapshot. El journal registra una vez cada celda distinta por partida y las recupera al arrancar.
- Purpur 2416, dos clientes reales de protocolo: reconexión inmediata con posición y lana exactas, vencimiento con victoria rival, y cierre forzado del proceso después de save-all flush. Se constataron ocho celdas del journal limpias, dos inventarios originales recuperados y ausencia de snapshots al terminar. El primer intento de la comprobación tras reinicio usó una consulta vanilla sobre un chunk descargado y expiró; Probe repitió la comprobación cargando la celda en Bukkit. Esto prueba reinicio del proceso tras guardado explícito, sin inferencia sobre pérdida de alimentación.
- Studio en Purpur 2416: creación de borrador, selección de una celda, captura, guardado rxtpl, carga desde menú, previsualización, aplicación, deshacer, reaplicación y publicación. El cliente verificó el bloque y su retirada. Primer intento del menú en espectador expiró; el recorrido de edición aprobado se ejecutó en creativo.
- Plantillas de este corte: hasta 512 bloques decorativos de estado por defecto, aplicación aditiva sobre aire, una última aplicación deshacible por sesión. La importación consiste en cargar un archivo propio .rxtpl validado en el repositorio de plantillas. Camas, marcadores, contenedores, estados complejos y WorldEdit requieren su propio flujo.
- Cliente gráfico: SKLauncher está instalado en el host, pero su lista local no contiene 1.21.4. Los resultados publicados corresponden a Purpur y clientes de protocolo. No se efectuaron cambios en perfiles ni cuentas del launcher.

### Carga progresiva · Purpur 1.21.4 build 2416

Windows 11, Java 21, heap 384–1400 MiB, servidor exclusivo en 127.0.0.1:25580, dos clientes Mineflayer 4.32.0 por arena y defensa automática por cliente. Ocho mapas cargados, con 1/2/4/8 partidas activas en secuencia. Se mantuvo cada etapa activa 18 s tras armar las defensas; las muestras inicial y final se separaron 12 s. TPS corresponde a la media móvil de un minuto. MSPT es el promedio nativo de cada muestra, no un percentil. CPU equivale a núcleos ocupados por el proceso, RSS es memoria residente y GC indica diferencias entre muestras.

| Arenas | Clientes | TPS 1 min (inicio → fin) | MSPT (inicio → fin) | Heap final MiB | RSS MiB | CPU núcleos | GC eventos/ms | Entidades (inicio → fin) | Salida y limpieza |
| --- | ---: | --- | --- | ---: | ---: | ---: | --- | --- | ---: |
| 1 | 2 | 20.002 → 20.054 | 1.315 → 0.968 | 584.1 | 1218.7 | 0.125 | 0/0 | 2 → 4 | 8.00 s |
| 2 | 4 | 19.995 → 20.040 | 1.106 → 0.872 | 542.8 | 1226.5 | 0.148 | 1/13 | 4 → 8 | 7.98 s |
| 4 | 8 | 20.011 → 20.053 | 1.320 → 1.252 | 721.8 | 1355.2 | 0.152 | 0/0 | 8 → 16 | 8.11 s |
| 8 | 16 | 19.978 → 20.026 | 2.028 → 2.465 | 732.5 | 1489.0 | 0.224 | 1/21 | 16 → 30 | 8.27 s |

El tiempo final incluye la espera de resultado de siete segundos y el sondeo de salida. Todas las etapas terminaron sin snapshots ni journals activos. Es una prueba corta de defensas y generadores con clientes estacionarios. PvP sostenido, soak, latencia remota y calidad audiovisual humana requieren ensayos separados.

Reproducción: Lab dedicado build/classic-load-lab con Purpur, caché del servidor, plugin, Probe, EULA autorizado y server-ip=127.0.0.1 / server-port=25580. Instalar Mineflayer 4.32.0 en build/client-qa y copiar allí classic_load.cjs. Ejecutar python tools/qa/run_classic_load.py. Para la recuperación, usar el laboratorio separado build/classic-recovery-lab en puerto 25579, instalar Probe, copiar classic_recovery.cjs y ejecutar python tools/qa/run_classic_recovery.py --allow-process-kill.

### Candidato de desarrollo aec8212

JAR 1.21.4 de 161713 bytes, SHA-256 09e0638bc3029aeb192b6940abd50c95df4963242e4e0af24ae2caa80faaad80. Pasaron 11 suites y la compilación e integridad para API 1.8.8 y 1.21.4.

- Purpur 2416, opción --simulate-torn-tail: se cortó el proceso tras un guardado explícito y se añadió un fragmento de registro sin LF para simular una última escritura incompleta. El reinicio verificó las ocho celdas del journal, ambos bloques de la cama y los dos inventarios originales. La restauración tras pérdida de alimentación sigue pendiente.
- Defensa híbrida al sur: una colocación manual por el cliente más siete piezas automáticas, ocho lanas descontadas. Paquetes de ActionBar de defensa y título de victoria confirmados. El adaptador retiró las dos mitades al recibir el evento de rotura del pie. Este caso de rotura usó un evento Bukkit sintético de Probe tras dos intentos de cliente que expiraron en la arena recovery.
- Paper 232: se repitió el recorrido de economía base, compra, HUD, audio, BossBar y restauración de inventario con el corte 3e158ac. La carga 1/2/4/8 y el recorrido de plantillas también usaron 3e158ac. El cambio posterior de aec8212 afecta la lectura del journal al recuperar el mundo.

En la arena realbeds del mismo candidato se repitió la defensa híbrida con una colocación manual y siete automáticas, con camas este/oeste. El modo --foot de classic_beds.cjs confirmó una rotura de pie enviada por el cliente; el servidor retiró las dos mitades. El traslado a la base y la eliminación rival se ejecutaron desde consola. El caso terminó con victoria, inventarios restaurados y journal ausente.

### CLASSIC Endgame (661abe7)

Purpur 1.21.4 build 2416, dos clientes Mineflayer y reloj adelantado mediante Probe. Pasaron colapso, daño fuera del borde, empate, mensaje de recuperación de inventario y verificación de los cuatro bloques de cama restaurados. Preparar el fixture de recuperación anterior, instalar Probe actualizado, copiar classic_endgame.cjs a build/client-qa y ejecutar python tools/qa/run_classic_endgame.py. La rampa se verificó en el núcleo. Queda pendiente una partida a ritmo normal.

Build offline con --version 1.8.8 --version 1.21.4, 11 suites e integridad de ambos JAR. JAR 1.21.4 SHA-256 d35011263cd38eafce38dbeaf397453798b08d9903044a41847d4c2911f265ca.

### Endgame CLASSIC a ritmo normal

Purpur 1.21.4 build 2416 en Windows, dos arenas simultáneas y cuatro clientes Mineflayer. Código del JAR 6cf3ff4 y prueba 0ecab30. Probe dio el inventario inicial y trasladó tres clientes al centro después del colapso. El reloj avanzó exclusivamente con el scheduler del servidor.

| Aserción | Evidencia automatizada |
| --- | --- |
| Colapso | 779.960 s y 779.962 s desde el aviso de inicio. Los cuatro clientes comprobaron ausencia de camas cerca de sus bases. |
| Borde | Llegaron los paquetes de reducción, el diámetro final de 32 bloques y la retirada del borde personal al salir. Los tres clientes en el centro quedaron sin daño. |
| Reconexión | Un cliente volvió durante el cierre, recibió la confirmación de partida recuperada y mantuvo su inventario de partida. |
| Derrota | Un cliente fuera del borde recibió 13 pulsos de daño, con intervalos de 953 a 1013 ms, y fue eliminado. El rival recibió la victoria. |
| Empate | La otra arena llegó a la fase final y empató a los 899.959 s. |
| Restauración | Regresaron los cuatro inventarios originales con 1, 2, 3 y 4 diamantes. Probe confirmó las cuatro mitades de cama de la arena del empate después del reset. |

Repetición sobre el fixture de recuperación en localhost:25579. Instalar el plugin y Probe actualizados, copiar classic_endgame_normal.cjs a build/client-qa y ejecutar python tools/qa/run_classic_endgame.py --normal. El runner crea endgame2 si falta. El modo sin --normal repite la regresión con reloj adelantado.

Los paquetes prueban que el servidor envía el límite visible al cliente moderno. Queda pendiente observarlo en un cliente gráfico y jugar el cierre con jugadores humanos. En 1.8.8 solo se valida la compilación e integridad del JAR.

Al cierre pasaron la regresión acelerada y las 11 suites con python tools/build.py --offline --version 1.8.8 --version 1.21.4. Los JAR compilados de nuevo coinciden con los entregados.

- 1.8.8 SHA-256 18ef6e6b12574687feea37b7045f55fe39eb337d90abaaeab313e92cc164a038
- 1.21.4 SHA-256 1374bfd2c4dabd50335bdb89579bf79d1d4c98698cfb5471f3fff5012c26a99f

### Last Breath (c86b215)

Purpur 1.21.4 build 2416, tres clientes de protocolo en BLITZ con `last-breath-test: true`. Una cama física fue destruida. Probe provocó las derrotas y el daño de interrupción. Los clientes comprobaron ambos clics de rescate, interrupción, reanimación a 1 HP en 2948 ms desde el aviso e inventario intacto. La segunda derrota fue definitiva y al salir regresaron los diamantes del inventario original.

Las pruebas de núcleo cubren Classic desactivado, opt-in, cama intacta, límites de 300 y 60 ticks, vacío, golpes simultáneos, desconexión del último compañero y recompensas. Las 11 suites y ambos JAR pasaron con `python tools/build.py --offline --version 1.8.8 --version 1.21.4`. El ensayo interactivo solo se ejecutó en 1.21.4. Comandos y fixture en [tools/qa/README.md](../tools/qa/README.md).

### Last Breath e Inner Regen experimental (8a21f78)

Purpur 1.21.4 build 2416. Con ambas opciones activas en BLITZ, el cliente de protocolo de Inner Regen recibió el primer pulso a 3005 ms y cuatro más a intervalos de 1994 a 2002 ms. Subió de 4 a 14 HP y bajó de 20 a 10 puntos de hambre. Verificó ralentización II, límite y cooldown, cancelación por movimiento y daño, y ausencia de regeneración natural durante la espera. El ensayo 1.21.4 detectó que Shift necesita el adaptador de PlayerInputEvent, además de conservar PlayerToggleSneakEvent para la API antigua.

Núcleo: 123 aserciones, incluyendo rescates con exactamente 60 ticks restantes y rechazo con menos, ayuda concurrente, ambas desconexiones y limpieza al terminar. Pasaron las 11 suites y compilación e integridad para 1.8.8 y 1.21.4. El comportamiento de juego en 1.8.8 y el ensayo humano quedan pendientes. Reproducción en [tools/qa/README.md](../tools/qa/README.md).

Last Breath en la misma configuración pasó con tres clientes. Se verificó el rechazo de ataque, colocación, drop, tienda y cambio de arena durante el derribo, además de la interrupción, el rescate en 2930 ms, la segunda muerte y el retorno de inventario.

Reinicio ordenado separado en Purpur con un jugador todavía derribado. Tras reiniciar, el cliente recuperó sus dos diamantes originales y pudo entrar y salir de una partida nueva sin arrastrar el derribo ni el canal anterior.

### Candidato para prueba humana de BLITZ

Purpur 1.21.4 build 2416 con ambas opciones habilitadas. La prueba combinada inicia Inner Regen en el rescatador y confirma que el rescate termina a 1 HP sin curación, débito de hambre ni lentitud residual para el ayudante. Inner Regen repitió cinco pulsos (primer pulso a 2983 ms, intervalos de 1999 a 2001 ms).

Probe ejercitó la ruta legacy con PlayerToggleSneakEvent en Purpur. Al soltar Shift se canceló el pulso y desapareció lentitud II. Se verificó limpieza tras una derrota con cama y, al desconectarse con concentración activa, la reconexión restauró salud y hambre sin lentitud residual. Esta prueba cubre el adaptador, no un servidor ni cliente 1.8.8 real.

Pasaron las 11 suites y la compilación e integridad de los JAR 1.8.8 y 1.21.4. No se repitió Endgame a 15 minutos. [Guía humana de cinco escenarios](PRUEBA-HUMANA-BLITZ.md).

Captura final del JAR bf9d88a en el laboratorio: QA_PASS_RESCUE_REGEN_OVERLAP, QA_PASS_LAST_BREATH (2961 ms), QA_PASS_REGEN_CLEANUP y QA_PASS_INNER_REGEN. SHA-256 1.21.4: a7a5b52763622e5ef1d7f874bfbe8b2a26800eb33f29f2c1deaf407d0b066b02.

### SmartShop (e9e73ac)

Purpur 1.21.4 build 2416 con clientes de protocolo y Probe. CLASSIC verificó compra directa, lote x4, reabastecimiento, indicadores de fondos, entrega en pila existente y reutilización del hueco que libera el pago. Inventario sin espacio y fondos insuficientes no cobraron ni entregaron. Un doble clic de inventario no compró; cinco intentos en el mismo tick con 24 lingotes solo entregaron un lote y cobraron 4. La ventana siguió abierta al cambiar de categoría.

Tras reiniciar Purpur en BLITZ, reaparecieron Favoritos y el producto marcado. Una compra debitó exactamente 6 créditos y entregó 32 bloques. Al reconectar se descartó el stock de partida y no reapareció la ventana. Reproducción en [tools/qa/README.md](../tools/qa/README.md). Pasaron las 11 suites y compilación 1.8.8/1.21.4. El runtime 1.8.8 y la prueba humana quedan pendientes.

### Incursion BLITZ (cf2c042)

Purpur 1.21.4 build 2416, cinco clientes distribuidos entre BLITZ y CLASSIC. La oleada generó Riftling y Revenant respetando el límite global de dos, con cero criaturas en CLASSIC. Probe confirmó daño de Revenant sin efecto wither, interrupción de Inner Regen, bloqueo de daño contra derribados, bases y otra arena, y rechazo de cambios de bloque. La prueba cobró cuatro créditos de recompensa como máximo, observó retirada sin criaturas restantes y restauró el inventario al salir.

Muestra corta con la misma población y posiciones, ocho lecturas de MSPT medio móvil por condición: mediana 1.387 ms sin incursión y 1.640 ms con dos criaturas, diferencia +0.253 ms. TPS mediana 20.0 en ambas al redondear. Los clientes se mantuvieron fuera de persecución durante las muestras. El dato describe este laboratorio y no estima carga sostenida de combate.

Pasaron las 11 suites (133 aserciones en CoreTest) y los JAR 1.8.8/1.21.4. La incursión requiere API de entidades no persistentes y no se activa en 1.8.8. [Configuración y reproducción](../tools/qa/README.md).

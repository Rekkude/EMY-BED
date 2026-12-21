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

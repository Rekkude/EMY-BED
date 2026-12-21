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

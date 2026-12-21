# FRACTURE v0.2 — QA y límites
**Fecha:** 20 de diciembre de 2026 (hora Perú).
**Servidor de prueba:** Purpur 1.21.4 build 2416, Java 21.0.13.1, sandbox localhost; 2 clientes Mineflayer 4.32.0. Servidor local autorizado por el operador, offline exclusivamente para QA. Los JAR distribuidos no incluyen Mineflayer, Purpur, Mojang ni el auxiliar Probe.

## Regresión v0.1 sobre servidor real
- Arranque, creación rápida de mapa y validación.
- Dos clientes se conectaron, entregaron 3 y 5 diamantes originales, se unieron a la arena, recibieron kit y comenzaron partida.
- Un cliente compró 32 lanas adicionales en GUI; el saldo virtual y respuesta del mercado se procesaron.
- Ambos salieron y recuperaron las cantidades originales. No quedó snapshot ni journal pendiente.
- **La colocación de bloques por paquete de cliente no quedó confirmada**. Mineflayer requirió deshabilitar física automática tras cambios de dimensión (paquetes de movimiento inválido); por tanto no se presenta como prueba de construcción vanilla completa.

## Prueba v0.2 en Purpur
- Nueva creación `rx studio fracture fracture` y validación.
- Dos clientes entraron y eligieron una carta mediante GUI Java.
- Un BlockPlaceEvent sintético real fue aceptado por los listeners del plugin en Purpur, con journal; no equivale a un bloque colocado manualmente por un jugador.
- La fase FRACTURE creó exactamente 40 bloques GLASS. Ambos equipos tenían un núcleo.
- El auxiliar de QA de consola efectuó la reubicación de jugadores y disparó PlayerInteractEvent para probar captura/anclaje. El núcleo llegó al socket autorizado alternativo y el segundo núcleo regresó al anterior por vencimiento del plazo.
- COLLAPSE eliminó los 40 bloques, destruyó la capacidad de reaparición y los dos clientes recuperaron sus inventarios. Reset comprobó sockets, puentes, journal y snapshots vacíos.
- El tick rate se aceleró (40 y 100): **no es un benchmark, ni recorrido humano, ni prueba de combate real**. Las pruebas en clases validan el caso CRITICAL, locks y daño al núcleo; sus efectos de combate todavía requieren cliente real.
- Tras verificar los inventarios, slimes del lobby de prueba mataron a los clientes estacionarios. Esto no fue una pérdida atribuida al plugin; ese mundo externo no es controlado por la arena. En la prueba de reinicio se utilizó dificultad peaceful.
- La pequeña mejora final de acceso por reflexión a clases no públicas de Floodgate fue compilada en toda la matriz. El ciclo posterior de crash usó el JAR final. No hubo Geyser/Floodgate conectado: no hay certificación del formulario Bedrock.

## Cierre forzado de proceso y recuperación (JAR final)
1. Inició otra copia del servidor de QA con dos clientes y partida FRACTURE.
2. Un jugador transportó el núcleo; los puentes estaban activos y se añadió un bloque de lana mediante evento de QA. Se comprobó la presencia de dos snapshots y journal.
3. Se ejecutó `save-all flush` y se mató deliberadamente el proceso Java, con el núcleo en CARRIED, sin deshabilitación normal de plugins.
4. Al reiniciar la instancia, se comprobaron los cuatro sockets restaurados, los 40 bloques ausentes, los bloques de lana de prueba eliminados y journal limpio.
5. Ambos clientes se reconectaron; recibieron exactamente los 3 y 5 diamantes de sus inventarios originales y no conservaron el kit. Snapshots eliminados.
**PASS:** restauración tras cierre de proceso con guardado previo. Esto no certifica pérdida de energía, corrupción de disco, transacciones con otros plugins o todos los estados de sesión.

## Métricas de compilación / core
- 69 verificaciones de NEXO, 1.000 ciclos simulados anteriores.
- 463 verificaciones de FRACTURE, incluida cobertura de las 12 cartas, semilla, cooldown, canal de anclaje, muerte, desconexión, timeout, exclusión, fases y niveles.
- 6 casos del empaquetador de arenas con fixtures.
- 22 JAR compilados, comprobación ZIP, bytecode Java 8, sin clases Bukkit embebidas. El benchmark del core del build mide el perfil EVOLUTION previamente existente, **no FRACTURE ni MSPT real**.

## Limitaciones y próximos gates
- Configuración de FRACTURE de dos equipos y un mapa generado: geometría editable/importable avanzada queda para Studio.
- Certificar cliente Java humano, ataque/colocación de bloques por paquetes, PvP, movimiento, anticheat, desconexión durante PvP real y todos los eventos de cartas.
- Certificar Floodgate/Geyser en dispositivo Bedrock/mando. Presenter nativo es opcional y falla hacia GUI/comando.
- Otras 21 APIs: únicamente compilación. Legacy queda experimental; no se ha arrancado cada servidor. No se certifica Folia, ViaVersion ni Purpur de otras versiones.
- Resultados de rendimiento y carga real pendientes. Se modifican solo 40 celdas de puente y cuatro marcadores; no hay escaneo volumétrico. Journal de v0.1 aún realiza flush local por colocación y guardado de mundo síncrono durante recuperación/reset.
- La recuperación tras reinicio **aborta** la partida y restaura mapa/inventarios; no reanuda la partida en curso.
- En QA se observó un error de DNS de autenticación Mojang en el entorno offline y advertencias de movimiento del bot por teletransporte de prueba. No se ocultaron; no impidieron los checks anteriores.
- No usar el plugin auxiliar en producción. No desplegar públicamente esta alpha sin pruebas adicionales.

Ver evidencia reproducible de las sesiones en RESULTADOS/QA-EVIDENCE.txt y código de prueba en tools/qa/.

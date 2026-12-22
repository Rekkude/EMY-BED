# QA local (no es código de producción)
Estos scripts y el plugin Probe son exclusivamente para reproducir los ensayos en un servidor aislado; **jamás instalar Probe en producción**. El auxiliar permite teleport controlado desde consola y genera eventos Bukkit sintéticos en el servidor para ejercitar el adaptador. No aparece en ningún JAR distribuido de RECODEX.

Requiere:
- Java 21, Python 3, Node.js, ECJ y el JAR oficial Purpur 1.21.4 build 2416.
- Solo si el operador acepta el EULA de Minecraft, configurar eula.txt en una carpeta de prueba. No iniciar si no acepta.
- Configuración localhost (127.0.0.1:25577), modo offline solo para los clientes automáticos, sin conexiones públicas. Restaurar online-mode=true para servidores reales.
- Obtener Purpur de https://api.purpurmc.org/v2/purpur/1.21.4/2416/download (SHA-256 del utilizado: 5d5e7fbac52581f468768260a6ca3fa5879dcb7839ecf2bfbba342a1c639793d).
- El bootstrap necesita el servidor original: https://piston-data.mojang.com/v1/objects/4707d00eb834b446575d89a61a11b5d548d8c001/server.jar (SHA-256 1066970b09e9c671844572291c4a871cc1ac2b85838bf7004fa0e778e10f1358). Emplear cache/mojang_1.21.4.jar si Java no puede descargarlo. No se redistribuye ninguno de los JAR de terceros.
- Instalar mineflayer@4.32.0 bajo build/client-qa, colocar baseline.cjs y fracture.cjs allí. Copiar los dos run_*.py directamente bajo build/.
- Crear build/server-baseline con el JAR alpha v0.1, iniciar y ejecutar `rx studio quick baseline 2`; apagarlo. Colocar Purpur como build/purpur-1.21.4.jar. Ejecutar `python build/run_baseline.py`.
- Para v0.2: copiar el servidor de prueba bajo build/server-v02, quitar JAR v0.1, instalar exclusivamente el JAR v0.2 para 1.21.4. Compilar Probe.java con ECJ contra la API y JAR v0.2, empacar clases y probe-plugin.yml como plugin.yml en un JAR de QA separado; instalarlo solo en la carpeta de test. Ejecutar `python build/run_fracture.py`.
- Se acelera tick rate durante la prueba de fases para reducir espera. No vale como benchmark de carga, ni test de recorrido humano.
- Ensayo de cierre abrupto: copiar server-v02 ya apagado y restaurado bajo build/server-crash, mantener el módulo QA aislado, usar dificultad peaceful, copiar crash.cjs a build/client-qa y run_crash.py a build/. Ejecutar `python build/run_crash.py`. **Este script mata deliberadamente el proceso del servidor de pruebas** después de `save-all flush`. No ejecutarlo en producción ni apuntarlo a mundos reales.

### Last Breath experimental

En un laboratorio aislado, usar un mapa de camas físicas preparado con Arena Studio. Con el servidor detenido, configurar su archivo de arena con `mode: BLITZ` y `last-breath-test: true`. CLASSIC ignora esta opción. Se requieren camas reconocidas por la API moderna. La prueba usa la arena `breathqa`, una copia de `endgame2` con su YAML, `level.dat` y directorio `region`, con nombre de mundo `rx_breathqa` y sin copiar `uid.dat`.

Compilar e instalar el plugin y Probe. Copiar `tools/qa/last_breath.cjs` a `build/client-qa` y ejecutar `python tools/qa/run_last_breath.py`. Probe rompe la cama y provoca daño mediante el servidor. Mineflayer inicia ambos intentos de rescate con interacción de protocolo.

### Inner Regen experimental

Añadir `inner-regen-test: true` al YAML de `breathqa` en BLITZ, con el servidor detenido. Puede coexistir con Last Breath. CLASSIC ignora ambas opciones. Copiar `inner_regen.cjs` al mismo directorio de clientes y añadir `--regen` al comando anterior. El cliente comprueba los pulsos, hambre, ralentización, cooldown y cancelaciones. Para volver a concentrarse tras una cancelación, hay que soltar y pulsar Shift otra vez.

La prueba habilita ambas opciones en la misma arena. Inner Regen desactiva allí la regeneración natural por saciedad y por dificultad pacífica, y conserva las fuentes existentes de curación de combate. El primer pulso cuesta 2 puntos de hambre al cumplir 3 s; los siguientes llegan cada 2 s. Iniciar un rescate válido sustituye la concentración activa. El enfriamiento empieza al terminar o cancelar la concentración.

Para probar el reinicio ordenado con un jugador todavía derribado, ejecutar el runner con `--restart`. Esta variante detiene e inicia otra vez solo el laboratorio en localhost:25579 y comprueba el inventario original y la entrada a una partida nueva.

### SmartShop

Entrar a la base y ejecutar `/bed tienda`. Clic izquierdo compra un lote, Mayús + clic izquierdo compra cuatro, y clic derecho marca o retira el favorito. Las categorías y favoritos se guardan por UUID. El cofre de reabastecimiento repite el último producto comprado en la partida. Los lotes se cobran y entregan completos o se rechazan.

Para repetir la prueba, usar Purpur 1.21.4 build 2416 en el laboratorio de recuperación localhost:25579, con `endgame2` en CLASSIC físico y `breathqa` en BLITZ. Instalar Probe y el JAR actualizados, copiar `smart_shop.cjs` a `build/client-qa` y ejecutar `python tools/qa/run_smart_shop.py`. Reinicia el laboratorio entre modos para comprobar persistencia. `--mode classic` o `--mode blitz` ejecuta solo uno.

### Incursion experimental

Activar solo en una arena BLITZ preparada. En su YAML, bajo `incursion`, configurar `enabled: true`, `zones: [[0.5, 121, 0.5]]` con coordenadas de suelo neutral del mapa, y opcionalmente `start`, `duration`, `entities`, `rewards`, `radius`, `riftling-damage` y `revenant-damage`. El límite global `incursion-global-limit` está en config.yml. Se requiere la API de entidades no persistentes para evitar restos tras un cierre. El JAR 1.8.8 compila con la incursión desactivada.

QA local: usar `breathqa` y `endgame2` del laboratorio con Probe e instalar `incursion.cjs` en `build/client-qa`. En breathqa habilitar Last Breath e Inner Regen, establecer inicio 5 s, duración 35 s, presupuesto de 4 entidades y 4 créditos, radio 10 y ambos daños en 2. Fijar el límite global en 2. Ejecutar `python tools/qa/run_incursion.py`. El runner mide control e incursión y reinicia el servidor aislado con la oleada activa para comprobar la recuperación.

# Primera prueba humana de BLITZ experimental

**Requisitos.** Purpur 1.21.4 build 2416, Java 21, JAR de desarrollo para 1.21.4 y tres clientes. Usar un servidor aislado. Un operador prepara el mapa; los jugadores solo necesitan `recodex.bedwars.play` (habilitado por defecto).

**Preparación.** En consola, crear el mapa de prueba con `bed studio classic humano 2`. Detener el servidor y editar el archivo de la arena `humano.yml` dentro de `plugins/RECODEX_BedWars/arenas`. Conservar los marcadores y las camas. Establecer:

```yaml
mode: BLITZ
last-breath-test: true
inner-regen-test: true
```

Reiniciar y ejecutar `bed studio validate humano`. Unirse con `/bed join humano` en orden A, B, C para que A y C compartan equipo. Usar `/bed leave` para salir y `/bed estado` para consultar la partida. No editar CLASSIC. Repetir con partida nueva cuando una prueba consuma el rescate.

| Escenario | Qué comprobar |
| --- | --- |
| 1. Rescate | B rompe la cama de A y C y derrota a A. C hace clic derecho sobre A y se queda quieto 3 s. A vuelve a 1 HP, conserva el inventario y su siguiente derrota es definitiva. Mientras está derribado, A no puede comprar, atacar, construir ni soltar objetos. |
| 2. Interrupción y plazo | C inicia el rescate y se mueve o recibe daño. A no revive. Con menos de 3 s restantes, otro intento no debe revivirlo. Confirmar eliminación al expirar los 15 s. |
| 3. Inner Regen | Con salud reducida y hambre suficiente, mantener Shift quieto. Verificar el primer corazón a los 3 s, los siguientes cada 2 s, coste de 2 puntos de hambre por pulso, máximo de cinco corazones, lentitud II y enfriamiento de 8 s. |
| 4. Ambas habilidades | C, con salud reducida, empieza a concentrarse y enseguida hace clic derecho en A derribado. Debe completarse el rescate sin curar ni cobrar hambre a C. En otra ronda, saltar o atacar durante la concentración debe cancelarla. |
| 5. Salida y reconexión | Salir o desconectarse mientras aparece lentitud II. Verificar recuperación del inventario y los efectos previos al entrar. Repetir tras morir con la cama intacta. BLITZ experimental trata la desconexión como abandono de la partida. |

Anotar arena, escenario, resultado, versión del cliente y, si falla, pasos y hora. Probar por separado en CLASSIC solo el control negativo: Shift no activa Inner Regen y una derrota sin cama no ofrece rescate.

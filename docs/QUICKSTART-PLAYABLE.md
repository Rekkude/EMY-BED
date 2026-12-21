# Guía rápida de instalación y prueba — EMY-BED (v0.3-dev)

## 1. Requisitos
- Servidor **Purpur** o **Paper** `1.21.4` (aislado, con copia de seguridad).
- **Java 21**.
- Instalar **un solo JAR** en `plugins/`: `RECODEX-BedWars-0.2.0-alpha-MC-1.21.4.jar` (compilado con `python tools/dev_lab.py --version 1.21.4`).

## 2. Crear una arena CLASSIC (admin)

En Paper/Purpur 1.21.4 con Java 21:

```text
/bed studio classic demo 2
/bed studio validate demo
```

La arena generada se publica si pasa la validacion. Incluye camas de dos bloques, hierro y oro en cada base, diamantes en los islotes y esmeraldas en el relevo. El mercado cobra recursos del inventario. Usa `/bed studio unpublish demo` para editar; sal del mundo con `/bed studio exit demo` antes de publicar. Las arenas CLASSIC anteriores con balizas y creditos conservan ese comportamiento.

## 3. Comandos de jugador (`/bed` o `/rx`)
- `/bed jugar <arena>` (`join`) — entrar a la partida.
- `/bed tienda` (`shop`) — abrir tienda cerca de tu base.
- `/bed defensa` (`defense`) — completar automáticamente los bloques faltantes de la protección clásica de **8 bloques** (solo `CLASSIC`, con lana real, sin estar bajo ataque).
- `/bed estado` (`status`) — estado actual de la partida y del nexo/cama.
- `/bed poder [1-3]` (`draft`) — elegir carta en `FRACTURE`.
- `/bed salir` (`leave`) — salir y restaurar el inventario original.

## 4. Comandos Arena Studio 2.0 (admin)
- `/bed studio2 session <arena>` — adquirir bloqueo exclusivo de edición.
- `/bed studio2 pos1` / `pos2` / `selection` — seleccionar región y revisar presupuesto de preview.
- `/bed studio2 templates` — listar plantillas `.rxtpl` guardadas.
- `/bed studio2 undo` / `redo` / `release` — deshacer, rehacer y liberar la sesión.
- `/bed studio2 worldedit` — comprobar si WorldEdit está disponible (detección opcional).

## 5. Recorrido opcional de un borrador

Como administrador, entra al borrador con `/bed studio edit <arena>` y cambia a espectador. Ejecuta `/bed studio tour <arena>` para iniciar. Repite el comando para cancelar. El recorrido devuelve al espectador a la posicion inicial al finalizar o al cancelar.

## 6. Validacion

Consulta [el registro del laboratorio](QA-V03-CLASSIC.md) para versiones exactas, pruebas y limitaciones. El recorrido automatico de Studio, camas reales y economia CLASSIC se valida en un servidor aislado, con clientes de protocolo. La sesion grafica, el flujo completo de plantillas de Studio 2.0 y las pruebas de carga y reconexion siguen pendientes.

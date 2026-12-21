# Guía rápida de instalación y prueba — EMY-BED (v0.3-dev)

## 1. Requisitos
- Servidor **Purpur** o **Paper** `1.21.4` (aislado, con copia de seguridad).
- **Java 21**.
- Instalar **un solo JAR** en `plugins/`: `RECODEX-BedWars-0.2.0-alpha-MC-1.21.4.jar` (compilado con `python tools/dev_lab.py --version 1.21.4`).

## 2. Crear una arena CLASSIC rápida (admin)
```text
/bed studio quick demo 2
/bed studio unpublish demo
/bed studio options demo CLASSIC 2 64 98
/bed studio validate demo
/bed studio publish demo
```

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

## 5. Estado honesto
Esta guía describe el flujo actual implementado en PR #12. La orientación automática de camas reales de 2 bloques, generadores físicos de hierro/oro/diamantes/esmeraldas y la prueba completa con clientes en servidor aislado siguen pendientes antes de certificar v0.3.

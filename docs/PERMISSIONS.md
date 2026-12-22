# Matriz de permisos y comandos v0.3

Permisos base:
- `recodex.bedwars.play` (por defecto: todos) - jugar y usar comandos de partida.
- `recodex.bedwars.admin` (por defecto: operadores) - Studio, panel de administracion y modo TEST.

La consola de servidor actua como operador (tiene ambos permisos).

| Comando | Jugador autorizado | Administrador | Consola | Resultado esperado / rechazo |
| --- | --- | --- | --- | --- |
| `/bed` | Sí | Sí | Ayuda de texto | Jugador: abre menú principal. Consola: lista de comandos. |
| `/bed menu` | Sí | Sí | No | Jugador: menú. Consola: `Solo jugadores`. |
| `/bed jugar <arena>` (`join`) | Sí (necesita `play`) | Sí | No | Entra a la arena. Sin `play`: `Sin permiso`. En TEST ajeno: `Arena en modo TEST: solo administradores`. En partida: `Arena en partida`. |
| `/bed salir` (`leave`) | Sí | Sí | No | Sale y restaura inventario. Consola: `Solo jugadores`. |
| `/bed arenas` (`lista`, `list`) | Sí | Sí | Sí | Lista arenas publicadas con estado, plazas y marca `TEST`. |
| `/bed ayuda` (`help`) | Sí | Sí | Sí | Ayuda por categorías. |
| `/bed estado` (`status`) | Sí | Sí | No | Estado de tu partida. Consola: `Solo jugadores`. |
| `/bed tienda` (`shop`) | Sí | Sí | No | Abre SmartShop en tu base. Fuera de base: `Tienda disponible en tu base durante la partida`. |
| `/bed defensa [menu]` | Sí | Sí | No | Defensa cerca de tu cama (CLASSIC con camas). |
| `/bed poder [1-3]` (`draft`) | Sí | Sí | No | Solo FRACTURE; si no: `Draft solo en FRACTURE`. |
| `/bed stats` | Sí | Sí | No | Consulta resultados locales (no TEST). Consola: `Solo jugadores`. |
| `/bed camara` | Sí | Sí | No | Espectador tras la partida. |
| `/bed admin` | No | Sí | No | Panel administrativo. Sin permiso: `Sin permiso`. Consola: `Solo jugadores`. |
| `/bed test iniciar <arena>` | No | Sí | Sí | Inicia partida TEST con 1+ jugadores reales. Sin permiso: `Sin permiso`. Arena ocupada: `Arena ocupada o en partida`. Sin jugadores: `Entra primero a la arena (/bed jugar <arena>)`. |
| `/bed test fin <arena>` | No | Sí | Sí | Finaliza una partida TEST y restaura todo. Si no es TEST: `Solo se finalizan partidas TEST`. Sin partida: `No hay partida en <arena>`. |
| `/bed studio ...` | No | Sí | Sí | Studio de arenas. Sin permiso: `Sin permiso`. |

Notas verificadas:
- Un jugador sin `recodex.bedwars.admin` recibe `Sin permiso` al ejecutar `/bed test iniciar` (probado en E2E).
- Una partida normal **no** se inicia con un solo jugador (`Match.start` exige 2; probado en E2E y CoreTest).
- El modo TEST solo se inicia desde consola/administrador y no escribe `results.tsv` (probado en E2E).
- Las partidas TEST no admiten jugadores sin permiso de administrador.

## Validacion dinamica (2026-12-22)

- Sin admin: `/bed admin` y `/bed test iniciar` -> `Sin permiso` (E2E).
- Concesion dinamica de `recodex.bedwars.admin` (PermissionAttachment del probe QA, equivalente a un proveedor externo): el menu admin abre y `/bed test iniciar` funciona.
- Revocacion: ambos vuelven a `Sin permiso`.
- Consola: puede iniciar/finalizar TEST sin restriccion de jugador.
- LuckPerms no esta instalado en el laboratorio; no se valido contra el. La comprobacion usa `hasPermission` de Bukkit, que cualquier proveedor externo alimenta.

## Arquitectura hibrida implementada (PermissionService)

- **Deteccion**: por presencia de plugin en Bukkit: `LuckPerms`, `PermissionsEx`, `GroupManager`,
  `zPermissions`, `UltraPermissions` o `Vault`; si ninguno esta activo: `EMY-BED nativo`.
- **Resolucion efectiva** (`PermissionService.has`):
  1. `Player#hasPermission(nodo)`: cubre LuckPerms u otro proveedor Bukkit, operadores y defaults de `plugin.yml`.
  2. Nodo `recodex.bedwars.admin` como superusuario de gestion documentado.
  3. Solo si **no hay proveedor externo**: concesiones nativas persistentes.
- **No duplicacion**: con proveedor externo activo, `grant`/`revoke` nativos se rechazan con
  `Proveedor externo activo (<nombre>): gestiona permisos alli`.
- **Nodos**: `play` (todos), `admin`/`setup`/`arena`/`test`/`bypass`/`reload` (op), `stats`/`top` (todos).
  `stats`/`top` no conceden privilegios administrativos.
- **Persistencia nativa**: `plugins/RECODEX_BedWars/native-permissions.properties`
  (Properties, escritura atomica, entradas invalidas ignoradas).
- **Comandos**: `/bed permisos [info|proveedor|diagnostico|grant|revoke <jugador> <permiso>]`.
- **Limitacion**: LuckPerms no esta instalado en el laboratorio; su integracion efectiva es la API
  estandar de Bukkit (cualquier proveedor que la implemente), validada con un proveedor dinamico
  de prueba (PermissionAttachment), no con LuckPerms real.

## Matriz ampliada

| Comando | Jugador autorizado | Administrador | Consola | Resultado / rechazo |
| --- | --- | --- | --- | --- |
| `/bed permisos info` | No | Si (`admin`) | Si | Proveedor, nodos y concesiones nativas. Sin permiso: `Sin permiso`. |
| `/bed permisos proveedor` | No | Si | Si | `Proveedor activo: <nombre>`. |
| `/bed permisos diagnostico` | No | Si | Si | Lista de nodos efectivos del emisor. |
| `/bed permisos grant/revoke` | No | Si | No | Solo sin proveedor externo; requiere jugador conectado y nodo conocido. |

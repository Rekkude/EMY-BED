# Despliegue Dual de EMY-BED

EMY-BED genera un JAR independiente por versión de servidor (compilado con bytecode `major version: 52` para máxima compatibilidad):

| JAR | Servidor objetivo | Java mínimo | Notas |
|---|---|---|---|
| `EMY-BED-UNIVERSAL.jar` | **Universal (`1.8.8` → `1.21.4`+)** | Java 8+ | Compilado sobre base `1.8.8` (`major version: 52`) con detección por reflexión para APIs modernas (`BlockData`, `sendBlockChange`, `attack-speed`, `hidePlayer`, `PRELOBBY`) |
| `EMY-BED-0.3.0-preview-dev-MC-1.8.8.jar` | Spigot / PaperSpigot **`1.8.8`** dedicado | Java 8+ | Sin dependencias modernas; `PvpKnockbackPolicy` y camas con fallback legacy |
| `EMY-BED-0.3.0-preview-dev-MC-1.21.4.jar` | Purpur / Paper **`1.21.x`**+ | Java 21+ | Soporta `ViaVersion`/`ViaBackwards`, `attack-speed` configurable (`pvp.preset`), `Bed` `BlockData` con sync de cliente |

## Presets de combate (`config.yml` → `pvp.preset`, `bedwars_classic` activo por defecto)
- `bedwars_classic`: `horizontal: 0.31`, `vertical: 0.29`, `vertical-limit: 0.36`, `extra-horizontal: 0.14`, `extra-vertical: 0.04`, `friction: 2.0`, `no-damage-ticks: 10`, `attack-speed: 20.0`
- `hy_smooth`: `horizontal: 0.29`, `vertical: 0.28`, `vertical-limit: 0.35`, `extra-horizontal: 0.12`, `extra-vertical: 0.03`, `friction: 2.1`, `attack-speed: 24.0`
- `vanilla`: `horizontal: 0.40`, `vertical: 0.40`, `vertical-limit: 0.40`, `no-damage-ticks: 20`, `attack-speed: 4.0`

Comandos admin (opcionales):
- `/bed pvp preset <bedwars_classic|hy_smooth|vanilla>`
- `/bed pvp reload`

## Acceso de clientes `1.8.8`
- **En Purpur `1.21.4` (`127.0.0.1:25566`):** `ViaVersion 5.13.2` + `ViaBackwards 5.13.2` + `ViaRewind 4.2.1` permiten conectar clientes desde `1.8.8` hasta `1.21.4`.
- **En servidor dedicado `1.8.8`:** instalar JRE 8 (ej. Adoptium Temurin 8), compilar/colocar Spigot/PaperSpigot `1.8.8`, copiar `dist/EMY-BED-0.3.0-preview-dev-MC-1.8.8.jar` en `plugins/`, y regenerar los mundos usando `tools/map-builder/` (`palette_188.py`).

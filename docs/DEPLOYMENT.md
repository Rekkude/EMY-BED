# Despliegue Dual de EMY-BED

EMY-BED genera un JAR independiente por versión de servidor (compilado con bytecode `major version: 52` para máxima compatibilidad):

| JAR | Servidor objetivo | Java mínimo | Notas |
|---|---|---|---|
| `EMY-BED-UNIVERSAL.jar` | **Universal (`1.8.8` → `1.21.4`+)** | Java 8+ | Compilado sobre base `1.8.8` (`major version: 52`) con detección por reflexión para APIs modernas (`BlockData`, `sendBlockChange`, `attack-speed`, `hidePlayer`, `PRELOBBY`) |
| `EMY-BED-0.3.0-preview-dev-MC-1.8.8.jar` | Spigot / PaperSpigot **`1.8.8`** dedicado | Java 8+ | Sin dependencias modernas; `PvpKnockbackPolicy` y camas con fallback legacy |
| `EMY-BED-0.3.0-preview-dev-MC-1.21.4.jar` | Purpur / Paper **`1.21.x`**+ | Java 21+ | Soporta `ViaVersion`/`ViaBackwards`, `attack-speed` configurable (`pvp.preset`), `Bed` `BlockData` con sync de cliente |

## Presets de combate (`config.yml` → `pvp.preset`)
- `bedwars_classic`: `horizontal: 0.40`, `vertical: 0.36`, `vertical-limit: 0.42`, `no-damage-ticks: 10`, `attack-speed: 20.0`
- `hy_smooth`: `horizontal: 0.38`, `vertical: 0.35`, `vertical-limit: 0.40`, `friction: 2.1`, `attack-speed: 24.0`
- `vanilla`: `horizontal: 0.40`, `vertical: 0.40`, `vertical-limit: 0.40`, `no-damage-ticks: 20`, `attack-speed: 4.0`

Comandos admin:
- `/bed pvp preset <bedwars_classic|hy_smooth|vanilla>`
- `/bed pvp reload`

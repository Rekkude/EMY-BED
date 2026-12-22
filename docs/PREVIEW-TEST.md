# Prueba del preview Windows — EMY-BED 0.3.0-preview-dev

Guía para probar el paquete `EMY-BED-dev-<commit>-windows.zip` en un laboratorio aislado.
El ZIP contiene los dos JAR (1.21.4 y 1.8.8), scripts de laboratorio, configuración de
ejemplo y evidencia; **no** contiene servidores Purpur/Paper, mundos, dependencias ni
credenciales.

## Requisitos

- Windows con PowerShell 5+ y **Java 21** (`java` en PATH o ruta indicada).
- Cliente Minecraft Java **1.21.4** (online-mode, cuenta autorizada por el operador).
- Aceptar el EULA de Minecraft solo si se está de acuerdo: https://aka.ms/MinecraftEULA
- Opcional: `purpur-1.21.4-2416.jar` oficial para evitar la descarga; el SHA-256 se
  comprueba igualmente (`5d5e7fbac52581f468768260a6ca3fa5879dcb7839ecf2bfbba342a1c639793d`).

## 1. Preparar el laboratorio aislado

Descomprimir el ZIP en una carpeta vacía y, desde ella:

```powershell
powershell -ExecutionPolicy Bypass -File .\Setup-Lab.ps1 -AcceptEula -ServerJar C:\ruta\purpur-1.21.4-2416.jar
```

- Verifica el SHA-256 del plugin contra `manifest.json` y el del servidor Purpur.
- Crea `.\lab` con `eula.txt`, `server.properties` (solo `127.0.0.1:25581`, sin RCON ni
  query) y el plugin en `lab\plugins\EMY-BED.jar`. Se niega a sobrescribir una carpeta
  existente.

## 2. Arrancar

```powershell
.\Start-Lab.ps1 -Java "C:\ruta\a\java.exe"
```

Esperar `Done (` en consola. El script rechaza cualquier `server.properties` que no sea
`127.0.0.1:25581`.

## 3. Crear las arenas de prueba

Pegar en la consola del servidor, una línea cada vez, esperando `Arena lista` tras cada ventana:

```
bed studio classic preview2 2
bed studio validate preview2
bed studio classic preview4 4
bed studio validate preview4
bed studio classic preview8 8
bed studio validate preview8
```

Opcional, experimental (no certificado para equilibrio humano):

```
bed studio fracture previewf 2
bed studio validate previewf
```

## 4. Jugar

1. Conectar Minecraft Java 1.21.4 a `127.0.0.1:25581` (dos jugadores por equipo).
2. `/bed jugar preview2` — esperar cuenta atrás y `Protege tu cama/nexo`.
3. `/bed tienda` — comprobar los productos, precios, categorías y favoritos.
4. `/bed defensa menu` — colocar la defensa híbrida de 8 bloques; el coste debe ser exacto.
5. `/bed salir` — el inventario original debe volver.
6. Al terminar, escribir `stop` en la consola (no matar Java desde el Administrador de tareas).

Ajustes opcionales del servidor: editar `lab\plugins\RECODEX_BedWars\config.yml`
(overrides `shop.*`, `defense.*`, `experience.*`), reiniciar y repetir.

## Criterios de aceptación y límites

Ver `evidence/GATE.md` dentro del ZIP. En resumen: el preview es válido para revisión
humana en 1.21.4; **no** es una versión estable ni certifica runtime 1.8.8.

## Problemas frecuentes

| Síntoma | Causa probable |
| --- | --- |
| `Plugin checksum mismatch` | ZIP alterado o incompleto; volver a descomprimir. |
| `Expected official Purpur...` | JAR de servidor distinto de Purpur 1.21.4 build 2416. |
| `Destination already exists` | `.\lab` ya existe; usar una carpeta nueva. |
| No aparecen las arenas | Faltó esperar `Arena lista` o el comando se escribió con errores. |
| El cliente no conecta | Puerto 25581 ocupado o cliente que no es 1.21.4. |

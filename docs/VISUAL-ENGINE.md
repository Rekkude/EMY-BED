# VISUAL ENGINE - arquitectura y estado

Rama `codex/v0.3-reconciled`. Motor visual de EMY-BED sobre los sistemas existentes
(`HudDirector`, `SidebarRenderer`, `BossBarArbiter`, `NotificationQueue`, `CarrierFeedback`,
`ExperienceService`).

## Arquitectura

- **Hud por jugador**: se crea al entrar al servidor y se elimina al desconectar. Se reutiliza
  al entrar/salir de arenas (no se recrea el scoreboard en cada actualización).
- **Contexto**: si el jugador esta en una arena, `ExperienceService.sidebar(...)` construye
  CLASSIC/BLITZ/FRACTURE/EVOLUTION segun `Match` (estado, tiempo, equipos, camas, nucleo,
  creditos); si esta en el lobby, `lobbySidebar(...)` usa solo datos reales (jugadores en
  linea y arenas publicadas por modalidad).
- **BossBar**: `BossBarArbiter` por arena con prioridades y TTL; `CarrierFeedback` renderiza
  una barra por arena (partida) y otra por jugador (lobby/prelobby), sin compartir estado.
- **Notificaciones**: `NotificationQueue` por jugador (prioridad/TTL/deduplicacion) para
  ActionBar; las alertas expiran y restauran la informacion anterior.
- **Actualizacion centralizada**: una tarea de 1 s recorre arenas y jugadores de lobby;
  escrituras diferenciales en sidebar y BossBar (sin paquetes identicos).

## Estado por version incremental

| Version | Contenido | Estado |
| --- | --- | --- |
| V1 Lobby/prelobby | Sidebar de lobby (jugadores, arenas, comandos), BossBar de lobby, prelobby con arena/modalidad/cuenta atras, restauracion al salir | **VERIFICADA en laboratorio** (`lobby-demo-2`) |
| V2 CLASSIC | Sidebar CLASSIC completa (equipo, camas, equipos, bajas, fase, tiempo, generadores), BossBar de partida y resultado | Base verificada (`classic-integration-visual-v1`); alertas de Endgame en BossBar pendientes |
| V3 BLITZ | Eventos de Incursion en BossBar y alertas; indicador de evento en sidebar | Parcial: Incursion ya usa el arbiter; falta indicador en sidebar |
| V4 FRACTURE | Identidad propia (nucleo, socket, nivel, fase, traslado) | Parcial: sidebar y barra de traslado ya existen; falta pulido visual |
| V5 Espectador/final | Scoreboard de espectador y de finalizacion, transicion al lobby | Parcial: estados ESPECTADOR/FINISHED existen; falta transicion y pulido |

## Limitaciones reales

- Sin cliente grafico 1.21.4 en el entorno: no se valida render, colores ni posicion.
- 1.8.8: limite de 16 caracteres por linea; textos largos se truncan con corte seguro.
- Lobby sin sistema de tops/estadisticas en sidebar: no existe un motor de rankings que se pueda
  mostrar sin inventar datos.
- LuckPerms real no instalado (ver docs/PERMISSIONS.md).

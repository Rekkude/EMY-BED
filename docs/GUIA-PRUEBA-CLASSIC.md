# EMY-BED CLASSIC · prueba personal del candidato

Código del JAR: commit 3e158ac, rama codex/v0.3-first-playable-handoff, PR #13 de Rekkude/EMY-BED.

1. Usa un servidor de pruebas separado de cualquier producción, con Java 21 y Paper 1.21.4 build 232 o Purpur 1.21.4 build 2416. Acepta el EULA únicamente si estás de acuerdo. Mantén la autenticación activa si dejas que personas externas se conecten.
2. Con el servidor apagado, instala solo EMY-BED-dev-3e158ac-MC-1.21.4.jar en plugins/. El descriptor interno conserva la etiqueta histórica 0.2.0-alpha. El nombre del archivo y su hash identifican este candidato.
3. Arranca y ejecuta desde consola bed studio classic demo 2. Comprueba bed studio validate demo. Entra con dos clientes Java 1.21.4 que tengan permiso recodex.bedwars.play y ejecuta /bed jugar demo.
4. Recoge hierro u oro de tu base, abre /bed tienda y compra lana. Coloca una lana en el perímetro de tu cama y usa /bed defensa para completar los espacios libres. Verifica que el coste coincide con las piezas colocadas.
5. Prueba cabecera y pie en partidas distintas. Antes de romper la cama rival, confirma que tu propia cama sigue intacta al golpearla. Termina una partida con una eliminación real. Anota qué títulos, sonidos y barras ves.
6. Prueba la primera reconexión en una posición segura, fuera de combate, antes de 30 segundos de partida. La sesión en curso debe conservar equipo, ubicación y los objetos de partida. Después usa /bed salir para comprobar que recuperas tu inventario anterior. Prueba por separado el vencimiento de la ventana.
7. Para Studio, crea un borrador con /bed studio create taller 2 y entra con /bed studio edit taller. /bed studio wizard taller abre el menú. Usa las dos marcas de selección, /bed studio2 capture <id> y /bed studio2 save. El menú carga plantillas guardadas, previsualiza hasta 128 marcas, aplica y deshace una copia decorativa. Publica tras validar. Una plantilla decorativa añade hasta 512 celdas de materiales admitidos sobre aire; los marcadores se configuran aparte.
8. Para explorar con Lens, entra a un borrador como administrador en modo espectador y usa /bed studio tour taller. En partida, /bed camara está disponible para espectadores después del resultado. Durante PvP la cámara adicional permanece deshabilitada.

Si encuentras un fallo, registra el SHA del JAR, build del servidor, versión del cliente, arena, hora y pasos. Incluye solo extractos de logs sin datos privados. Issues #1 (estabilidad) y #5 (Studio). Conserva una copia del mundo e inventarios antes de ensayar fallos deliberados.

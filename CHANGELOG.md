# Clima 0.6.2: estados y errores

- **Sin conexión:** en el tiempo y en Lugares aparece arriba una franja «Sin conexión» mientras el teléfono no tiene internet (el pronóstico guardado se sigue viendo).
- **Lugares, pantallas que dicen qué hacer:** sin lugares guardados, una búsqueda sin resultados y una búsqueda que falló (con «Reintentar» y «Borrar búsqueda»), con el diseño común de la familia.
- **Lugares:** mientras busca se ve la silueta de la lista; con el límite de lugares lleno, lo dice bajo la caja de búsqueda en cuanto escribes.
- Permiso «ver la conexión» (`ACCESS_NETWORK_STATE`, sin diálogo) solo para saber si hay internet.

# Clima 0.6.1: mejor en horizontal

- **Teléfono en horizontal:** el tiempo se reparte en dos columnas (ahora y consejos a la izquierda; por horas, 7 días
  y detalles a la derecha), cada una con su desplazamiento, en vez de quedar casi todo bajo el borde.
- **Lugares** y **Ajustes** mantienen un ancho cómodo, centrados, en pantallas anchas.
- La muesca de la cámara y la barra de navegación ya no tapan nada cuando quedan a los lados.
- Sin herramienta MCP nueva: es solo dibujo.

# Clima 0.6.0: conexión IPC con Gateway Hub

- **Sin Modo MCP, relay ni tokens:** las herramientas de Clima solo llegan a **Arka (Gateway Hub)** por IPC nativo de
  Android firmado (`FAMILIA.md` §3): solo el paquete oficial de Arka con la misma firma, cada petición firmada con
  HMAC-SHA256 por sesión y sin puertos ni enlace público.
- **Ajustes › «Conexión IPC con Gateway Hub»:** un interruptor (apagado de fábrica), «Ir al Hub» y las últimas llamadas
  (cuándo, qué herramienta, resultado; nunca argumentos ni respuestas). Si Arka deja de llegar a Clima, enciéndelo.
- Se borran del teléfono el token y la clave del relay que guardaba la versión anterior.

# Clima 0.5.0

- **Historial de accesos del Modo MCP:** cada petición que llega por el enlace público, o desde otra app del
  teléfono, queda anotada: cuándo, desde qué dirección, la respuesta (401 token equivocado, 429 demasiadas…) y qué
  herramienta se pidió; nunca el token ni los argumentos. Las últimas 200, solo en el teléfono y fuera de copias.
  Solo Arka (misma firma) lo lee y lo muestra en MCP › Puertos, con aviso si alguien insiste. Esta app no abre
  ningún puerto: solo el hub, con su token, llega a ella por el relay.

# Clima 0.4.0

- **Ajustes de Stone, compartidos por toda la familia** (módulo `familia`, el mismo código en todas las apps): Ajustes
  suma **Personalización** (Temas y personalización, **Pantalla inmersiva**, Idioma), **Sistema** (Modo MCP, que abre Arka) y **Ayuda y
  acerca de Clima** (**Opiniones y sugerencias**, **Sobre Clima**).
- **Temas y personalización** en su propia página, como en Stone: vista previa en vivo, tema, color de acento con la
  paleta y el mezclador **«Mío»** (cualquier color), **tamaño de letra**, icono de la app y «Restablecer personalización».
- **Nueva: Pantalla inmersiva**: oculta las barras del sistema en toda la app (apagada de fábrica). Android las muestra
  un instante al deslizar desde el borde.
- **Nuevo: Idioma** dentro de la app (Español o English); se abre de nuevo en el elegido.
- **Nueva: Opiniones y sugerencias** (de Stone): reportar error (con categoría), sugerir función o enviar opinión, hasta
  4 capturas y, si quieres, versión, Android y pantalla. Nada se envía solo: eliges la app para compartirlo.
- **Nuevo: Agitar para reportar** (encendido de fábrica, se apaga en Opiniones y sugerencias): una sacudida deliberada
  abre «Reportar error» con la captura de lo que estabas viendo ya adjunta (queda en la memoria temporal de la app).
- **Nueva: Sobre Clima**: icono, versión, Calificarnos (GitHub), Política de privacidad, Términos de servicio y Licencias
  de código abierto.


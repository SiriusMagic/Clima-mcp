# Clima 1.0.1: tus lugares los quitas tú y tu ubicación no sale

> **No probado en un teléfono real.** Pasa las pruebas en el ordenador, con datos inventados y ataques simulados.
>
> **Reduce el riesgo, no lo elimina.** Una app con permiso de **accesibilidad** puede leer la pantalla y tocar por ti: contra
> eso esta app no puede hacer nada.

**Fallos corregidos**
- **Otra app podía quitar tus lugares.** La notificación «¿Quitar Quito?» llevaba el botón «Quitar», y cualquier app con acceso a
  las notificaciones puede pulsar botones ajenos. Ahora no tiene botones ni dice el lugar: abre Clima, donde decides.
- **La IA recibía las coordenadas de «Mi ubicación»** con cualquier pregunta del tiempo. Ahora recibe el clima de ahí, sin las
  coordenadas. El huso horario y las horas del sol siguen dando una idea de la zona.

**Lo que pide la IA**
- Espera tu «Confirmar» dentro de Clima: quitar un lugar. *Arka: «quita Quito del clima».*
- Lo lees entero antes. Si algo cambió desde que se pidió, no se hace nada. Como mucho 3 peticiones esperando y 5 cada diez
  minutos (`TOO_MANY`); caducan en una hora. La notificación no tiene botones ni dice de qué se trata.
- Siguen inmediatos: consultar el tiempo, buscar, añadir y ordenar lugares, y encender o apagar los avisos (se ve y se cambia en
  Ajustes).
- Los nombres de los lugares no se tapan: vienen de la lista pública de Open‑Meteo, no los escribes tú.

**Órdenes de otras apps**
- Cualquier app puede abrir Clima, en uno de tus lugares o en la página de la conexión, pero nada se confirma, se quita ni se
  enciende desde fuera. Si tienes «Ubicación actual» encendida, abrir Clima la actualiza, como al tocar su icono.
- La pantalla que elige el lugar de un widget solo acepta widgets de Clima.

**Conexión con Arka**
- **Solo tú la enciendes, dentro de Clima** (Ajustes › Conexión IPC con Gateway Hub).
- **Dura 1, 7 o 30 días** (7 de fábrica). **Al actualizar queda apagada** y la app lo explica una vez.
- **Toda petición va firmada**, siempre. Las versiones de Arka que no firman dejan de funcionar.

**Lo que pierdes:** el botón «Quitar» de la notificación, y encender de nuevo la conexión cada cierto tiempo.

# Clima 1.0.0: widgets, avisos, 16 días y nueva pantalla

> **No probado en un teléfono real.** Todo pasa las pruebas automáticas (unidad y Robolectric, con respuestas guardadas
> de Open‑Meteo, sin internet), pero nada de esta versión se ha probado aún en un teléfono.

> **Hay que desinstalar una vez.** El APK está firmado con otra clave de depuración que 0.6.2: Android no lo instala
> encima. Desinstala Clima y luego instala 1.0.0; **se pierden los lugares guardados y los ajustes**. La conexión con
> Arka y el resumen para Inicio exigen la misma firma en todas las apps de la familia.

Cada función, con su frase para Arka (o por qué no la tiene):

- **Widgets (8, diseño propio):** mínimo 2×1, ahora 2×2, mañana 2×2, por horas 4×2, varios días 4×2, reloj y clima 4×2,
  dos lugares 4×2 e índices de vida 5×2 (temperatura con viaje, resfriado, ropa y deporte); pintan el pronóstico guardado (dicen su antigüedad si es viejo), «Toca para elegir un lugar» sin
  lugar, icono de flechas para cambiar su lugar y botón «Actualizar». *Sin frase:* los widgets se ponen con el dedo en
  la pantalla de inicio; Arka no puede colocarlos.
- **Resumen de la mañana y de la noche** (hacia las 8:00 el día de hoy, hacia las 20:00 el de mañana) y **aviso de
  lluvia** (probable en 2 horas, una vez por lluvia), apagados de fábrica, con el programador de trabajos de Android
  (inexacto, sin alarmas exactas) y solo hacia Open‑Meteo. **Internet en segundo plano solo con un widget, el aviso de
  lluvia o un resumen encendido**; con «Actualizar con datos móviles» apagado todos los trabajos (cada hora, resúmenes y
  «Actualizar» del widget) piden Wi‑Fi a Android, y si uno corre igualmente con datos móviles (un resumen al final de
  su ventana) usa el pronóstico guardado. *Arka:* «Avísame si va a llover» → `weather_alert_set`;
  «¿Qué avisos tengo en Clima?» → `weather_settings`.
- **¿Va a llover?** *Arka:* «¿Va a llover en Quito en las próximas horas?» → `weather_rain_next`.
- **16 días** (hoy y 15 más) con **lluvia en mm** y gráficas por horas y por días. *Arka:* «¿Qué tiempo hará en Cuenca
  la semana que viene?» → `weather_forecast` (`days` hasta 16, con `precipitation_mm`).
- **Línea horaria** con amanecer y atardecer intercalados, marca de mañana y frase de cambio («Lluvia hacia las 14:00»).
  *Arka:* «¿A qué hora empieza a llover?» → `weather_rain_next` (`next_24h`).
- **Arco del sol** y horas de luz. *Arka:* «¿A qué hora se pone el sol hoy?» → `weather_sun`.
- **Frases en los detalles** (lluvia, viento Beaufort, UV, humedad) y **lo destacado del día**. *Arka:* «¿Hace mucho
  viento?» → `weather_now` (`levels`, `highlight`).
- **Para tu día:** 9 consejos con reglas propias. *Arka:* «¿Es buen día para lavar el coche?» → `weather_indices`.
- **Cielo animado** dibujado por el teléfono (respeta «quitar animaciones»). *Sin frase:* es solo dibujo.
- **Sonido de fondo** opcional (lluvia, tormenta, viento), generado en el teléfono, sin grabaciones; apagado de fábrica
  y solo con Clima abierto. *Sin frase:* se oye con la app delante; encenderlo desde la IA no tendría efecto.
- **Lugares:** deslizar para quitar con «Deshacer», pulsación larga para elegir varios y quitarlos, arrastrar para
  ordenar, máximo 10 (quien tenía más los conserva). *Arka:* «Pon Loja la primera» → `weather_place_move`; «Quita
  Quito» → `weather_place_remove`, que **ahora pregunta en el teléfono** («¿Quitar Quito?» con el botón «Quitar»; un
  receptor no exportado y un PendingIntent inmutable) y no quita nada hasta que la persona toca. Deshacer y la selección múltiple son gestos de pantalla: *sin frase propia*.
- **Añadir lugar** separado, con **ciudades populares** según la región y **«Ubicación actual»** (la ubicación se pide
  solo al tocar). *Arka:* «Añade Guayaquil» → `weather_search` + `weather_place_add` (ya existían).
- **Navegación:** tirar para actualizar, cabecera con la temperatura al desplazar, puntos con pin para «Mi ubicación».
  *Sin frase:* gestos de pantalla.
- **Actualizar con datos móviles** (encendido de fábrica): apagado, las actualizaciones automáticas esperan al Wi‑Fi.
  *Arka:* «¿Clima usa datos móviles?» → `weather_settings` (solo lectura: cambiarlo es cosa de la persona).
- **°F de fábrica** solo con región de EE. UU. o territorios afines. *Sin frase nueva:* `weather_settings` lo dice.
- **Privacidad al día:** dice que el pronóstico lleva `timezone=auto` y la búsqueda el idioma del teléfono, cuándo hay
  internet en segundo plano y que sin datos móviles solo va por Wi‑Fi.
- **Búsqueda hasta 60 caracteres** (como en 0.6): la referencia de diseño usa 20, pero nombres con región («San Cristóbal
  de las Casas, Chiapas») no caben en 20; se queda en 60.
- **Excepción aceptada de la familia (no es de Clima):** en Ajustes, «Calificarnos» abre la página del proyecto en
  GitHub en el navegador, y «Opiniones y sugerencias» / «Agitar para reportar» solo abren el menú de compartir de
  Android. Ninguno envía nada por sí solo: sale solo lo que la persona comparte, con la app que elija.
- **Textos legales veraces:** licencias propias con Open‑Meteo (CC BY 4.0) y OkHttp, términos sin las líneas de enlace
  público que Clima no tiene (`FamiliaApp(mcp = false)`), privacidad al día y archivo `LICENSE` (Apache 2.0).
- Permisos nuevos: `POST_NOTIFICATIONS` (al encender un aviso) y `RECEIVE_BOOT_COMPLETED` (Android conserva los trabajos
  tras reiniciar). Sin ubicación en segundo plano, sin alarmas exactas, sin hosts nuevos.
- Pruebas: 42 en la app (antes 17: nuevas `RulesTest`, `NewScreensTest`, `RemoveAskTest`, `BackgroundJobsTest` y `WidgetDeleteTest`;
  `McpTest` ampliado) más las 33 del módulo `familia`; lint sin avisos.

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


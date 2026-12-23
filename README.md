# Clima (el tiempo MCP)

El tiempo para Android, sobre un cielo que cambia con el clima y la noche, con acento naranja. Parte de la familia de
Stone, Luma, Calculadora, Notas, Filem, Brújula, Nivel, Reloj, Calendario, Inicio y QR: tu IA (Claude, ChatGPT…) puede
**consultar el clima de tus lugares** por MCP.

## Estado (1.0.1)

> **No probado en un teléfono real.** Todo lo de abajo está implementado y pasa las pruebas automáticas (unidad y
> Robolectric, sin internet), pero ninguna función de 1.0.0 se ha probado aún en un teléfono: en especial los widgets,
> las notificaciones programadas, el sonido de fondo y los gestos de arrastrar y deslizar.

- **Pantalla del tiempo:** un lugar por página con puntos (un pin para «Mi ubicación»), botones de lugares, ajustes y
  actualizar arriba, **tirar hacia abajo para actualizar** y tarjetas en vertical. Al desplazar, la cabecera muestra la
  temperatura y el cielo se oscurece para leer mejor. **Cielo animado** dibujado por el teléfono (nubes, lluvia, nieve,
  niebla, estrellas, relámpagos), quieto si Android pide «quitar animaciones».
- **Ahora:** temperatura (cuenta hasta su valor), cielo, máxima y mínima, sensación y consejos; **lo destacado del día**
  cuando algo sobresale (mucha lluvia, viento fuerte, UV extremo, sensación muy distinta, lluvia casi segura).
- **Próximas 24 horas:** curva de temperatura con iconos, probabilidad de lluvia, **amanecer y atardecer intercalados**,
  marca del día siguiente y una frase («Lluvia hacia las 14:00», «Deja de llover…»).
- **Pronóstico de 16 días** (hoy y 15 más): día, fecha, cielo, probabilidad y **mm de lluvia**, y curvas de máxima y
  mínima, con desplazamiento horizontal.
- **Detalles con frase:** precipitación (mm y %), viento (fuerza Beaufort), UV (consejo), humedad (confort), presión y
  **arco del sol** (después del atardecer, el próximo amanecer).
- **Para tu día:** 9 consejos con reglas propias (protección solar, comodidad, deporte, ropa, resfriado, viaje,
  conducción, lavar el coche, mosquitos); al tocar, cómo se calcula.
- **Lugares:** tarjetas sobre el cielo de cada lugar; **deslizar para quitar** con «Deshacer»; **pulsación larga** para
  elegir varios (seleccionar todo, quitar) y **arrastrar el asa para ordenar** (también «Subir»/«Bajar» para lectores de
  pantalla); **hasta 10** lugares (quien tenía 11 o 12 los conserva, pero no puede añadir más hasta bajar de 10).
- **Añadir lugar:** búsqueda (Open‑Meteo), **ciudades populares** según la región del teléfono y **«Ubicación actual»**:
  la ubicación aproximada se pide solo al tocar ahí (o el interruptor de Ajustes), solo con Clima abierto. Nunca en
  segundo plano.
- **Widgets propios (8):** mínimo 2×1, ahora 2×2, mañana 2×2, por horas 4×2, varios días 4×2, reloj y clima 4×2, dos
  lugares 4×2 e **índices de vida** 5×2 (temperatura y viaje, resfriado, ropa y deporte). Pintan el pronóstico guardado (con su antigüedad si es viejo), cada uno con su lugar (icono de flechas) y
  «Actualizar».
- **Notificaciones (apagadas de fábrica):** resumen de la mañana (hacia las 8:00, hoy), de la noche (hacia las 20:00,
  mañana) y **aviso de lluvia** (probable en las próximas 2 horas, una vez por lluvia). Piden el permiso al encenderlas.
- **Ajustes:** °C/°F (de fábrica °F solo en EE. UU. y territorios afines), km/h · m/s · mph, Ubicación actual,
  notificaciones, **Actualizar con datos móviles**, **Sonido de fondo** (lluvia, tormenta o viento generados por el
  teléfono, solo con Clima abierto; apagado de fábrica), Conexión IPC con Gateway Hub, Temas, privacidad y versión.
- **Herramientas para Arka (IPC firmado):** lectura `weather_places`, `weather_now`, `weather_forecast` (16 días),
  `weather_search`, `weather_rain_next`, `weather_sun`, `weather_indices`, `weather_settings`; con escritura
  `weather_place_add`, `weather_place_remove`, `weather_place_move` y `weather_alert_set`. Módulo `weather_`.
  `weather_place_remove` **no quita nada por sí sola**: el lugar solo se va si lo confirmas dentro de Clima (sin
  notificaciones permitidas, no puede preguntar y lo dice). Las coordenadas de «Mi ubicación» no salen.
- **Resumen para Inicio:** «El clima» en la pantalla «Hoy» de Inicio, desde el pronóstico guardado.
- **Internet:** solo a las dos direcciones fijas de Open‑Meteo. El pronóstico lleva las coordenadas de tus lugares y
  `timezone=auto` (Open‑Meteo deduce la zona de las coordenadas); la búsqueda lleva lo que escribes (hasta 60
  caracteres) y el idioma del teléfono. **En segundo plano** (también con Clima cerrado) esa misma consulta se repite
  solo si hay un widget, el aviso de lluvia o un resumen encendido: más o menos cada hora con widget o aviso de lluvia,
  y una vez hacia cada resumen. Con «Actualizar con datos móviles» apagado, **todos** esos trabajos (también
  «Actualizar» del widget) esperan al Wi‑Fi; si Android los corre sin él, usan el pronóstico guardado. Sin anuncios,
  cuentas ni estadísticas.
- **Permisos:** internet, ver la conexión, ubicación aproximada (solo al pedirla), notificaciones (solo al encender un
  aviso) y «al iniciar» para que Android conserve los trabajos programados tras reiniciar.

Datos del tiempo: [Open‑Meteo.com](https://open-meteo.com/) (CC BY 4.0). Código: Apache 2.0 ([`LICENSE`](LICENSE)).

APK: [`android/Clima-1.0.1.apk`](android/Clima-1.0.1.apk) (`com.zirakusa.clima`, versión 11).

**Actualizar desde 0.6.2:** este APK está firmado con la clave de depuración del entorno donde se compiló, que **no es
la misma** que firmó 0.6.2. Android no deja instalarlo encima: hay que **desinstalar Clima una vez** y luego instalar
1.0.0, y **se pierden los lugares guardados y los ajustes** (vuelven a añadirse a mano). Además, la conexión con Arka y
el resumen para Inicio solo aceptan apps con la misma firma: si Arka e Inicio siguen firmados con la clave de 0.6.2, no
reconocerán a Clima 1.0.0 hasta que todas las apps se firmen con la misma clave.

## Compilar y probar

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

## Siguiente

Ver [`ROADMAP.md`](ROADMAP.md).

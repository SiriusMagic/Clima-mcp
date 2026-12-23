# Arquitectura de Clima

Carpeta = package (`android/app/src/main/java/com/zirakusa/clima/`):

| Carpeta | Qué hay |
|---|---|
| `data/` | Lógica pura, con pruebas. `Weather` (`Sky` desde el código WMO, `Now`, `Hour` con mm, humedad y viento, `Day` con mm y viento máximo, `Forecast.parse` de Open‑Meteo con 16 días, fresco 30 min; `City` y la búsqueda); `Units` (°C/°F con °F de fábrica en EE. UU. y afines, viento, rumbo, UV), `Advice` (`Tip`s de las próximas 12 h) y `Api` (las dos direcciones fijas, `forecast_days=16`); `Service`; `Settings` (`Settings` con avisos, datos móviles, sonido y lugar de cada widget; `Places`: hasta 10, quitar varios con `Removed` para deshacer, ordenar); `Insights` (`Levels`: Beaufort, UV, humedad, lluvia; `Outlook`; `Highlight`); `Sun` (`SunArc`, `Timeline` de 24 h con amanecer y atardecer, `Curve`); `Scene` (`Scene`, `Sound`, `Noise`: el sonido de fondo hecho con números); `Alerts` (`Brief` mañana/noche, `RainSoon`, `Schedule`); `LifeIndex` (9 consejos y `Popular`); `WidgetModel`; `Updater` (la actualización en segundo plano: pronósticos, avisos sin repetir). |
| `ui/` | `ClimaState` (único dueño del estado: lugares, el mostrado, pronósticos, cargando/sin conexión, búsqueda y ajustes; el trabajo de internet va por `launch`) y `ClimaApp` (`AppActions`). |
| `ui/screens/` | `WeatherScreen` (un lugar por página con puntos, tirar para actualizar, cabecera al desplazar, esqueleto, sin conexión, bienvenida), `WeatherParts` (ahora, consejos, lo destacado, `Pane`), `Charts` (24 horas y 16 días), `DetailCards` (detalles con frase, arco del sol, «Para tu día»), `SkyScene` (cielo animado en `Canvas`), `SkyLook` (iconos propios en `res/drawable/ic_sky_*`, nombres, degradados, `countUp`, `Bone`), `PlacesScreen` y `PlaceParts` (deslizar, elegir varios, `DragColumn`), `AddPlaceScreen`, `SettingsScreen`, `Parts`, `Chrome` y `SettingsParts`. |
| `ui/theme/` | `Theme`: `ThemeMode` y `Accent` (naranja de fábrica) para las páginas; el tiempo siempre va sobre su cielo con texto blanco. |
| `mcp/` | Herramientas para Arka por IPC firmado (`HubLinkProvider` sobre `familia` › hub, `FAMILIA.md` §3; `McpMode` las responde): `Tokens`, `WeatherTools` (lectura `weather_places`, `weather_now`, `weather_forecast`, `weather_search`, `weather_rain_next`, `weather_sun`, `weather_indices`, `weather_settings`; con escritura `weather_place_add`, `weather_place_remove`, `weather_place_move`, `weather_alert_set`; a través de `WeatherData`), `McpHandler`, `McpMode` (`LiveData`), `RemoveAsk` (`weather_place_remove` pregunta en el teléfono; `RemovePlaceReceiver` no exportado quita solo tras el toque) y `HubLinkProvider` (módulo `weather_`). |
| `widget/` | `Widgets` (8 `AppWidgetProvider` con `RemoteViews`, todos desde el pronóstico guardado; cada uno solo atiende sus propios ids), `WidgetConfigActivity`/`WidgetConfigScreen` (elegir el lugar; solo para ids de Clima) y `WidgetActions` (botón «Actualizar», no exportado). |
| `background/` | `Jobs` (programador de trabajos de Android, sin alarmas exactas, según `Schedule.plan`: cada hora con widgets o aviso de lluvia, mañana 8:00 y noche 20:00 si están encendidos; todos piden Wi‑Fi con «datos móviles» apagado; `UpdateJob` no exportado) y `Notices` (canales y notificaciones, solo con permiso). |
| `Net.kt` | El único acceso a internet para el tiempo: OkHttp, https, solo `Api.hosts`, 20 s y 2 MiB como mucho, sin redirecciones. |
| `Location.kt` | `Here`: la posición aproximada con `LocationManager` (sin Google). |
| `Summary.kt` | `SummaryLines` (pura, con prueba) y `SummaryProvider`: «El clima» para Inicio desde el pronóstico guardado, solo con la misma firma. |
| `Ambience.kt` | Sonido de fondo opcional: `AudioTrack` con `Noise`, solo con Clima delante y callado si suena otra música. |
| `MainActivity.kt` | Crea el estado, pide la ubicación solo al tocar «Ubicación actual», pide el permiso de notificaciones al encender un aviso, repinta widgets y reprograma trabajos al cambiar algo, abre el lugar de una notificación, actualiza al volver, copia e «Ir al Hub». |

Reglas:
- Texto visible en `res/values/strings.xml` (español) y `values-en`.
- Las pantallas de páginas usan `ClimaColors`; la del tiempo, blanco sobre `skyBrush`.
- Archivos de pantalla de unas 150 líneas como mucho; si crece, se divide (`WeatherScreen` y `Widgets` pasan de 200: a
  dividir).
- Internet en segundo plano: solo `Updater` › `Net`, hacia `Api.hosts`, y solo con un widget, el aviso de lluvia o un
  resumen encendido; con «datos móviles» apagado, solo por Wi‑Fi (`Schedule.mayFetchInBackground`).

## Quién hace cada cosa (1.0.1)
- **La IA propone, la persona hace.** La herramienta guarda una petición congelada (`data/Requests.kt`) y `AskNotes` avisa sin
  botones ni datos; `AskDesk` la enseña entera y la hace una vez, solo si el lugar sigue igual. La respuesta lleva
  `needs_confirmation: true, done: false`.
- **`MainActivity.handle`** es la única entrada de órdenes: solo muestra algo e ignora las repetidas desde recientes.
- **`mcp/Proposals.kt`** dice qué se pide y lo hace: un solo lugar, el mismo que había. «Mi ubicación» no se quita así.
- **Ubicación:** `WeatherTools.place` deja sin coordenadas a «Mi ubicación».

## Ajustes compartidos (módulo `familia/`)
`android/familia` trae los Ajustes que toda la familia copia de Stone: Temas y personalización (`LookPage`: vista previa,
tema, acento con «Mío», tamaño de letra, icono), Pantalla inmersiva, Idioma, Conexión IPC con Gateway Hub, Opiniones y sugerencias (con
«Agitar para reportar» y captura) y «Sobre Clima». El tema de la app lo envuelve con `FamiliaHost` y le pasa sus colores;
Ajustes pinta `FamiliaSettingsRows` y abre `FamiliaPageScreen`. **No se edita aquí**: el original vive en Inicio
(`laucher-mcp/android/familia`) y se copia con `python3 tools/sync_familia.py`. Sus pruebas corren con
`:app:testDebugUnitTest`.

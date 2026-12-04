# Arquitectura de Clima

Carpeta = package (`android/app/src/main/java/com/zirakusa/clima/`):

| Carpeta | Qué hay |
|---|---|
| `data/` | Lógica pura, con pruebas. `Weather` (`Sky` desde el código WMO, `Now`, `Hour`, `Day`, `Forecast.parse` de Open‑Meteo, fresco 30 min; `City` y la búsqueda); `Units` (°C/°F, viento, rumbo en 8 puntos, nivel UV), `Advice` (`Tip`s de las próximas 12 h) y `Api` (las dos direcciones fijas, coordenadas y búsqueda revisadas y codificadas); `Service` (`Fetch`, `WeatherService`: guardado si está fresco, si no uno nuevo; sin internet, el guardado); `Settings` (`Settings`, `Places`: lugares, el mostrado, «Mi ubicación» y el pronóstico guardado de cada uno). |
| `ui/` | `ClimaState` (único dueño del estado: lugares, el mostrado, pronósticos, cargando/sin conexión, búsqueda y ajustes; el trabajo de internet va por `launch`) y `ClimaApp` (`AppActions`). |
| `ui/screens/` | `WeatherScreen` (un lugar por página, arriba lugar y botones, esqueleto, sin conexión, bienvenida), `WeatherParts` (ahora con cuenta hasta el valor, consejos, por horas, 7 días, detalles), `SkyLook` (iconos, nombres, degradados del cielo, `countUp`, `Bone`), `PlacesScreen`, `SettingsScreen` (igual que en las apps hermanas), `Parts`, `Chrome` y `SettingsParts`. |
| `ui/theme/` | `Theme`: `ThemeMode` y `Accent` (naranja de fábrica) para las páginas; el tiempo siempre va sobre su cielo con texto blanco. |
| `mcp/` | Herramientas para Arka por IPC firmado (`HubLinkProvider` sobre `familia` › hub, `FAMILIA.md` §3; `McpMode` las responde): `Tokens` (`cli_…`, cifrados con), `WeatherTools` (`weather_places`, `weather_now`, `weather_forecast`, `weather_search`; con escritura `weather_place_add`, `weather_place_remove`; a través de `WeatherData`), `McpHandler`, `McpMode` (`LiveData`) y `HubLinkProvider` (módulo `weather_`). |
| `Net.kt` | El único acceso a internet para el tiempo: OkHttp, https, solo `Api.hosts`, 20 s y 2 MiB como mucho, sin redirecciones. |
| `Location.kt` | `Here`: la posición aproximada con `LocationManager` (sin Google). |
| `Summary.kt` | `SummaryLines` (pura, con prueba) y `SummaryProvider`: «El clima» para Inicio desde el pronóstico guardado, solo con la misma firma. |
| `MainActivity.kt` | Crea el estado, pide la ubicación cuando el usuario quiere «Mi ubicación», actualiza al volver, copia e «Ir al Hub». |

Reglas:
- Texto visible en `res/values/strings.xml` (español) y `values-en`.
- Las pantallas de páginas usan `ClimaColors`; la del tiempo, blanco sobre `skyBrush`.
- Archivos de pantalla de unas 150 líneas como mucho; si crece, se divide.

## Ajustes compartidos (módulo `familia/`)
`android/familia` trae los Ajustes que toda la familia copia de Stone: Temas y personalización (`LookPage`: vista previa,
tema, acento con «Mío», tamaño de letra, icono), Pantalla inmersiva, Idioma, Conexión IPC con Gateway Hub, Opiniones y sugerencias (con
«Agitar para reportar» y captura) y «Sobre Clima». El tema de la app lo envuelve con `FamiliaHost` y le pasa sus colores;
Ajustes pinta `FamiliaSettingsRows` y abre `FamiliaPageScreen`. **No se edita aquí**: el original vive en Inicio
(`laucher-mcp/android/familia`) y se copia con `python3 tools/sync_familia.py`. Sus pruebas corren con
`:app:testDebugUnitTest`.

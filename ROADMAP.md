# Hoja de ruta

Hecho en 1.0.0 (ver `CHANGELOG.md`): widgets, resumen diario y aviso de lluvia, 16 días con gráficas, lluvia en mm,
arco del sol, fondos animados, sonido de fondo, gestión de lugares con deslizar, selección y arrastre. **Nada de 1.0.0
se ha probado aún en un teléfono real**: es lo primero.

## Pendiente
- **Probar 1.0.1 en un teléfono real** (confirmar que se quita un lugar, conexión con Arka tras actualizar, widgets en varios lanzadores, notificaciones a su hora, sonido, gestos).
- **Calidad del aire y polen** — *pendiente de que el dueño amplíe la excepción*: Open‑Meteo los da en otra dirección
  (`air-quality-api.open-meteo.com`), que no está en `Api.hosts`. Clima no la usa hasta que el dueño la permita.
- Firmar todas las apps de la familia con la misma clave, para que la actualización no obligue a desinstalar y Arka e
  Inicio reconozcan a Clima.
- Avisos de lluvia más finos (cada 15 min): Open‑Meteo ofrece `minutely_15` en la misma dirección; hoy se usa la serie
  por horas.
- Abrir la ciudad de un evento de Calendario.

- **Actualizar al encender la pantalla:** desde Android 8 una app no recibe «pantalla encendida» con su receptor
  declarado; haría falta un proceso siempre vivo o un servicio en primer plano, lo que gasta batería. Hoy los widgets
  se refrescan cada hora (y con «Actualizar») y dicen la antigüedad del dato. Se revisará si Android ofrece una vía
  barata.

## No se hará (con motivo)
- **Notificación fija (permanente con el tiempo):** es opcional en la referencia y es decisión propia no tenerla: ocupa
  la barra siempre, exige refrescos frecuentes en segundo plano (batería y datos) y lo mismo lo dan los widgets y los
  resúmenes.
- **Radar y mapa de lluvia:** Open‑Meteo no da teselas de radar; haría falta otro proveedor (y a menudo una clave).
- **Avisos meteorológicos oficiales en texto:** Open‑Meteo no los ofrece en sus direcciones permitidas.
- **Ubicación en segundo plano («permitir siempre»):** los widgets y avisos usan las coordenadas que Clima guardó la
  última vez que la pidió con la app abierta; con la app cerrada no se pide la ubicación.
- **Pantalla exterior de plegables y sus widgets:** es propia de un fabricante.
- **Compartir datos con otras apps del sistema:** ya está el resumen para Inicio y Arka, ambos con firma.
- **Tarjeta destacada por país:** sustituida por «Lo destacado de hoy», igual para todos con una regla propia.
- **Índices de respiración y maquillaje:** el primero necesita la calidad del aire (ver arriba); el segundo no tiene
  una regla útil con los datos de Open‑Meteo.
- **Páginas web del proveedor, reporte de tiempo enviado a un servidor, búsqueda de actualizaciones, petición de
  valoración, grupos de seguidores, analítica, identificador publicitario y configuración remota:** Clima no tiene
  servidor, cuentas ni seguimiento (las opiniones siguen saliendo solo si tú las compartes).
- **Ver todas las apps instaladas:** permiso amplio que Clima no necesita.

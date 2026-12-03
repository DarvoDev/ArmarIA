# Evidencias de conexión con las APIs

Capturas tomadas en un emulador el 3 de diciembre de 2026 (la de quitar fondo, la misma noche). Todas las peticiones se hacen con **Volley**, y las respuestas de clima y calendario se guardan en **SQLite** antes de mostrarse.

| Servicio | Petición | Se guarda en |
|----------|----------|--------------|
| Clima (OpenWeatherMap) | `GET /data/2.5/weather` y `/forecast` | `clima_cache` (con el JSON original en `json_crudo`) |
| Calendario (MockAPI) | `GET`, `POST`, `PUT` y `DELETE /eventos` | `evento` |
| Quitar fondo | `POST /remove` con la foto | archivo PNG y `prenda.ruta_sin_fondo` |

## Con conexión

| Sincronización | Inicio | Agenda del calendario | Foto sin fondo |
|---|---|---|---|
| ![](evidencias/1_sincronizado.jpg) | ![](evidencias/2_inicio.jpg) | ![](evidencias/3_agenda.jpg) | ![](evidencias/7_fondo_removido.jpg) |

Parte de una respuesta real del clima, tal como quedó en `clima_cache.json_crudo`:

```json
{"weather":[{"id":802,"main":"Clouds","description":"nubes dispersas"}],
 "main":{"temp":12.87,"feels_like":12.82,"pressure":1018,"humidity":100},
 "wind":{"speed":0,"deg":0},"name":"Guadalajara","cod":200}
```

## Cuando algo falla

En los cuatro casos la app siguió abierta y conservó los datos guardados en SQLite.

| Prueba | Cómo se provocó | Qué ve el usuario |
|--------|-----------------|-------------------|
| Sin conexión | Modo avión | Aviso con *Reintentar* y los últimos datos guardados |
| Tiempo agotado | Se bloqueó el tráfico HTTPS del emulador | *El servicio de clima tardó demasiado en responder* |
| HTTP 401 | Llave de clima falsa | *La llave del servicio de clima no es válida* |
| JSON inválido | La URL del calendario apuntó a una página HTML | *Respuesta inválida del servicio de calendario* |

| Sin conexión | Tiempo agotado | HTTP 401 y JSON inválido |
|---|---|---|
| ![](evidencias/4_sin_conexion.jpg) | ![](evidencias/5_timeout.jpg) | ![](evidencias/6_error_http_y_json.jpg) |

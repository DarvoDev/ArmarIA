package com.example.armariointeligente.network;

import android.content.Context;
import android.util.Log;

import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.RetryPolicy;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.StringRequest;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.utils.Callback;
import com.example.armariointeligente.utils.Constantes;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cliente del calendario mock (mockapi.com, proyecto "armaria"). Dueño: Integrante 3.
 *
 * <p>Habla con el servidor: listar, crear, modificar y borrar eventos.
 * NO toca SQLite: comparar lo remoto con lo local (sincronizar) es tarea de ContextoRepository.
 *
 * <p>Forma de las respuestas de MockAPI (vista en pruebas reales):
 * <pre>
 * GET  /eventos       → 200 {"data": [ {evento}, {evento}, ... ]}
 * POST /eventos       → 201 {"data": {evento}}
 * PUT  /eventos/{id}  → 200 {"data": {evento}}          404 si ya no existe
 * DELETE /eventos/{id}→ 204 (sin cuerpo)                404 si ya no existe
 * </pre>
 */
public class CalendarioApi {

    private static final String TAG = "CalendarioApi";

    private final Context appContext;

    public CalendarioApi(Context context) {
        appContext = context.getApplicationContext();
    }

    // =====================================================================
    // Peticiones
    // =====================================================================

    /**
     * GET /eventos: todos los eventos del calendario remoto.
     *
     * @param cb onExito(lista, puede venir vacía) u onError(mensaje para el usuario).
     */
    public void listar(Callback<List<Evento>> cb) {
        if (!ApiConfig.hayLlaveCalendario()) {
            cb.onError("Falta configurar la llave del servicio de calendario");
            return;
        }

        PeticionJson peticion = new PeticionJson(
                Request.Method.GET,
                ApiConfig.CALENDARIO_EVENTOS,
                null,
                respuesta -> {
                    List<Evento> eventos;
                    try {
                        eventos = listaDesdeRespuesta(respuesta);
                    } catch (JSONException e) {
                        // Todo o nada: no se entrega una lista a medias (ver listaDesdeRespuesta).
                        Log.e(TAG, "JSON inesperado de GET /eventos: " + respuesta, e);
                        cb.onError("Respuesta inválida del servicio de calendario");
                        return;
                    }
                    Log.d(TAG, "GET /eventos: " + eventos.size() + " eventos");
                    cb.onExito(eventos);
                },
                error -> {
                    registrarError("GET /eventos", error);
                    cb.onError(ErroresRed.mensaje(error, "calendario"));
                });

        enviar(peticion, ApiConfig.politicaReintentos());
    }

    /**
     * POST /eventos: sube un evento nuevo.
     *
     * @param cb onExito(el evento como quedó en el servidor, con su idRemoto y actualizado)
     *           u onError(mensaje). Quien llama guarda ese idRemoto en SQLite.
     */
    public void crear(Evento evento, Callback<Evento> cb) {
        if (!ApiConfig.hayLlaveCalendario()) {
            cb.onError("Falta configurar la llave del servicio de calendario");
            return;
        }
        JSONObject cuerpo;
        try {
            cuerpo = aJson(evento);
        } catch (JSONException e) {
            cb.onError("No se pudo preparar el evento para enviarlo");
            return;
        }

        PeticionJson peticion = new PeticionJson(
                Request.Method.POST,
                ApiConfig.CALENDARIO_EVENTOS,
                cuerpo, // el JSON que se manda en el cuerpo
                respuesta -> entregarUno(respuesta, "POST /eventos", cb),
                error -> {
                    registrarError("POST /eventos", error);
                    cb.onError(ErroresRed.mensaje(error, "calendario"));
                });

        // SIN reintentos: un POST repetido crearía el evento dos veces.
        enviar(peticion, ApiConfig.politicaSinReintentos());
    }

    /**
     * PUT /eventos/{idRemoto}: reemplaza el evento en el servidor con los datos de {@code evento}.
     *
     * @param cb onExito(el evento como quedó en el servidor) u onError(mensaje).
     */
    public void actualizar(Evento evento, Callback<Evento> cb) {
        if (!ApiConfig.hayLlaveCalendario()) {
            cb.onError("Falta configurar la llave del servicio de calendario");
            return;
        }
        if (evento.getIdRemoto() == null) {
            // Es un evento solo local: el servidor no sabe cuál es. Se usa crear() en su lugar.
            cb.onError("El evento no está en el calendario remoto");
            return;
        }
        JSONObject cuerpo;
        try {
            cuerpo = aJson(evento);
        } catch (JSONException e) {
            cb.onError("No se pudo preparar el evento para enviarlo");
            return;
        }

        PeticionJson peticion = new PeticionJson(
                Request.Method.PUT,
                ApiConfig.urlEvento(evento.getIdRemoto()),
                cuerpo,
                respuesta -> entregarUno(respuesta, "PUT /eventos", cb),
                error -> {
                    registrarError("PUT /eventos", error);
                    if (ErroresRed.codigoHttp(error) == 404) {
                        cb.onError("El evento ya no existe en el calendario remoto");
                    } else {
                        cb.onError(ErroresRed.mensaje(error, "calendario"));
                    }
                });

        // PUT sí se puede reintentar: mandar lo mismo dos veces deja el mismo resultado.
        enviar(peticion, ApiConfig.politicaReintentos());
    }

    /**
     * DELETE /eventos/{idRemoto}: borra el evento del servidor.
     *
     * <p>Un 404 cuenta como ÉXITO: si ya no existía, el objetivo ("que no esté allá") ya se
     * cumple. Repetir el borrado da el mismo resultado (idempotencia).
     *
     * @param cb onExito(null) u onError(mensaje).
     */
    public void eliminar(String idRemoto, Callback<Void> cb) {
        if (!ApiConfig.hayLlaveCalendario()) {
            cb.onError("Falta configurar la llave del servicio de calendario");
            return;
        }
        if (idRemoto == null) {
            cb.onExito(null); // nunca se subió: no hay nada que borrar allá
            return;
        }

        // StringRequest y no JsonObjectRequest: el 204 llega SIN cuerpo, y convertir "nada"
        // en JSON daría ParseError aunque el borrado haya funcionado.
        PeticionTexto peticion = new PeticionTexto(
                Request.Method.DELETE,
                ApiConfig.urlEvento(idRemoto),
                respuesta -> {
                    Log.d(TAG, "DELETE /eventos/" + idRemoto + ": borrado");
                    cb.onExito(null);
                },
                error -> {
                    if (ErroresRed.codigoHttp(error) == 404) {
                        Log.d(TAG, "DELETE /eventos/" + idRemoto + ": ya no existía (404, se toma como éxito)");
                        cb.onExito(null);
                        return;
                    }
                    registrarError("DELETE /eventos", error);
                    cb.onError(ErroresRed.mensaje(error, "calendario"));
                });

        enviar(peticion, ApiConfig.politicaReintentos());
    }

    // ---------------------------------------------------------------------

    /** Común a POST y PUT: la respuesta trae {"data": {evento}}. */
    private static void entregarUno(JSONObject respuesta, String operacion, Callback<Evento> cb) {
        Evento evento;
        try {
            evento = unoDesdeRespuesta(respuesta);
        } catch (JSONException e) {
            Log.e(TAG, "JSON inesperado de " + operacion + ": " + respuesta, e);
            cb.onError("Respuesta inválida del servicio de calendario");
            return;
        }
        Log.d(TAG, operacion + ": ok, id " + evento.getIdRemoto());
        cb.onExito(evento);
    }

    private static void registrarError(String operacion, VolleyError error) {
        Log.e(TAG, "Falló " + operacion + " (" + error.getClass().getSimpleName()
                + ", HTTP " + ErroresRed.codigoHttp(error) + ")", error);
    }

    /** Último paso de toda petición: política de reintentos, etiqueta y a la cola de Volley. */
    private void enviar(Request<?> peticion, RetryPolicy politica) {
        peticion.setRetryPolicy(politica);
        peticion.setTag(TAG);
        VolleySingleton.getInstance(appContext).agregar(peticion);
    }

    /**
     * Un JsonObjectRequest que además manda la llave de MockAPI en el encabezado.
     *
     * <p>Volley pide los encabezados de cada petición llamando a {@code getHeaders()} justo antes
     * de enviarla; aquí se sobrescribe para agregar {@code x-api-key}. Así la llave va en
     * UN solo lugar y ningún método del calendario puede olvidarla.
     */
    private static class PeticionJson extends JsonObjectRequest {

        PeticionJson(int metodo, String url, JSONObject cuerpo,
                     Response.Listener<JSONObject> exito, Response.ErrorListener error) {
            super(metodo, url, cuerpo, exito, error);
        }

        @Override
        public Map<String, String> getHeaders() {
            return encabezados();
        }
    }

    /** Igual que PeticionJson, pero la respuesta se recibe como texto (para el DELETE sin cuerpo). */
    private static class PeticionTexto extends StringRequest {

        PeticionTexto(int metodo, String url,
                      Response.Listener<String> exito, Response.ErrorListener error) {
            super(metodo, url, exito, error);
        }

        @Override
        public Map<String, String> getHeaders() {
            return encabezados();
        }
    }

    /** Encabezados comunes de todas las peticiones al calendario. */
    private static Map<String, String> encabezados() {
        Map<String, String> h = new HashMap<>();
        h.put(ApiConfig.HEADER_API_KEY, ApiConfig.CALENDARIO_KEY);
        h.put("Accept", "application/json");
        return h;
    }

    // =====================================================================
    // JSON → Evento (al LEER lo que manda el servidor)
    // =====================================================================

    /**
     * Respuesta de GET /eventos → lista de eventos.
     *
     * <p>TODO O NADA: si un solo evento viene mal, se lanza JSONException y se descarta la
     * respuesta entera. Si se saltara el evento roto, la sincronización creería que ya no
     * existe y lo marcaría CANCELADO por error.
     */
    static List<Evento> listaDesdeRespuesta(JSONObject respuesta) throws JSONException {
        JSONArray data = respuesta.getJSONArray("data");
        List<Evento> lista = new ArrayList<>();
        for (int i = 0; i < data.length(); i++) {
            lista.add(desdeJson(data.getJSONObject(i)));
        }
        return lista;
    }

    /** Respuesta de POST o PUT → el evento que guardó el servidor (ya con su id). */
    static Evento unoDesdeRespuesta(JSONObject respuesta) throws JSONException {
        return desdeJson(respuesta.getJSONObject("data"));
    }

    /** Un evento del servidor → objeto Evento. Sin id local ni usuario: los pone el repositorio. */
    static Evento desdeJson(JSONObject json) throws JSONException {
        Evento e = new Evento();

        // Obligatorios: sin id no se puede sincronizar; sin título ni inicio no es un evento.
        e.setIdRemoto(json.getString("id"));
        e.setTitulo(json.getString("titulo"));
        e.setInicio(leerFecha(json.getString("inicio")));

        // Opcionales.
        String fin = texto(json, "fin");
        long finMillis = fin != null ? leerFecha(fin) : 0;
        e.setFin(finMillis > e.getInicio() ? finMillis : 0); // un fin antes del inicio no tiene sentido
        e.setUbicacion(texto(json, "ubicacion"));
        e.setCodigo(normalizarCodigo(texto(json, "codigo")));
        e.setAireLibre(json.optBoolean("aireLibre", false));

        // updatedAt lo pone el servidor en cada cambio: es lo que se compara para detectar MODIFICADO.
        String actualizado = texto(json, "updatedAt");
        e.setActualizado(actualizado != null ? leerFecha(actualizado) : 0);

        // Esto no viene en el JSON: lo sabemos porque vino del servidor.
        e.setOrigen("CALENDARIO");
        e.setEstado(Constantes.EVENTO_ACTIVO);
        return e;
    }

    // =====================================================================
    // Evento → JSON (al MANDAR con POST o PUT)
    // =====================================================================

    /**
     * Cuerpo para POST / PUT. Va COMPLETO siempre: en MockAPI, un PUT rellena al azar los
     * campos que falten. Lo vacío se manda como null (el mock lo acepta y lo guarda así).
     * No se mandan id ni updatedAt: esos los pone el servidor.
     */
    static JSONObject aJson(Evento e) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("titulo", e.getTitulo());
        json.put("inicio", escribirFecha(e.getInicio()));
        json.put("fin", e.getFin() > 0 ? escribirFecha(e.getFin()) : JSONObject.NULL);
        json.put("ubicacion", e.getUbicacion() != null ? e.getUbicacion() : JSONObject.NULL);
        json.put("codigo", normalizarCodigo(e.getCodigo()));
        json.put("aireLibre", e.isAireLibre());
        return json;
    }

    // =====================================================================
    // Fechas: texto ISO 8601 ↔ milisegundos
    // =====================================================================

    /**
     * Formatos que puede mandar el servidor, del más al menos específico:
     * <ul>
     *   <li>"2026-12-03T01:28:02.277Z"   → updatedAt y datos al azar (milisegundos, UTC)</li>
     *   <li>"2026-12-02T15:00:00-06:00"  → los que creamos nosotros (con zona horaria)</li>
     *   <li>"2026-12-02T15:00:00"        → si alguien edita el mock a mano sin zona: hora local</li>
     * </ul>
     * Se usa SimpleDateFormat porque java.time necesita API 26 y el proyecto soporta desde la 24.
     */
    private static final String[] FORMATOS = {
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
    };

    /** Texto ISO → milisegundos. Si ningún formato encaja, JSONException (= respuesta inválida). */
    static long leerFecha(String texto) throws JSONException {
        for (String formato : FORMATOS) {
            // SimpleDateFormat no es seguro entre hilos: se crea uno nuevo en cada uso.
            SimpleDateFormat sdf = new SimpleDateFormat(formato, Locale.US);
            sdf.setLenient(false);
            ParsePosition pos = new ParsePosition(0);
            Date fecha = sdf.parse(texto, pos);
            // Solo vale si se leyó el texto COMPLETO. Si no, "…15:00:00-06:00" encajaría en el
            // formato sin zona ignorando el "-06:00" y la hora saldría corrida 6 horas.
            if (fecha != null && pos.getIndex() == texto.length()) {
                return fecha.getTime();
            }
        }
        throw new JSONException("Fecha con formato desconocido: " + texto);
    }

    /** Milisegundos → "2026-12-02T15:00:00-06:00" con la zona horaria del teléfono. */
    static String escribirFecha(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date(millis));
    }

    // =====================================================================
    // Auxiliares
    // =====================================================================

    /**
     * Texto de un campo, o null si falta o vale null.
     * (optString de Android devuelve el texto "null" cuando el valor es null: por eso este método.)
     */
    private static String texto(JSONObject json, String campo) throws JSONException {
        if (json.isNull(campo)) return null; // isNull = no existe, o vale null
        String valor = json.getString(campo).trim();
        return valor.isEmpty() ? null : valor;
    }

    /** Solo se aceptan los códigos que entiende el generador; cualquier otro cuenta como CASUAL. */
    static String normalizarCodigo(String codigo) {
        if (codigo == null) return Constantes.CODIGO_CASUAL;
        String c = codigo.trim().toUpperCase(Locale.ROOT);
        switch (c) {
            case Constantes.CODIGO_CASUAL:
            case Constantes.CODIGO_SMART:
            case Constantes.CODIGO_FORMAL:
            case Constantes.CODIGO_DEPORTE:
            case Constantes.CODIGO_FIESTA:
                return c;
            default:
                return Constantes.CODIGO_CASUAL;
        }
    }
}
